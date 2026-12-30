package com.example.simine.client;

import com.example.simine.HaloManager;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Нимб с зубами на голове игрока. Координаты головы: ось Y смотрит вниз, макушка на -0.5. */
public class HaloLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/mirror_white.png");
    private static final int SEGMENTS = 20;
    private static final float INNER = 0.37F, OUTER = 0.45F, THICK = 0.055F;

    public HaloLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float headYaw, float headPitch) {
        HaloClient.Halo halo = HaloClient.of(player.getUUID());
        if (halo == null || player.isInvisible()) return;
        int kills = halo.stage >= HaloManager.DEVOURED ? 7 : halo.stage - 1;
        float eating = HaloClient.eatingSeconds(halo);
        // высота: парит, после пятого убийства садится на макушку и с каждым новым уходит глубже
        float target = kills < 5 ? -0.74F : -0.47F + (kills - 5) * 0.085F;
        if (eating >= 0) target = -0.42F + 0.3F * Mth.clamp(eating / HaloClient.HEAD_GONE, 0.0F, 1.0F);
        if (halo.shownDepth == -1) halo.shownDepth = target;
        halo.shownDepth += (target - halo.shownDepth) * 0.06F;
        float y = halo.shownDepth + (kills < 5 && eating < 0 ? Mth.sin(ageInTicks * 0.08F) * 0.015F : 0.0F);
        float down0 = HaloClient.descent(halo);
        y -= (1.0F - down0) * 6.0F;   // при появлении спускается с высоты

        int teeth = Math.min(5, kills) * 4;
        float bite = eating < HaloClient.BITE ? 0.0F : Math.abs(Mth.sin(eating * 9.0F));
        // пока нимб парит, зубы короткие и смотрят вниз; в голове они вгрызаются к центру
        float inward = kills < 5 && eating < 0 ? 0.035F + kills * 0.012F : 0.12F + (kills - 5) * 0.04F + bite * 0.22F;
        float down = kills < 5 && eating < 0 ? 0.045F + kills * 0.02F : 0.05F;

        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        if (down0 < 1.0F) pose.mulPose(Axis.YP.rotation((1.0F - down0) * 18.0F));   // и крутится
        if (HaloClient.headless(player)) stump(pose.last(), buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE)), light);
        PoseStack.Pose last = pose.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for (int i = 0; i < SEGMENTS; i++) {
            float a = i * Mth.TWO_PI / SEGMENTS, b = (i + 1) * Mth.TWO_PI / SEGMENTS;
            float ax = Mth.cos(a), az = Mth.sin(a), bx = Mth.cos(b), bz = Mth.sin(b);
            int gold = i % 2 == 0 ? 0xFFD850 : 0xF0B830;
            quad(vc, last, gold, 0xF000F0, ax * INNER, y - THICK, az * INNER, ax * OUTER, y - THICK, az * OUTER,
                    bx * OUTER, y - THICK, bz * OUTER, bx * INNER, y - THICK, bz * INNER);
            quad(vc, last, 0xC89020, 0xF000F0, ax * INNER, y, az * INNER, bx * INNER, y, bz * INNER,
                    bx * OUTER, y, bz * OUTER, ax * OUTER, y, az * OUTER);
            quad(vc, last, gold, 0xF000F0, ax * OUTER, y - THICK, az * OUTER, ax * OUTER, y, az * OUTER,
                    bx * OUTER, y, bz * OUTER, bx * OUTER, y - THICK, bz * OUTER);
            quad(vc, last, 0x701010, light, ax * INNER, y - THICK, az * INNER, bx * INNER, y - THICK, bz * INNER,
                    bx * INNER, y, bz * INNER, ax * INNER, y, az * INNER);
        }
        for (int i = 0; i < teeth; i++) {
            float a = (i * 7 % 20) * Mth.TWO_PI / 20 + Mth.TWO_PI / 40;   // новые зубы прорастают по всему кругу
            float cos = Mth.cos(a), sin = Mth.sin(a);
            float half = 0.028F;
            float tipR = INNER - inward * (i % 2 == 0 ? 1.0F : 0.7F);
            float tx = cos * tipR, tz = sin * tipR, ty = y + down * (i % 3 == 0 ? 1.3F : 1.0F);
            float lx = cos * INNER + sin * half, lz = sin * INNER - cos * half;
            float rx = cos * INNER - sin * half, rz = sin * INNER + cos * half;
            quad(vc, last, 0xF0E6CC, light, lx, y - THICK, lz, rx, y - THICK, rz, tx, ty, tz, tx, ty, tz);
            quad(vc, last, 0xD8CCB0, light, lx, y, lz, rx, y, rz, tx, ty, tz, tx, ty, tz);
            quad(vc, last, 0xB8AC94, light, lx, y - THICK, lz, lx, y, lz, tx, ty, tz, tx, ty, tz);
            quad(vc, last, 0xB8AC94, light, rx, y - THICK, rz, rx, y, rz, tx, ty, tz, tx, ty, tz);
        }
        pose.popPose();
    }

    /** Рваная шея на месте головы. */
    private static void stump(PoseStack.Pose pose, VertexConsumer vc, int light) {
        float r = 0.17F;
        quad(vc, pose, 0x6A0006, light, -r, -0.01F, -r, r, -0.01F, -r, r, -0.01F, r, -r, -0.01F, r);
        quad(vc, pose, 0xE8DCC0, light, -0.04F, -0.09F, 0, 0.04F, -0.09F, 0, 0.04F, -0.01F, 0, -0.04F, -0.01F, 0);
        for (int i = 0; i < 12; i++) {
            float a = i * Mth.TWO_PI / 12, b = a + 0.45F, tall = 0.04F + (i * 7 % 5) * 0.022F;
            quad(vc, pose, i % 2 == 0 ? 0x8A0008 : 0x500004, light,
                    Mth.cos(a) * r, -0.01F, Mth.sin(a) * r, Mth.cos(b) * r, -0.01F, Mth.sin(b) * r,
                    Mth.cos(a + 0.22F) * r, -tall, Mth.sin(a + 0.22F) * r, Mth.cos(a + 0.22F) * r, -tall, Mth.sin(a + 0.22F) * r);
        }
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, int rgb, int light, float... p) {
        for (int i = 0; i < 12; i += 3) {
            vc.addVertex(pose, p[i], p[i + 1], p[i + 2]).setColor(0xFF000000 | rgb).setUv(0.5F, 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, -1.0F, 0.0F);
        }
    }
}
