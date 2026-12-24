package com.example.simine.mixin;

import com.example.simine.client.PowerCrossbowClient;
import com.example.simine.client.SwordAnimations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Свои анимации меча (блок, вращение, осмотр) и скрытие рук в оптике. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$animate(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                float swing, ItemStack stack, float equip, PoseStack pose,
                                MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (PowerCrossbowClient.scoped() || com.example.simine.client.CasinoClient.hudHidden()
                || SwordAnimations.render((ItemInHandRenderer) (Object) this, player, hand, stack, swing, equip,
                        partialTick, pose, buffer, light)) {
            ci.cancel();
        }
    }
}
