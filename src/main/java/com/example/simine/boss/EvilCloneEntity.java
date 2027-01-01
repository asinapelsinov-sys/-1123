package com.example.simine.boss;

import com.example.simine.Sfx;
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
    /** Сколько тиков копия выходит из портала. */
    public static final int PORTAL_TICKS = 45;
    private static final EntityDataAccessor<Long> PORTAL =
            SynchedEntityData.defineId(EvilCloneEntity.class, EntityDataSerializers.LONG);

    private record Move(boolean sneak, boolean sprint, boolean jump, boolean swing, ItemStack item) { }

    private final ArrayDeque<Move> memory = new ArrayDeque<>();
    private boolean wasSwinging;
    private boolean wasOnGround = true;
    private int rest;
    private TimeEaterEntity master;
    private boolean planted;   // выпущен из админ-панели, а не боссом
    private int pretend = 60;   // пока больше нуля - изображает союзника
    private int angry;

    public EvilCloneEntity(EntityType<? extends EvilCloneEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    public UUID owner() { return entityData.get(OWNER).orElse(null); }

    void copy(Player player, TimeEaterEntity boss) {
        entityData.set(OWNER, Optional.of(player.getUUID()));
        master = boss;
        for (EquipmentSlot slot : EquipmentSlot.values()) {   // вся экипировка, как у оригинала
            if (slot == EquipmentSlot.BODY) continue;
            setItemSlot(slot, player.getItemBySlot(slot).copy());
            setDropChance(slot, 0.0F);
        }
        setCustomName(player.getName().copy());   // чтобы в сообщении о смерти был ник игрока
        pretend = 80 + random.nextInt(120);
        double attack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(5.0, Math.min(10.0, attack * 0.8)));
    }

    /** Админская копия: выходит из портала, долго притворяется игроком и бьёт в подходящий момент. */
    public void plant(Player original) {
        copy(original, null);
        planted = true;
        entityData.set(PORTAL, level().getGameTime());
        setPersistenceRequired();
        pretend = 600 + random.nextInt(1200);   // от 30 секунд до полутора минут
    }

    /** Тики с открытия портала; у копий босса портала нет. */
    public float portalAge(float partial) {
        long start = entityData.get(PORTAL);
        return start == 0L ? 1.0E6F : level().getGameTime() - start + partial;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() { return false; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
        builder.define(PORTAL, 0L);
    }

    @Override
    protected void registerGoals() { }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;   // никаких частиц: они бы выдали копию
        if (!isAlive()) return;
        if (planted) {
            live();
            return;
        }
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
        if (angry > 0 && --angry == 0) pretend = 80 + random.nextInt(120);
        if (pretend > 0 && --pretend == 0) angry = 120 + random.nextInt(100);
        setTarget(angry > 0 ? target : null);
        if (memory.size() > DELAY) act(memory.poll());
        if (angry > 0 && target != null) {
            if (tickCount % 6 == 0) getNavigation().moveTo(target, 1.3);
            getLookControl().setLookAt(target, 40.0F, 40.0F);
            setSprinting(distanceTo(target) > 4);
            fight(target);
        } else {
            actLikeAlly(owner);
        }
    }

    /** Поведение копии из админ-панели. */
    private void live() {
        // ушёл с сервера - копии не с кого брать облик
        if (level().getServer() == null || level().getServer().getPlayerList().getPlayer(owner()) == null) {
            discard();
            return;
        }
        if (portalAge(0) < PORTAL_TICKS) {
            getNavigation().stop();
            return;
        }
        if (rest > 0) rest--;
        Player friend = level().getNearestPlayer(this, 48.0);
        if (friend == null) return;
        Player prey = friend.isCreative() || friend.isSpectator() || !friend.isAlive() ? null : friend;

        if (angry > 0) {
            if (prey == null || distanceTo(prey) > 40) {   // жертвы нет - снова «свой»
                angry = 0;
                pretend = 400 + random.nextInt(600);
                return;
            }
            setShiftKeyDown(false);
            setTarget(prey);
            setSprinting(distanceTo(prey) > 3.5F);
            if (tickCount % 6 == 0) getNavigation().moveTo(prey, 1.3);
            getLookControl().setLookAt(prey, 40.0F, 40.0F);
            if (onGround() && distanceTo(prey) < 4 && random.nextInt(14) == 0) getJumpControl().jump();
            fight(prey);
            return;
        }

        setTarget(null);
        // момент: время вышло или игрок рядом и смотрит в другую сторону
        boolean turned = prey != null && distanceTo(prey) < 3.5F
                && prey.getViewVector(1.0F).dot(position().subtract(prey.position()).normalize()) < 0;
        if (pretend > 0) pretend--;
        if (prey != null && (pretend == 0 || turned && portalAge(0) > 300 && random.nextInt(60) == 0)) {
            angry = 1;
            return;
        }
        if (tickCount % 40 == 0) {
            if (random.nextInt(4) == 0) {
                getNavigation().stop();   // постоял, «открыл инвентарь»
            } else {
                double a = random.nextDouble() * Math.PI * 2, r = 2.5 + random.nextDouble() * 4;
                getNavigation().moveTo(friend.getX() + Math.cos(a) * r, friend.getY(), friend.getZ() + Math.sin(a) * r, 1.1);
            }
        }
        setSprinting(distanceTo(friend) > 9);
        if (distanceTo(friend) > 9 && tickCount % 10 == 0) getNavigation().moveTo(friend, 1.3);
        getLookControl().setLookAt(friend, 30.0F, 30.0F);
        int greet = tickCount % 240;   // «здоровается» приседаниями
        setShiftKeyDown(greet < 24 && greet % 8 < 4 && distanceTo(friend) < 6);
        if (random.nextInt(50) == 0) swing(InteractionHand.MAIN_HAND);
        if (onGround() && random.nextInt(90) == 0) getJumpControl().jump();
    }

    /** Притворяется вторым игроком: бегает вокруг босса и «бьёт» его, а подошедшего слишком близко ударит. */
    private void actLikeAlly(Player owner) {
        if (master == null) return;
        if (tickCount % 20 == 0) {
            double a = random.nextDouble() * Math.PI * 2, r = 2.8 + random.nextDouble() * 2.5;
            getNavigation().moveTo(master.getX() + Math.cos(a) * r, master.getY(), master.getZ() + Math.sin(a) * r, 1.15);
            setSprinting(distanceTo(master) > 7);
        }
        getLookControl().setLookAt(master, 40.0F, 40.0F);
        if (distanceTo(master) < 5.0F && random.nextInt(9) == 0) swing(InteractionHand.MAIN_HAND);
        if (onGround() && random.nextInt(60) == 0) getJumpControl().jump();
        // коварный удар: игрок подошёл вплотную
        if (rest == 0 && !owner.isCreative() && distanceTo(owner) < 2.2F && random.nextInt(25) == 0) angry = 140;
    }

    private void act(Move move) {
        setShiftKeyDown(move.sneak());
        if (move.jump() && onGround()) getJumpControl().jump();
        if (!ItemStack.isSameItem(move.item(), getMainHandItem())) setItemSlot(EquipmentSlot.MAINHAND, move.item());
        if (move.swing()) swing(InteractionHand.MAIN_HAND);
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
    public boolean hurt(DamageSource source, float amount) {
        if (portalAge(0) < PORTAL_TICKS) return false;
        boolean hit = super.hurt(source, amount);
        if (hit && source.getEntity() instanceof Player) {   // раскрыли - дерётся
            pretend = 0;
            angry = 200;
        }
        return hit;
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
    public float getVoicePitch() { return 1.0F; }
}
