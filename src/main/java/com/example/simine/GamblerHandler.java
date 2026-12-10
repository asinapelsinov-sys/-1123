package com.example.simine;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * ПКМ инструментом с руной лудомана открывает колесо удачи.
 * Если нужно открыть, целясь в блок (бревно, землю), - ПКМ с зажатым Shift.
 * Топор с руной верности по обычному ПКМ бросается, колесо открывает Shift+ПКМ.
 */
public class GamblerHandler {

    public static InteractionResultHolder<ItemStack> onUse(Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || !stack.has(ModComponents.GAMBLER_RUNE)) {
            return InteractionResultHolder.pass(stack);
        }
        if (stack.getItem() instanceof AxeItem && stack.has(ModComponents.LOYALTY_RUNE) && !player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            open(player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || player.isSpectator() || !stack.has(ModComponents.GAMBLER_RUNE)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            open(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void open(Player player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new GamblerMenu(id, inventory),
                Component.translatable("container.simine.gambler")));
    }
}
