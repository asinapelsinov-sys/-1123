package com.example.simine;

import com.example.simine.network.HaloPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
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
    private static final int EATING_TICKS = 40;

    private static final Map<UUID, Integer> EATING = new HashMap<>();

    private HaloManager() {}

    public static void init() {
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, killer, killed) -> {
            if (killer instanceof ServerPlayer player && killed instanceof Mob) onKill(player);
        });
        ServerTickEvents.END_SERVER_TICK.register(HaloManager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer joined = handler.getPlayer();
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                sender.sendPacket(new HaloPayload(other.getUUID(), score(other).get(), EATING.containsKey(other.getUUID())));
            }
            int stage = score(joined).get();
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other != joined) ServerPlayNetworking.send(other, new HaloPayload(joined.getUUID(), stage, false));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            // вышел посреди пожирания - голова всё равно считается съеденной
            if (EATING.remove(handler.getPlayer().getUUID()) != null) score(handler.getPlayer()).set(DEVOURED);
        });
    }

    static void give(ServerPlayer player) {
        ScoreAccess halo = score(player);
        if (halo.get() == 0) halo.set(1);
        sync(player);
    }

    static void remove(ServerPlayer player) {
        EATING.remove(player.getUUID());
        score(player).set(0);
        sync(player);
    }

    private static void onKill(ServerPlayer player) {
        ScoreAccess halo = score(player);
        int stage = halo.get();
        if (stage == 0 || !player.isAlive() || EATING.containsKey(player.getUUID())) return;
        if (stage == DEVOURED || stage >= KILLS_TO_DIE) {
            EATING.put(player.getUUID(), EATING_TICKS);
        } else {
            halo.set(stage + 1);
        }
        sync(player);
    }

    private static void tick(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Integer>> it = EATING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> entry = it.next();
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() > 0) continue;
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) continue;
            score(player).set(DEVOURED);
            if (player.isAlive()) {
                server.getPlayerList().broadcastSystemMessage(
                        Component.translatable("message.simine.halo.death", player.getDisplayName()), false);
                player.kill();
            }
            sync(player);
        }
    }

    private static void sync(ServerPlayer player) {
        HaloPayload payload = new HaloPayload(player.getUUID(), score(player).get(), EATING.containsKey(player.getUUID()));
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) ServerPlayNetworking.send(other, payload);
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
