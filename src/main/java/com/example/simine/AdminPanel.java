package com.example.simine;

import com.example.simine.network.AdminActionPayload;
import com.example.simine.network.AdminPayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Админ-панель (/siadmin). Пароль проверяет сервер: без него кнопки не действуют. */
public final class AdminPanel {

    public static final int OPEN = 1, LOGIN_RESULT = 2, VISION = 3, SIN = 4, MOON_EYE = 5;   // сервер -> клиент
    public static final int LOGIN = 1, SET_VISION = 2, SET_MIRROR = 3, SET_HALO = 4, HALO_SKIP = 5, ANOMALY_CREATE = 6, ANOMALY_CLEAR = 7, RIFT_OPEN = 8, BONES_CLEAR = 9, MOON_OPEN = 10, EYRI_CLEAR = 11, CLONE_SPAWN = 12;          // клиент -> сервер
    private static final String PASSWORD = "Marvel2001";

    private static final Set<UUID> AUTHORIZED = new HashSet<>();

    private AdminPanel() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("siadmin").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    send(player, OPEN, AUTHORIZED.contains(player.getUUID()) ? 1 : 0);
                    send(player, VISION, vision(player.server).get());
                    return 1;
                })));
        ServerPlayNetworking.registerGlobalReceiver(AdminActionPayload.TYPE,
                (payload, context) -> handle(context.player(), payload));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                send(handler.getPlayer(), VISION, vision(server).get()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                AUTHORIZED.remove(handler.getPlayer().getUUID()));
    }

    private static void handle(ServerPlayer player, AdminActionPayload payload) {
        if (payload.kind() == HALO_SKIP) {   // пропуск своей же катсцены: пароль не нужен
            HaloManager.skip(player);
        } else if (payload.kind() == LOGIN) {
            boolean ok = PASSWORD.equals(payload.text());
            if (ok) AUTHORIZED.add(player.getUUID());
            send(player, LOGIN_RESULT, ok ? 1 : 0);
        } else if (payload.kind() == SET_MIRROR && AUTHORIZED.contains(player.getUUID())) {
            MirrorManager.set(player.server, payload.value() != 0);
        } else if (payload.kind() == SET_HALO && AUTHORIZED.contains(player.getUUID())) {
            ServerPlayer target = player.server.getPlayerList().getPlayerByName(payload.text());
            if (target != null) {
                if (payload.value() != 0) HaloManager.give(target);
                else HaloManager.remove(target);
            }
        } else if (payload.kind() == CLONE_SPAWN && AUTHORIZED.contains(player.getUUID())) {
            ServerPlayer original = player.server.getPlayerList().getPlayerByName(payload.text());
            if (original != null) spawnClone(player, original);
        } else if (payload.kind() == EYRI_CLEAR && AUTHORIZED.contains(player.getUUID())) {
            ServerPlayer target = player.server.getPlayerList().getPlayerByName(payload.text());
            if (target != null) com.example.simine.mobs.EyriKeeper.clear(target);
        } else if (payload.kind() == ANOMALY_CREATE && AUTHORIZED.contains(player.getUUID())) {
            AnomalyManager.create(player);
        } else if (payload.kind() == ANOMALY_CLEAR && AUTHORIZED.contains(player.getUUID())) {
            AnomalyManager.clear(player.server);
        } else if (payload.kind() == RIFT_OPEN && AUTHORIZED.contains(player.getUUID())) {
            com.example.simine.bones.GodBones.summon(player);
        } else if (payload.kind() == BONES_CLEAR && AUTHORIZED.contains(player.getUUID())) {
            com.example.simine.bones.GodBones.clear(player.serverLevel());
        } else if (payload.kind() == MOON_OPEN && AUTHORIZED.contains(player.getUUID())) {
            net.minecraft.server.level.ServerLevel world = player.server.overworld();
            // та же формула, по которой игра ведёт луну по небу
            double height = -Math.cos(world.getTimeOfDay(1.0F) * Math.PI * 2);
            if (height < 0.15 || world.isRaining() || player.serverLevel() != world) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Луны сейчас не видно: нужна ясная ночь в обычном мире"), false);
            } else {
                for (ServerPlayer other : player.server.getPlayerList().getPlayers()) send(other, MOON_EYE, 0);
            }
        } else if (payload.kind() == SET_VISION && AUTHORIZED.contains(player.getUUID())) {
            int on = payload.value() != 0 ? 1 : 0;
            if (vision(player.server).get() == on) return;
            vision(player.server).set(on);
            // 2 и 3 - «с эффектами»: клиент проиграет переход и закроет открытую админ-панель
            for (ServerPlayer other : player.server.getPlayerList().getPlayers()) send(other, VISION, on == 1 ? 2 : 3);
        }
    }

    static boolean visionOn(MinecraftServer server) {
        return vision(server).get() != 0;
    }

    /** Состояние хранится в таблице очков мира, поэтому переживает перезапуск. */
    private static ScoreAccess vision(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        Objective objective = board.getObjective("simine_admin");
        if (objective == null) {
            objective = board.addObjective("simine_admin", ObjectiveCriteria.DUMMY, Component.literal("simine_admin"),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
        }
        return board.getOrCreatePlayerScore(ScoreHolder.forNameOnly("#vision"), objective);
    }

    private static void send(ServerPlayer player, int kind, int value) {
        ServerPlayNetworking.send(player, new AdminPayload(kind, value, ""));
    }
    /** Портал с копией открывается в нескольких шагах перед тем, кто нажал кнопку. */
    private static void spawnClone(ServerPlayer admin, ServerPlayer original) {
        net.minecraft.server.level.ServerLevel level = admin.serverLevel();
        com.example.simine.boss.EvilCloneEntity clone = com.example.simine.boss.ModBoss.CLONE.create(level);
        if (clone == null) return;
        net.minecraft.world.phys.Vec3 ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, admin.getYRot());
        float yaw = admin.getYRot() + 180.0F;
        double distance = 5;
        do {   // не в стене: при нехватке места подходим ближе
            clone.moveTo(admin.getX() + ahead.x * distance, admin.getY(), admin.getZ() + ahead.z * distance, yaw, 0);
            distance -= 1;
        } while (!level.noCollision(clone) && distance > 0);
        clone.yBodyRot = yaw;
        clone.yHeadRot = yaw;
        clone.plant(original);
        level.addFreshEntity(clone);
        level.playSound(null, clone.blockPosition(), Sfx.of("block.portal.travel"),
                net.minecraft.sounds.SoundSource.HOSTILE, 0.35F, 1.4F);
    }
}
