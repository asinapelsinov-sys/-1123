package com.example.simine.mixin;

import com.example.simine.client.PowerCrossbowClient;
import com.example.simine.client.VisionEffect;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Зум прицела мощного арбалета: уменьшаем угол обзора. require = 0: при несовпадении версии зума просто не будет. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {

    /** Чёрно-белое зрение из админ-панели: после мира, до интерфейса. */
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V", shift = At.Shift.AFTER), require = 0)
    private void simine$redVision(CallbackInfo ci) {
        VisionEffect.render();
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void simine$scopeZoom(CallbackInfoReturnable<Double> cir) {
        float factor = PowerCrossbowClient.fovFactor();
        if (factor < 0.999F) {
            cir.setReturnValue(cir.getReturnValue() * factor);
        }
    }
}
