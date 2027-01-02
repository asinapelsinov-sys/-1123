package com.example.simine.client;

import com.example.simine.mobs.DarkMothEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class MothRenderer extends MobRenderer<DarkMothEntity, MothModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("simine", "textures/entity/dark_moth.png");
    public MothRenderer(EntityRendererProvider.Context context) {
        super(context, new MothModel(), 0.9F);
    }

    @Override
    public ResourceLocation getTextureLocation(DarkMothEntity entity) {
        return TEXTURE;
    }

    /** Крылья намного шире хитбокса: не даём им пропадать у края экрана. */
    @Override
    public boolean shouldRender(DarkMothEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }
}
