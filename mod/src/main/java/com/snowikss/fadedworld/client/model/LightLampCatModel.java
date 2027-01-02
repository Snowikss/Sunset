package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightLampCatMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Sleeps. If it has to move, it shuffles along without getting up. For a friend it holds the lampshade a little further out. */
public class LightLampCatModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_lamp_cat"), "main");
    private final Turn[] share;
    private final ModelPart[] tassels;

    public LightLampCatModel(ModelPart root) {
        super(root);
        know("body/paw_r", "body/paw_l", "body/haunch_r", "body/haunch_l", "body/head/ear_r", "body/head/ear_l", "body/tail0/tail1/tail2/tail3/shade/lamp");
        share = pose("head -12 14 -6; tail1 14 0 0; tail2 18 0 0; lamp -26 0 0");
        tassels = row("lamp", "tassel", 12);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = Math.min(1, amount * 5), w = swing * 2.2F, breath = Mth.sin(t * 0.07F);
        ModelPart body = part("body");
        body.yScale = 1 + 0.030F * breath - walk * 0.07F * Mth.cos(w * 2);
        body.xScale = 1 + 0.012F * breath + walk * 0.05F * Mth.cos(w * 2);
        body.zRot += Mth.sin(w) * walk * 0.09F;
        body.yRot += Mth.cos(w) * walk * 0.07F;
        body.y -= Math.abs(Mth.sin(w)) * walk * 0.9F;
        part("paw_r").z -= Math.max(0, Mth.sin(w)) * walk * 1.6F;
        part("paw_l").z -= Math.max(0, -Mth.sin(w)) * walk * 1.6F;
        part("head").xRot += 0.05F * breath + 0.06F * (1 - alert) * smooth(Mth.sin(t * 0.02F) * 2);     // it nods off a little deeper
        part("head").zRot += 0.03F * Mth.sin(t * 0.035F);
        part("head").yRot += yaw * 0.3F * alert;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1, tick = Math.max(0, Mth.sin(t * 0.06F + i * 2.7F) - 0.9F) * 8 * Mth.sin(t * 1.5F);
            part(i == 0 ? "ear_r" : "ear_l").zRot += s * tick * 0.5F;
        }
        float sway = Mth.sin(t * 0.045F), late = Mth.sin(t * 0.045F - 0.9F);
        part("tail1").zRot += 0.05F * sway + walk * 0.06F * Mth.sin(w - 0.6F);
        part("tail2").zRot += 0.07F * late + walk * 0.08F * Mth.sin(w - 1.2F);
        part("lamp").zRot -= 0.08F * late + walk * 0.12F * Mth.sin(w - 1.8F);
        part("lamp").xRot += 0.03F * Mth.cos(t * 0.05F);
        wave(tassels, t, 0.09F, 0.10F + walk * 0.25F, 0);
        add(share, alert);
    }

    public static LayerDefinition createBodyLayer() {
        return LightLampCatMesh.create();
    }
}
