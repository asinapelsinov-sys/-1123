package com.example.simine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Демон азарта на троне в адском казино. Бессмертный, отвечает на клик (см. CasinoSessions).
 * Время в синхронизируемых полях - время мира: оно одинаково у сервера и всех клиентов.
 */
public class CasinoDemon extends Entity {

    public static final int MODE_SEATED = 0;
    public static final int MODE_KICK = 1;     // стоит и бьёт ногой
    public static final int MODE_HIDDEN = 2;   // исчез на время сцены

    public static final int SCENE_NONE = 0;
    public static final int SCENE_SHUFFLE = 1; // эффектно тасует колоду
    public static final int SCENE_SULK = 2;    // проиграл и злится

    private static final EntityDataAccessor<Long> REACT = SynchedEntityData.defineId(CasinoDemon.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(CasinoDemon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SCENE = SynchedEntityData.defineId(CasinoDemon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SCENE_AT = SynchedEntityData.defineId(CasinoDemon.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> FLICK = SynchedEntityData.defineId(CasinoDemon.class, EntityDataSerializers.LONG);

    public CasinoDemon(EntityType<? extends CasinoDemon> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public long reactAt() { return this.entityData.get(REACT); }
    public int mode() { return this.entityData.get(MODE); }
    public int scene() { return this.entityData.get(SCENE); }
    public long sceneAt() { return this.entityData.get(SCENE_AT); }
    public long flickAt() { return this.entityData.get(FLICK); }

    /** Короткий поклон: с ним заговорили. */
    public void markReact() { this.entityData.set(REACT, level().getGameTime()); }
    /** Кинул карту на стол. */
    public void markFlick() { this.entityData.set(FLICK, level().getGameTime()); }

    public void setScene(int scene) {
        this.entityData.set(SCENE, scene);
        this.entityData.set(SCENE_AT, level().getGameTime());
    }

    public void setMode(int mode) {
        this.entityData.set(MODE, mode);
        this.entityData.set(SCENE_AT, level().getGameTime());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && mode() == MODE_SEATED && level().getGameTime() % 480 == 304) {
            level().playSound(null, blockPosition(), Sfx.of("entity.evoker.celebrate"), SoundSource.HOSTILE, 2.0F, 0.55F);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) CasinoSessions.onInteract(sp, this);
        return InteractionResult.CONSUME;
    }

    @Override public boolean isPickable() { return mode() == MODE_SEATED; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(REACT, -1000L);
        builder.define(MODE, MODE_SEATED);
        builder.define(SCENE, SCENE_NONE);
        builder.define(SCENE_AT, 0L);
        builder.define(FLICK, -1000L);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
