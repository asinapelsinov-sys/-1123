package com.example.simine.client;

import com.example.simine.GateTimeline;
import com.example.simine.HellGate;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Рисует Адские врата: кости двигаются по GatePose, светящиеся части всегда яркие. */
public class GateRenderer extends EntityRenderer<HellGate> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/hell_gate.png");
    private GatePose animation;

    public GateRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(HellGate gate) {
        return TEXTURE;
    }

    @Override
    public void render(HellGate gate, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        DemonModel model = DemonModel.get("/assets/simine/gate_model.txt");
        if (animation == null) animation = new GatePose(model.names);
        float t = gate.tickCount + partial;
        animation.update(t, gate.life() < 0 ? 1.0e6F : gate.life());

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-gate.getYRot()));
        float unit = 1.0F / 16.0F;
        pose.scale(unit, unit, unit);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutout(TEXTURE));
        for (int bone = 0; bone < model.names.length; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            Vector3f pv = model.pivots[bone];
            Vector3f off = animation.offset[bone];
            Vector3f sc = animation.scale[bone];
            pose.pushPose();
            pose.translate(pv.x + off.x, pv.y + off.y, pv.z + off.z);
            pose.scale(sc.x, sc.y, sc.z);
            pose.mulPose(animation.rot[bone]);
            pose.translate(-pv.x, -pv.y, -pv.z);
            model.draw(out, pose.last(), bone, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
