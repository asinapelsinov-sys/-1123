package com.example.simine;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** ПКМ дурманящим сахаром = внюхать: расходуется 1 сахар и начинается случайная галлюцинация. */
public class SugarHandler {

    public static InteractionResultHolder<ItemStack> onUse(Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || !stack.is(Items.SUGAR) || !stack.has(ModComponents.INTOXICATION_RUNE)) {
            return InteractionResultHolder.pass(stack);
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
            sp.getCooldowns().addCooldown(Items.SUGAR, 40);
            level.playSound(null, sp.getX(), sp.getEyeY(), sp.getZ(),
                    Sfx.of("entity.player.breath"), SoundSource.PLAYERS, 1.0F, 1.4F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getEyeY(), sp.getZ(),
                        6, 0.2, 0.1, 0.2, 0.01);
            }
            HallucinationManager.startRandom(sp);
            Achievements.grant(sp, "sugar_overdose");
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
