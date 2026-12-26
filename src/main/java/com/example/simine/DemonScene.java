package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Счётчик проигрышей в колесе и запуск сцены с демоном на каждом десятом. */
public class DemonScene {

    private static final int LOSSES = 10;
    private static final String OBJECTIVE = "simine_losses"; // хранится в мире
    private static final Set<UUID> PENDING = new HashSet<>();

    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "demon_gamble"));

    public static void onLoss(ServerPlayer player) {
        Scoreboard board = player.getServer().getScoreboard();
        Objective objective = board.getObjective(OBJECTIVE);
        if (objective == null) {
            objective = board.addObjective(OBJECTIVE, ObjectiveCriteria.DUMMY, Component.literal(OBJECTIVE),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
        }
        ScoreAccess score = board.getOrCreatePlayerScore(player, objective);
        int losses = score.get() + 1;
        if (losses >= LOSSES) {
            losses = 0;
            PENDING.add(player.getUUID()); // запускаем в конце тика, когда меню закончит работу
        }
        score.set(losses);
    }

    private static boolean inScene(ServerPlayer player) {
        return !player.serverLevel().getEntitiesOfClass(GamblerDemon.class, player.getBoundingBox().inflate(8.0),
                d -> d.targetId() == player.getId() && d.tickCount < DemonTimeline.KILL).isEmpty();
    }

    public static void kill(ServerPlayer player) {
        player.hurt(player.damageSources().source(DAMAGE), Float.MAX_VALUE);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (PENDING.isEmpty()) return;
            for (UUID id : PENDING) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null || !player.isAlive() || inScene(player)) continue;
                player.closeContainer();
                player.stopRiding();
                player.stopUsingItem();
                GamblerDemon demon = new GamblerDemon(ModEntities.GAMBLER_DEMON, player.serverLevel());
                demon.begin(player);
                player.serverLevel().addFreshEntity(demon);
                Achievements.grant(player, "where_is_my_head");   // «Где моя голова?»: демон в обычном мире
            }
            PENDING.clear();
        });
        // во время сцены жертву не может убить никто, кроме демона
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                !(victim instanceof ServerPlayer player) || source.is(DAMAGE) || !inScene(player));
    }
}
