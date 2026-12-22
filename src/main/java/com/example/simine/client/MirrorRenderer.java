package com.example.simine.client;

import com.example.simine.MirrorBlock;
import com.example.simine.MirrorBlockEntity;
import com.example.simine.ModItems;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Живое зеркало. Рисуется на нижней половине и занимает оба блока.
 * Отражение - плоская фигурка игрока из его скина: по законам зеркала она вдвое меньше игрока и повторяет
 * его положение (идёшь вбок - отражение идёт вбок, приседаешь - приседает).
 * После команды /simine mirror start лицо отражения размывается (дрожащие полупрозрачные копии),
 * а на его месте проявляется вращающийся уроборос.
 *
 * Координаты внутри рендерера - «локальные»: зеркало смотрит в сторону -Z, x растёт влево от зрителя.
 */
public class MirrorRenderer implements BlockEntityRenderer<MirrorBlockEntity> {

    private static final ResourceLocation OUROBOROS =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/ouroboros.png");
    private static final ResourceLocation GLASS =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/block/mirror_glass.png");

    /** Стекло: от 2/16 нижнего блока до 14/16 верхнего, ширина 12/16. */
    private static final float HALF_W = 0.375F;
    private static final float Y0 = 0.125F;
    private static final float Y1 = 1.875F;
    /** Плоскость зеркала чуть перед стеклом (стекло на z = 14/16 - 0.5). */
    private static final float PLANE = 0.372F;
    /** Размер пикселя скина в зеркале: рост 1.8 блока = 32 пикселя, в зеркале всё вдвое меньше. */
    private static final float K = 0.5F * 1.8F / 32.0F;

    public MirrorRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static float smooth(float a, float b, float x) {
        float u = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    @Override
    public void render(MirrorBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        if (be.getLevel() == null) return;
        BlockState state = be.getBlockState();
        if (!state.is(ModItems.MIRROR)) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        MirrorClient.update();

        Direction facing = state.getValue(MirrorBlock.FACING);
        BlockPos pos = be.getBlockPos();
        double theta = Math.toRadians(180.0F - facing.toYRot());
        // зритель в локальных координатах зеркала
        Vec3 eye = player.getEyePosition(partial);
        Vec3 feet = player.getPosition(partial);
        double dx = eye.x - (pos.getX() + 0.5);
        double dz = eye.z - (pos.getZ() + 0.5);
        float lx = (float) (dx * Math.cos(theta) - dz * Math.sin(theta));
        float lz = (float) (dx * Math.sin(theta) + dz * Math.cos(theta));
        if (lz > PLANE - 0.05F || lz < PLANE - 24.0F) return;   // за зеркалом или слишком далеко
        float eyeY = (float) (eye.y - pos.getY());
        float feetY = (float) (feet.y - pos.getY());

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));

        float t = MirrorClient.seconds();
        float p = MirrorClient.progress();
        float blur = smooth(0.0F, 0.7F, p);
        float ouro = smooth(0.45F, 1.0F, p);

