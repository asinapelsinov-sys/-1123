package com.example.simine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;

/** В адском казино в выживании ничего нельзя ломать и ставить, а мобы не появляются. */
public final class CasinoRules {

    private CasinoRules() {}

    private static boolean locked(Level level, net.minecraft.world.entity.player.Player player) {
        return level.dimension() == HellTravel.DIM && !player.isCreative();
    }

    public static void init() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> !locked(world, player));
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) ->
                locked(world, player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
                locked(world, player) && !world.getBlockState(hit.getBlockPos()).is(ModItems.RADIO)
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, world, hand) -> {
            var stack = player.getItemInHand(hand);
            if (locked(world, player) && stack.getItem() instanceof BucketItem) return InteractionResultHolder.fail(stack);
            return InteractionResultHolder.pass(stack);
        });
        // никто не должен появляться самостоятельно: любой моб в этом измерении сразу исчезает
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (world.dimension() == HellTravel.DIM && entity instanceof Mob) entity.discard();
        });
    }
}
