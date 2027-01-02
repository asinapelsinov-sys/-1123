package com.example.simine.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Тёмный Мотылёк. Охотится на всех Эйри (и на тех, что на игроке). Найдя крикуна или мстительного духа,
 * пять секунд кружит над ним, садится сверху и усиливает, пока сидит.
 */
public class DarkMothEntity extends PathfinderMob {

    private static final int CIRCLE = 100;

    private LivingEntity host;
    private int circling;
    private int rest;
    private Vec3 goal;
    private int latchedClient;

    public DarkMothEntity(EntityType<? extends DarkMothEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2);
    }

    /** Сколько тиков сидит на хозяине (для анимации на клиенте). */
    public int latchedTicks() { return latchedClient; }

    @Override
    public void tick() {
        super.tick();
        latchedClient = isPassenger() ? latchedClient + 1 : 0;
        if (level().isClientSide) {
            if (random.nextInt(isPassenger() ? 6 : 3) == 0) {
                level().addParticle(ParticleTypes.WITCH, getRandomX(1.2), getRandomY(), getRandomZ(1.2), 0, -0.02, 0);
            }
            return;
        }
        if (!isAlive()) return;
        if (rest > 0) rest--;

        EyriEntity prey = tickCount % 5 == 0 || !isPassenger() ? nearestEyri() : null;
        if (isPassenger()) {
            if (prey != null) {          // Эйри рядом важнее: взлетает охотиться
                stopRiding();
            } else if (getVehicle() instanceof LivingEntity under) {
                setYRot(under.yBodyRot);
                yBodyRot = under.yBodyRot;
                yHeadRot = under.yBodyRot;
            }
            return;
        }
        if (prey != null) hunt(prey);
        else if (!visitHost()) wander();
    }

    private EyriEntity nearestEyri() {
        List<EyriEntity> list = level().getEntitiesOfClass(EyriEntity.class, getBoundingBox().inflate(32), Entity::isAlive);
        EyriEntity best = null;
        for (EyriEntity e : list) {
            if (best == null || distanceToSqr(e) < distanceToSqr(best)) best = e;
        }
        return best;
    }

    private void hunt(EyriEntity prey) {
        flyTo(prey.position(), 0.42);
        if (rest == 0 && distanceToSqr(prey) < 4.0) {
            rest = 20;
            level().playSound(null, getX(), getY(), getZ(), ModSounds.of("moth.hurt"), SoundSource.HOSTILE, 1.5F, 1.4F);
            com.example.simine.Advancements.giveNearby((ServerLevel) level(), position(), 48, "godzilla");
            EyriKeeper.kill(((ServerLevel) level()).getServer(), prey);
        }
    }

    private boolean freeHost(LivingEntity e) {
        return e.isAlive() && e.getPassengers().isEmpty()
                && (e instanceof ScreamerEntity || e instanceof SpiritEntity);
    }

    private boolean visitHost() {
        if (host == null || !freeHost(host) || distanceToSqr(host) > 24 * 24) {
            host = null;
            circling = 0;
            if (rest > 0 || tickCount % 10 != 0) return false;
            List<LivingEntity> found = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16), this::freeHost);
            if (found.isEmpty()) return false;
            host = found.get(0);
        }
        double angle = circling * 0.11;
        Vec3 above = host.position().add(0, host.getBbHeight() + 1.4, 0);
        if (circling == 0 && position().distanceTo(above) > 2.8) {
            flyTo(above, 0.3);
        } else if (circling < CIRCLE) {
            circling++;
            flyTo(above.add(Math.cos(angle) * 1.9, Math.sin(angle * 2) * 0.3, Math.sin(angle) * 1.9), 0.3);
            if (circling % 10 == 0) {
                ((ServerLevel) level()).sendParticles(ParticleTypes.WITCH, host.getX(), host.getY() + host.getBbHeight(),
                        host.getZ(), 6, 0.4, 0.3, 0.4, 0);
            }
        } else {
            flyTo(host.position().add(0, host.getBbHeight(), 0), 0.35);
            if (distanceTo(host) < host.getBbHeight() + 1.2F && startRiding(host, true)) {
                level().playSound(null, getX(), getY(), getZ(), ModSounds.of("moth.latch"), SoundSource.HOSTILE, 3.0F, 1.0F);
                ((ServerLevel) level()).sendParticles(ParticleTypes.REVERSE_PORTAL, host.getX(), host.getY() + 1, host.getZ(),
                        80, 0.5, 0.8, 0.5, 0.1);
                circling = 0;
                host = null;
            }
        }
        return true;
    }

    private void wander() {
        if (goal == null || position().distanceToSqr(goal) < 2 || tickCount % 120 == 0) {
            goal = position().add((random.nextDouble() - 0.5) * 16, (random.nextDouble() - 0.5) * 5,
                    (random.nextDouble() - 0.5) * 16);
            for (int down = 1; down <= 3; down++) {
                if (!level().getBlockState(BlockPos.containing(goal.x, goal.y - down, goal.z)).isAir()) {
                    goal = goal.add(0, 3, 0);
                    break;
                }
            }
        }
        flyTo(goal, 0.14);
    }

    private void flyTo(Vec3 to, double speed) {
        Vec3 way = to.subtract(position()).normalize().scale(speed);
        setDeltaMovement(getDeltaMovement().scale(0.7).add(way.scale(0.3)));
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0F;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) move(MoverType.SELF, getDeltaMovement());
        calculateEntityAnimation(false);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }

    @Override
    public boolean removeWhenFarAway(double distance) { return !isPassenger(); }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.of("moth.ambient"); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.of("moth.hurt"); }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.of("moth.death"); }
}
