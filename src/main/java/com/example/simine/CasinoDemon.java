package com.example.simine;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Демон азарта, который восседает на троне в адском казино. Бессмертный, не двигается, отвечает на клик. */
public class CasinoDemon extends Entity {

    public static final int QUIPS = 8;
    private static final EntityDataAccessor<Integer> REACT =
            SynchedEntityData.defineId(CasinoDemon.class, EntityDataSerializers.INT);

    public CasinoDemon(EntityType<? extends CasinoDemon> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    /** Тик, когда с ним последний раз заговорили (для поклона). */
    public int reactAt() { return this.entityData.get(REACT); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 480 == 304) {
            level().playSound(null, blockPosition(), Sfx.of("entity.evoker.celebrate"), SoundSource.HOSTILE, 2.0F, 0.55F);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (tickCount - reactAt() < 50) return InteractionResult.CONSUME;
        this.entityData.set(REACT, tickCount);
        int n = 1 + random.nextInt(QUIPS);
        player.sendSystemMessage(Component.translatable("entity.simine.gambler_demon").withStyle(ChatFormatting.DARK_RED)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("casino.simine.quip." + n).withStyle(ChatFormatting.LIGHT_PURPLE)));
        level().playSound(null, blockPosition(), Sfx.of("entity.wither.ambient"), SoundSource.HOSTILE, 1.0F, 0.5F);
        return InteractionResult.CONSUME;
    }

    @Override public boolean isPickable() { return true; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(REACT, -1000);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
