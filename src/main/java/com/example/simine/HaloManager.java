package com.example.simine;

import com.example.simine.network.HaloPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Зубастый нимб. Стадия хранится в очках мира: 0 - нимба нет; 1..8 - нимб есть, убито (стадия - 1) мобов;
 * 9 - голову уже съели, нимб так и сидит в ней, и каждое следующее убийство снова кончается пожиранием.
 */
public final class HaloManager {

    public static final int DEVOURED = 9;
    private static final int KILLS_TO_DIE = 8;   // 5 - нимб садится на голову, ещё 3 - съедает её
    private static final int EATING_TICKS = 190;   // длина катсцены смерти
    private static final int TAUNTS = 21;
    private static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "halo"));

    private static final Map<UUID, Integer> EATING = new HashMap<>();

    private HaloManager() {}

    public static void init() {
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, killer, killed) -> {
            if (killer instanceof ServerPlayer player && killed instanceof Mob) onKill(player);
        });
        ServerTickEvents.END_SERVER_TICK.register(HaloManager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer joined = handler.getPlayer();
            // в списке игроков самого вошедшего в этот момент ещё нет - его нимб шлём отдельно
            sender.sendPacket(new HaloPayload(joined.getUUID(), score(joined).get(), false, false, -1));
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other == joined) continue;
                sender.sendPacket(new HaloPayload(other.getUUID(), score(other).get(), EATING.containsKey(other.getUUID()), false, -1));
            }
            int stage = score(joined).get();
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other != joined) ServerPlayNetworking.send(other, new HaloPayload(joined.getUUID(), stage, false, false, -1));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            // вышел посреди пожирания - голова всё равно считается съеденной
            if (EATING.remove(handler.getPlayer().getUUID()) != null) score(handler.getPlayer()).set(DEVOURED);
        });
    }

    static void give(ServerPlayer player) {
        ScoreAccess halo = score(player);
        boolean fresh = halo.get() == 0;
        if (fresh) halo.set(1);
        sync(player, fresh, -1);
    }

    static void remove(ServerPlayer player) {
        EATING.remove(player.getUUID());
        score(player).set(0);
        sync(player, false, -1);
    }

    private static void onKill(ServerPlayer player) {
        ScoreAccess halo = score(player);
        int stage = halo.get();
        if (stage == 0 || !player.isAlive() || EATING.containsKey(player.getUUID())) return;
        if (stage == DEVOURED || stage >= KILLS_TO_DIE) {
            EATING.put(player.getUUID(), EATING_TICKS);
            player.stopRiding();
        } else {
            halo.set(stage + 1);
        }
        sync(player, false, player.getRandom().nextInt(TAUNTS));
    }

    private static void tick(MinecraftServer server) {
        // раз в несколько секунд напоминаем всем о нимбах: так они не теряются после перезахода или смены мира
        if (server.getTickCount() % 100 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (score(player).get() != 0) sync(player, false, -1);
            }
        }
        for (Iterator<Map.Entry<UUID, Integer>> it = EATING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> entry = it.next();
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() > 0) {
                // пока идёт катсцена, жертву нельзя ни убить раньше времени, ни увести с места
                ServerPlayer held = server.getPlayerList().getPlayer(entry.getKey());
                if (held != null && held.isAlive()) {
                    held.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 10, 4, false, false));
                    held.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 6, false, false));
                }
                continue;
            }
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) continue;
            score(player).set(DEVOURED);
            if (player.isAlive()) {
                // свой тип урона даёт одну-единственную надпись о смерти
                Holder<DamageType> type = player.serverLevel().registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE);
                player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                player.invulnerableTime = 0;
                player.hurt(new DamageSource(type), Float.MAX_VALUE);
                if (player.isAlive()) player.kill();
                Achievements.grant(player, "angelic");
            }
            sync(player, false, -1);
        }
    }

    /** Двойной пробел: катсцена обрывается, смерть наступает сразу. */
    static void skip(ServerPlayer player) {
        EATING.computeIfPresent(player.getUUID(), (id, left) -> 1);
    }

    /** taunt - номер укора; его получает только сам убийца. */
    private static void sync(ServerPlayer player, boolean appear, int taunt) {
        int stage = score(player).get();
        boolean eating = EATING.containsKey(player.getUUID());
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(other,
                    new HaloPayload(player.getUUID(), stage, eating, appear, other == player ? taunt : -1));
        }
    }

    private static ScoreAccess score(ServerPlayer player) {
        Scoreboard board = player.getScoreboard();
        Objective objective = board.getObjective("simine_halo");
        if (objective == null) {
            objective = board.addObjective("simine_halo", ObjectiveCriteria.DUMMY, Component.literal("simine_halo"),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
        }
        return board.getOrCreatePlayerScore(player, objective);
    }
}