        // --- отражение игрока из его скина ---
        ResourceLocation skin = player.getSkin().texture();
        boolean slim = player.getSkin().model().id().equals("slim");
        VertexConsumer skinOut = buffer.getBuffer(RenderType.entityTranslucent(skin));
        PoseStack.Pose last = pose.last();
        float base = (eyeY + feetY) * 0.5F;                 // где в зеркале ступни отражения
        float cx = Mth.clamp(lx, -HALF_W + 0.1F, HALF_W - 0.1F);
        float edge = 1.0F - smooth(0.0F, 0.35F, Math.abs(lx) - HALF_W);   // у края стекла отражение гаснет
        int a = (int) (235 * edge);
        int c = 232;   // зеркало слегка темнит отражение
        int aw = slim ? 3 : 4;
        // тело, руки и ноги (справа от зрителя в зеркале - правая рука игрока)
        part(skinOut, last, cx, base, -4, 4, 12, 24, 20, 20, 8, 12, c, c, c, a, light, 0.0F);
        part(skinOut, last, cx, base, -4 - aw, -4, 12, 24, 44, 20, aw, 12, c, c, c, a, light, 0.0F);
        part(skinOut, last, cx, base, 4, 4 + aw, 12, 24, 36, 52, aw, 12, c, c, c, a, light, 0.0F);
        part(skinOut, last, cx, base, -4, 0, 0, 12, 4, 20, 4, 12, c, c, c, a, light, 0.0F);
        part(skinOut, last, cx, base, 0, 4, 0, 12, 20, 52, 4, 12, c, c, c, a, light, 0.0F);
        // второй слой скина (куртка, рукава, штаны)
        if (player.isModelPartShown(PlayerModelPart.JACKET)) part(skinOut, last, cx, base, -4, 4, 12, 24, 20, 36, 8, 12, c, c, c, a, light, -0.0004F);
        if (player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE)) part(skinOut, last, cx, base, -4 - aw, -4, 12, 24, 44, 36, aw, 12, c, c, c, a, light, -0.0004F);
        if (player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE)) part(skinOut, last, cx, base, 4, 4 + aw, 12, 24, 52, 52, aw, 12, c, c, c, a, light, -0.0004F);
        if (player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG)) part(skinOut, last, cx, base, -4, 0, 0, 12, 4, 36, 4, 12, c, c, c, a, light, -0.0004F);
        if (player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG)) part(skinOut, last, cx, base, 0, 4, 0, 12, 4, 52, 4, 12, c, c, c, a, light, -0.0004F);

        // --- лицо: чёткое, пока всё спокойно; при наваждении расплывается ---
        float sharp = 1.0F - 0.88F * blur;
        float fade = 1.0F - 0.85F * ouro;
        int gr = (int) (c * (1.0F - 0.55F * blur));
        int gb = (int) (c * (1.0F - 0.35F * blur));
        if (blur > 0.01F) {
            int copies = 11;
            for (int i = 0; i < copies; i++) {
                double ang = i * (Math.PI * 2.0 / copies) + t * (1.6 + 0.1 * i);
                float rad = blur * 0.06F * (0.55F + 0.45F * (float) Math.sin(t * 2.7 + i * 1.9));
                float ox = (float) Math.cos(ang) * rad;
                float oy = (float) Math.sin(ang) * rad * 1.15F;
                float grow = 1.0F + 0.30F * blur;
                int ga = (int) (a * 0.20F * blur * fade);
                head(skinOut, last, cx + ox, base + oy, grow, 8, 8, gr, c, gb, ga, light, -0.0008F);
                if (player.isModelPartShown(PlayerModelPart.HAT)) head(skinOut, last, cx + ox, base + oy, grow, 40, 8, gr, c, gb, ga, light, -0.0012F);
            }
        }
        int ha = (int) (a * sharp * (1.0F - 0.6F * ouro));
        head(skinOut, last, cx, base, 1.0F, 8, 8, gr, c, gb, ha, light, -0.0016F);
        if (player.isModelPartShown(PlayerModelPart.HAT)) head(skinOut, last, cx, base, 1.0F, 40, 8, gr, c, gb, ha, light, -0.002F);

        // --- блик, ползущий по стеклу ---
        VertexConsumer glass = buffer.getBuffer(RenderType.entityTranslucent(GLASS));
        float sweep = ((t * 0.18F) % 1.6F) - 0.3F;
        glint(glass, last, sweep, 0.10F, 0.12F + 0.1F * ouro, light);
        glint(glass, last, sweep + 0.22F, 0.04F, 0.08F, light);

        // --- уроборос на месте лица ---
        if (ouro > 0.01F) {
            float faceY = base + 28.0F * K;
            float ocx = Mth.clamp(cx, -HALF_W + 0.26F, HALF_W - 0.26F);
            float ocy = Mth.clamp(faceY, Y0 + 0.26F, Y1 - 0.26F);
            VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(OUROBOROS));
            float size = 0.27F * (1.0F + 0.04F * (float) Math.sin(t * 3.0));
            int oa = (int) (255 * ouro * edge);
            spin(glow, last, ocx, ocy, size * 1.45F, -t * 0.7F, (int) (oa * 0.32F));   // ореол, вращается медленно в другую сторону
            spin(glow, last, ocx, ocy, size, t * 1.25F, oa);
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ рисование
    /** Одна часть тела: x и y в пикселях скина относительно центра фигуры и её ступней, ui/vi/uw/vh - область скина. */
    private static void part(VertexConsumer vc, PoseStack.Pose pose, float cx, float base,
                             float px0, float px1, float py0, float py1,
                             int tu, int tv, int tw, int th, int r, int g, int b, int a, int light, float dz) {
        if (a <= 0) return;
        clippedQuad(vc, pose, cx + px0 * K, cx + px1 * K, base + py0 * K, base + py1 * K, PLANE + dz,
                tu / 64.0F, (tu + tw) / 64.0F, tv / 64.0F, (tv + th) / 64.0F, r, g, b, a, light);
    }

    /** Голова 8x8 пикселей (лицо или шапка), увеличенная в grow раз вокруг своего центра. */
    private static void head(VertexConsumer vc, PoseStack.Pose pose, float cx, float base, float grow,
                             int tu, int tv, int r, int g, int b, int a, int light, float dz) {
        if (a <= 0) return;
        float half = 4.0F * K * grow;
        float cy = base + 28.0F * K;
        clippedQuad(vc, pose, cx - half, cx + half, cy - half, cy + half, PLANE + dz,
                tu / 64.0F, (tu + 8) / 64.0F, tv / 64.0F, (tv + 8) / 64.0F, r, g, b, a, light);
    }

    /** Четырёхугольник, обрезанный по стеклу: части вне зеркала не рисуются, текстура сдвигается соответственно. */
    private static void clippedQuad(VertexConsumer vc, PoseStack.Pose pose, float xl, float xr, float y0, float y1, float z,
                                    float u0, float u1, float v0, float v1, int r, int g, int b, int a, int light) {
        float cxl = Math.max(xl, -HALF_W), cxr = Math.min(xr, HALF_W);
        float cy0 = Math.max(y0, Y0), cy1 = Math.min(y1, Y1);
        if (cxl >= cxr || cy0 >= cy1) return;
        float uA = Mth.lerp((cxl - xl) / (xr - xl), u0, u1);
        float uB = Mth.lerp((cxr - xl) / (xr - xl), u0, u1);
        // v растёт вниз, а y вверх
        float vTop = Mth.lerp((y1 - cy1) / (y1 - y0), v0, v1);
        float vBot = Mth.lerp((y1 - cy0) / (y1 - y0), v0, v1);
        vertex(vc, pose, cxl, cy0, z, uA, vBot, r, g, b, a, light);
        vertex(vc, pose, cxr, cy0, z, uB, vBot, r, g, b, a, light);
        vertex(vc, pose, cxr, cy1, z, uB, vTop, r, g, b, a, light);
        vertex(vc, pose, cxl, cy1, z, uA, vTop, r, g, b, a, light);
    }

    /** Квадрат с уроборосом, повёрнутый на angle радиан вокруг центра. */
    private static void spin(VertexConsumer vc, PoseStack.Pose pose, float cx, float cy, float size, float angle, int a) {
        if (a <= 0) return;
        float cs = (float) Math.cos(angle), sn = (float) Math.sin(angle);
        float[][] corner = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        float z = PLANE - 0.003F;
        for (float[] c : corner) {
            float x = c[0] * size, y = c[1] * size;
            vertex(vc, pose, cx + x * cs - y * sn, cy + x * sn + y * cs, z, c[2], c[3], 255, 255, 255, a, 0xF000F0);
        }
    }

    /** Косая светлая полоса по стеклу (края подрезаются по рамке). */
    private static void glint(VertexConsumer vc, PoseStack.Pose pose, float x, float width, float alpha, int light) {
        float xl = Mth.clamp(x, -HALF_W, HALF_W), xr = Mth.clamp(x + width, -HALF_W, HALF_W);
        float shear = 0.55F;
        float xl2 = Mth.clamp(x + shear, -HALF_W, HALF_W), xr2 = Mth.clamp(x + width + shear, -HALF_W, HALF_W);
        if (xr <= xl && xr2 <= xl2) return;
        int a = (int) (255 * alpha);
        float z = PLANE - 0.0025F;
        vertex(vc, pose, xl, Y0, z, 0.2F, 0.8F, 255, 255, 255, a, light);
        vertex(vc, pose, xr, Y0, z, 0.4F, 0.8F, 255, 255, 255, a, light);
        vertex(vc, pose, xr2, Y1, z, 0.4F, 0.2F, 255, 255, 255, a, light);
        vertex(vc, pose, xl2, Y1, z, 0.2F, 0.2F, 255, 255, 255, a, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int r, int g, int b, int a, int light) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, -1.0F);
    }
}
