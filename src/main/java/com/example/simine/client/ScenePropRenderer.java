package com.example.simine.client;

import com.example.simine.SceneProp;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Гигантская карта, падающая как гильотина, и огненный круг под игроком. */
public class ScenePropRenderer extends EntityRenderer<SceneProp> {

    private static final ResourceLocation DEMON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/gambler_demon.png");
    private static final ResourceLocation GATE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/hell_gate.png");

    public ScenePropRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SceneProp prop) {
        return DEMON_TEXTURE;
    }

    private static float ease(float a, float b, float t) {
        float u = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return u * u * (3 - 2 * u);
    }

    private static int bone(DemonModel model, String name) {
        for (int i = 0; i < model.names.length; i++) if (model.names[i].equals(name)) return i;
        return -1;
    }

    @Override
    public void render(SceneProp prop, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        float age = prop.age(partial);
        pose.pushPose();
        if (prop.kind() == SceneProp.GIANT_CARD) {
            DemonModel model = DemonModel.get("/assets/simine/demon_model.txt");
            int card = bone(model, "card0");
            // парит над игроком, потом падает ребром вниз и на миг замирает в земле
            float fall = ease(20, 33, age);
            fall = fall * fall;
            float y = Mth.lerp(fall, 6.2F + 0.15F * Mth.sin(age * 0.2F), 1.5F);
            float vanish = 1.0F - ease(90, 125, age);
            float s = 0.47F * Math.max(0.001F, ease(0, 12, age)) * vanish;
            pose.mulPose(Axis.YP.rotationDegrees(prop.getYRot()));
            pose.translate(0.0F, y, 0.0F);
            pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(age * 0.3F) * 3.0F * (1 - fall)));
            pose.scale(s, s, s);
            pose.translate(-21.0F, -33.0F, 0.0F);   // центр карты в модели
            VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(DEMON_TEXTURE));
            if (card >= 0) model.draw(out, pose.last(), card, light);
        } else {
            DemonModel model = DemonModel.get("/assets/simine/gate_model.txt");
            float grow = ease(0, 26, age) * (1.0F - ease(100, 135, age));
            float s = Math.max(0.001F, grow) / 16.0F * 0.95F;
            pose.scale(s, s, s);
            VertexConsumer out = buffer.getBuffer(RenderType.entityCutout(GATE_TEXTURE));
            int a = bone(model, "ringA");
            int b = bone(model, "ringB");
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(age * 4.5F));
            if (a >= 0) model.draw(out, pose.last(), a, light);
            pose.popPose();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-age * 6.5F));
            if (b >= 0) model.draw(out, pose.last(), b, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
