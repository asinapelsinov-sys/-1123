package com.example.simine.client;

import com.example.simine.ModComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/**
 * Анимации меча от первого лица.
 * Блок: клинок плавно поднимается поперёк тела и закрывает грудь и лицо.
 * Вращение (руна скорости душ): меч крутится в кисти. Осмотр: показываем обе стороны клинка.
 */
public class SwordAnimations {

    /** Длительность осмотра в тиках. */
    private static final int INSPECT_TICKS = 70;

    private static float block, blockOld;
    private static float spin, spinOld;       // 0..1 - насколько "разогнано" вращение
    private static float angle, angleOld;     // угол вращения в градусах
    private static int inspect = 0;

    public static void startInspect() {
        if (inspect == 0) inspect = 1;
    }

    public static void reset() {
        block = blockOld = spin = spinOld = angle = angleOld = 0.0F;
        inspect = 0;
    }

    public static void tick(boolean blocking, boolean spinning, boolean runeSword) {
        blockOld = block;
        spinOld = spin;
        angleOld = angle;
        block = Mth.clamp(block + (blocking ? 0.34F : -0.34F), 0.0F, 1.0F);
        if (spinning) {
            spin = Math.min(1.0F, spin + 0.2F);
            angle += 55.0F * spin;
        } else {
            // докручиваем до целого оборота, чтобы меч не дёргался при остановке
            float full = (float) Math.ceil(angle / 360.0F) * 360.0F;
            angle = Math.min(full, angle + 45.0F);
            if (angle >= full) spin = Math.max(0.0F, spin - 0.2F);
            if (spin <= 0.0F) angle = angleOld = 0.0F;
        }
        if (inspect > 0 && (++inspect > INSPECT_TICKS || spinning || blocking || !runeSword)) inspect = 0;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** true - меч нарисован здесь, обычный рендер руки отменяется. */
    public static boolean render(ItemInHandRenderer renderer, AbstractClientPlayer player, InteractionHand hand,
                                 ItemStack stack, float swing, float equip, float partial,
                                 PoseStack pose, MultiBufferSource buffer, int light) {
        if (hand != InteractionHand.MAIN_HAND || player != Minecraft.getInstance().player
                || !(stack.getItem() instanceof SwordItem)) return false;
        float b = smooth(Mth.lerp(partial, blockOld, block));
        float s = smooth(Mth.lerp(partial, spinOld, spin));
        float i = stack.has(ModComponents.SOUL_SPEED_RUNE) && inspect > 0 ? inspect + partial : 0.0F;
        if (b <= 0.0F && s <= 0.0F && i <= 0.0F) return false;

        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        int side = right ? 1 : -1;
        // вес анимации и обычное положение, из которого плавно выходим
        float in = i > 0.0F ? smooth(Math.min(i / 10.0F, (INSPECT_TICKS - i) / 10.0F)) : 0.0F;
        float k = Math.max(b, Math.max(s, in));

        float x = Mth.lerp(k, 0.62F, 0.0F);
        float y = Mth.lerp(k, -0.40F, 0.0F);
        float z = -0.80F;
        float yaw = Mth.lerp(k, -80.0F, 0.0F);
        float tilt = Mth.lerp(k, 15.0F, 0.0F);   // поворот клинка в плоскости экрана
        float lean = 0.0F;
        float size = 0.75F;

        if (b > 0.0F) {                    // защита: клинок почти горизонтально перед лицом
            x = Mth.lerp(b, x, 0.10F);
            y = Mth.lerp(b, y, -0.17F);
            yaw = Mth.lerp(b, yaw, -12.0F);
            tilt = Mth.lerp(b, tilt, 108.0F);
            lean = -18.0F * b;
            size = Mth.lerp(b, size, 0.90F);
        } else if (in > 0.0F) {            // осмотр: сначала одна сторона, переворот, другая
            float flip = smooth((i - 26.0F) / 16.0F);
            x = Mth.lerp(in, x, 0.18F);
            y = Mth.lerp(in, y, -0.12F);
            yaw = Mth.lerp(in, yaw, -30.0F + 240.0F * flip + 8.0F * Mth.sin(i * 0.15F));
            tilt = Mth.lerp(in, tilt, 10.0F + 25.0F * Mth.sin(i * 0.09F));
        }
        if (s > 0.0F) {                    // вращение в кисти
            x = Mth.lerp(s, x, 0.42F);
            y = Mth.lerp(s, y, -0.26F);
            yaw = Mth.lerp(s, yaw, -25.0F);
        }

        pose.pushPose();
        pose.translate(side * x, y - equip * 0.6F, z);
        // обычный взмах при ударе
        float sw = Mth.sin(Mth.sqrt(swing) * Mth.PI);
        pose.translate(-side * 0.25F * sw, 0.1F * sw, -0.15F * sw);
        pose.mulPose(Axis.XP.rotationDegrees(-60.0F * sw + lean));
        pose.mulPose(Axis.YP.rotationDegrees(side * yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (tilt - Mth.lerp(partial, angleOld, angle))));
        pose.scale(size, size, size);
        renderer.renderItem(player, stack, ItemDisplayContext.NONE, !right, pose, buffer, light);
        pose.popPose();
        return true;
    }
}
