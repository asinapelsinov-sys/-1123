package com.example.simine.client;

import com.example.simine.level32.QueenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class QueenRenderer extends MobRenderer<QueenEntity, QueenModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/skeleton_queen.png");

    public QueenRenderer(EntityRendererProvider.Context context) {
        super(context, new QueenModel(), 0.7F);
    }

    @Override
    public ResourceLocation getTextureLocation(QueenEntity entity) {
        return TEXTURE;
    }
}
