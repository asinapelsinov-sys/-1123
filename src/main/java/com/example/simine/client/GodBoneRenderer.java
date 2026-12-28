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

/** Гладкая модель кости из сужающихся труб и шаров плюс светящиеся фиолетовые трещины. */
public class GodBoneRenderer extends EntityRenderer<GodBoneEntity> {

    private static final ResourceLocation BONE = ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/god_bone.png");
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/god_bone_glow.png");
    private static final int SIDES = 12, RINGS = 8;

    public GodBoneRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(GodBoneEntity entity) {
        return BONE;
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
        int lit = LevelRenderer.getLightColor(bone.level(), BlockPos.containing(bone.position().add(off).add(0, 4, 0)));
        stack.pushPose();
        stack.translate(off.x, off.y, off.z);
        draw(bone, stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(BONE)), lit, left, grow);
        draw(bone, stack.last(), buffers.getBuffer(RenderType.eyes(GLOW)), 0xF000F0, left, grow);
        stack.popPose();
    }

    private void draw(GodBoneEntity bone, PoseStack.Pose pose, VertexConsumer out, int light, float left, float grow) {
        double yaw = bone.yaw() + left * 2.5, tilt = bone.tilt() + left * 1.6, roll = left * 4.0;
        for (BoneShape.Part part : BoneShape.parts(bone.kind())) {
            Vec3 a = BoneShape.rotate(part.a().scale(grow), yaw, tilt, roll);
            Vec3 b = BoneShape.rotate(part.b().scale(grow), yaw, tilt, roll);
            int color = part.dark() ? 0xFF1A0A28 : 0xFFFFFFFF;
            tube(pose, out, a, b, part.ra() * grow, part.rb() * grow, color, light);
            ball(pose, out, a, part.ra() * grow, color, light);
            ball(pose, out, b, part.rb() * grow, color, light);
        }
    }

    private static void tube(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, double ra, double rb, int color, int light) {
        Vec3 axis = b.subtract(a);
        if (axis.lengthSqr() < 1.0E-6) return;
        Vec3 d = axis.normalize();
        Vec3 u = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = d.cross(u);
        float length = (float) Math.min(1.0, axis.length() / 6.0);
        for (int i = 0; i < SIDES; i++) {
            double a0 = Math.PI * 2 * i / SIDES, a1 = Math.PI * 2 * (i + 1) / SIDES;
            Vec3 n0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 n1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            float u0 = i / (float) SIDES, u1 = (i + 1) / (float) SIDES;
            vertex(pose, out, a.add(n0.scale(ra)), n0, u0, 0, color, light);
            vertex(pose, out, a.add(n1.scale(ra)), n1, u1, 0, color, light);
            vertex(pose, out, b.add(n1.scale(rb)), n1, u1, length, color, light);
            vertex(pose, out, b.add(n0.scale(rb)), n0, u0, length, color, light);
        }
    }

    private static void ball(PoseStack.Pose pose, VertexConsumer out, Vec3 center, double radius, int color, int light) {
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SIDES; j++) {
                corner(pose, out, center, radius, i, j, color, light);
                corner(pose, out, center, radius, i, j + 1, color, light);
                corner(pose, out, center, radius, i + 1, j + 1, color, light);
                corner(pose, out, center, radius, i + 1, j, color, light);
            }
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer out, Vec3 center, double radius, int i, int j,
                               int color, int light) {
        double lat = Math.PI * i / RINGS, lon = Math.PI * 2 * j / SIDES;
        Vec3 n = new Vec3(Math.sin(lat) * Math.cos(lon), Math.cos(lat), Math.sin(lat) * Math.sin(lon));
        vertex(pose, out, center.add(n.scale(radius)), n, j / (float) SIDES, i / (float) RINGS, color, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 at, Vec3 n, float u, float v, int color, int light) {
        out.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
