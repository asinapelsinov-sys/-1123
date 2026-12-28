package com.example.simine.mixin;

import com.example.simine.client.DemonClient;
import com.example.simine.client.HaloClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Прячет голову жертвы после рывка демона. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 0)
    private void simine$headless(LivingEntity entity, float a, float b, float c, float d, float e, CallbackInfo ci) {
        if (DemonClient.headless(entity) || HaloClient.headless(entity)) {
            HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
            model.head.visible = false;
            model.hat.visible = false;
        }
    }
}
