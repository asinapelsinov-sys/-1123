package com.example.simine.client;

import com.example.simine.GamblerDemon;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Vector3f;

import static com.example.simine.DemonTimeline.*;

public class DemonRenderer extends EntityRenderer<GamblerDemon> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/gambler_demon.png");

    private DemonPose animation;

    public DemonRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(GamblerDemon demon) {
        return TEXTURE;
    }

    @Override
    public void render(GamblerDemon demon, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        float t = demon.tickCount + partial;
        float appear = ease(0, APPEAR_END, t);
        float vanish = ease(END - 25, END, t);

        DemonModel model = DemonModel.get();
        if (animation == null) animation = new DemonPose(model.names, model.parents, model.pivots);
        animation.update(t);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-demon.getYRot()));
        pose.translate(0.0F, (appear - 1.0F) * 1.6F, FAR - distanceAt(t));

        float size = UNIT * Math.max(0.001F, (0.4F + 0.6F * appear) * (1.0F - vanish));
        pose.pushPose();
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
            PoseStack.Pose matrix = pose.last();
            for (DemonModel.Cube cube : model.cubes.get(bone)) {
                int lit = cube.glow() ? LightTexture.FULL_BRIGHT : light;
                for (DemonModel.Face face : cube.faces()) {
                    float[] v = face.v();
                    Vector3f n = face.normal();
                    for (int i = 0; i < 20; i += 5) {
                        out.addVertex(matrix, v[i], v[i + 1], v[i + 2]).setColor(255, 255, 255, 255)
                                .setUv(v[i + 3], v[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit)
                                .setNormal(matrix, n.x, n.y, n.z);
                    }
                }
            }
            pose.popPose();
        }
        pose.popPose();

        // оторванная голова висит под правой ладонью
        Player victim = demon.level().getEntity(demon.targetId()) instanceof Player p ? p : null;
        if (t >= TEAR && vanish <= 0.0F && victim != null) {
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, new ResolvableProfile(victim.getGameProfile()));
            Vector3f grip = animation.headGrip;
            pose.pushPose();
            pose.translate(grip.x * size, grip.y * size, grip.z * size);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            Minecraft.getInstance().getItemRenderer().renderStatic(head, ItemDisplayContext.NONE, light,
                    OverlayTexture.NO_OVERLAY, pose, buffer, demon.level(), demon.getId());
            pose.popPose();
        }
        pose.popPose();
    }
}
