package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShadePorterMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** A good-natured mountain: he waddles, carries planks in front of him and hammers with the mallet from his belt. */
public class ShadePorterModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shade_porter"), "main");
    private static final int HEM = 22;
    private final ModelPart root, body, chest, head, load, belt, held;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], leg = new ModelPart[2];
    private final ModelPart[] hem = new ModelPart[HEM], grown = new ModelPart[3];
    private float work, carry;

    public ShadePorterModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        head = chest.getChild("head");
        load = chest.getChild("load");
        belt = body.getChild("mallet");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            leg[i] = root.getChild("leg_" + s);
        }
        held = hand[0].getChild("held");
        for (int i = 0; i < HEM; i++) hem[i] = body.getChild(i < 7 ? "hem0_" + i : i < 14 ? "hem1_" + (i - 7) : i < 18 ? "hem2_" + (i - 14) : "hem3_" + (i - 18));
        for (int i = 0; i < 3; i++) grown[i] = chest.getChild("grown" + i);
    }

    public static LayerDefinition createBodyLayer() {
        return ShadePorterMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        work = e.workAmount(partial);
        carry = e.loadAmount(partial);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 29, walk = Math.min(1, limbAmount * 2.2F), w = limbSwing * 0.85F;
        float roll = Mth.cos(w) * walk, breath = Mth.sin(t * 0.055F), free = (1 - carry) * (1 - work);

        // His whole weight goes over one leg, then over the other.
        body.zRot += roll * 0.07F;
        body.yRot += Mth.sin(w) * walk * 0.06F;
        body.y -= Math.abs(Mth.sin(w)) * walk * 0.9F;
        chest.zRot -= roll * 0.05F;
        chest.xRot += breath * 0.015F - carry * 0.06F;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            leg[i].xRot += Mth.sin(w) * s * walk * 0.40F;
            leg[i].y -= Math.max(0, Mth.cos(w) * s) * walk * 1.5F;
            arm[i].xRot += -Mth.sin(w) * s * walk * 0.24F * free + breath * 0.02F - carry * 0.52F;
            arm[i].zRot += s * 0.02F * breath - s * carry * 0.10F;
            fore[i].xRot -= carry * 0.86F;
            hand[i].xRot += carry * 0.10F;
        }

        // The mallet: a slow lift, a short quick blow, the whole back helps.
        float p = t * 0.05F - Mth.floor(t * 0.05F);
        float up = p < 0.62F ? Mth.sin(p / 0.62F * Mth.PI / 2) : Math.max(0, 1 - (p - 0.62F) / 0.10F), hit = p > 0.72F ? Math.max(0, 1 - (p - 0.72F) / 0.28F) : 0;
        held.visible = work > 0.5F;
        belt.visible = !held.visible;
        load.visible = carry > 0.5F;
        arm[0].xRot += work * (-0.62F - up * 1.23F);
        fore[0].xRot += work * (-0.33F - up * 0.40F);
        hand[0].xRot += work * (0.74F - up * 0.56F);
        chest.xRot += work * (0.20F - up * 0.24F);
        chest.yRot += work * (0.10F - up * 0.18F);
        arm[1].xRot -= work * 0.72F;
        fore[1].xRot -= work * 0.50F;
        body.y += work * hit * 0.4F * Math.abs(Mth.sin(p * 40));

        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -55, 55) * Mth.DEG_TO_RAD * 0.7F + 0.05F * Mth.sin(t * 0.021F) * free;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F + work * (0.20F - up * 0.10F) - carry * 0.05F;
        head.zRot += 0.05F * Mth.sin(t * 0.03F) - roll * 0.04F;
        belt.zRot += 0.03F * Mth.sin(t * 0.05F) + roll * 0.16F;
        for (int i = 0; i < HEM; i++) hem[i].xRot += 0.02F * Mth.sin(t * 0.05F + i * 1.3F) + walk * 0.07F * Mth.sin(w * 2 - i * 0.9F);
        for (int i = 0; i < 3; i++) grown[i].zRot += 0.05F * Mth.sin(t * 0.06F + i * 1.9F) + roll * 0.07F + work * hit * 0.06F * Mth.sin(p * 50 + i);
    }
}
