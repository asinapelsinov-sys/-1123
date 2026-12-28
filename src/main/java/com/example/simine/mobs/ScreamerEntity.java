package com.example.simine.mobs;

import com.example.simine.Sfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** Крикун: притворяется коровой, курицей или овцой, а вблизи раскрывается и визжит, созывая монстров. */
public class ScreamerEntity extends PathfinderMob {

    public static final int COW = 0, CHICKEN = 1, SHEEP = 2;

    private static final EntityDataAccessor<Integer> DISGUISE =
            SynchedEntityData.defineId(ScreamerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> REVEALED =
            SynchedEntityData.defineId(ScreamerEntity.class, EntityDataSerializers.BOOLEAN);

    private int revealTicks;
    private int lonely;

    public ScreamerEntity(EntityType<? extends ScreamerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2);
    }

    public int disguise() { return entityData.get(DISGUISE); }
    public boolean revealed() { return entityData.get(REVEALED); }
    /** Сколько тиков назад раскрылся (на клиенте считается отдельно). */
    public int revealTicks() { return revealTicks; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DISGUISE, COW);
        builder.define(REVEALED, false);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, SpawnGroupData data) {
        entityData.set(DISGUISE, level.getRandom().nextInt(3));
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void tick() {
        super.tick();
        revealTicks = revealed() ? revealTicks + 1 : 0;
        if (level().isClientSide || !isAlive()) return;
        if (!revealed()) {
            if (tickCount % 4 == 0 && level().getNearestPlayer(this, 3.5) != null) reveal();
            return;
        }
        getNavigation().stop();
        Player near = level().getNearestPlayer(this, 16.0);
        if (near != null) {
            lonely = 0;
            getLookControl().setLookAt(near, 60.0F, 60.0F);
            if (revealTicks % 30 == 10) scream((ServerLevel) level(), near);
        } else if (++lonely > 200) {   // все ушли - снова притворяется
            entityData.set(REVEALED, false);
        }
    }

    private void reveal() {
        if (revealed()) return;
        entityData.set(REVEALED, true);
        lonely = 0;
        level().playSound(null, getX(), getY(), getZ(), Sfx.of("entity.zombie_villager.converted"), SoundSource.HOSTILE, 1.5F, 0.6F);
    }

    private void scream(ServerLevel level, Player player) {
        level.playSound(null, getX(), getY(), getZ(), Sfx.of("entity.ghast.scream"), SoundSource.HOSTILE, 5.0F, 1.3F);
        level.playSound(null, getX(), getY(), getZ(), Sfx.of("entity.goat.screaming.ambient"), SoundSource.HOSTILE, 5.0F, 0.6F);
        level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1.0, getZ(), 1, 0, 0, 0, 0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(32, 16, 32), m -> m instanceof Enemy)) {
            if (!player.isCreative() && !player.isSpectator()) mob.setTarget(player);
            mob.getNavigation().moveTo(this, 1.2);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) reveal();
        return hit;
    }

    /** Притворяясь, мычит как настоящий зверь, но чуть ниже обычного. */
    @Override
    protected SoundEvent getAmbientSound() {
        if (revealed()) return null;
        return Sfx.of(disguise() == COW ? "entity.cow.ambient"
                : disguise() == CHICKEN ? "entity.chicken.ambient" : "entity.sheep.ambient");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Sfx.of("entity.enderman.hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Sfx.of("entity.enderman.death");
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.8F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("disguise", disguise());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DISGUISE, tag.getInt("disguise"));
    }
}
