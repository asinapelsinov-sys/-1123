package com.example.simine.level32;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Белль: молчит, манит за собой и ведёт к месту, где станет Королевой. */
public class BelleEntity extends PathfinderMob {

    private static final EntityDataAccessor<Boolean> BECKON =
            SynchedEntityData.defineId(BelleEntity.class, EntityDataSerializers.BOOLEAN);

    private ServerPlayer guest;
    private Vec3 goal;

    public BelleEntity(EntityType<? extends BelleEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    public boolean beckoning() { return entityData.get(BECKON); }

    void lead(ServerPlayer guest, Vec3 goal) {
        this.guest = guest;
        this.goal = goal;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BECKON, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(6) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.7), getY() + 0.1, getRandomZ(0.7), 0, 0.01, 0);
            return;
        }
        if (guest == null || guest.isRemoved() || guest.level() != level() || distanceTo(guest) > 40) {
            discard();
            return;
        }
        double gap = distanceTo(guest);
        Vec3 way = goal.subtract(position()).multiply(1, 0, 1);
        // уходит, пока гость близко; отстал - останавливается и манит
        boolean walk = gap < 9 && way.length() > 1.5;
        if (walk) {
            Vec3 step = way.normalize().scale(gap < 4 ? 0.26 : 0.17);
            setPos(getX() + step.x, getY(), getZ() + step.z);   // скользит, проходя сквозь ветки
            float yaw = (float) Math.toDegrees(Math.atan2(step.z, step.x)) - 90.0F;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        } else {
            float yaw = (float) Math.toDegrees(Math.atan2(guest.getZ() - getZ(), guest.getX() - getX())) - 90.0F;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        entityData.set(BECKON, !walk);
        if (way.length() <= 1.5 && gap < 9) Level32Manager.reveal(guest, this);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) { return false; }

    @Override
    public boolean isPushable() { return false; }
}
