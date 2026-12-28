package com.example.simine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static com.example.simine.GateTimeline.*;

/**
 * Адские врата. Вся анимация считается по возрасту сущности (см. GateTimeline и GatePose).
 * mode 0 - ведут в адское казино, mode 1 - обратно. life - сколько тиков врата открыты (-1 - всегда).
 */
public class HellGate extends Entity {

    private static final EntityDataAccessor<Integer> MODE =
            SynchedEntityData.defineId(HellGate.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE =
            SynchedEntityData.defineId(HellGate.class, EntityDataSerializers.INT);
    /** Время мира в момент появления: по нему считается анимация, чтобы она не начиналась заново у клиента. */
    private static final EntityDataAccessor<Long> BORN =
            SynchedEntityData.defineId(HellGate.class, EntityDataSerializers.LONG);

    /** Клиентский тик (частицы), назначается в клиентской части. */
    public static Consumer<HellGate> clientTicker = gate -> { };

    /** Сколько тиков каждый игрок уже стоит в проёме. */
    private final Map<UUID, Integer> inside = new HashMap<>();
    /** По какую сторону от плоскости врат игрок был тик назад: так ловим тех, кто проскочил проём на бегу. */
    private final Map<UUID, Double> depth = new HashMap<>();

    public HellGate(EntityType<? extends HellGate> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public void begin(double x, double y, double z, float yaw, int mode, int life) {
        this.moveTo(x, y, z, yaw, 0.0F);
        this.entityData.set(MODE, mode);
        this.entityData.set(LIFE, life);
        this.entityData.set(BORN, level().getGameTime());
    }

    /** Сразу открытые врата, без повторной постройки. */
    public void openNow() {
        this.entityData.set(BORN, level().getGameTime() - OPEN_AT);
    }

    /** Возраст врат в тиках (по времени мира). */
    public int age() {
        long born = this.entityData.get(BORN);
        return born < 0 ? tickCount : (int) Math.max(0, level().getGameTime() - born);
    }

    public float age(float partial) {
        return age() + partial;
    }

    public int mode() { return this.entityData.get(MODE); }
    public int life() { return this.entityData.get(LIFE); }

    /** Тик, с которого врата закрываются. */
    public int closeAt() {
        return life() < 0 ? Integer.MAX_VALUE / 2 : life();
    }

    public boolean isOpen() {
        return age() >= OPEN_AT && age() < closeAt();
    }

    /** Куда смотрят врата (в эту сторону выходят из них). */
    public Vec3 front() {
        return Vec3.directionFromRotation(0.0F, getYRot());
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTicker.accept(this);
            return;
        }
        int t = age();
        int close = closeAt();
        if (t == 2) sound("block.beacon.activate", 0.8F, 0.6F);
        if (t == 16) sound("block.deepslate.place", 1.6F, 0.5F);
        if (t == 30 || t == 40) sound("block.stone.place", 1.3F, 0.6F);
        if (t == 55) sound("block.anvil.land", 0.9F, 0.5F);
        if (t == 76) sound("block.amethyst_cluster.break", 1.2F, 0.6F);
        if (t == 90) sound("entity.evoker.prepare_summon", 1.0F, 0.7F);
        if (t == 106) sound("block.iron_door.open", 1.0F, 0.5F);
        if (t == 114) sound("block.portal.trigger", 0.7F, 1.1F);
        if (t == OPEN_AT) sound("block.end_portal_frame.fill", 1.2F, 0.7F);
        if (isOpen() && t % 80 == 0) sound("block.portal.ambient", 0.8F, 0.9F);
        if (t == close) sound("block.portal.travel", 0.4F, 1.6F);
        if (t == close + 8) sound("block.iron_door.close", 1.0F, 0.5F);
        if (t == close + 32) sound("block.deepslate.break", 1.5F, 0.5F);
        if (life() >= 0 && t >= close + CLOSE_LEN) {
            discard();
            return;
        }
        if (isOpen()) checkPlayers();
        else inside.clear();
    }

    /**
     * Проём большой и начинается от земли: достаточно просто пройти сквозь врата
     * (по бокам 1.25, в глубину 1.2, по высоте от -1.5 до +3.6 блока от основания).
     */
    private void checkPlayers() {
        Vec3 f = front();
        Vec3 side = new Vec3(f.z, 0.0, -f.x);
        AABB search = new AABB(position(), position()).inflate(4.0, 5.0, 4.0);
        List<ServerPlayer> players = level().getEntitiesOfClass(ServerPlayer.class, search);
        for (ServerPlayer player : players) {
            Vec3 rel = player.position().subtract(position());
            double d = rel.dot(f);
            boolean lane = Math.abs(rel.dot(side)) < 1.7 && rel.y > -1.8 && rel.y < 4.0;
            Double before = lane ? depth.put(player.getUUID(), d) : depth.remove(player.getUUID());
            if (lane && before != null && before * d < 0 && Math.abs(before - d) < 4.0) {
                inside.remove(player.getUUID());
                HellTravel.enter(player, this);
                continue;
            }
            boolean in = lane && Math.abs(d) < 1.4;
            if (!in) {
                inside.remove(player.getUUID());
                continue;
            }
            int ticks = inside.merge(player.getUUID(), 1, Integer::sum);
            if (ticks >= 2) {
                inside.remove(player.getUUID());
                HellTravel.enter(player, this);
            }
        }
        for (Iterator<UUID> it = inside.keySet().iterator(); it.hasNext(); ) {
            UUID id = it.next();
            if (players.stream().noneMatch(p -> p.getUUID().equals(id))) it.remove();
        }
    }

    private void sound(String id, float volume, float pitch) {
        level().playSound(null, blockPosition(), Sfx.of(id), SoundSource.BLOCKS, volume, pitch);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MODE, 0);
        builder.define(LIFE, 700);
        builder.define(BORN, -1L);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
