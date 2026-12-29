package com.example.simine.client;

import com.example.simine.mobs.EyriEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class EyriRenderer extends MobRenderer<EyriEntity, EyriModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/eyri.png");
    private static final RenderType GLOW = RenderType.eyes(
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/eyri_eyes.png"));

    public EyriRenderer(EntityRendererProvider.Context context) {
        super(context, new EyriModel(context.bakeLayer(EyriModel.LAYER)), 0.2F);
        addLayer(new EyesLayer<EyriEntity, EyriModel>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(EyriEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(EyriEntity entity, PoseStack stack, float partial) {
        stack.scale(0.36F, 0.36F, 0.36F);
        stack.translate(0.0F, -20.0F / 16.0F, 0.0F);   // хвост не уходит в землю
    }

    /** Дух сам немного светится даже в темноте. */
    @Override
    protected int getBlockLightLevel(EyriEntity entity, BlockPos pos) {
        return Math.max(11, super.getBlockLightLevel(entity, pos));
    }
}
