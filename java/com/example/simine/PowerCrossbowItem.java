package com.example.simine;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Мощный арбалет (результат руны мощного выстрела).
 * Магазин на 5 стрел: ПКМ - выстрел одной стрелой, зажать ПКМ - перезарядка до 5,
 * Shift+ПКМ - дозарядка, если магазин неполный. Выстрел громкий, как у снайперской винтовки.
 */
public class PowerCrossbowItem extends CrossbowItem {

    public static final int MAGAZINE = 5;
    /** Сколько тиков нужно держать ПКМ для перезарядки. */
    public static final int CHARGE_TICKS = 22;
    public static final String POWER_TAG = "simine_power_arrow";

    public PowerCrossbowItem(Properties properties) {
        super(properties);
    }

    public static List<ItemStack> getLoaded(ItemStack stack) {
        ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
        return charged == null ? new ArrayList<>() : new ArrayList<>(charged.getItems());
    }

    public static int loadedCount(ItemStack stack) {
        return getLoaded(stack).size();
    }

    private static ItemStack findAmmo(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ItemTags.ARROWS)) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int loaded = loadedCount(stack);

        // есть заряд и не зажат Shift - стреляем одной стрелой
        if (loaded > 0 && !player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                fireOne(level, player, hand, stack);
            }
            return InteractionResultHolder.consume(stack);
        }
        // иначе - перезарядка (если есть куда и чем)
        if (loaded < MAGAZINE && (player.getAbilities().instabuild || !findAmmo(player).isEmpty())) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }

    /** Отпустили ПКМ: если держали достаточно долго - добиваем магазин до 5 стрел. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        if (entity.getTicksUsingItem() < CHARGE_TICKS) return;

        List<ItemStack> loaded = getLoaded(stack);
        boolean creative = player.getAbilities().instabuild;
        int before = loaded.size();
        while (loaded.size() < MAGAZINE) {
            ItemStack ammo = findAmmo(player);
            if (ammo.isEmpty()) {
                if (!creative) break;
                loaded.add(new ItemStack(Items.ARROW));
                continue;
            }
            loaded.add(ammo.copyWithCount(1));
            if (!creative) ammo.shrink(1);
        }
        if (loaded.size() > before) {
            stack.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(loaded));
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    Sfx.of("item.crossbow.loading_end"), SoundSource.PLAYERS, 1.0F, 0.7F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    Sfx.of("block.iron_trapdoor.close"), SoundSource.PLAYERS, 0.6F, 1.8F);
        }
    }

    private void fireOne(Level level, Player player, InteractionHand hand, ItemStack crossbow) {
        List<ItemStack> loaded = getLoaded(crossbow);
        if (loaded.isEmpty()) return;
        ItemStack ammo = loaded.remove(0);
        crossbow.set(DataComponents.CHARGED_PROJECTILES,
                loaded.isEmpty() ? ChargedProjectiles.EMPTY : ChargedProjectiles.of(loaded));

        AbstractArrow arrow = ammo.is(Items.SPECTRAL_ARROW)
                ? new SpectralArrow(level, player, ammo, crossbow)
                : new Arrow(level, player, ammo, crossbow);
        arrow.setCritArrow(true);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.addTag(POWER_TAG);
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 7.0F, 0.0F);
        level.addFreshEntity(arrow);

        // ---- звук "как у AWP": хлопок + раскат + эхо + передёргивание затвора
        double x = player.getX();
        double y = player.getEyeY();
        double z = player.getZ();
        level.playSound(null, x, y, z, Sfx.of("entity.generic.explode"), SoundSource.PLAYERS, 0.8F, 2.0F);
        level.playSound(null, x, y, z, Sfx.of("entity.firework_rocket.blast"), SoundSource.PLAYERS, 1.5F, 0.9F);
        level.playSound(null, x, y, z, Sfx.of("item.crossbow.shoot"), SoundSource.PLAYERS, 1.0F, 0.4F);
        if (level instanceof ServerLevel serverLevel) {
            Scheduler.runLater(serverLevel, 3, () -> serverLevel.playSound(null, x, y, z,
                    Sfx.of("entity.generic.explode"), SoundSource.PLAYERS, 0.35F, 1.2F));
            Scheduler.runLater(serverLevel, 10, () -> serverLevel.playSound(null, x, y, z,
                    Sfx.of("block.iron_trapdoor.open"), SoundSource.PLAYERS, 0.6F, 1.7F));
            Scheduler.runLater(serverLevel, 15, () -> serverLevel.playSound(null, x, y, z,
                    Sfx.of("block.iron_trapdoor.close"), SoundSource.PLAYERS, 0.6F, 1.9F));

            Vec3 look = player.getLookAngle();
            serverLevel.sendParticles(ParticleTypes.CLOUD, x + look.x * 1.2, y - 0.2 + look.y * 1.2, z + look.z * 1.2,
                    8, 0.1, 0.1, 0.1, 0.06);
            serverLevel.sendParticles(ParticleTypes.FLASH, x + look.x * 1.0, y - 0.2 + look.y * 1.0, z + look.z * 1.0,
                    1, 0.0, 0.0, 0.0, 0.0);
        }

        // небольшая отдача
        Vec3 look = player.getLookAngle();
        player.setDeltaMovement(player.getDeltaMovement().add(-look.x * 0.2, 0.02, -look.z * 0.2));
        player.hurtMarked = true;

        crossbow.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }
}
