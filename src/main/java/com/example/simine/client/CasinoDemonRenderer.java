package com.example.simine.client;

import com.example.simine.CasinoDemon;
import com.example.simine.DemonTimeline;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Демон азарта, восседающий на троне: следит головой за игроком, тасует карты, пьёт, смеётся. */
public class CasinoDemonRenderer extends EntityRenderer<CasinoDemon> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/gambler_demon.png");
    private DemonPose animation;

    public CasinoDemonRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(CasinoDemon demon) {
        return TEXTURE;
    }

    @Override
    public void render(CasinoDemon demon, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        DemonModel model = DemonModel.get("/assets/simine/demon_model.txt");
        if (animation == null) animation = new DemonPose(model.names, model.parents, model.pivots);
        float t = demon.tickCount + partial;

        // куда смотреть: на ближайшего игрока в радиусе 18 блоков
        float lookYaw = 0.0F;
        float lookPitch = 0.0F;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.level() == demon.level()) {
            double dx = player.getX() - demon.getX();
            double dz = player.getZ() - demon.getZ();
            double dy = demon.getY() + 2.0 - player.getEyeY();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal < 18.0 && horizontal > 0.01) {
                lookYaw = Mth.wrapDegrees((float) (Math.atan2(dx, dz) * Mth.RAD_TO_DEG) + demon.getYRot());
                lookPitch = (float) (Math.atan2(dy, horizontal) * Mth.RAD_TO_DEG);
            }
        }
        // поклон после обращения
        float since = demon.reactAt() < 0 ? -1.0F : demon.tickCount - demon.reactAt() + partial;
        float bow = since < 0 ? 0.0F : DemonTimeline.ease(0, 10, since) * (1.0F - DemonTimeline.ease(26, 46, since));
        animation.updateSeated(t, lookYaw, lookPitch, bow);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-demon.getYRot()));
        float size = DemonTimeline.UNIT;
        pose.scale(size, size, size);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int bone = 0; bone < model.names.length; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            Vector3f at = animation.pos[bone];
            Vector3f pivot = model.pivots[bone];
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(animation.rot[bone]);
            pose.translate(-pivot.x, -pivot.y, -pivot.z);
            model.draw(out, pose.last(), bone, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
