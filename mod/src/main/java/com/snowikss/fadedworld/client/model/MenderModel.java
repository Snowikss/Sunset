package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.MenderMesh;
import com.snowikss.fadedworld.entity.MenderEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A rag doll of a woman in a skirt of patches, with three pairs of hands and a needle that shines. */
public class MenderModel extends HierarchicalModel<MenderEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("mender"), "main");
    public static final int PATCHES = 6;
    private final ModelPart root, skirt, torso, neck, head, rack, bladeR, bladeL;
    private final ModelPart[][] arm = new ModelPart[3][2], fore = new ModelPart[3][2], hand = new ModelPart[3][2];
    private final ModelPart[] train = new ModelPart[3], patch = new ModelPart[PATCHES], reel = new ModelPart[3], pin = new ModelPart[5];
    private final Strips hem, shawl, hair;
    private float work;

    public MenderModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        skirt = root.getChild("skirt");
        torso = skirt.getChild("torso");
        neck = torso.getChild("neck");
        head = neck.getChild("head");
        rack = torso.getChild("rack");
        for (int i = 0; i < 3; i++) {
            train[i] = (i == 0 ? skirt : train[i - 1]).getChild("train" + i);
            patch[i * 2] = train[i].getChild("patch" + i * 2);
            patch[i * 2 + 1] = train[i].getChild("patch" + (i * 2 + 1));
            reel[i] = rack.getChild("reel" + i);
            for (int s = 0; s < 2; s++) {
                String n = i + (s == 0 ? "_r" : "_l");
                arm[i][s] = torso.getChild("arm" + n);
                fore[i][s] = arm[i][s].getChild("fore" + n);
                hand[i][s] = fore[i][s].getChild("hand" + n);
            }
        }
        for (int i = 0; i < 5; i++) pin[i] = head.getChild("pin" + i);
        ModelPart scissors = hand[1][1].getChild("scissors");
        bladeR = scissors.getChild("blade_r");
        bladeL = scissors.getChild("blade_l");
        hem = Strips.hung(skirt, "hem", 14);
        shawl = Strips.hung(torso, "shawl", 8);
        hair = Strips.hung(head, "lock", 9);
    }

    public static LayerDefinition createBodyLayer() {
        return MenderMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(MenderEntity e, float limbSwing, float limbAmount, float partial) {
        work = e.workAmount(partial);
    }

    @Override
    public void setupAnim(MenderEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 19, walk = Math.min(1, limbAmount * 4), breath = Mth.sin(t * 0.05F);

        // Nobody has seen her feet: many small quick steps under the skirt.
        float w = limbSwing * 1.6F;
        skirt.y -= Math.abs(Mth.sin(w)) * walk * 0.5F;
        skirt.zRot += Mth.sin(w) * walk * 0.035F;
        skirt.xRot += walk * 0.05F;
        for (int i = 0; i < 3; i++) {
            train[i].yRot += Mth.sin(t * 0.03F - i * 0.9F) * 0.05F + Mth.sin(w * 0.5F - i) * walk * 0.09F;
            train[i].xRot -= i == 0 ? walk * 0.05F : 0;
        }
        for (int i = 0; i < PATCHES; i++) patch[i].visible = i < e.patches();

        torso.xRot += 0.02F * breath + work * 0.12F;
        torso.zRot += Mth.sin(t * 0.019F) * 0.03F;
        neck.xRot += work * 0.16F;
        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -65, 65) * Mth.DEG_TO_RAD * 0.85F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.4F + Mth.sin(t * 0.031F) * 0.03F + work * 0.10F;
        head.zRot += Mth.sin(t * 0.023F + 1) * 0.09F;
        for (int i = 0; i < 5; i++) pin[i].zRot += Mth.sin(t * 0.09F + i * 1.7F) * 0.05F + Mth.sin(w + i) * walk * 0.06F;

        // The needle hand draws the thread out in long pulls, the other one holds the cloth.
        float p = t * 0.17F, pull = Mth.sin(p), dip = Math.max(0, Mth.cos(p));
        arm[0][0].xRot += work * (-0.18F - 0.34F * pull) + (1 - work) * (0.18F + 0.03F * breath);
        arm[0][0].zRot += work * Math.max(0, pull) * 0.45F;
        fore[0][0].xRot += work * (0.20F * pull - 0.12F);
        hand[0][0].zRot += work * dip * 0.7F;
        arm[0][1].xRot += work * (-0.16F + 0.05F * Mth.sin(p + 1)) + (1 - work) * (0.16F + 0.03F * breath);
        hand[0][1].xRot += work * dip * 0.25F;
        for (int s = 0; s < 2; s++) {
            float k = s == 0 ? 1 : -1;
            arm[1][s].xRot += 0.05F * Mth.sin(t * 0.04F + s);
            fore[1][s].xRot += 0.08F * Mth.sin(t * 0.06F + s * 2);
            // the upper pair feels for the reels behind her, one hand after the other
            arm[2][s].zRot += k * (0.07F * Mth.sin(t * 0.027F + s * 2.2F) + walk * 0.05F * Mth.sin(w * 0.5F));
            fore[2][s].zRot -= k * (0.10F * Mth.sin(t * 0.035F + s * 1.4F) + work * 0.16F * Mth.sin(p + s * Mth.PI));
            hand[2][s].xRot += 0.25F * Mth.sin(t * 0.05F + s * 1.9F);
        }
        float snip = Math.max(0, Mth.sin(t * 0.045F) - 0.72F) * 3.4F * Math.abs(Mth.sin(t * 0.5F));
        bladeR.zRot -= snip * 0.4F;
        bladeL.zRot += snip * 0.4F;
        for (int i = 0; i < 3; i++) reel[i].yRot += Mth.sin(t * 0.02F + i) * 0.5F + work * p * (0.5F + i * 0.17F);

        hem.sway(t, 0.02F + walk * 0.07F, 0.06F + walk * 0.1F);
        shawl.sway(t, 0.03F + walk * 0.04F, 0.05F);
        hair.sway(t, 0.05F + walk * 0.06F, 0.06F);
    }
}
