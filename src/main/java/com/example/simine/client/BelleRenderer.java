package com.example.simine.client;

import com.example.simine.level32.BelleEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class BelleRenderer extends MobRenderer<BelleEntity, BelleModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/belle.png");

    public BelleRenderer(EntityRendererProvider.Context context) {
        super(context, new BelleModel(), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(BelleEntity entity) {
        return TEXTURE;
    }
}
