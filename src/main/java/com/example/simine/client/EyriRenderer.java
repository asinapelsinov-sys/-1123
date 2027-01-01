package com.example.simine.client;

import com.example.simine.mobs.EyriEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class EyriRenderer extends MobRenderer<EyriEntity, EyriModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/eyri.png");
    public EyriRenderer(EntityRendererProvider.Context context) {
        super(context, new EyriModel(), 0.2F);
    }

    @Override
    public ResourceLocation getTextureLocation(EyriEntity entity) {
        return TEXTURE;
    }

    /** Дух сам немного светится даже в темноте. */
    @Override
    protected int getBlockLightLevel(EyriEntity entity, BlockPos pos) {
        return Math.max(11, super.getBlockLightLevel(entity, pos));
    }
}
