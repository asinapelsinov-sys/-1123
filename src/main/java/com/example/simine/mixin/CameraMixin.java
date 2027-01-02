package com.example.simine.mixin;

import com.example.simine.client.CasinoClient;
import com.example.simine.client.DemonClient;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Кинокамера и тряска во время сцены с демоном. */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow private boolean detached;
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"), require = 0)
    private void simine$demonCamera(BlockGetter level, Entity entity, boolean third, boolean reverse,
                                    float partialTick, CallbackInfo ci) {
        float shake = DemonClient.shake(partialTick) + com.example.simine.client.PitClient.shake(partialTick);
        Vec3 pos = DemonClient.cameraPos(partialTick);
        Vec3 look = pos != null ? DemonClient.cameraTarget(partialTick).subtract(pos) : null;
        boolean seePlayer = pos != null && DemonClient.showPlayer(partialTick);
        if (pos == null) {   // сцены казино: интро, пинок, казни
            pos = CasinoClient.cameraPos(partialTick);
            if (pos != null) {
                look = CasinoClient.cameraTarget(partialTick).subtract(pos);
                seePlayer = CasinoClient.showPlayer();
            }
        }
        if (pos == null) {   // катсцены Пожирателя Времени
            pos = com.example.simine.client.TimeBossClient.cameraPos(partialTick);
            if (pos != null) {
                look = com.example.simine.client.TimeBossClient.cameraTarget(partialTick).subtract(pos);
                seePlayer = true;
            }
        }
        if (pos == null) {   // прибытие на Уровень 32
            pos = com.example.simine.client.Level32Client.cameraPos(partialTick);
            if (pos != null) {
                look = com.example.simine.client.Level32Client.cameraTarget(partialTick).subtract(pos);
                seePlayer = true;
            }
        }
        if (pos != null) {
            if (seePlayer) this.detached = true; // чтобы игрок был виден
            setPosition(pos);
            setRotation((float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90.0F + shake,
                    (float) -(Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG) + shake * 0.5F);
        } else if (shake != 0.0F) {
            setRotation(this.yRot + shake, this.xRot + shake * 0.7F);
        }
    }
}
