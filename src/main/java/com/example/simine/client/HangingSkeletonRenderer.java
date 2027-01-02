package com.example.simine.client;

import com.example.simine.level32.HangingSkeletonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Ванильный скелет, подвешенный за шею: покачивается на ветру, кости поблёскивают в лунном свете. */
public class HangingSkeletonRenderer implements BlockEntityRenderer<HangingSkeletonBlockEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");

    private final ModelPart root;

    public HangingSkeletonRenderer(BlockEntityRendererProvider.Context context) {
        root = context.bakeLayer(ModelLayers.SKELETON);
    }

    @Override
    public void render(HangingSkeletonBlockEntity skeleton, float partial, PoseStack stack, MultiBufferSource buffers,
                       int light, int overlay) {
        if (skeleton.getLevel() == null) return;
        int seed = Math.floorMod((int) skeleton.getBlockPos().asLong() * 31, 1000);
        float time = (skeleton.getLevel().getGameTime() % 24000) + partial + seed;

        root.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = root.getChild("head");
        head.xRot = 0.45F + Mth.sin(time * 0.03F) * 0.12F;
        head.zRot = (seed % 7 - 3) * 0.09F;
        root.getChild("hat").visible = false;
        root.getChild("right_arm").zRot = 0.08F + Mth.sin(time * 0.07F) * 0.07F;
        root.getChild("left_arm").zRot = -0.08F - Mth.sin(time * 0.07F + 1.3F) * 0.07F;
        root.getChild("right_arm").xRot = Mth.sin(time * 0.05F) * 0.1F;
        root.getChild("left_arm").xRot = Mth.sin(time * 0.05F + 2.0F) * 0.1F;
        root.getChild("right_leg").xRot = Mth.sin(time * 0.06F + 0.7F) * 0.09F;
        root.getChild("left_leg").xRot = Mth.sin(time * 0.06F + 2.4F) * 0.09F;

        // лунный блик медленно проходит по костям
        int glint = Math.max(0, (int) (Mth.sin(time * 0.045F) * 70));
        int color = 0xFF000000 | Math.min(255, 185 + glint) << 16 | Math.min(255, 190 + glint) << 8 | Math.min(255, 215 + glint);

        stack.pushPose();
        stack.translate(0.5, 1.0, 0.5);
        stack.mulPose(Axis.YP.rotationDegrees(seed % 360 + Mth.sin(time * 0.021F) * 25));
        stack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.05F) * 7));
        stack.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.037F) * 5));
        stack.translate(0.0, -0.5, 0.0);
        stack.scale(-1.0F, -1.0F, 1.0F);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        root.render(stack, out, light, overlay, color);
        stack.popPose();
    }
}
