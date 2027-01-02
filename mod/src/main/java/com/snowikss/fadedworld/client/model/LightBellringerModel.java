package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightBellringerMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** He is the bell himself. Every step rocks him from side to side; with both mallets he beats his own gold. */
public class LightBellringerModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_bellringer"), "main");
    private final Turn[] wide, struck;

    public LightBellringerModel(ModelPart root) {
        super(root);
        know("leg_r", "leg_l", "body/chest/head/halo", "body/chest/arm_r/fore_r/hand_r/mallet_r", "body/chest/arm_l/fore_l/hand_l/mallet_l");
        wide = pose("chest -10 0 0; head -14 0 0; arm_r -26 0 42; fore_r 0 0 -20; mallet_r 6 0 0; arm_l -26 0 -42; fore_l 0 0 20; mallet_l 6 0 0; body + 0 -1 0");
        struck = pose("chest 6 0 0; head 8 0 0; arm_r 2 0 2; fore_r 0 0 68; mallet_r 10 0 0; arm_l 14 0 -4; fore_l 12 0 -64; body + 0 1.2 0");
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = Math.min(1, amount * 3), w = swing * 1.05F, s = Mth.sin(w), c = Mth.cos(w), breath = Mth.sin(t * 0.045F);
        ModelPart body = part("body");
        body.zRot += c * walk * 0.11F + 0.008F * breath;
        body.yRot += s * walk * 0.08F;
        body.y -= Math.abs(s) * walk * 0.9F;
        for (int i = 0; i < 2; i++) {
            float k = i == 0 ? 1 : -1;
            ModelPart leg = part(i == 0 ? "leg_r" : "leg_l"), arm = part(i == 0 ? "arm_r" : "arm_l");
            leg.xRot += s * k * walk * 0.34F;
            leg.y -= Math.max(0, c * k) * walk * 1.5F;
            arm.xRot -= s * k * walk * 0.12F - breath * 0.025F;
            arm.zRot += k * (0.02F * breath + 0.05F * walk * Math.abs(s));
            part(i == 0 ? "mallet_r" : "mallet_l").xRot += 0.04F * Mth.sin(t * 0.05F + i * 2) + walk * 0.08F * Mth.sin(w - 0.8F);
        }
        part("chest").zRot -= c * walk * 0.07F;
        part("head").yRot += yaw * 0.7F;
        part("head").xRot += pitch * 0.4F;
        part("head").zRot += 0.04F * Mth.sin(t * 0.027F) - c * walk * 0.05F;
        part("halo").y += 0.35F * Mth.sin(t * 0.06F);
        add(wide, lift());
        add(struck, hit());
        // The gold trembles long after the blow.
        float ring = shock(), q = Mth.sin(strike * 110);
        body.xScale = 1 + ring * 0.045F * q;
        body.zScale = 1 - ring * 0.045F * q;
        part("head").zRot += ring * 0.10F * Mth.sin(strike * 75);
        part("halo").zRot += ring * 0.25F * Mth.sin(strike * 60);
    }

    public static LayerDefinition createBodyLayer() {
        return LightBellringerMesh.create();
    }
}
