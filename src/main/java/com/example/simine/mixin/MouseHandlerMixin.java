package com.example.simine.mixin;

import com.example.simine.client.DemonClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Во время сцены мышь не крутит камеру. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$freeze(CallbackInfo ci) {
        if (DemonClient.active() || com.example.simine.client.CasinoClient.locked()) ci.cancel();
    }
}
