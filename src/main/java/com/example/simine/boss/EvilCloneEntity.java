package com.example.simine.boss;

import com.example.simine.Sfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.Optional;
import java.util.UUID;

/** Злая копия игрока: с задержкой повторяет приседания, прыжки, бег, удары и оружие - и нападает. */
public class EvilCloneEntity extends Monster {

    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(EvilCloneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final int DELAY = 15;

    private record Move(boolean sneak, boolean sprint, boolean jump, boolean swing, ItemStack item) { }

    private final ArrayDeque<Move> memory = new ArrayDeque<>();
    private boolean wasSwinging;
    private boolean wasOnGround = true;
    private int rest;
    private TimeEaterEntity master;

    public EvilCloneEntity(EntityType<? extends EvilCloneEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    public UUID owner() { return entityData.get(OWNER).orElse(null); }

    void copy(Player player, TimeEaterEntity boss) {
        entityData.set(OWNER, Optional.of(player.getUUID()));
        master = boss;
        setItemSlot(EquipmentSlot.MAINHAND, player.getMainHandItem().copy());
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        double attack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(5.0, Math.min(10.0, attack * 0.8)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
    }

    @Override
    protected void registerGoals() { }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.DRAGON_BREATH, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0, 0);
            return;
        }
        if (!isAlive()) return;
        Player owner = owner() == null ? null : level().getPlayerByUUID(owner());
        // хозяин пропал или боя больше нет - копия растворяется
        if (owner == null || !owner.isAlive() || (master != null && master.isRemoved())) {
            discard();
            return;
        }
        memory.add(new Move(owner.isShiftKeyDown(), owner.isSprinting(), wasOnGround && !owner.onGround() && owner.getDeltaMovement().y > -0.1,
                owner.swinging && !wasSwinging, owner.getMainHandItem().copy()));
        wasSwinging = owner.swinging;
        wasOnGround = owner.onGround();
        if (rest > 0) rest--;

        Player target = owner.isCreative() || owner.isSpectator() ? null : owner;
        setTarget(target);
        if (memory.size() > DELAY) act(memory.poll(), owner);
        if (tickCount % 6 == 0) getNavigation().moveTo(owner, isSprinting() ? 1.3 : isShiftKeyDown() ? 0.55 : 1.0);
        getLookControl().setLookAt(owner, 40.0F, 40.0F);
        if (target != null) fight(target);
    }

    private void act(Move move, Player owner) {
        setShiftKeyDown(move.sneak());
        setSprinting(move.sprint());
        if (move.jump() && onGround()) getJumpControl().jump();
        if (!ItemStack.isSameItem(move.item(), getMainHandItem())) setItemSlot(EquipmentSlot.MAINHAND, move.item());
        if (move.swing()) {
            swing(InteractionHand.MAIN_HAND);
            if (getTarget() != null && distanceTo(owner) < 3.4F && rest == 0) hit(owner);
        }
    }

    private void fight(Player target) {
        if (rest > 0) return;
        ItemStack held = getMainHandItem();
        boolean shooter = held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem;
        if (shooter && distanceTo(target) > 4 && hasLineOfSight(target)) {
            Arrow arrow = new Arrow(level(), this, new ItemStack(Items.ARROW), held);
            double dx = target.getX() - getX(), dz = target.getZ() - getZ();
            double dy = target.getY(0.4) - arrow.getY() + Math.sqrt(dx * dx + dz * dz) * 0.2;
            arrow.shoot(dx, dy, dz, 1.6F, 4.0F);
            level().addFreshEntity(arrow);
            playSound(Sfx.of("entity.skeleton.shoot"), 1.0F, 0.7F);
            rest = 35;
        } else if (distanceTo(target) < 2.6F) {
            swing(InteractionHand.MAIN_HAND);
            hit(target);
        }
    }

    private void hit(Player target) {
        rest = 18;
        target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    protected boolean shouldDropLoot() { return false; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return Sfx.of("entity.player.hurt"); }

    @Override
    protected SoundEvent getDeathSound() { return Sfx.of("entity.player.death"); }

    @Override
    public float getVoicePitch() { return 0.55F; }
}
