package com.example.simine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Декорация казни: гигантская карта (kind 0) или огненное кольцо под игроком (kind 1). Живёт недолго. */
public class SceneProp extends Entity {

    public static final int GIANT_CARD = 0;
    public static final int FIRE_RING = 1;
    private static final int LIFE = 140;

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SceneProp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(SceneProp.class, EntityDataSerializers.LONG);

    public SceneProp(EntityType<? extends SceneProp> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public void begin(int kind, double x, double y, double z, float yaw) {
        this.moveTo(x, y, z, yaw, 0.0F);
        this.entityData.set(KIND, kind);
        this.entityData.set(BORN, level().getGameTime());
    }

    public int kind() { return this.entityData.get(KIND); }

    public float age(float partial) {
        long born = this.entityData.get(BORN);
        return born < 0 ? tickCount + partial : (float) (level().getGameTime() - born) + partial;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && age(0.0F) > LIFE) discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, GIANT_CARD);
        builder.define(BORN, -1L);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
