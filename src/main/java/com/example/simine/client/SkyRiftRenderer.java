package com.example.simine.client;

import com.example.simine.bones.SkyRiftEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Рваная фиолетово-чёрная расщелина: ореол, кромка, чёрная бездна со звёздами и ветвящиеся трещины. */
public class SkyRiftRenderer extends EntityRenderer<SkyRiftEntity> {

    private static final int STEPS = 28;

    public SkyRiftRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SkyRiftEntity entity) {
        return ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    }

    @Override
    public boolean shouldRender(SkyRiftEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    private static float noise(int n) {
        double s = Math.sin(n * 127.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3 - 2 * t);
    }

    @Override
    public void render(SkyRiftEntity rift, float entityYaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        float age = rift.age(partial);
        float close = smooth((age - 165) / 40.0F);
        float open = smooth((age - 8) / 36.0F) * (1.0F - close);
        float length = 23.0F * smooth(age / 16.0F) * (1.0F - close);   // сначала тонкий разрыв, потом раскрывается
        if (length <= 0.01F) return;
        float width = 0.15F + 7.0F * open;
        float pulse = 1.0F + 0.08F * Mth.sin(age * 0.25F);

        stack.pushPose();
        stack.translate(0.0, SkyRiftEntity.HEIGHT, 0.0);
        stack.mulPose(Axis.YP.rotation(-rift.yaw()));
        Matrix4f m = stack.last().pose();

        // чем ближе слой к земле, тем позже он рисуется
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        lens(out, m, 0.30F, length * 1.12F, width * 2.1F * pulse + 1.5F, age, 0x35661ACC);
        lens(out, m, 0.20F, length * 1.06F, width * 1.55F * pulse + 0.8F, age, 0x777A22E0);
        lens(out, m, 0.10F, length * 1.02F, width * 1.15F + 0.35F, age, 0xFFB050FF);
        lens(out, m, 0.00F, length, width, age, 0xFF08000F);

        for (int i = 0; i < 70; i++) {   // звёзды по ту сторону
            float x = (noise(i * 3 + 1) * 2 - 1) * length * 0.9F;
            float z = spine(x / length, age) + (noise(i * 3 + 2) * 2 - 1) * half(x / length, width) * 0.7F;
            float size = 0.08F + 0.1F * Math.max(0, Mth.sin(age * 0.2F + i));
            if (open > 0.3F) quad(out, m, x - size, z, x, z - size, x + size, z, x, z + size, -0.05F, 0xFFD8B0FF);
        }

        for (int i = 0; i < 14; i++) {   // трещины расходятся от краёв
            float t = noise(i + 40) * 1.7F - 0.85F;
            float side = i % 2 == 0 ? 1 : -1;
            float x = t * length;
            float z = spine(t, age) + side * half(t, width);
            for (int step = 0; step < 4; step++) {
                float nx = x + (noise(i * 11 + step) - 0.5F) * 4.5F * open;
                float nz = z + side * (1.0F + noise(i * 17 + step) * 2.0F) * open;
                float thick = 0.22F * (4 - step) / 4.0F;
                quad(out, m, x - thick, z, nx - thick * 0.6F, nz, nx + thick * 0.6F, nz, x + thick, z, -0.02F, 0xDD9A3CFF);
                x = nx;
                z = nz;
            }
        }
        stack.popPose();
    }

    private static float spine(float t, float age) {
        int i = Math.round((t + 1) * STEPS / 2);
        return (noise(i) - 0.5F) * 2.6F + Mth.sin(age * 0.08F + i) * 0.15F;
    }

    private static float half(float t, float width) {
        int i = Math.round((t + 1) * STEPS / 2);
        return width * (float) Math.pow(Math.max(0, 1 - t * t), 0.8) * (0.65F + 0.5F * noise(i + 7));
    }

    private static void lens(VertexConsumer out, Matrix4f m, float y, float length, float width, float age, int argb) {
        for (int i = 0; i < STEPS; i++) {
            float t0 = i * 2.0F / STEPS - 1, t1 = (i + 1) * 2.0F / STEPS - 1;
            float c0 = spine(t0, age), c1 = spine(t1, age), w0 = half(t0, width), w1 = half(t1, width);
            quad(out, m, t0 * length, c0 - w0, t1 * length, c1 - w1, t1 * length, c1 + w1, t0 * length, c0 + w0, y, argb);
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, float x0, float z0, float x1, float z1,
                             float x2, float z2, float x3, float z3, float y, int argb) {
        out.addVertex(m, x0, y, z0).setColor(argb);
        out.addVertex(m, x1, y, z1).setColor(argb);
        out.addVertex(m, x2, y, z2).setColor(argb);
        out.addVertex(m, x3, y, z3).setColor(argb);
    }
}
