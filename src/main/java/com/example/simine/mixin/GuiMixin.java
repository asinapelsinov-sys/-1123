package com.example.simine.mixin;

import com.example.simine.client.CasinoClient;
import com.example.simine.client.PowerCrossbowClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Перекрестие скрыто в оптике; в катсценах скрыты ещё хотбар, здоровье, опыт и название предмета. */
@Mixin(Gui.class)
public class GuiMixin {

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideCrosshair(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (PowerCrossbowClient.scoped() || CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideHotbar(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideItemName(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideHealth(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderVehicleHealth", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideVehicle(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideExperience(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideLevel(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$hideEffects(CallbackInfo ci) {
        if (CasinoClient.hudHidden()) ci.cancel();
    }
}
