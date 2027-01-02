package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightKnightMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Slow and sure of himself. All of him goes into one shove of the mirror. */
public class LightKnightModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_knight"), "main");
    private final Turn[] drawn, shove, guard;
    private final ModelPart[] cape, plume, skirt;

    public LightKnightModel(ModelPart root) {
        super(root);
        know("hips", "leg_r/shin_r", "leg_l/shin_l", "torso/head", "torso/arm_r/fore_r/hand_r", "torso/arm_l/fore_l/hand_l/shield", "torso/pad_r", "torso/pad_l");
        drawn = pose("torso -9 20 0; head 4 -16 0; arm_l 30 0 0; fore_l -22 0 0; hand_l 2 0 0; arm_r -16 0 8; leg_r -14 0 0; shin_r 12 0 0; leg_l 18 0 0; shin_l 10 0 0; torso + 0 0.8 1.6; hips + 0 0.8 1.2");
        shove = pose("torso 20 -8 0; head -18 6 0; arm_l -40 0 6; fore_l 8 0 0; hand_l 14 0 0; arm_r 42 0 8; fore_r -40 0 0; leg_r 30 0 0; shin_r 10 0 0; leg_l -36 0 0; shin_l 24 0 0; hips 6 0 0; torso + 0 0.6 -2.4; hips + 0 0.6 -1.6");
        guard = pose("torso 8 12 0; head 4 -10 0; arm_l -14 0 10; fore_l 4 0 6; hand_l 4 0 0; torso + 0 1 0; hips + 0 1 0; leg_r 12 0 4; leg_l -16 0 -4; shin_l 16 0 0");
        cape = row("torso", "cape", 5);
        plume = row("head", "plume", 5);
        skirt = row("hips", "skirt", 8);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = Math.min(1, amount * 2.8F), w = swing * 0.78F, s = Mth.sin(w), c = Mth.cos(w), breath = Mth.sin(t * 0.05F);
        part("leg_r").xRot += s * walk * 0.44F;
        part("leg_l").xRot -= s * walk * 0.44F;
        part("shin_r").xRot += Math.max(0, c) * walk * 0.48F;
        part("shin_l").xRot += Math.max(0, -c) * walk * 0.48F;
        float stamp = -Math.abs(c) * walk * 0.9F;
        part("torso").y += stamp;
        part("hips").y += stamp;
        part("torso").zRot += c * walk * 0.04F;
        part("torso").yRot += s * walk * 0.06F;
        part("torso").xRot += breath * 0.012F + walk * 0.04F;
        part("pad_r").zRot -= 0.03F * breath + walk * 0.05F * Math.abs(c);
        part("pad_l").zRot += 0.03F * breath + walk * 0.05F * Math.abs(c);
        part("head").yRot += yaw * 0.7F;
        part("head").xRot += pitch * 0.5F;
        part("arm_r").xRot -= s * walk * 0.34F;
        part("fore_r").xRot -= walk * 0.15F;
        part("arm_l").xRot += s * walk * 0.07F;
        part("shield").zRot += 0.015F * breath + c * walk * 0.03F;
        wave(cape, t, 0.07F + walk * 0.1F, 0.02F + walk * 0.05F, walk * 0.16F - lift() * 0.05F + hit() * 0.10F);
        wave(skirt, t, 0.05F, 0.01F + walk * 0.04F, 0);
        flicker(plume, t);
        for (ModelPart p : plume) p.xRot -= walk * 0.14F + hit() * 0.3F;
        float free = strike > 0 ? 0 : 1;
        add(guard, alert * free);
        add(drawn, lift());
        add(shove, hit());
        part("shield").zRot += shock() * 0.05F * Mth.sin(strike * 90);
    }

    public static LayerDefinition createBodyLayer() {
        return LightKnightMesh.create();
    }
}
