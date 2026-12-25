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
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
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
 * Слои, от дальнего к ближнему: стекло -> «окружение» зала с параллаксом (двигается, когда смотришь под другим углом)
 * -> настоящая 3D-модель игрока со скином, отражённая и сплюснутая по глубине (вдвое меньше игрока, как в зеркале)
 * -> эффект наваждения: размытое лицо и вращающийся уроборос.
 * После команды /simine mirror start лицо размывается, на его месте проявляется уроборос.
 *
 * Внутри рендерера координаты «локальные»: зеркало смотрит в сторону -Z, x растёт влево от зрителя.
 * Это не настоящее отражение мира (клиент не рисует сцену второй раз): отражаются сам игрок и нарисованный зал.
 */
public class MirrorRenderer implements BlockEntityRenderer<MirrorBlockEntity> {

    private static final ResourceLocation OUROBOROS =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/ouroboros.png");
    private static final ResourceLocation GLASS =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/block/mirror_glass.png");
    private static final ResourceLocation ENV_FAR =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/mirror_env_far.png");
    private static final ResourceLocation ENV_NEAR =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/mirror_env_near.png");

    /** Проём: от 2/16 нижнего блока до 14/16 верхнего, ширина 12/16. */
    private static final float HALF_W = 0.375F;
    private static final float Y0 = 0.125F;
    private static final float Y1 = 1.875F;
    /** Стекло лежит в глубине рамы (z = 15/16 - 0.5); перед ним окружение, затем фигура, затем эффекты. */
    private static final float Z_ENV_FAR = 0.432F;
    private static final float Z_ENV_NEAR = 0.426F;
    private static final float Z_BODY = 0.40F;
    private static final float Z_FX = 0.37F;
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
        float rotDeg = 180.0F - facing.toYRot();
        double theta = Math.toRadians(rotDeg);
        // зритель в локальных координатах зеркала
        Vec3 eye = player.getEyePosition(partial);
        Vec3 feet = player.getPosition(partial);
        double dx = eye.x - (pos.getX() + 0.5);
        double dz = eye.z - (pos.getZ() + 0.5);
        float lx = (float) (dx * Math.cos(theta) - dz * Math.sin(theta));
        float lz = (float) (dx * Math.sin(theta) + dz * Math.cos(theta));
        if (lz > Z_BODY - 0.05F || lz < Z_BODY - 24.0F) return;   // за зеркалом или слишком далеко
        float eyeY = (float) (eye.y - pos.getY());
        float feetY = (float) (feet.y - pos.getY());

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(rotDeg));

        float t = MirrorClient.seconds();
        float p = MirrorClient.progress();
        float blur = smooth(0.0F, 0.7F, p);
        float ouro = smooth(0.45F, 1.0F, p);
        PoseStack.Pose last = pose.last();

        // --- окружение: дальний слой (стены, окно, знамёна) и ближний (люстра, стол); сдвигаются вслед за зрителем ---
        float shift = Mth.clamp(lx, -0.6F, 0.6F);
        VertexConsumer far = buffer.getBuffer(RenderType.entityCutoutNoCull(ENV_FAR));
        envQuad(far, last, 0.125F - shift * 0.05F, 0.875F - shift * 0.05F, Z_ENV_FAR, light, 235);
        VertexConsumer near = buffer.getBuffer(RenderType.entityTranslucent(ENV_NEAR));
        envQuad(near, last, 0.125F - shift * 0.12F, 0.875F - shift * 0.12F, Z_ENV_NEAR, light, 235);

        // --- игрок: его настоящая 3D-модель, отражённая относительно плоскости зеркала ---
        float base = (eyeY + feetY) * 0.5F;                    // где в зеркале ступни отражения
        float cx = Mth.clamp(lx, -0.2F, 0.2F);
        boolean fits = base > 0.0F && base + 32.0F * K < 2.0F;
        if (fits) {
            EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
            dispatcher.setRenderShadow(false);   // тень под отражением не нужна
            pose.pushPose();
            pose.translate(cx, base, Z_BODY);
            pose.scale(0.5F, 0.5F, -0.05F);                     // вдвое меньше, зеркально и почти плоско по глубине
            pose.mulPose(Axis.YP.rotationDegrees(-rotDeg));     // фигура рисуется в осях мира: убираем поворот зеркала
            dispatcher.render(player, 0.0, 0.0, 0.0, 0.0F, partial, pose, buffer, light);
            pose.popPose();
            dispatcher.setRenderShadow(true);    // по умолчанию тени включены (так же делают превью игрока в меню)
        }

        // --- лицо: пока всё спокойно, чёткое 3D; при наваждении поверх него дрожат размытые копии ---
        if (fits && blur > 0.01F) {
            ResourceLocation skin = player.getSkin().texture();
            VertexConsumer skinOut = buffer.getBuffer(RenderType.entityTranslucent(skin));
            float fade = 1.0F - 0.85F * ouro;
            int gr = (int) (235 * (1.0F - 0.55F * blur));
            int gb = (int) (235 * (1.0F - 0.35F * blur));
            int copies = 11;
            for (int i = 0; i < copies; i++) {
                double ang = i * (Math.PI * 2.0 / copies) + t * (1.6 + 0.1 * i);
                float rad = blur * 0.06F * (0.55F + 0.45F * (float) Math.sin(t * 2.7 + i * 1.9));
                float ox = (float) Math.cos(ang) * rad;
                float oy = (float) Math.sin(ang) * rad * 1.15F;
                float grow = 1.0F + 0.30F * blur;
                int ga = (int) (255 * 0.34F * Math.min(1.0F, blur * 1.4F) * fade);
                head(skinOut, last, cx + ox, base + oy, grow, 8, 8, gr, 235, gb, ga, light, Z_FX + 0.0004F * (i % 3));
                if (player.isModelPartShown(PlayerModelPart.HAT)) head(skinOut, last, cx + ox, base + oy, grow, 40, 8, gr, 235, gb, ga, light, Z_FX - 0.001F);
            }
        }

        // --- блик, ползущий по стеклу ---
        VertexConsumer glass = buffer.getBuffer(RenderType.entityTranslucent(GLASS));
        float sweep = ((t * 0.18F) % 1.6F) - 0.3F;
        glint(glass, last, sweep, 0.10F, 0.10F + 0.1F * ouro, light);
        glint(glass, last, sweep + 0.22F, 0.04F, 0.07F, light);

        // --- уроборос на месте лица ---
        if (fits && ouro > 0.01F) {
            float faceY = base + 28.0F * K;
            float ocx = Mth.clamp(cx, -HALF_W + 0.26F, HALF_W - 0.26F);
            float ocy = Mth.clamp(faceY, Y0 + 0.26F, Y1 - 0.26F);
            VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(OUROBOROS));
            float size = 0.25F * (1.0F + 0.04F * (float) Math.sin(t * 3.0));
            int oa = (int) (255 * ouro);
            spin(glow, last, ocx, ocy, size * 1.35F, -t * 0.7F, (int) (oa * 0.30F));   // ореол: вращается медленно в другую сторону
            spin(glow, last, ocx, ocy, size, t * 1.25F, oa);
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ рисование
    /** Слой окружения на всё стекло; u0..u1 - окно по ширине текстуры (сдвигается для параллакса). */
    private static void envQuad(VertexConsumer vc, PoseStack.Pose pose, float u0, float u1, float z, int light, int a) {
        u0 = Mth.clamp(u0, 0.0F, 0.25F);
        u1 = u0 + 0.75F;
        vertex(vc, pose, -HALF_W, Y0, z, u0, 1.0F, 255, 255, 255, a, light);
        vertex(vc, pose, HALF_W, Y0, z, u1, 1.0F, 255, 255, 255, a, light);
        vertex(vc, pose, HALF_W, Y1, z, u1, 0.0F, 255, 255, 255, a, light);
        vertex(vc, pose, -HALF_W, Y1, z, u0, 0.0F, 255, 255, 255, a, light);
    }

    /** Голова 8x8 пикселей (лицо или шапка), увеличенная в grow раз вокруг своего центра. */
    private static void head(VertexConsumer vc, PoseStack.Pose pose, float cx, float base, float grow,
                             int tu, int tv, int r, int g, int b, int a, int light, float z) {
        if (a <= 0) return;
        float half = 4.0F * K * grow;
        float cy = base + 28.0F * K;
        clippedQuad(vc, pose, cx - half, cx + half, cy - half, cy + half, z,
                tu / 64.0F, (tu + 8) / 64.0F, tv / 64.0F, (tv + 8) / 64.0F, r, g, b, a, light);
    }

    /** Четырёхугольник, обрезанный по проёму: части вне зеркала не рисуются, текстура сдвигается соответственно. */
    private static void clippedQuad(VertexConsumer vc, PoseStack.Pose pose, float xl, float xr, float y0, float y1, float z,
                                    float u0, float u1, float v0, float v1, int r, int g, int b, int a, int light) {
        float cxl = Math.max(xl, -HALF_W), cxr = Math.min(xr, HALF_W);
        float cy0 = Math.max(y0, Y0), cy1 = Math.min(y1, Y1);
        if (cxl >= cxr || cy0 >= cy1) return;
        // лицо в зеркале перевёрнуто по горизонтали: u растёт к +x (влево от зрителя)
        float uA = Mth.lerp((cxl - xl) / (xr - xl), u0, u1);
        float uB = Mth.lerp((cxr - xl) / (xr - xl), u0, u1);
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
        float z = Z_FX - 0.004F;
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
        float z = Z_FX - 0.002F;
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
