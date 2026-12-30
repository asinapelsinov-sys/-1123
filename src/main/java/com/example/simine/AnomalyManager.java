package com.example.simine;

import com.example.simine.network.AnomalyPayload;
import com.example.simine.network.EchoHitPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** Временные аномалии: сервер только хранит их места, всё остальное делает клиент (AnomalyClient). */
public final class AnomalyManager {

    private static final int LIMIT = 32;

    private AnomalyManager() {}

    private static final class Store extends SavedData {
        private final List<AnomalyPayload.Spot> spots = new ArrayList<>();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (AnomalyPayload.Spot s : spots) {
                CompoundTag one = new CompoundTag();
                one.putString("dimension", s.dimension().toString());
                one.putDouble("x", s.x());
                one.putDouble("y", s.y());
                one.putDouble("z", s.z());
                list.add(one);
            }
            tag.put("spots", list);
            return tag;
        }

        private static Store load(CompoundTag tag, HolderLookup.Provider registries) {
            Store store = new Store();
            ListTag list = tag.getList("spots", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag one = list.getCompound(i);
                store.spots.add(new AnomalyPayload.Spot(ResourceLocation.parse(one.getString("dimension")),
                        one.getDouble("x"), one.getDouble("y"), one.getDouble("z")));
            }
            return store;
        }
    }

    private static final Map<UUID, Long> LAST_ECHO_HIT = new HashMap<>();

    /** Удар копии настоящий: достаётся мобу перед ней и засчитывается хозяину. */
    private static void echoHit(ServerPlayer player, EchoHitPayload hit) {
        ServerLevel level = player.serverLevel();
        Vec3 from = new Vec3(hit.x(), hit.y(), hit.z());
        if (player.isSpectator() || !player.isAlive() || player.distanceToSqr(from) > 48 * 48) return;
        boolean inAnomaly = store(player.server).spots.stream().anyMatch(s ->
                s.dimension().equals(level.dimension().location()) && from.distanceToSqr(s.x(), s.y(), s.z()) <= 36);
        long now = level.getGameTime();
        if (!inAnomaly || now - LAST_ECHO_HIT.getOrDefault(player.getUUID(), -100L) < 5) return;
        LAST_ECHO_HIT.put(player.getUUID(), now);

        Vec3 eye = from.add(0, 1.62, 0);
        Vec3 end = eye.add(Vec3.directionFromRotation(hit.pitch(), hit.yaw()).scale(3.5));
        Mob target = null;
        double best = Double.MAX_VALUE;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(eye, end).inflate(1.0))) {
            if (mob instanceof TamableAnimal pet && pet.isTame()) continue;
            AABB box = mob.getBoundingBox().inflate(0.3);
            if (!box.contains(eye) && box.clip(eye, end).isEmpty()) continue;
            double distance = mob.distanceToSqr(from);
            if (distance < best) {
                best = distance;
                target = mob;
            }
        }
        if (target == null) return;
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.75F;
        if (target.hurt(level.damageSources().playerAttack(player), damage)) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    Sfx.of("entity.player.attack.sweep"), SoundSource.PLAYERS, 1.0F, 0.7F);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY(0.5), target.getZ(),
                    20, 0.3, 0.3, 0.3, 0.05);
        }
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(EchoHitPayload.TYPE,
                (payload, context) -> echoHit(context.player(), payload));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                sender.sendPacket(new AnomalyPayload(List.copyOf(store(server).spots))));
    }

    private static Store store(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Store::new, Store::load, null), "simine_anomalies");
    }

    /** Аномалия появляется там, где стоит нажавший кнопку. */
    static void create(ServerPlayer player) {
        Store store = store(player.server);
        if (store.spots.size() >= LIMIT) return;
        store.spots.add(new AnomalyPayload.Spot(player.level().dimension().location(),
                player.getX(), player.getY(), player.getZ()));
        store.setDirty();
        sync(player.server);
    }

    static void clear(MinecraftServer server) {
        Store store = store(server);
        store.spots.clear();
        store.setDirty();
        sync(server);
    }

    private static void sync(MinecraftServer server) {
        AnomalyPayload payload = new AnomalyPayload(List.copyOf(store(server).spots));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, payload);
    }
}
