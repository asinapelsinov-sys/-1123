package com.example.simine.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Мстительный дух: маленький, летает, бьёт слабо и сам хрупкий. */
public class SpiritEntity extends Monster {

    private static final EntityDataAccessor<Boolean> EMPOWERED =
            SynchedEntityData.defineId(SpiritEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int CROWD = 40;

    private int nearEyri;
    private boolean multiplied;

    public SpiritEntity(EntityType<? extends SpiritEntity> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FLYING_SPEED, 0.12)
                .add(Attributes.MOVEMENT_SPEED, 0.12)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    public boolean empowered() { return entityData.get(EMPOWERED); }

    @Override
    public LivingEntity getControllingPassenger() { return null; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(EMPOWERED, false);
    }

    /** Мотылёк сел или улетел: меняем размер, здоровье и урон. */
    private void setEmpowered(boolean on) {
        if (on == empowered()) return;
        entityData.set(EMPOWERED, on);
        getAttribute(Attributes.SCALE).setBaseValue(on ? 1.8 : 1.0);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(on ? 24.0 : 6.0);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(on ? 5.0 : 2.0);
        setHealth(on ? getMaxHealth() : Math.min(getHealth(), getMaxHealth()));
    }

    /** 30 секунд рядом с Эйри - и дух делится: ещё четыре. Потомки делятся так же, каждый один раз. */
    private void multiply(ServerLevel level) {
        boolean near = !level.getEntitiesOfClass(EyriEntity.class, getBoundingBox().inflate(6)).isEmpty();
        nearEyri = near ? nearEyri + 20 : 0;
        if (nearEyri < 600) return;
        // предел, чтобы цепное деление не повесило игру
        if (level.getEntitiesOfClass(SpiritEntity.class, getBoundingBox().inflate(48)).size() > CROWD - 4) return;
        multiplied = true;
        com.example.simine.Advancements.giveNearby(level, position(), 32, "faster_than_rabbits");
        for (int i = 0; i < 4; i++) {
            SpiritEntity child = ModMobs.SPIRIT.create(level);
            if (child == null) continue;
            double angle = i * Math.PI / 2;
            child.moveTo(getX() + Math.cos(angle) * 0.8, getY() + 0.3, getZ() + Math.sin(angle) * 0.8, getYRot(), 0);
            level.addFreshEntity(child);
        }
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.3, getZ(), 60, 0.6, 0.4, 0.6, 0.05);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.of("spirit.death"), getSoundSource(), 2.0F, 1.5F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("multiplied", multiplied);
        tag.putBoolean("empowered", empowered());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        multiplied = tag.getBoolean("multiplied");
        entityData.set(EMPOWERED, tag.getBoolean("empowered"));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) {
            moveRelative(getSpeed(), input);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.91));
        }
        calculateEntityAnimation(false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive()) {
            setEmpowered(getPassengers().stream().anyMatch(p -> p instanceof DarkMothEntity));
            if (!multiplied && tickCount % 20 == 0) multiply((ServerLevel) level());
        }
        if (level().isClientSide && random.nextInt(5) == 0) {
            level().addParticle(ParticleTypes.SOUL, getRandomX(0.6), getY() + random.nextDouble() * 0.3,
                    getRandomZ(0.6), 0, -0.01, 0);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.of("spirit.ambient"); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.of("spirit.hurt"); }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.of("spirit.death"); }

    @Override
    public float getVoicePitch() { return super.getVoicePitch() * (empowered() ? 0.6F : 1.0F); }
}
