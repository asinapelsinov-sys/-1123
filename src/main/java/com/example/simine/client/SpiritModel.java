package com.example.simine.client;

import com.example.simine.mobs.SpiritEntity;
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

/** Дух в капюшоне: рогатый, с рёбрами, когтистыми руками, рваными крыльями и тающим хвостом. */
public class SpiritModel extends HierarchicalModel<SpiritEntity> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("simine", "vengeful_spirit"), "main");

    private final ModelPart root;

    SpiritModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-2F, 0F, -1F, 4, 4, 2),
                PartPose.offset(0F, 19F, 0F));
        PartDefinition ribs = body.addOrReplaceChild("ribs", CubeListBuilder.create()
                .texOffs(8, 30).addBox(-2F, 1F, -1.25F, 4, 1, 0)
                .texOffs(16, 30).addBox(-1.5F, 2.5F, -1.25F, 3, 1, 0),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -6F, -3F, 6, 6, 6),
                PartPose.offset(0F, 19F, 0F));
        PartDefinition hood = head.addOrReplaceChild("hood", CubeListBuilder.create()
                .texOffs(10, 12).addBox(-4F, -7F, -3.5F, 8, 1, 7)
                .texOffs(40, 12).addBox(-4F, -6F, 2.5F, 8, 6, 1)
                .texOffs(24, 0).addBox(-4F, -6F, -3.5F, 1, 6, 6)
                .texOffs(38, 0).addBox(3F, -6F, -3.5F, 1, 6, 6),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition horns = head.addOrReplaceChild("horns", CubeListBuilder.create()
                .texOffs(30, 24).addBox(-4F, -9F, -1F, 1, 2, 1)
                .texOffs(34, 24).addBox(3F, -9F, -1F, 1, 2, 1)
                .texOffs(56, 24).addBox(-5F, -10F, -1F, 1, 1, 1)
                .texOffs(60, 24).addBox(4F, -10F, -1F, 1, 1, 1),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(20, 24).addBox(-1.5F, 0F, -1F, 3, 2, 2),
                PartPose.offset(0F, 4F, 0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(38, 24).addBox(-1F, 0F, -0.5F, 2, 2, 1),
                PartPose.offset(0F, 2F, 0F));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                .texOffs(44, 24).addBox(-0.5F, 0F, -0.5F, 1, 2, 1),
                PartPose.offset(0F, 2F, 0F));
        PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(12, 24).addBox(-1.5F, 0F, -0.5F, 1, 4, 1)
                .texOffs(0, 30).addBox(-1.5F, 4F, -0.5F, 1, 1, 1)
                .texOffs(48, 24).addBox(-2F, 5F, -1F, 0, 2, 1)
                .texOffs(50, 24).addBox(-1F, 5F, 0F, 0, 2, 1),
                PartPose.offset(-2F, 19.5F, 0F));
        PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 24).addBox(0.5F, 0F, -0.5F, 1, 4, 1)
                .texOffs(4, 30).addBox(0.5F, 4F, -0.5F, 1, 1, 1)
                .texOffs(52, 24).addBox(2F, 5F, -1F, 0, 2, 1)
                .texOffs(54, 24).addBox(1F, 5F, 0F, 0, 2, 1),
                PartPose.offset(2F, 19.5F, 0F));
        PartDefinition rightRag = body.addOrReplaceChild("right_rag", CubeListBuilder.create()
                .texOffs(52, 0).addBox(0F, 0F, 0F, 0, 7, 5),
                PartPose.offset(-1F, 0.5F, 1F));
        PartDefinition leftRag = body.addOrReplaceChild("left_rag", CubeListBuilder.create()
                .texOffs(0, 12).addBox(0F, 0F, 0F, 0, 7, 5),
                PartPose.offset(1F, 0.5F, 1F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SpiritEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float hover = Mth.sin(age * 0.15F) * 0.7F;
        ModelPart head = root.getChild("head"), body = root.getChild("body");
        head.y += hover;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        body.y += hover;
        body.xRot = 0.15F + Math.min(amount, 1.0F) * 0.6F;
        ModelPart tail1 = body.getChild("tail1"), tail2 = tail1.getChild("tail2"), tail3 = tail2.getChild("tail3");
        tail1.xRot = 0.3F + Mth.sin(age * 0.2F) * 0.2F;
        tail2.xRot = 0.3F + Mth.sin(age * 0.2F - 1.0F) * 0.25F;
        tail3.xRot = 0.3F + Mth.sin(age * 0.2F - 2.0F) * 0.3F;
        float reach = e.isAggressive() ? -1.4F : -0.2F;
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = root.getChild(side < 0 ? "right_arm" : "left_arm");
            arm.y += hover;
            arm.xRot = reach + Mth.sin(age * 0.12F + side) * 0.15F;
            arm.zRot = -side * (0.3F + Mth.cos(age * 0.1F) * 0.1F);
            ModelPart rag = body.getChild(side < 0 ? "right_rag" : "left_rag");
            rag.yRot = side * (0.7F + Mth.sin(age * 0.6F) * 0.45F);
        }
    }
}
