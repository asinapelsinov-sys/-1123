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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Анимации меча от первого лица.
 * Всё крутится вокруг рукояти, начальное положение в точности совпадает с обычным ванильным.
 * Блок: клинок поднимается поперёк тела. Осмотр (как нож в CS2): поднять, показать одну сторону,
 * перевернуть кистью, показать другую, вернуть.
 */
public class SwordAnimations {

    /** Длительность осмотра в тиках (4.5 с). */
    private static final int INSPECT_TICKS = 90;
    private static final float SIZE = 0.68F;
    /** Где на спрайте меча рукоять (относительно центра). */
    private static final float GRIP = -0.3F;

    /** Ключевые кадры осмотра: тик, x, y, z рукояти, наклон X, поворот Y, крен Z. */
    private static final float[][] KEYS = {
            { 0,  0.00F,  0.00F,  0.00F,   0,    0,   0},   // подменяется ванильной позой
            {10,  0.52F, -0.42F, -0.80F, -12,  -18,  18},
            {24,  0.50F, -0.40F, -0.80F,  -6,  -28,  26},
            {40,  0.50F, -0.41F, -0.80F, -10,  -15,  20},
            {52,  0.53F, -0.40F, -0.80F, -14,  165,  34},
            {66,  0.51F, -0.39F, -0.80F,  -8,  152,  26},
            {76,  0.52F, -0.42F, -0.80F, -14,  170,  30},
            {90,  0.00F,  0.00F,  0.00F,   0,    0,   0},
    };

    private static float block, blockOld;
    private static int inspect = 0;
    private static ItemStack inspected = ItemStack.EMPTY;

    public static void startInspect() {
        Minecraft mc = Minecraft.getInstance();
        if (inspect == 0 && mc.player != null) {
            inspect = 1;
            inspected = mc.player.getMainHandItem();
        }
    }

    public static void reset() {
        block = blockOld = 0.0F;
        inspect = 0;
        inspected = ItemStack.EMPTY;
    }

    public static void tick(boolean blocking, ItemStack main, boolean attacking) {
        blockOld = block;
        block = Mth.clamp(block + (blocking ? 0.34F : -0.34F), 0.0F, 1.0F);
        // удар, блок или смена предмета прерывают осмотр
        if (inspect > 0 && (++inspect >= INSPECT_TICKS || blocking || attacking || main != inspected)) inspect = 0;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static Quaternionf rotation(float x, float y, float z) {
        return new Quaternionf().rotationXYZ(x * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, z * Mth.DEG_TO_RAD);
    }

    /** true - меч нарисован здесь, обычный рендер руки отменяется. */
    public static boolean render(ItemInHandRenderer renderer, AbstractClientPlayer player, InteractionHand hand,
                                 ItemStack stack, float swing, float equip, float partial,
                                 PoseStack pose, MultiBufferSource buffer, int light) {
        if (hand != InteractionHand.MAIN_HAND || player != Minecraft.getInstance().player
                || !(stack.getItem() instanceof SwordItem)) return false;
        float b = smooth(Mth.lerp(partial, blockOld, block));
        boolean looking = inspect > 0 && stack.has(ModComponents.SOUL_SPEED_RUNE);
        if (b <= 0.0F && !looking) return false;

        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        int side = right ? 1 : -1;

        // обычное ванильное положение: рукоять и ориентация
        Quaternionf idleRot = rotation(0, -90, 25);
        Vector3f idlePos = new Vector3f(GRIP * SIZE, GRIP * SIZE, 0).rotate(idleRot)
                .add(0.56F + 1.13F / 16, -0.52F + 3.2F / 16, -0.72F + 1.13F / 16);
        Vector3f pos = new Vector3f(idlePos);
        Quaternionf rot = new Quaternionf(idleRot);
        float size = SIZE;

        if (b > 0.0F) {                    // защита: клинок почти горизонтально перед грудью
            Quaternionf guard = rotation(-18, -12, 108);
            Vector3f guardPos = new Vector3f(GRIP * 0.9F, GRIP * 0.9F, 0).rotate(guard).add(0.10F, -0.17F, -0.80F);
            pos.lerp(guardPos, b);
            rot.slerp(guard, b);
            size = Mth.lerp(b, SIZE, 0.9F);
        } else {
            float t = inspect + partial;
            int n = 1;
            while (n < KEYS.length - 1 && t > KEYS[n][0]) n++;
            float[] from = KEYS[n - 1];
            float[] to = KEYS[n];
            float k = smooth((t - from[0]) / (to[0] - from[0]));
            Vector3f a = n - 1 == 0 ? idlePos : new Vector3f(from[1], from[2], from[3]);
            Vector3f c = n == KEYS.length - 1 ? idlePos : new Vector3f(to[1], to[2], to[3]);
            Quaternionf qa = n - 1 == 0 ? idleRot : rotation(from[4], from[5], from[6]);
            Quaternionf qc = n == KEYS.length - 1 ? idleRot : rotation(to[4], to[5], to[6]);
            pos.set(a).lerp(c, k);
            rot.set(qa).slerp(qc, k);
        }

        pose.pushPose();
        pose.translate(side * pos.x, pos.y - equip * 0.6F, pos.z);
        // обычный взмах при ударе
        float sw = Mth.sin(Mth.sqrt(swing) * Mth.PI);
        pose.translate(-side * 0.25F * sw, 0.1F * sw, -0.15F * sw);
        pose.mulPose(Axis.XP.rotationDegrees(-60.0F * sw));
        if (!right && b > 0.0F) rot.set(rot.x, -rot.y, -rot.z, rot.w);   // зеркально для левши
        pose.mulPose(rot);
        pose.scale(size, size, size);
        pose.translate(-GRIP, -GRIP, 0.0F);   // вращаемся вокруг рукояти
        renderer.renderItem(player, stack, ItemDisplayContext.NONE, !right, pose, buffer, light);
        pose.popPose();
        return true;
    }
}
