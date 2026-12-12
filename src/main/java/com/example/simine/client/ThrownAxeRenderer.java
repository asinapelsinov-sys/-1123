package com.example.simine.client;

import com.example.simine.ThrownAxe;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/** Рисует летящий топор: он вращается по кругу, пока летит. */
public class ThrownAxeRenderer extends EntityRenderer<ThrownAxe> {

    private final ItemRenderer itemRenderer;

    public ThrownAxeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(ThrownAxe axe, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        // повернуть по направлению полёта
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, axe.yRotO, axe.getYRot()) - 90.0F));
        // вращение вокруг оси, перпендикулярной полёту
        float spin = (axe.tickCount + partialTick) * 45.0F;
        poseStack.mulPose(Axis.ZP.rotationDegrees(-spin));
        poseStack.scale(1.6F, 1.6F, 1.6F);
        this.itemRenderer.renderStatic(axe.getAxeStack(), ItemDisplayContext.FIXED, packedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, axe.level(), axe.getId());
        poseStack.popPose();
        super.render(axe, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownAxe axe) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
