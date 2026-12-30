package com.example.simine;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** ПКМ топором с руной верности = бросок (теряет 1 прочность, ещё 1 - при попадании). */
public class AxeThrowHandler {

    public static InteractionResultHolder<ItemStack> onUse(Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator()
                || !(stack.getItem() instanceof AxeItem)
                || !stack.has(ModComponents.LOYALTY_RUNE)) {
            return InteractionResultHolder.pass(stack);
        }

        // Shift+ПКМ при руне лудомана открывает колесо, а не бросает топор
        if (player.isShiftKeyDown() && stack.has(ModComponents.GAMBLER_RUNE)) {
            return InteractionResultHolder.pass(stack);
        }

        if (!level.isClientSide) {
            boolean creative = player.getAbilities().instabuild;
            ItemStack thrown = stack.copyWithCount(1);

            // прочность: бросок стоит 1 единицу
            if (!creative && thrown.isDamageableItem()) {
                int damage = thrown.getDamageValue() + 1;
                if (damage >= thrown.getMaxDamage()) {
                    // топор сломался прямо при броске
                    stack.shrink(1);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.8F, 0.9F);
                    return InteractionResultHolder.sidedSuccess(stack, false);
                }
                thrown.setDamageValue(damage);
            }

            ThrownAxe axe = new ThrownAxe(level, player, thrown);
            axe.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.5F, 1.0F);
            axe.pickup = creative ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
            level.addFreshEntity(axe);
            Achievements.grant(player, "axe_throw");
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
            if (!creative) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
