package com.example.simine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Брошенный топор с руной верности. Ведёт себя как трезубец с "Верностью":
 * после удара или падения летит обратно к владельцу.
 */
public class ThrownAxe extends AbstractArrow {

    private static final EntityDataAccessor<ItemStack> DATA_ITEM =
            SynchedEntityData.defineId(ThrownAxe.class, EntityDataSerializers.ITEM_STACK);

    /** Сила "верности" (как у зачарования): скорость возврата. */
    private static final int LOYALTY = 3;
    private static final float DAMAGE = 7.0F;

    private boolean dealtDamage;
    private int returnTicks;

    public ThrownAxe(EntityType<? extends ThrownAxe> type, Level level) {
        super(type, level);
    }

    public ThrownAxe(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.THROWN_AXE, owner, level, stack.copyWithCount(1), null);
        this.entityData.set(DATA_ITEM, stack.copyWithCount(1));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ITEM, ItemStack.EMPTY);
    }

    /** Актуальный предмет (с учётом износа) - его получит игрок при подборе. */
    private ItemStack currentStack() {
        ItemStack stack = this.entityData.get(DATA_ITEM);
        return stack.isEmpty() ? new ItemStack(Items.IRON_AXE) : stack.copy();
    }

    /** Снимает прочность у топора. true - топор сломался. */
    private boolean damageAxe(int amount) {
        ItemStack stack = this.entityData.get(DATA_ITEM);
        if (stack.isEmpty() || !stack.isDamageableItem()) return false;
        if (this.getOwner() instanceof Player owner && owner.getAbilities().instabuild) return false;
        ItemStack copy = stack.copy();
        int damage = copy.getDamageValue() + amount;
        if (damage >= copy.getMaxDamage()) return true;
        copy.setDamageValue(damage);
        this.entityData.set(DATA_ITEM, copy);
        return false;
    }

    private void breakAxe() {
        this.playSound(SoundEvents.ITEM_BREAK, 0.8F, 0.9F);
        this.discard();
    }

    /** Предмет для отрисовки (с запасным вариантом). */
    public ItemStack getAxeStack() {
        ItemStack stack = this.entityData.get(DATA_ITEM);
        return stack.isEmpty() ? new ItemStack(Items.IRON_AXE) : stack;
    }

    @Override
    public void tick() {
        if (this.inGroundTime > 4) {
            this.dealtDamage = true;
        }

        Entity owner = this.getOwner();
        if ((this.dealtDamage || this.isNoPhysics()) && owner != null) {
            if (!this.isAcceptableReturnOwner()) {
                if (!this.level().isClientSide && this.pickup == AbstractArrow.Pickup.ALLOWED) {
                    this.spawnAtLocation(this.currentStack(), 0.1F);
                }
                this.discard();
            } else {
                this.setNoPhysics(true);
                Vec3 toOwner = owner.getEyePosition().subtract(this.position());
                this.setPosRaw(this.getX(), this.getY() + toOwner.y * 0.015 * LOYALTY, this.getZ());
                if (this.level().isClientSide) {
                    this.yOld = this.getY();
                }
                double accel = 0.05 * LOYALTY;
                this.setDeltaMovement(this.getDeltaMovement().scale(0.95)
                        .add(toOwner.normalize().scale(accel)));
                if (this.returnTicks == 0) {
                    this.playSound(SoundEvents.ENDER_EYE_LAUNCH, 1.0F, 1.2F);
                }
                this.returnTicks++;
            }
        }
        super.tick();
    }

    private boolean isAcceptableReturnOwner() {
        Entity owner = this.getOwner();
        if (owner == null || !owner.isAlive()) return false;
        return !(owner instanceof ServerPlayer) || !owner.isSpectator();
    }

    @Override
    protected EntityHitResult findHitEntity(Vec3 start, Vec3 end) {
        return this.dealtDamage ? null : super.findHitEntity(start, end);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        DamageSource source = this.damageSources().thrown(this, owner == null ? this : owner);
        this.dealtDamage = true;
        target.hurt(source, DAMAGE);
        if (this.entityData.get(DATA_ITEM).has(ModComponents.IGNITION_RUNE)) {
            IgnitionHandler.ignite(target);
        }
        this.setDeltaMovement(this.getDeltaMovement().multiply(-0.01, -0.1, -0.01));
        this.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        // удар стоит 1 прочности; если топор сломался - он исчезает и не возвращается
        if (!this.level().isClientSide && this.damageAxe(1)) {
            this.breakAxe();
        }
    }

    @Override
    protected boolean tryPickup(Player player) {
        ItemStack stack = this.currentStack();
        return switch (this.pickup) {
            case ALLOWED -> player.getInventory().add(stack);
            case CREATIVE_ONLY -> player.getAbilities().instabuild;
            default -> false;
        };
    }

    @Override
    public void playerTouch(Player player) {
        if (this.ownedBy(player) || this.getOwner() == null) {
            super.playerTouch(player);
        }
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.IRON_AXE);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.ARROW_HIT;
    }

    @Override
    public void tickDespawn() {
        // как у трезубца с верностью: не исчезает, пока может вернуться
        if (this.pickup != AbstractArrow.Pickup.ALLOWED) {
            super.tickDespawn();
        }
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("DealtDamage", this.dealtDamage);
        ItemStack stack = this.entityData.get(DATA_ITEM);
        if (!stack.isEmpty()) {
            tag.put("AxeStack", stack.save(this.registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.dealtDamage = tag.getBoolean("DealtDamage");
        if (tag.contains("AxeStack")) {
            ItemStack.parse(this.registryAccess(), tag.get("AxeStack"))
                    .ifPresent(s -> this.entityData.set(DATA_ITEM, s));
        }
    }
}
