package com.example.simine.client;

import com.example.simine.mobs.SpiritEntity;
import net.minecraft.client.renderer.RenderType;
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
        addLayer(new EyesLayer<SpiritEntity, SpiritModel>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(SpiritEntity entity) {
        return TEXTURE;
    }
}
