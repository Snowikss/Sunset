package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.WhispererEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** Placeholder model until the Blockbench one: a very tall, thin figure with arms below the knees. */
public class WhispererModel extends HierarchicalModel<WhispererEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("whisperer"), "main");
    private final ModelPart root, head, body, armR, armL, legR, legL;

    public WhispererModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.armR = root.getChild("arm_r");
        this.armL = root.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        r.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -8, -3, 6, 8, 6), PartPose.offset(0, -14, 0));
        r.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-3, 0, -1.5F, 6, 14, 3), PartPose.offset(0, -14, 0));
        r.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(40, 0).addBox(-1, -1, -1, 2, 20, 2), PartPose.offset(-4, -13, 0));
        r.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(48, 0).addBox(-1, -1, -1, 2, 20, 2), PartPose.offset(4, -13, 0));
        r.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(40, 24).addBox(-1, 0, -1, 2, 24, 2), PartPose.offset(-1.6F, 0, 0));
        r.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(48, 24).addBox(-1, 0, -1, 2, 24, 2), PartPose.offset(1.6F, 0, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WhispererEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        head.zRot = 0.25F + Mth.sin(age * 0.05F) * 0.1F;
        body.xRot = 0.08F;
        armR.zRot = 0.05F + Mth.sin(age * 0.07F) * 0.04F;
        armL.zRot = -0.05F - Mth.sin(age * 0.07F + 1) * 0.04F;
        armR.xRot = Mth.cos(limbSwing * 0.5F) * 0.3F * limbAmount;
        armL.xRot = -Mth.cos(limbSwing * 0.5F) * 0.3F * limbAmount;
        legR.xRot = Mth.cos(limbSwing * 0.5F) * 0.6F * limbAmount;
        legL.xRot = -Mth.cos(limbSwing * 0.5F) * 0.6F * limbAmount;
    }
}
