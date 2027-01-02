package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.CandlerMesh;
import com.snowikss.fadedworld.entity.CandlerEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A bent figure that has run down like a candle and carries other candles on its back. */
public class CandlerModel extends HierarchicalModel<CandlerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("candler"), "main");
    public static final int CANDLES = 9;
    private final ModelPart root, base, skirt, torso, hump, neck, head, gift, present, presentFire;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2];
    private final ModelPart[] candle = new ModelPart[CANDLES], fire = new ModelPart[CANDLES];
    private final Strips runs = new Strips();
    private float offer;

    public CandlerModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        base = root.getChild("base");
        skirt = root.getChild("skirt");
        torso = skirt.getChild("torso");
        hump = torso.getChild("hump");
        neck = torso.getChild("neck");
        head = neck.getChild("head");
        gift = torso.getChild("gift");
        present = gift.getChild("present");
        presentFire = present.getChild("present_fire");
        for (int i = 0; i < CANDLES; i++) {
            candle[i] = hump.getChild("candle" + i);
            fire[i] = candle[i].getChild("candle" + i + "_fire");
        }
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = torso.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            hang(arm[i], "sleeve_" + s);
        }
        for (int i = 0; i < 10; i++) hang(skirt, "run" + i);
        for (int i = 0; i < 3; i++) hang(head, "drop" + i);
    }

    private void hang(ModelPart from, String name) {
        ModelPart a = from.getChild(name).getChild(name + "_a");
        runs.add(a, a.getChild(name + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return CandlerMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(CandlerEntity e, float limbSwing, float limbAmount, float partial) {
        offer = e.offerAmount(partial);
    }

    @Override
    public void setupAnim(CandlerEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 23, walk = Math.min(1, limbAmount * 4), breath = Mth.sin(t * 0.045F);

        // It drags itself on: the upper body goes first, the spill of wax follows.
        float w = limbSwing * 0.9F, pull = Mth.sin(w) * walk;
        base.z += pull * 1.2F;
        base.zScale = 1 + pull * 0.07F;
        base.xScale = 1 - pull * 0.04F + 0.01F * breath;
        skirt.xRot += 0.06F * pull + 0.05F * walk;
        skirt.zRot += Mth.sin(w * 0.5F) * walk * 0.06F;
        torso.xRot += 0.02F * breath + 0.10F * pull - offer * 0.10F;
        torso.zRot += Mth.sin(t * 0.017F) * 0.03F;
        hump.xRot += 0.015F * breath;

        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -70, 70) * Mth.DEG_TO_RAD * 0.8F;
        neck.xRot -= offer * 0.12F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.4F + Mth.sin(t * 0.03F) * 0.04F;
        head.zRot += Mth.sin(t * 0.023F + 1) * 0.07F;

        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            arm[i].xRot += (1 - offer) * 0.22F + 0.02F * breath;
            fore[i].xRot += (1 - offer) * 0.10F;
            hand[i].xRot += Mth.sin(t * 0.05F + i) * 0.04F;
            arm[i].zRot += s * 0.02F * breath;
        }
        gift.y += (1 - offer) * 1.9F - breath * 0.2F;
        gift.z += (1 - offer) * 1.9F;
        present.visible = e.hasGift();
        flame(presentFire, t, 11);
        int n = e.candles();
        for (int i = 0; i < CANDLES; i++) {
            candle[i].visible = i < n;
            flame(fire[i], t, i);
        }
        runs.sway(t, 0.012F + walk * 0.03F, 0.05F);
    }

    private static void flame(ModelPart f, float t, int i) {
        f.yScale = 0.9F + 0.16F * Mth.sin(t * 0.37F + i * 2.1F) + 0.10F * Mth.sin(t * 0.83F + i);
        f.zRot += 0.10F * Mth.sin(t * 0.21F + i * 1.3F);
        f.xRot += 0.08F * Mth.cos(t * 0.17F + i * 0.7F);
    }
}
