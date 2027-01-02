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

    private static final ResourceLocation PIG = ResourceLocation.withDefaultNamespace("textures/entity/pig/pig.png");
    private static final ResourceLocation VILLAGER = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
    private static final ResourceLocation VILLAGER_CLOTHES =
            ResourceLocation.withDefaultNamespace("textures/entity/villager/type/plains.png");

    public ScreamerRenderer(EntityRendererProvider.Context context) {
        super(context, new ScreamerModel(context), 0.6F);
        addLayer(new Extras(this));
    }

    @Override
    public ResourceLocation getTextureLocation(ScreamerEntity e) {
        return switch (e.disguise()) {
            case ScreamerEntity.CHICKEN -> CHICKEN;
            case ScreamerEntity.SHEEP -> SHEEP;
            case ScreamerEntity.PIG -> PIG;
            case ScreamerEntity.VILLAGER -> VILLAGER;
            default -> COW;
        };
    }

    @Override
    protected void scale(ScreamerEntity e, PoseStack stack, float partial) {
        if (e.disguise() == ScreamerEntity.VILLAGER) stack.scale(0.9375F, 0.9375F, 0.9375F);   // как у настоящего
    }

    static void paintBox(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float w, float h, float d,
                         int color, int light) {
        Extras.box(pose, out, x, y, z, w, h, d, color, light);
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

            boolean villager = kind == ScreamerEntity.VILLAGER;
            if (villager) {   // одежда равнинного жителя поверх модели
                getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(VILLAGER_CLOTHES)),
                        light, overlay, -1);
            }

            // морда в пикселях модели: полуширина, верх, низ, передняя грань, ряд глаз
            float[] face = switch (kind) {
                case ScreamerEntity.CHICKEN -> new float[]{2, -6, 0, -2, -5};
                case ScreamerEntity.SHEEP -> new float[]{3, -4, 2, -6, -2};
                case ScreamerEntity.PIG -> new float[]{4, -4, 4, -8, -1};
                case ScreamerEntity.VILLAGER -> new float[]{4, -10, 0, -4, -5};
                default -> new float[]{4, -4, 4, -6, -1};
            };
            float half = face[0], top = face[1], bottom = face[2], front = face[3], eyeY = face[4];

            stack.pushPose();
            getParentModel().head().translateAndRotate(stack);
            PoseStack.Pose pose = stack.last();
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            boolean open = e.revealed();
            int eyeLight = open ? 0xF000F0 : light;
            if (open || !villager) {   // спокойный житель ничем не выдаёт себя
                for (int side = -1; side <= 1; side += 2) {
                    float x = side < 0 ? -half : half - 1;
                    box(pose, out, x, eyeY, front - 0.06F, 1, 1, 0.05F, open ? 0xFFFF1020 : 0xFF7A0A10, eyeLight);
                }
            }
            if (open) {
                boolean strong = e.empowered();
                mouth(pose, out, light, half, top, bottom, kind == ScreamerEntity.PIG ? front - 1 : front,
                        e.revealTicks() + partial, strong);
                if (strong) wrath(pose, out, light, half, top, front);
            }
            stack.popPose();
        }

        private void mouth(PoseStack.Pose pose, VertexConsumer out, int light, float half, float top, float bottom,
                           float front, float time, boolean strong) {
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
            int tongues = strong ? 3 : 1;
            for (int t = -tongues; t <= tongues; t++) {   // извивающиеся языки
                float x = t * half * (strong ? 0.28F : 0.45F), y = lower - 0.9F, z = front - 0.2F;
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

        /** Усиленный мотыльком: лишние глаза, шипы и светящиеся трещины. */
        private void wrath(PoseStack.Pose pose, VertexConsumer out, int light, float half, float top, float front) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 3; i++) {
                    float x = side * (half - 0.8F - i * 0.9F) - 0.35F;
                    box(pose, out, x, top + 0.3F + i * 0.55F, front - 0.14F, 0.7F, 0.7F, 0.1F, 0xFFD050FF, 0xF000F0);
                    float height = 4.5F - i;
                    float sx = side * (half - 0.6F - i * 1.2F) - 0.5F;
                    box(pose, out, sx, top - height, front + 2 + i, 1, height, 1, 0xFF1A0820, light);
                    box(pose, out, sx + 0.25F, top - height - 1.2F, front + 2.25F + i, 0.5F, 1.2F, 0.5F, 0xFF9A40E0, 0xF000F0);
                }
            }
        }

        static void box(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float w, float h,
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
