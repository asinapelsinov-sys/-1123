package com.example.simine.mixin;

import com.example.simine.client.DemonClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Вместе с головой прячем и шлем. */
@Mixin(HumanoidArmorLayer.class)
public class ArmorLayerMixin {

    @Inject(method = "renderArmorPiece", at = @At("HEAD"), cancellable = true, require = 0)
    private void simine$noHelmet(PoseStack pose, MultiBufferSource buffer, LivingEntity entity, EquipmentSlot slot,
                                 int light, HumanoidModel<?> model, CallbackInfo ci) {
        if (slot == EquipmentSlot.HEAD && DemonClient.headless(entity)) ci.cancel();
    }
}
