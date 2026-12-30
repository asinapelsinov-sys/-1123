package com.example.simine.client;

import com.example.simine.boss.EvilCloneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.UUID;

/** Копия выглядит как её игрок (его скин и оружие), только потемневший и фиолетовый. */
public class EvilCloneRenderer extends LivingEntityRenderer<EvilCloneEntity, PlayerModel<EvilCloneEntity>> {

    public EvilCloneRenderer(EntityRendererProvider.Context context) {
        super(context, new Dark(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    private static final class Dark extends PlayerModel<EvilCloneEntity> {
        private Dark(ModelPart root) {
            super(root, false);
        }

        @Override
        public void renderToBuffer(PoseStack stack, VertexConsumer out, int light, int overlay, int color) {
            super.renderToBuffer(stack, out, light, overlay, FastColor.ARGB32.multiply(color, 0xFF6A3C92));
        }
    }

    @Override
    public void render(EvilCloneEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        model.crouching = e.isShiftKeyDown();
        super.render(e, yaw, partial, stack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(EvilCloneEntity e) {
        UUID owner = e.owner();
        if (owner == null) return DefaultPlayerSkin.getDefaultTexture();
        PlayerInfo info = Minecraft.getInstance().getConnection() == null ? null
                : Minecraft.getInstance().getConnection().getPlayerInfo(owner);
        return info != null ? info.getSkin().texture() : DefaultPlayerSkin.get(owner).texture();
    }

    @Override
    protected boolean shouldShowName(EvilCloneEntity entity) {
        return false;
    }
}
