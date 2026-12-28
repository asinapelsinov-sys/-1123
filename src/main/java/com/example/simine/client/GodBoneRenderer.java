package com.example.simine.client;

import com.example.simine.bones.BoneShape;
import com.example.simine.bones.GodBoneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Кости из кубиков с ванильной текстурой костного блока: 16 пикселей на блок. */
public class GodBoneRenderer extends EntityRenderer<GodBoneEntity> {

    private static final ResourceLocation SIDE = ResourceLocation.withDefaultNamespace("textures/block/bone_block_side.png");
    private static final ResourceLocation TOP = ResourceLocation.withDefaultNamespace("textures/block/bone_block_top.png");
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public GodBoneRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(GodBoneEntity entity) {
        return SIDE;
    }

    @Override
    public boolean shouldRender(GodBoneEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(GodBoneEntity bone, float entityYaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        float age = bone.fallAge(partial);
        if (age < 0) return;
        float left = Math.max(0.0F, 1.0F - age / GodBoneEntity.FALL);
        float grow = Math.min(1.0F, 0.15F + age / 10.0F);
        Vec3 off = bone.offset(age);
        int lit = LevelRenderer.getLightColor(bone.level(), BlockPos.containing(bone.position().add(off).add(0, 5, 0)));
        double yaw = bone.yaw() + left * 2.5, tilt = bone.tilt() + left * 1.6, roll = left * 4.0;

        stack.pushPose();
        stack.translate(off.x, off.y, off.z);
        PoseStack.Pose pose = stack.last();
        // проходы по текстурам раздельно: переключение слоя закрывает предыдущий буфер
        for (int pass = 0; pass < 3; pass++) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(pass == 0 ? SIDE : pass == 1 ? TOP : WHITE));
            for (BoneShape.Box box : BoneShape.boxes(bone.kind())) {
                if ((box.look() == BoneShape.BONE) == (pass == 2)) continue;
                int color = box.look() == BoneShape.DARK ? 0xFF140A1C : box.look() == BoneShape.GLOW ? 0xFFB45CFF : -1;
                int shine = box.look() == BoneShape.GLOW ? 0xF000F0 : lit;
                box(pose, out, box, pass, color, shine, yaw, tilt, roll, grow);
            }
        }
        stack.popPose();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer out, BoneShape.Box b, int pass, int color, int light,
                            double yaw, double tilt, double roll, float grow) {
        double[] center = {b.x(), b.y(), b.z()};
        double[] half = {b.hx(), b.hy(), b.hz()};
        int along = half[0] >= half[1] && half[0] >= half[2] ? 0 : half[1] >= half[2] ? 1 : 2;   // ось волокон
        for (int axis = 0; axis < 3; axis++) {
            boolean cap = axis == along;   // торцы - кольца, бока - полосы
            if (pass < 2 && cap != (pass == 1)) continue;
            int a = (axis + 1) % 3, c = (axis + 2) % 3;
            if (a == along) {   // v всегда вдоль кости
                int swap = a;
                a = c;
                c = swap;
            }
            for (int side = -1; side <= 1; side += 2) {
                double[] n = new double[3];
                n[axis] = side;
                Vec3 normal = BoneShape.rotate(new Vec3(n[0], n[1], n[2]), yaw, tilt, roll);
                double sizeU = half[a] * 2, sizeV = half[c] * 2;
                for (double u = 0; u < sizeU - 1.0E-6; u += 1) {
                    for (double v = 0; v < sizeV - 1.0E-6; v += 1) {
                        double w = Math.min(1, sizeU - u), h = Math.min(1, sizeV - v);
                        double[][] uv = {{0, 0}, {w, 0}, {w, h}, {0, h}};
                        for (double[] corner : uv) {
                            double[] p = new double[3];
                            p[axis] = center[axis] + side * half[axis];
                            p[a] = center[a] - half[a] + u + corner[0];
                            p[c] = center[c] - half[c] + v + corner[1];
                            Vec3 at = BoneShape.rotate(new Vec3(p[0] * grow, p[1] * grow, p[2] * grow), yaw, tilt, roll);
                            out.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                                    .setColor(color)
                                    .setUv((float) corner[0], (float) corner[1])
                                    .setOverlay(OverlayTexture.NO_OVERLAY)
                                    .setLight(light)
                                    .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
                        }
                    }
                }
            }
        }
    }
}
