package com.example.simine.client;

import com.example.simine.mobs.ScreamerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ScreamerRenderer extends MobRenderer<ScreamerEntity, ScreamerModel> {

    private static final ResourceLocation COW = ResourceLocation.withDefaultNamespace("textures/entity/cow/cow.png");
    private static final ResourceLocation CHICKEN = ResourceLocation.withDefaultNamespace("textures/entity/chicken.png");
    private static final ResourceLocation SHEEP = ResourceLocation.withDefaultNamespace("textures/entity/sheep/sheep.png");
    private static final ResourceLocation WOOL = ResourceLocation.withDefaultNamespace("textures/entity/sheep/sheep_fur.png");
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public ScreamerRenderer(EntityRendererProvider.Context context) {
        super(context, new ScreamerModel(context), 0.6F);
        addLayer(new Extras(this));
    }

    @Override
    public ResourceLocation getTextureLocation(ScreamerEntity e) {
        return e.disguise() == ScreamerEntity.CHICKEN ? CHICKEN : e.disguise() == ScreamerEntity.SHEEP ? SHEEP : COW;
    }

    /** Шерсть овцы, красные зрачки, а в истинной форме - пасть, зубы и языки. */
    private static class Extras extends RenderLayer<ScreamerEntity, ScreamerModel> {

        Extras(ScreamerRenderer parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack stack, MultiBufferSource buffers, int light, ScreamerEntity e, float swing,
                           float amount, float partial, float age, float headYaw, float headPitch) {
            if (e.isInvisible()) return;
            int overlay = LivingEntityRenderer.getOverlayCoords(e, 0.0F);
            int kind = e.disguise();
            if (kind == ScreamerEntity.SHEEP) {
                getParentModel().renderWool(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(WOOL)), light, overlay);
            }

            // морда в пикселях модели: полуширина, верх, низ, передняя грань, ряд глаз, отступ глаза от центра
            float half = kind == ScreamerEntity.COW ? 4 : kind == ScreamerEntity.SHEEP ? 3 : 2;
            float top = kind == ScreamerEntity.CHICKEN ? -6 : -4;
            float bottom = kind == ScreamerEntity.COW ? 4 : kind == ScreamerEntity.SHEEP ? 2 : 0;
            float front = kind == ScreamerEntity.CHICKEN ? -2 : -6;
            float eyeY = kind == ScreamerEntity.COW ? -1 : kind == ScreamerEntity.SHEEP ? -2 : -5;

            stack.pushPose();
            getParentModel().head().translateAndRotate(stack);
            PoseStack.Pose pose = stack.last();
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            boolean open = e.revealed();
            int eyeLight = open ? 0xF000F0 : light;
            for (int side = -1; side <= 1; side += 2) {
                float x = side < 0 ? -half : half - 1;
                box(pose, out, x, eyeY, front - 0.06F, 1, 1, 0.05F, open ? 0xFFFF1020 : 0xFF7A0A10, eyeLight);
            }
            if (open) mouth(pose, out, light, half, top, bottom, front, e.revealTicks() + partial);
            stack.popPose();
        }

        private void mouth(PoseStack.Pose pose, VertexConsumer out, int light, float half, float top, float bottom,
                           float front, float time) {
            float gape = Math.min(1.0F, time / 10.0F);
            float height = bottom - top;
            float upper = top + height * 0.55F;
            float lower = upper + height * 0.6F * gape + Mth.sin(time * 0.9F) * 0.4F;
            box(pose, out, -half + 0.3F, upper, front - 0.12F, half * 2 - 0.6F, lower - upper, 0.1F, 0xFF1C0006, light);
            box(pose, out, -half + 0.3F, lower, front - 0.8F, half * 2 - 0.6F, 0.9F, 2.0F, 0xFF4A1420, light);   // челюсть
            float tooth = half / 5.0F + 0.15F;
            int i = 0;
            for (float x = -half + 0.4F; x + tooth <= half - 0.3F; x += tooth * 1.5F, i++) {
                float length = (i % 2 == 0 ? 0.45F : 0.25F) * (lower - upper);
                box(pose, out, x, upper, front - 0.45F, tooth, length, 0.35F, 0xFFEDE6D0, light);
                box(pose, out, x + tooth * 0.6F, lower - length * 0.8F, front - 0.75F, tooth, length * 0.8F, 0.35F,
                        0xFFD8CFB4, light);
            }
            for (int t = -1; t <= 1; t++) {   // три извивающихся языка
                float x = t * half * 0.45F, y = lower - 0.9F, z = front - 0.2F;
                float width = 0.35F + half * 0.18F;
                for (int s = 0; s < 6; s++) {
                    x += Mth.sin(time * 0.5F + s * 0.9F + t * 2) * 0.45F + t * 0.3F;
                    y += s * 0.2F + Mth.cos(time * 0.4F + s + t) * 0.25F;
                    z -= half * 0.3F * gape;
                    box(pose, out, x - width / 2, y, z, width, 0.45F, half * 0.35F, s % 2 == 0 ? 0xFFB0304A : 0xFF8E2040, light);
                    width *= 0.88F;
                }
            }
        }

        private static void box(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float w, float h,
                                float d, int color, int light) {
            float[] p = {x / 16, y / 16, z / 16};
            float[] size = {w / 16, h / 16, d / 16};
            for (int axis = 0; axis < 3; axis++) {
                for (int side = 0; side <= 1; side++) {
                    float[] n = new float[3];
                    n[axis] = side * 2 - 1;
                    for (int corner = 0; corner < 4; corner++) {
                        float[] v = p.clone();
                        v[axis] += side * size[axis];
                        if (corner == 1 || corner == 2) v[(axis + 1) % 3] += size[(axis + 1) % 3];
                        if (corner >= 2) v[(axis + 2) % 3] += size[(axis + 2) % 3];
                        out.addVertex(pose, v[0], v[1], v[2]).setColor(color).setUv(0, 0)
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                                .setNormal(pose, n[0], n[1], n[2]);
                    }
                }
            }
        }
    }
}
