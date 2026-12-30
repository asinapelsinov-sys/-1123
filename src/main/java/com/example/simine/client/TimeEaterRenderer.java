package com.example.simine.client;

import com.example.simine.boss.TimeEaterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Сам босс, его фиолетовый луч и трещины в земле во время выхода и смерти. */
public class TimeEaterRenderer extends MobRenderer<TimeEaterEntity, TimeEaterModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/time_eater.png");

    public TimeEaterRenderer(EntityRendererProvider.Context context) {
        super(context, new TimeEaterModel(), 2.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(TimeEaterEntity entity) {
        return TEXTURE;
    }

    @Override
    public boolean shouldRender(TimeEaterEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(TimeEaterEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        super.render(e, yaw, partial, stack, buffers, light);
        float s = e.stateAge(partial);
        if (e.state() != TimeEaterEntity.FIGHT) {
            float size = e.state() == TimeEaterEntity.EMERGE
                    ? Math.min(1, s / 40) * (1 - Mth.clamp((s - 160) / 40, 0, 1))
                    : Math.min(1, s / 60);
            cracks(stack, buffers, size, s);
        } else if (e.attack() == TimeEaterEntity.BEAM) {
            beam(e, stack, buffers, partial);
        }
    }

    private void cracks(PoseStack stack, MultiBufferSource buffers, float size, float age) {
        if (size <= 0.01F) return;
        Matrix4f m = stack.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        for (int i = 0; i < 13; i++) {
            double a = i * 2.4;
            float x = 0, z = 0, width = 0.35F;
            for (int step = 0; step < 6; step++) {
                double bend = a + Mth.sin(i * 7.3F + step * 2.1F) * 0.7;
                float nx = x + (float) Math.cos(bend) * size, nz = z + (float) Math.sin(bend) * size;
                float px = (float) -Math.sin(bend) * width, pz = (float) Math.cos(bend) * width;
                int color = (Mth.sin(age * 0.2F + step) > 0 ? 0xF0 : 0xB0) << 24 | 0x8A2CF0;
                quad(out, m, color, new Vec3(x + px, 0.04, z + pz), new Vec3(nx + px * 0.7, 0.04, nz + pz * 0.7),
                        new Vec3(nx - px * 0.7, 0.04, nz - pz * 0.7), new Vec3(x - px, 0.04, z - pz));
                x = nx;
                z = nz;
                width *= 0.72F;
            }
        }
    }

    private void beam(TimeEaterEntity e, PoseStack stack, MultiBufferSource buffers, float partial) {
        float t = e.attackAge(partial);
        Vec3 from = e.mouth(e.beamYaw()).subtract(e.position());
        Vec3 dir = Vec3.directionFromRotation(e.beamPitch(), e.beamYaw());
        Vec3 to = from.add(dir.scale(e.beamLength()));
        Matrix4f m = stack.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        if (t < 30) {   // прицел: тонкая нить и растущий шар в пасти
            tube(out, m, from, to, 0.03F, 0x70B050FF);
            float r = t / 30.0F * 0.9F;
            tube(out, m, from.subtract(dir.scale(r)), from.add(dir.scale(r)), r, 0x80A040FF);
            return;
        }
        if (t > 66) return;
        float grow = Math.min(1, (t - 30) / 4) * Math.min(1, (66 - t) / 4);
        float pulse = 1.0F + Mth.sin(t * 3.0F) * 0.12F;
        tube(out, m, from, to, 0.22F * grow, 0xFFF4DCFF);
        tube(out, m, from, to, 0.55F * grow * pulse, 0xA0B050FF);
        tube(out, m, from, to, 0.95F * grow * pulse, 0x505A14C8);
        for (int i = 0; i < 3; i++) {   // спирали вокруг луча
            Vec3 last = null;
            Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(dir);
            for (double d = 0; d <= e.beamLength(); d += 0.8) {
                double a = d * 1.4 - t * 0.9 + i * Math.PI * 2 / 3;
                Vec3 p = from.add(dir.scale(d)).add(side.scale(Math.cos(a) * 1.15 * grow)).add(up.scale(Math.sin(a) * 1.15 * grow));
                if (last != null) tube(out, m, last, p, 0.07F, 0xC0D088FF);
                last = p;
            }
        }
    }

    private static void tube(VertexConsumer out, Matrix4f m, Vec3 a, Vec3 b, float r, int color) {
        Vec3 d = b.subtract(a).normalize();
        Vec3 u = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), v = d.cross(u);
        for (int i = 0; i < 8; i++) {
            double a0 = Math.PI * 2 * i / 8, a1 = Math.PI * 2 * (i + 1) / 8;
            Vec3 n0 = u.scale(Math.cos(a0) * r).add(v.scale(Math.sin(a0) * r));
            Vec3 n1 = u.scale(Math.cos(a1) * r).add(v.scale(Math.sin(a1) * r));
            quad(out, m, color, a.add(n0), a.add(n1), b.add(n1), b.add(n0));
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, int color, Vec3... corners) {
        for (Vec3 c : corners) out.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(color);
    }
}
