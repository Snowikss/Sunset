package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.AshBirdMesh;
import com.snowikss.fadedworld.entity.AshBird;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

public class AshBirdModel extends HierarchicalModel<AshBird> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("ash_bird"), "main");
    private final ModelPart root, body, head, tail, wingR, wingL, tipR, tipL, legR, legL;

    public AshBirdModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        tail = body.getChild("tail");
        wingR = body.getChild("wing_r");
        wingL = body.getChild("wing_l");
        tipR = wingR.getChild("wing_r_tip");
        tipL = wingL.getChild("wing_l_tip");
        legR = root.getChild("leg_r");
        legL = root.getChild("leg_l");
    }

    public static LayerDefinition createBodyLayer() {
        return AshBirdMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(AshBird e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 23;
        if (e.isAloft()) {
            float flap = Mth.sin(t * 1.5F);
            wingL.zRot = -flap * 0.9F;
            wingR.zRot = flap * 0.9F;
            tipL.zRot = -Mth.sin(t * 1.5F - 0.8F) * 0.6F;
            tipR.zRot = Mth.sin(t * 1.5F - 0.8F) * 0.6F;
            legR.visible = legL.visible = false;
            tipL.visible = tipR.visible = true;
            tail.xRot = 0.05F;
            return;
        }
        legR.visible = legL.visible = true;
        // folded: the wings hang along the sides, the tips slide under them
        wingL.zRot = 1.45F;
        wingR.zRot = -1.45F;
        tipL.zRot = 0.25F;
        tipR.zRot = -0.25F;
        wingL.xScale = wingR.xScale = 0.75F;
        tipL.visible = tipR.visible = false;
        head.yRot = Mth.sin(t * 0.11F) * 0.7F;
        float peck = Mth.sin(t * 0.06F);
        if (peck > 0.7F) {
            body.xRot = (peck - 0.7F) * 2.2F;
            head.xRot = Math.abs(Mth.sin(t * 0.5F)) * 0.7F;
        }
        tail.xRot += Mth.sin(t * 0.3F) * 0.08F;
    }
}
