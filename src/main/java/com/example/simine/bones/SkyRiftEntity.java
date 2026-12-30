package com.example.simine.bones;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Расщелина в небе. Сама сущность стоит на земле, рисуется на высоте HEIGHT. */
public class SkyRiftEntity extends Entity {

    public static final int HEIGHT = 42;
    public static final int LIFE = 210;

    private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(SkyRiftEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(SkyRiftEntity.class, EntityDataSerializers.FLOAT);

    public SkyRiftEntity(EntityType<? extends SkyRiftEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    void begin(float yaw) {
        entityData.set(BORN, level().getGameTime());
        entityData.set(YAW, yaw);
    }

    public float yaw() { return entityData.get(YAW); }

    public float age(float partial) {
        return (float) (level().getGameTime() - entityData.get(BORN)) + partial;
    }

    @Override
    public void tick() {
        super.tick();
        float age = age(0.0F);
        if (!level().isClientSide) {
            if (age > LIFE) discard();
            return;
        }
        for (int i = 0; i < 8; i++) {
            double along = (random.nextDouble() - 0.5) * 36;
            level().addParticle(ParticleTypes.REVERSE_PORTAL, true, getX() + Math.cos(yaw()) * along,
                    getY() + HEIGHT - random.nextDouble() * 3, getZ() + Math.sin(yaw()) * along,
                    random.nextGaussian() * 0.05, -0.1, random.nextGaussian() * 0.05);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BORN, 0L);
        builder.define(YAW, 0.0F);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
