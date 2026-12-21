package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.WarmlingMesh;
import com.snowikss.fadedworld.entity.Warmling;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** A knee-high creature: one body, eight hats and scarves. */
public class WarmlingModel extends HierarchicalModel<Warmling> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("warmling"), "main");
    private static final int KINDS = 8;
    private final ModelPart root, body, head, armR, armL, legR, legL;
    private final ModelPart[] hats = new ModelPart[KINDS], scarves = new ModelPart[KINDS];

    public WarmlingModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        armR = body.getChild("arm_r");
        armL = body.getChild("arm_l");
        legR = root.getChild("leg_r");
        legL = root.getChild("leg_l");
        for (int i = 0; i < KINDS; i++) {
            hats[i] = head.getChild("hat" + i);
            scarves[i] = body.getChild("scarf" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        return WarmlingMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Warmling e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        int kind = e.kind();
        for (int i = 0; i < KINDS; i++) hats[i].visible = scarves[i].visible = i == kind;
        float t = age + e.getId() * 17;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        head.zRot = Mth.sin(t * 0.045F) * 0.06F;
        // walking is a waddle
        float step = limbSwing * 1.3F;
        legR.xRot = Mth.cos(step) * 1.1F * limbAmount;
        legL.xRot = -Mth.cos(step) * 1.1F * limbAmount;
        body.zRot = Mth.sin(step) * 0.16F * limbAmount;
        body.y -= Math.abs(Mth.sin(step)) * 0.8F * limbAmount;
        armR.xRot = -Mth.cos(step) * 0.8F * limbAmount;
        armL.xRot = Mth.cos(step) * 0.8F * limbAmount;
        armR.zRot += Mth.sin(t * 0.08F) * 0.05F;
        armL.zRot -= Mth.sin(t * 0.08F) * 0.05F;
        switch (e.mood()) {
            case Warmling.SIT -> {
                legR.xRot = legL.xRot = -1.45F;
                legR.y = legL.y = 22.6F;
                body.y += 1.8F;
                body.zRot = Mth.sin(t * 0.09F) * 0.1F;      // sways to the tune
                head.zRot = -body.zRot * 0.8F;
                armR.xRot = armL.xRot = -0.7F;
            }
            case Warmling.JOY -> {
                body.y -= Math.abs(Mth.sin(t * 0.35F)) * 3;
                legR.y -= Math.abs(Mth.sin(t * 0.35F)) * 3;
                legL.y -= Math.abs(Mth.sin(t * 0.35F)) * 3;
                armR.zRot = 2.4F + Mth.sin(t * 0.7F) * 0.35F;
                armL.zRot = -2.4F - Mth.sin(t * 0.7F) * 0.35F;
            }
            case Warmling.SULK -> {
                head.xRot = 0.45F;
                armR.xRot = armL.xRot = -0.9F;
                armR.zRot = -0.5F;
                armL.zRot = 0.5F;
            }
            case Warmling.POINT -> {
                head.xRot = -0.65F;
                armR.xRot = -2.5F + Mth.sin(t * 0.1F) * 0.08F;
            }
            default -> { }
        }
    }
}
