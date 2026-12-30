package com.example.simine.client;

import com.example.simine.mobs.SpiritEntity;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class SpiritRenderer extends MobRenderer<SpiritEntity, SpiritModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/vengeful_spirit.png");
    private static final RenderType EYES = RenderType.eyes(
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/vengeful_spirit_eyes.png"));

    public SpiritRenderer(EntityRendererProvider.Context context) {
        super(context, new SpiritModel(context.bakeLayer(SpiritModel.LAYER)), 0.25F);
        addLayer(new Wrath(this));
        addLayer(new EyesLayer<SpiritEntity, SpiritModel>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    /** Под мотыльком: алые глаза, большие рога и шипы на спине. */
    private static final class Wrath extends RenderLayer<SpiritEntity, SpiritModel> {
        private Wrath(SpiritRenderer parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack stack, MultiBufferSource buffers, int light, SpiritEntity e, float swing,
                           float amount, float partial, float age, float headYaw, float headPitch) {
            if (!e.empowered() || e.isInvisible()) return;
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(
                    ResourceLocation.withDefaultNamespace("textures/misc/white.png")));
            ModelPart root = getParentModel().root();
            stack.pushPose();
            root.getChild("head").translateAndRotate(stack);
            for (int side = -1; side <= 1; side += 2) {
                box(stack, out, side * 2.0F - 0.6F, -4.2F, -3.2F, 1.2F, 1.2F, 0.1F, 0xFFFF2030, 0xF000F0);
                box(stack, out, side * 4.2F - 0.6F, -9, -0.6F, 1.2F, 3, 1.2F, 0xFF2A1020, light);
                box(stack, out, side * 5.4F - 0.5F, -11, -0.5F, 1, 2.4F, 1, 0xFFB0A898, light);
                box(stack, out, side * 6.2F - 0.35F, -12.6F, -0.35F, 0.7F, 1.8F, 0.7F, 0xFFFF4050, 0xF000F0);
            }
            stack.popPose();
            stack.pushPose();
            root.getChild("body").translateAndRotate(stack);
            for (int i = 0; i < 3; i++) {
                box(stack, out, -0.4F, i * 1.3F - 0.5F, 1, 0.8F, 0.8F, 3.2F - i * 0.6F, 0xFFB0A898, light);
            }
            stack.popPose();
        }

        private static void box(PoseStack stack, VertexConsumer out, float x, float y, float z, float w, float h, float d,
                                int color, int light) {
            ScreamerRenderer.paintBox(stack.last(), out, x, y, z, w, h, d, color, light);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(SpiritEntity entity) {
        return TEXTURE;
    }
}
