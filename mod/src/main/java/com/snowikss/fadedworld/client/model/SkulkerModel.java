package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.SkulkerMesh;
import com.snowikss.fadedworld.entity.SkulkerEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** It runs like a dog and is built like a man. */
public class SkulkerModel extends HierarchicalModel<SkulkerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("skulker"), "main");
    private final ModelPart root, body, chest, neck, head, jaw;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2], foot = new ModelPart[2];
    private final Strips hair, skin;
    private float tense;

    public SkulkerModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            leg[i] = body.getChild("leg_" + s);
            shin[i] = leg[i].getChild("shin_" + s);
            foot[i] = shin[i].getChild("foot_" + s);
        }
        hair = Strips.hung(head, "hair", 5);
        skin = new Strips();
        for (int i = 0; i < 6; i++) {
            ModelPart a = chest.getChild("peel" + i + "_a");
            skin.add(a, a.getChild("peel" + i + "_tip"));
        }
    }

    public static LayerDefinition createBodyLayer() {
        return SkulkerMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(SkulkerEntity e, float limbSwing, float limbAmount, float partial) {
        tense = e.tenseAmount(partial);
    }

    @Override
    public void setupAnim(SkulkerEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 31, run = Math.min(1, limbAmount * 1.3F), still = 1 - run;
        float w = limbSwing * 0.55F, strike = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) : 0;
        // A gallop: the back bends, both hands go together, a little out of step.
        float bend = Mth.sin(w) * run;
        body.y += -Math.abs(Mth.sin(w)) * 1.6F * run + tense * 1.0F * still;
        body.xRot += bend * 0.16F + tense * 0.10F;
        chest.xRot += -bend * 0.20F + still * 0.03F * Mth.sin(t * 0.10F);
        neck.xRot += tense * 0.12F - run * 0.18F - strike * 0.5F + pitch * Mth.DEG_TO_RAD * 0.4F;
        neck.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -60, 60) * Mth.DEG_TO_RAD * 0.6F;
        // The head never stops turning a little further than it should.
        head.zRot += 0.16F * Mth.sin(t * 0.06F) + tense * 0.35F * Mth.sin(t * 0.022F);
        jaw.xRot -= 0.10F + 0.08F * Mth.sin(t * 0.3F) * run + tense * 0.25F + strike * 0.7F;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1, late = i * 0.55F;
            float a = Mth.sin(w - late), b = Mth.sin(w + 2.4F - late);
            arm[i].xRot += -a * 0.85F * run - tense * still * 0.35F - strike * 0.6F;
            fore[i].xRot += -Math.max(0, Mth.cos(w - late)) * 0.75F * run - tense * still * -0.30F;
            hand[i].xRot += Math.max(0, Mth.cos(w - late)) * 0.6F * run;
            arm[i].zRot -= s * tense * still * 0.28F;
            leg[i].xRot += -b * 0.80F * run - tense * still * 0.40F;
            shin[i].xRot += Math.max(0, Mth.cos(w + 2.4F - late)) * 0.7F * run + tense * still * 0.55F;
            foot[i].xRot -= tense * still * 0.15F;
        }
        hair.sway(t, 0.05F + run * 0.14F, 0.10F + run * 0.2F);
        skin.sway(t, 0.05F + run * 0.18F, 0.09F + run * 0.25F);
    }
}
