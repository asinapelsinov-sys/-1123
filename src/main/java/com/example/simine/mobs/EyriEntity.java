package com.example.simine.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/**
 * Эйри - маленький дух-аксолотль. Дикий летает и ищет игрока. Прицепившись, кружит вокруг хозяина:
 * его нельзя ни ударить, ни задеть, а после смерти хозяина он появляется снова (см. EyriKeeper).
 */
public class EyriEntity extends PathfinderMob {

    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(EyriEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> INDEX =
            SynchedEntityData.defineId(EyriEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PEEKING =
            SynchedEntityData.defineId(EyriEntity.class, EntityDataSerializers.BOOLEAN);

    private Vec3 goal;
    private int peek;

    public EyriEntity(EntityType<? extends EyriEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2);
    }

    public boolean attached() { return entityData.get(OWNER).isPresent(); }
    public boolean peeking() { return entityData.get(PEEKING); }
    UUID owner() { return entityData.get(OWNER).orElse(null); }

    void attachTo(UUID owner, int index) {
        entityData.set(OWNER, Optional.of(owner));
        entityData.set(INDEX, index);
        noPhysics = true;
    }

    /** Заглянуть хозяину прямо в лицо на несколько секунд. */
    void startPeek(int ticks) {
        peek = ticks;
        entityData.set(PEEKING, true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
        builder.define(INDEX, 0);
        builder.define(PEEKING, false);
    }

    /** Место рядом с хозяином: считается одинаково на сервере и клиенте, поэтому полёт плавный. */
    private Vec3 orbit(Player player) {
        if (peeking()) {
            Vec3 look = player.getViewVector(1.0F);
            return player.getEyePosition().add(look.scale(0.9)).add(0, -0.25, 0);
        }
        int i = entityData.get(INDEX);
        double time = level().getGameTime() * (0.05 + (i % 3) * 0.012) + i * Math.PI * 2 / 10;
        double radius = 1.1 + (i % 3) * 0.3;
        return player.position().add(Math.cos(time) * radius,
                1.3 + (i % 4) * 0.22 + Math.sin(time * 2.3) * 0.2, Math.sin(time) * radius);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && random.nextInt(8) == 0) {
            level().addParticle(ParticleTypes.GLOW, getX(), getY() + 0.2, getZ(), 0, 0, 0);
        }
        if (attached()) {
            noPhysics = true;
            if (!level().isClientSide && peek > 0 && --peek == 0) entityData.set(PEEKING, false);
            Player player = level().getPlayerByUUID(owner());
            if (player == null) return;
            Vec3 to = orbit(player);
            Vec3 next = position().distanceToSqr(to) > 36 ? to : position().lerp(to, peeking() ? 0.6 : 0.4);
            float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - next.z, player.getX() - next.x)) - 90.0F;
            setPos(next.x, next.y, next.z);
            setDeltaMovement(Vec3.ZERO);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        } else if (!level().isClientSide && isAlive()) {
            roam();
        }
    }

    /** Дикий Эйри: увидел игрока - летит к нему, иначе порхает. */
    private void roam() {
        Player player = level().getNearestPlayer(this, 24.0);
        if (player instanceof ServerPlayer server && !player.isSpectator() && player.isAlive()
                && EyriKeeper.count(server) < EyriKeeper.LIMIT && hasLineOfSight(player)) {
            if (distanceTo(player) < 1.8F) {
                EyriKeeper.attach(server, this);
                return;
            }
            flyTo(player.getEyePosition(), 0.24);
        } else {
            if (goal == null || position().distanceToSqr(goal) < 1 || tickCount % 80 == 0) {
                goal = position().add((random.nextDouble() - 0.5) * 12, (random.nextDouble() - 0.5) * 4,
                        (random.nextDouble() - 0.5) * 12);
                if (!level().getBlockState(BlockPos.containing(goal.x, goal.y - 2, goal.z)).isAir()) goal = goal.add(0, 2, 0);
            }
            flyTo(goal, 0.09);
        }
    }

    private void flyTo(Vec3 to, double speed) {
        Vec3 way = to.subtract(position()).normalize().scale(speed);
        setDeltaMovement(getDeltaMovement().scale(0.6).add(way.scale(0.4)));
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0F;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    public void travel(Vec3 input) {
        if (attached()) return;
        if (isControlledByLocalInstance()) {
            move(MoverType.SELF, getDeltaMovement());
        }
        calculateEntityAnimation(false);
    }

    /** У прицепившегося своё положение, посчитанное на клиенте: пакеты сервера его не дёргают. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (!attached()) super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !attached() && super.hurt(source, amount);
    }

    @Override
    public boolean isPickable() { return !attached() && super.isPickable(); }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean shouldBeSaved() { return !attached() && super.shouldBeSaved(); }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.of("eyri.ambient"); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.of("eyri.hurt"); }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.of("eyri.hurt"); }

    @Override
    public int getAmbientSoundInterval() { return 100; }

    void chirp(String id, float volume) {
        level().playSound(null, getX(), getY(), getZ(), ModSounds.of(id), SoundSource.NEUTRAL, volume, 0.9F + random.nextFloat() * 0.3F);
    }
}
