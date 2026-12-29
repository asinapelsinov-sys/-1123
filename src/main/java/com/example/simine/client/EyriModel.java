package com.example.simine.client;

import com.example.simine.mobs.EyriEntity;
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

/** Эйри: маленький дух-аксолотль с ветвистыми жабрами, светлым воротником, плавниками и длинным хвостом. */
public class EyriModel extends HierarchicalModel<EyriEntity> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("simine", "eyri"), "main");

    private final ModelPart root;

    EyriModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, -11F, -6F, 14, 11, 11)
                .texOffs(0, 23).addBox(-5F, -12F, -5F, 10, 1, 9)
                .texOffs(51, 0).addBox(-8F, -9F, -4F, 1, 8, 8)
                .texOffs(70, 0).addBox(7F, -9F, -4F, 1, 8, 8)
                .texOffs(65, 44).addBox(-5F, -9F, 5F, 10, 7, 1),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0F, 0F, 0F));
        PartDefinition p_gill_r0 = p_head.addOrReplaceChild("gill_r0", CubeListBuilder.create()
                .texOffs(97, 23).addBox(-13F, -4F, 0F, 13, 9, 0),
                PartPose.offsetAndRotation(-7F, -9F, 0F, 0F, 0F, 0.55F));
        PartDefinition p_gill_r1 = p_head.addOrReplaceChild("gill_r1", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-13F, -4F, 0F, 13, 9, 0),
                PartPose.offsetAndRotation(-7F, -6F, 0F, 0F, 0F, 0.05F));
        PartDefinition p_gill_r2 = p_head.addOrReplaceChild("gill_r2", CubeListBuilder.create()
                .texOffs(27, 34).addBox(-13F, -4F, 0F, 13, 9, 0),
                PartPose.offsetAndRotation(-7F, -3F, 0F, 0F, 0F, -0.45F));
        PartDefinition p_gill_l0 = p_head.addOrReplaceChild("gill_l0", CubeListBuilder.create()
                .texOffs(54, 34).addBox(0F, -4F, 0F, 13, 9, 0),
                PartPose.offsetAndRotation(7F, -9F, 0F, 0F, 0F, -0.55F));
        PartDefinition p_gill_l1 = p_head.addOrReplaceChild("gill_l1", CubeListBuilder.create()
                .texOffs(81, 34).addBox(0F, -4F, 0F, 13, 9, 0),
                PartPose.offsetAndRotation(7F, -6F, 0F, 0F, 0F, -0.05F));
        PartDefinition p_gill_l2 = p_head.addOrReplaceChild("gill_l2", CubeListBuilder.create()
                .texOffs(0, 44).addBox(0F, -4F, 0F, 13, 9, 0),
                PartPose.offsetAndRotation(7F, -3F, 0F, 0F, 0F, 0.45F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(89, 0).addBox(-4F, 0F, -3F, 8, 6, 5)
                .texOffs(27, 54).addBox(-2F, 6F, -2.5F, 4, 3, 4),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0F, 0F, 0F));
        PartDefinition p_collar_r = p_body.addOrReplaceChild("collar_r", CubeListBuilder.create()
                .texOffs(44, 54).addBox(-5F, -1F, 0F, 6, 7, 0),
                PartPose.offsetAndRotation(-3F, 0F, -3.5F, 0F, 0F, 0.25F));
        PartDefinition p_collar_l = p_body.addOrReplaceChild("collar_l", CubeListBuilder.create()
                .texOffs(57, 54).addBox(-1F, -1F, 0F, 6, 7, 0),
                PartPose.offsetAndRotation(3F, 0F, -3.5F, 0F, 0F, -0.25F));
        PartDefinition p_arm_r = p_body.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(88, 44).addBox(-1F, 0F, -1F, 2, 6, 2)
                .texOffs(104, 54).addBox(-2F, 6F, 0F, 4, 2, 0),
                PartPose.offsetAndRotation(-4F, 2F, 0F, 0F, 0F, 0.9F));
        PartDefinition p_arm_l = p_body.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(97, 44).addBox(-1F, 0F, -1F, 2, 6, 2)
                .texOffs(113, 54).addBox(-2F, 6F, 0F, 4, 2, 0),
                PartPose.offsetAndRotation(4F, 2F, 0F, 0F, 0F, -0.9F));
        PartDefinition p_fin_r = p_body.addOrReplaceChild("fin_r", CubeListBuilder.create()
                .texOffs(39, 23).addBox(-14F, -2F, 0F, 14, 10, 0),
                PartPose.offsetAndRotation(-3F, 7F, 0F, 0F, 0F, 0F));
        PartDefinition p_fin_l = p_body.addOrReplaceChild("fin_l", CubeListBuilder.create()
                .texOffs(68, 23).addBox(0F, -2F, 0F, 14, 10, 0),
                PartPose.offsetAndRotation(3F, 7F, 0F, 0F, 0F, 0F));
        PartDefinition p_tail1 = p_body.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(27, 44).addBox(-3F, 0F, -2F, 6, 5, 4),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(0, 54).addBox(-5F, 0F, -1.5F, 10, 5, 3),
                PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
        PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                .texOffs(70, 54).addBox(-4F, 0F, -1F, 8, 5, 2),
                PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
        PartDefinition p_tail4 = p_tail3.addOrReplaceChild("tail4", CubeListBuilder.create()
                .texOffs(91, 54).addBox(-2.5F, 0F, -0.5F, 5, 4, 1),
                PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
        PartDefinition p_tail5 = p_tail4.addOrReplaceChild("tail5", CubeListBuilder.create()
                .texOffs(48, 44).addBox(-4F, 0F, 0F, 8, 9, 0),
                PartPose.offsetAndRotation(0F, 4F, 0F, 0F, 0F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(EyriEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = root.getChild("head"), body = root.getChild("body");
        float bob = Mth.sin(age * 0.18F) * 1.2F;
        head.y += bob;
        body.y += bob;
        boolean peek = e.peeking();
        head.zRot = peek ? Mth.sin(age * 0.5F) * 0.35F : Mth.sin(age * 0.07F) * 0.1F;
        head.xRot = Mth.sin(age * 0.11F) * 0.08F;
        for (int k = 0; k < 3; k++) {   // жабры колышутся волной
            float wave = Mth.sin(age * 0.22F - k * 0.8F) * 0.18F;
            head.getChild("gill_r" + k).zRot += wave;
            head.getChild("gill_l" + k).zRot -= wave;
            head.getChild("gill_r" + k).yRot = -Mth.sin(age * 0.15F + k) * 0.2F;
            head.getChild("gill_l" + k).yRot = Mth.sin(age * 0.15F + k) * 0.2F;
        }
        float flap = Mth.sin(age * (peek ? 0.9F : 0.3F));
        body.getChild("fin_r").yRot = -0.25F + flap * 0.5F;
        body.getChild("fin_l").yRot = 0.25F - flap * 0.5F;
        float wiggle = peek ? Mth.sin(age * 1.3F) * 0.8F : Mth.sin(age * 0.25F) * 0.2F;
        body.getChild("arm_r").zRot += wiggle;
        body.getChild("arm_l").zRot -= wiggle;
        ModelPart tail = body;
        for (int i = 1; i <= 5; i++) {   // по хвосту бежит волна
            tail = tail.getChild("tail" + i);
            tail.zRot = Mth.sin(age * 0.2F - i * 0.85F) * 0.24F;
            tail.xRot = 0.1F + Mth.cos(age * 0.14F - i * 0.7F) * 0.14F;
        }
    }
}
