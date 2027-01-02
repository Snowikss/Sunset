package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightLamplighterMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Long unhurried strides, the pole for a staff. He lifts the lantern over his shoulder and brings it down on somebody's head. */
public class LightLamplighterModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_lamplighter"), "main");
    private final Turn[] raised, struck;
    private final ModelPart[] coat, flames;

    public LightLamplighterModel(ModelPart root) {
        super(root);
        know("hips", "leg_r/shin_r", "leg_l/shin_l", "torso/neck/head/hat/hat_top", "torso/arm_r/fore_r/hand_r/pole/lamp", "torso/arm_l/fore_l/hand_l/shear_a", "torso/arm_l/fore_l/hand_l/shear_b");
        raised = pose("torso -12 -14 0; head 6 10 0; arm_r -84 0 6; fore_r 16 0 0; hand_r 20 0 0; lamp -26 0 0; arm_l 18 0 -18; leg_r 16 0 0; leg_l -14 0 0");
        struck = pose("torso 20 6 0; head -14 0 0; arm_r -44 0 4; fore_r -8 0 0; hand_r -104 0 0; lamp 62 0 0; arm_l 26 0 -14; leg_r -26 0 0; shin_r 18 0 0; leg_l 22 0 0");
        coat = row("hips", "coat", 13);
        flames = row("hat_top", "flame", 3);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = Math.min(1, amount * 2.4F), w = swing * 0.62F, s = Mth.sin(w), c = Mth.cos(w), idle = (1 - walk) * (strike > 0 ? 0 : 1);
        part("leg_r").xRot += s * walk * 0.46F;
        part("leg_l").xRot -= s * walk * 0.46F;
        part("shin_r").xRot += Math.max(0, c) * walk * 0.50F;
        part("shin_l").xRot += Math.max(0, -c) * walk * 0.50F;
        float bob = -Math.abs(c) * walk * 0.7F;
        part("torso").y += bob;
        part("hips").y += bob;
        part("torso").xRot += walk * 0.07F + 0.012F * Mth.sin(t * 0.05F);
        part("torso").yRot += s * walk * 0.07F;
        part("neck").xRot -= walk * 0.05F;
        part("head").yRot += yaw * 0.8F + idle * 0.16F * Mth.sin(t * 0.021F);
        part("head").xRot += pitch * 0.5F;
        part("head").zRot += idle * 0.05F * Mth.sin(t * 0.033F);
        part("hat_top").zRot += 0.03F * Mth.sin(t * 0.06F) - s * walk * 0.04F;
        // The staff goes forward with every second step; the lantern on it swings late.
        part("arm_r").xRot -= s * walk * 0.20F;
        part("hand_r").xRot -= s * walk * 0.20F;
        part("lamp").xRot += 0.05F * Mth.sin(t * 0.055F) + walk * 0.22F * Mth.sin(w - 0.9F);
        part("lamp").zRot += 0.05F * Mth.cos(t * 0.047F) + walk * 0.08F * c;
        part("arm_l").xRot += s * walk * 0.26F;
        // Snip, snip.
        float snip = Math.max(0, Mth.sin(t * 0.06F) - 0.55F) * 2.2F * Math.abs(Mth.sin(t * 0.42F)) * 0.16F;
        part("shear_a").xRot += snip;
        part("shear_b").xRot -= snip;
        wave(coat, t, 0.06F + walk * 0.12F, 0.02F + walk * 0.06F, walk * 0.05F + hit() * 0.14F);
        flicker(flames, t);
        add(raised, lift());
        add(struck, hit());
        part("lamp").xRot += shock() * 0.5F * Mth.sin(strike * 45);
    }

    public static LayerDefinition createBodyLayer() {
        return LightLamplighterMesh.create();
    }
}
