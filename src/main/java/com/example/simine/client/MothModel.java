package com.example.simine.client;

import com.example.simine.mobs.DarkMothEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Гигантский тёмный мотылёк: четыре узорчатых крыла с «глазами», перистые усики, пушистый воротник. */
public class MothModel extends HierarchicalModel<DarkMothEntity> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("simine", "dark_moth"), "main");

    private final ModelPart root;

    MothModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(202, 25).addBox(-4F, -4F, -5F, 8, 8, 10)
                .texOffs(85, 50).addBox(-5F, -5F, -6F, 10, 9, 3)
                .texOffs(156, 50).addBox(-3F, -5F, -2F, 6, 1, 6),
                PartPose.offsetAndRotation(0F, 12F, 0F, 0F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(112, 50).addBox(-3F, -3F, -5F, 6, 6, 5)
                .texOffs(181, 50).addBox(-5F, -2F, -4F, 3, 4, 3)
                .texOffs(194, 50).addBox(2F, -2F, -4F, 3, 4, 3)
                .texOffs(25, 67).addBox(-1F, 2F, -5F, 2, 3, 1),
                PartPose.offsetAndRotation(0F, -1F, -6F, 0F, 0F, 0F));
        PartDefinition p_antenna_r = p_head.addOrReplaceChild("antenna_r", CubeListBuilder.create()
                .texOffs(0, 50).addBox(-14F, -13F, 0F, 14, 16, 0),
                PartPose.offsetAndRotation(-2F, -3F, -3F, 0.3F, 0.45F, 0F));
        PartDefinition p_antenna_l = p_head.addOrReplaceChild("antenna_l", CubeListBuilder.create()
                .texOffs(29, 50).addBox(0F, -13F, 0F, 14, 16, 0),
                PartPose.offsetAndRotation(2F, -3F, -3F, 0.3F, -0.45F, 0F));
        PartDefinition p_abdomen1 = p_body.addOrReplaceChild("abdomen1", CubeListBuilder.create()
                .texOffs(58, 50).addBox(-3.5F, -3F, 0F, 7, 7, 6),
                PartPose.offsetAndRotation(0F, 0F, 5F, -0.15F, 0F, 0F));
        PartDefinition p_abdomen2 = p_abdomen1.addOrReplaceChild("abdomen2", CubeListBuilder.create()
                .texOffs(135, 50).addBox(-2.5F, -2F, 0F, 5, 5, 5),
                PartPose.offsetAndRotation(0F, 0F, 6F, -0.2F, 0F, 0F));
        PartDefinition p_abdomen3 = p_abdomen2.addOrReplaceChild("abdomen3", CubeListBuilder.create()
                .texOffs(207, 50).addBox(-1.5F, -1F, 0F, 3, 3, 4),
                PartPose.offsetAndRotation(0F, 0F, 5F, -0.25F, 0F, 0F));
        PartDefinition p_fore_r = p_body.addOrReplaceChild("fore_r", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-36F, 0F, -18F, 36, 0, 24),
                PartPose.offsetAndRotation(-4F, -3F, -2F, 0F, 0F, 0F));
        PartDefinition p_fore_l = p_body.addOrReplaceChild("fore_l", CubeListBuilder.create()
                .texOffs(121, 0).addBox(0F, 0F, -18F, 36, 0, 24),
                PartPose.offsetAndRotation(4F, -3F, -2F, 0F, 0F, 0F));
        PartDefinition p_hind_r = p_body.addOrReplaceChild("hind_r", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-26F, 0F, -5F, 26, 0, 24),
                PartPose.offsetAndRotation(-4F, -2F, 2F, 0F, 0F, 0F));
        PartDefinition p_hind_l = p_body.addOrReplaceChild("hind_l", CubeListBuilder.create()
                .texOffs(101, 25).addBox(0F, 0F, -5F, 26, 0, 24),
                PartPose.offsetAndRotation(4F, -2F, 2F, 0F, 0F, 0F));
        PartDefinition p_leg_r0 = p_body.addOrReplaceChild("leg_r0", CubeListBuilder.create()
                .texOffs(222, 50).addBox(-0.5F, 0F, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(-3F, 3F, -3F, -0.35F, 0F, 0.5F));
        PartDefinition p_foot_r0 = p_leg_r0.addOrReplaceChild("foot_r0", CubeListBuilder.create()
                .texOffs(252, 50).addBox(-0.5F, 0F, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, -0.8F));
        PartDefinition p_leg_r1 = p_body.addOrReplaceChild("leg_r1", CubeListBuilder.create()
                .texOffs(227, 50).addBox(-0.5F, 0F, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(-3F, 3F, 0F, 0.0F, 0F, 0.5F));
        PartDefinition p_foot_r1 = p_leg_r1.addOrReplaceChild("foot_r1", CubeListBuilder.create()
                .texOffs(0, 67).addBox(-0.5F, 0F, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, -0.8F));
        PartDefinition p_leg_r2 = p_body.addOrReplaceChild("leg_r2", CubeListBuilder.create()
                .texOffs(232, 50).addBox(-0.5F, 0F, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(-3F, 3F, 3F, 0.35F, 0F, 0.5F));
        PartDefinition p_foot_r2 = p_leg_r2.addOrReplaceChild("foot_r2", CubeListBuilder.create()
                .texOffs(5, 67).addBox(-0.5F, 0F, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, -0.8F));
        PartDefinition p_leg_l0 = p_body.addOrReplaceChild("leg_l0", CubeListBuilder.create()
                .texOffs(237, 50).addBox(-0.5F, 0F, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(3F, 3F, -3F, -0.35F, 0F, -0.5F));
        PartDefinition p_foot_l0 = p_leg_l0.addOrReplaceChild("foot_l0", CubeListBuilder.create()
                .texOffs(10, 67).addBox(-0.5F, 0F, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0.8F));
        PartDefinition p_leg_l1 = p_body.addOrReplaceChild("leg_l1", CubeListBuilder.create()
                .texOffs(242, 50).addBox(-0.5F, 0F, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(3F, 3F, 0F, 0.0F, 0F, -0.5F));
        PartDefinition p_foot_l1 = p_leg_l1.addOrReplaceChild("foot_l1", CubeListBuilder.create()
                .texOffs(15, 67).addBox(-0.5F, 0F, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0.8F));
        PartDefinition p_leg_l2 = p_body.addOrReplaceChild("leg_l2", CubeListBuilder.create()
                .texOffs(247, 50).addBox(-0.5F, 0F, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(3F, 3F, 3F, 0.35F, 0F, -0.5F));
        PartDefinition p_foot_l2 = p_leg_l2.addOrReplaceChild("foot_l2", CubeListBuilder.create()
                .texOffs(20, 67).addBox(-0.5F, 0F, -0.5F, 1, 5, 1),
                PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0.8F));
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(DarkMothEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        ModelPart body = root.getChild("body");
        // 0 - летит, 1 - обнял хозяина крыльями (переход занимает секунду)
        float grip = e.isPassenger() ? Mth.clamp((e.latchedTicks() + Mth.frac(age)) / 20.0F, 0.0F, 1.0F) : 0.0F;
        grip = grip * grip * (3 - 2 * grip);
        float free = 1.0F - grip;
        float beat = Mth.sin(age * 0.45F), lag = Mth.sin(age * 0.45F - 0.9F);
        body.y += Mth.sin(age * 0.45F + 1.6F) * 1.8F * free + grip * 7.0F;
        body.xRot = free * 0.12F;

        float fore = free * (beat * 0.85F - 0.1F) + grip * (-0.95F + Mth.sin(age * 0.12F) * 0.08F);
        float hind = free * (lag * 0.7F - 0.05F) + grip * (-1.15F + Mth.sin(age * 0.12F - 0.6F) * 0.08F);
        // знак: у правого крыла (уходит в -x) положительный zRot поднимает кончик
        body.getChild("fore_r").zRot = fore;
        body.getChild("fore_l").zRot = -fore;
        body.getChild("hind_r").zRot = hind;
        body.getChild("hind_l").zRot = -hind;
        body.getChild("fore_r").yRot = grip * 0.35F;
        body.getChild("fore_l").yRot = -grip * 0.35F;

        ModelPart head = body.getChild("head");
        head.yRot = headYaw * Mth.DEG_TO_RAD * free;
        head.xRot = Mth.sin(age * 0.09F) * 0.1F + grip * 0.35F;
        head.getChild("antenna_r").zRot = Mth.sin(age * 0.17F) * 0.18F;
        head.getChild("antenna_l").zRot = -Mth.sin(age * 0.17F + 0.7F) * 0.18F;
        ModelPart abdomen = body;
        for (int i = 1; i <= 3; i++) {
            abdomen = abdomen.getChild("abdomen" + i);
            abdomen.xRot += Mth.sin(age * (0.45F - grip * 0.3F) - i * 0.7F) * 0.09F - grip * 0.22F;
        }
        for (int k = 0; k < 3; k++) {
            for (int side = -1; side <= 1; side += 2) {
                ModelPart leg = body.getChild("leg_" + (side < 0 ? "r" : "l") + k);
                leg.zRot += Mth.sin(age * 0.2F + k * 1.7F + side) * 0.12F * free - side * grip * 0.55F;
                leg.getChild("foot_" + (side < 0 ? "r" : "l") + k).zRot += side * grip * 0.9F;
            }
        }
    }
}
