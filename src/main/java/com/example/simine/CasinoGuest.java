package com.example.simine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Гость адского казино: сидит за своим столиком, с ним можно поговорить (ПКМ), а когда ставка слишком
 * крупная, двое случайных гостей пересаживаются за стол к демону и играют в дурака.
 * Варианты: 0 - Чёрный Цилиндр, 1 - Барашек, 2 - Безликий Мясник, 3 - Господин Трость.
 */
public class CasinoGuest extends Entity {

    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(CasinoGuest.class, EntityDataSerializers.INT);
    /** Время мира, когда гость в последний раз заговорил или бросил карту: по нему играют жесты. */
    private static final EntityDataAccessor<Long> SPEAK = SynchedEntityData.defineId(CasinoGuest.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> FLICK = SynchedEntityData.defineId(CasinoGuest.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(CasinoGuest.class, EntityDataSerializers.BOOLEAN);

    public CasinoGuest(EntityType<? extends CasinoGuest> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public int variant() { return this.entityData.get(VARIANT); }
    public void setVariant(int v) { this.entityData.set(VARIANT, Math.max(0, Math.min(3, v))); }
    public long speakAt() { return this.entityData.get(SPEAK); }
    public long flickAt() { return this.entityData.get(FLICK); }
    public boolean hiddenNow() { return this.entityData.get(HIDDEN); }
    public void setHidden(boolean hidden) { this.entityData.set(HIDDEN, hidden); }

    public void markSpeak() { this.entityData.set(SPEAK, level().getGameTime()); }
    public void markFlick() { this.entityData.set(FLICK, level().getGameTime()); }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) CasinoSessions.onGuestInteract(sp, this);
        return InteractionResult.CONSUME;
    }

    @Override public boolean isPickable() { return !hiddenNow(); }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(VARIANT, 0);
        builder.define(SPEAK, -1000L);
        builder.define(FLICK, -1000L);
        builder.define(HIDDEN, false);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
