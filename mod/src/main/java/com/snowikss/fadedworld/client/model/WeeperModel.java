package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.WeeperEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Placeholder model: a hunched, gaunt figure with a veil of hair and very long arms; twitches in jerks. */
public class WeeperModel extends HierarchicalModel<WeeperEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("weeper"), "main");
    private final ModelPart root, upper, head, armR, armL, legR, legL;

    public WeeperModel(ModelPart root) {
        this.root = root;
        this.upper = root.getChild("upper");
        this.head = upper.getChild("head");
        this.armR = upper.getChild("arm_r");
        this.armL = upper.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        PartDefinition upper = r.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 16).addBox(-3.5F, -15, -2, 7, 15, 4),
                PartPose.offsetAndRotation(0, -4, 0, 0.35F, 0, 0));
        PartDefinition head = upper.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -9, -3.5F, 7, 9, 7),
                PartPose.offsetAndRotation(0, -15, -1, -0.2F, 0, 0));
        head.addOrReplaceChild("veil", CubeListBuilder.create().texOffs(0, 36).addBox(-4, -9.5F, -4, 8, 14, 1),
                PartPose.ZERO);
        head.addOrReplaceChild("veil_back", CubeListBuilder.create().texOffs(20, 36).addBox(-4, -9.5F, 3.5F, 8, 16, 1),
                PartPose.ZERO);
        upper.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(32, 0).addBox(-1, -1, -1, 2, 24, 2), PartPose.offset(-4.5F, -14, 0));
        upper.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(40, 0).addBox(-1, -1, -1, 2, 24, 2), PartPose.offset(4.5F, -14, 0));
        r.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(48, 0).addBox(-1, 0, -1, 2, 28, 2), PartPose.offset(-2, -4, 0));
        r.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(56, 0).addBox(-1, 0, -1, 2, 28, 2), PartPose.offset(2, -4, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WeeperEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        if (e.isFrozen()) {
            head.zRot = 0.5F;
            armR.xRot = -0.3F;
            armL.xRot = -0.2F;
            return;
        }
        // Twitchy: the head snaps to a new angle every few ticks.
        int step = (int) (age / 7);
        float twitch = (float) ((Math.sin(step * 12.9898) * 43758.5453) % 1.0);
        head.zRot = twitch * 0.6F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F;
        upper.xRot = 0.35F + Mth.sin(age * 0.08F) * 0.05F;
        armR.xRot = -0.35F + Mth.cos(limbSwing * 0.6F) * 0.5F * limbAmount;
        armL.xRot = -0.35F - Mth.cos(limbSwing * 0.6F) * 0.5F * limbAmount;
        armR.zRot = 0.1F;
        armL.zRot = -0.1F;
        legR.xRot = Mth.cos(limbSwing * 0.6F) * 0.7F * limbAmount;
        legL.xRot = -Mth.cos(limbSwing * 0.6F) * 0.7F * limbAmount;
    }
}
