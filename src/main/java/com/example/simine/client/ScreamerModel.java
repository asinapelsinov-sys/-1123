package com.example.simine.client;

import com.example.simine.mobs.ScreamerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** Ванильные модели коровы, курицы и овцы: крикун выглядит точно как они. */
public class ScreamerModel extends EntityModel<ScreamerEntity> {

    private final ModelPart cow, chicken, sheep, wool, pig, villager;
    private int disguise;
    private boolean revealed;
    private boolean empowered;

    ScreamerModel(EntityRendererProvider.Context context) {
        cow = context.bakeLayer(ModelLayers.COW);
        chicken = context.bakeLayer(ModelLayers.CHICKEN);
        sheep = context.bakeLayer(ModelLayers.SHEEP);
        wool = context.bakeLayer(ModelLayers.SHEEP_FUR);
        pig = context.bakeLayer(ModelLayers.PIG);
        villager = context.bakeLayer(ModelLayers.VILLAGER);
    }

    private ModelPart root() {
        return switch (disguise) {
            case ScreamerEntity.CHICKEN -> chicken;
            case ScreamerEntity.SHEEP -> sheep;
            case ScreamerEntity.PIG -> pig;
            case ScreamerEntity.VILLAGER -> villager;
            default -> cow;
        };
    }

    ModelPart head() {
        return root().getChild("head");
    }

    @Override
    public void setupAnim(ScreamerEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
        disguise = e.disguise();
        revealed = e.revealed();
        empowered = e.empowered();
        float rad = Mth.DEG_TO_RAD;
        // примета: изредка голова неестественно дёргается вбок
        float twitch = !revealed && disguise != ScreamerEntity.VILLAGER && (e.tickCount + e.getId() * 37) % 140 < 6 ? 0.6F : 0.0F;
        float shake = revealed ? Mth.sin(age * 3.0F) * 0.12F : 0.0F;
        float scale = revealed ? 1.0F + (empowered ? 0.75F : 0.3F) * Math.min(1.0F, e.revealTicks() / 10.0F) : 1.0F;
        for (ModelPart root : new ModelPart[]{cow, chicken, sheep, wool, pig, villager}) {
            ModelPart head = root.getChild("head");
            head.xRot = revealed ? -0.25F : headPitch * rad;
            head.yRot = headYaw * rad + shake;
            head.zRot = twitch + shake;
            head.xScale = head.yScale = head.zScale = scale;
            boolean bird = root == chicken;
            boolean biped = bird || root == villager;
            float step = Mth.cos(swing * 0.6662F) * 1.4F * amount;
            root.getChild(biped ? "right_leg" : "right_hind_leg").xRot = step;
            root.getChild(biped ? "left_leg" : "left_hind_leg").xRot = -step;
            if (!biped) {
                root.getChild("right_front_leg").xRot = -step;
                root.getChild("left_front_leg").xRot = step;
            }
        }
        for (String part : new String[]{"beak", "red_thing"}) {
            chicken.getChild(part).copyFrom(chicken.getChild("head"));
        }
        float flap = revealed ? 0.6F + Mth.sin(age * 2.0F) * 0.6F : 0.0F;
        chicken.getChild("right_wing").zRot = flap;
        chicken.getChild("left_wing").zRot = -flap;
    }

    private int tint(int color) {
        return revealed ? FastColor.ARGB32.multiply(color, empowered ? 0xFF54284C : 0xFF8C4456) : color;
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer out, int light, int overlay, int color) {
        root().render(stack, out, light, overlay, tint(color));
    }

    void renderWool(PoseStack stack, VertexConsumer out, int light, int overlay) {
        wool.render(stack, out, light, overlay, tint(-1));
    }
}
