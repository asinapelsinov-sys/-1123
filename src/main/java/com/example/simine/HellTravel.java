package com.example.simine;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Переходы через Адские врата: в казино и обратно. Место возврата хранится в тегах игрока. */
public final class HellTravel {

    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hell_casino"));

    private static final String TAG = "simine_return|";
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    private HellTravel() {}

    public static void enter(ServerPlayer player, HellGate gate) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        long now = server.getTickCount();
        // счётчик тиков сервера обнуляется при смене мира, а эта таблица живёт дольше: старую запись не слушаем
        long until = COOLDOWN.getOrDefault(player.getUUID(), 0L);
        if (until > now && until - now <= 40) return;
        COOLDOWN.put(player.getUUID(), now + 40);
        if (gate.mode() == 0) toCasino(player, gate, server);
        else exit(player);
    }

    private static void toCasino(ServerPlayer player, HellGate gate, MinecraftServer server) {
        ServerLevel casino = server.getLevel(DIM);
        if (casino == null) {
            player.displayClientMessage(Component.translatable("message.simine.gate.no_dimension"), true);
            return;
        }
        Vec3 back = gate.position().add(gate.front().scale(3.2));
        for (String tag : new ArrayList<>(player.getTags())) {
            if (tag.startsWith(TAG)) player.removeTag(tag);
        }
        player.addTag(TAG + player.serverLevel().dimension().location() + "|" + back.x + "|" + back.y + "|" + back.z
                + "|" + gate.getYRot());
        HellCasino.prepare(casino);
        player.teleportTo(casino, HellCasino.ARRIVE_X, HellCasino.ARRIVE_Y, HellCasino.ARRIVE_Z, 180.0F, 0.0F);
        HellCasino.spawnResidents(casino);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
        casino.playSound(null, player.blockPosition(), Sfx.of("block.portal.travel"), SoundSource.PLAYERS, 0.5F, 0.8F);
    }

    /** Возвращает игрока туда, откуда он вошёл (или к точке спавна мира). */
    public static void exit(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        ServerLevel target = server.overworld();
        double x = target.getSharedSpawnPos().getX() + 0.5;
        double y = target.getSharedSpawnPos().getY();
        double z = target.getSharedSpawnPos().getZ() + 0.5;
        float yaw = player.getYRot();
        for (String tag : new ArrayList<>(player.getTags())) {
            if (!tag.startsWith(TAG)) continue;
            player.removeTag(tag);
            try {
                String[] p = tag.substring(TAG.length()).split("\\|");
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(p[0])));
                if (level != null) {
                    target = level;
                    x = Double.parseDouble(p[1]);
                    y = Double.parseDouble(p[2]);
                    z = Double.parseDouble(p[3]);
                    yaw = Float.parseFloat(p[4]);
                }
            } catch (RuntimeException ignored) {
                // повреждённый тег: вернём к точке спавна мира
            }
        }
        player.teleportTo(target, x, y, z, yaw, 0.0F);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0));
        target.playSound(null, player.blockPosition(), Sfx.of("block.portal.travel"), SoundSource.PLAYERS, 0.5F, 1.2F);
    }
}
