package com.example.simine.mixin;

import com.example.simine.PowerCrossbowItem;
import com.example.simine.client.SwordBlockClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Поза модели игрока (вид от 3-го лица): винтовку держим двумя руками, при блоке меч поднят. */
@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin {

    @Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true, require = 0)
    private static void simine$armPose(AbstractClientPlayer player, InteractionHand hand,
                                       CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
        if (hand != InteractionHand.MAIN_HAND) return;
        if (player.getItemInHand(hand).getItem() instanceof PowerCrossbowItem) {
            cir.setReturnValue(HumanoidModel.ArmPose.CROSSBOW_HOLD);
        } else if (player == Minecraft.getInstance().player && SwordBlockClient.blocking) {
            cir.setReturnValue(HumanoidModel.ArmPose.BLOCK);
        }
    }
}
