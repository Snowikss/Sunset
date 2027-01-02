package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.HillockMesh;
import com.snowikss.fadedworld.entity.HillockEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A piece of living ground with a tree and a lamp on it, that gets up and walks. */
public class HillockModel extends HierarchicalModel<HillockEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("hillock"), "main");
    public static final int BEDS = 6;
    private static final String[] LEGS = {"fr", "bl", "fl", "br"};
    private final ModelPart root, body, neck, head, lidR, lidL, tail, tree, tree2, bough, crown0, crown1, lamp;
    private final ModelPart[] leg = new ModelPart[4], plant = new ModelPart[BEDS];
    private final Strips roots, beard, ears = new Strips();
    private float rest;

    public HillockModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        lidR = head.getChild("lid_r");
        lidL = head.getChild("lid_l");
        tail = body.getChild("tail");
        tree = body.getChild("tree");
        tree2 = tree.getChild("tree2");
        crown0 = tree2.getChild("crown0");
        bough = tree.getChild("bough");
        crown1 = bough.getChild("crown1");
        lamp = bough.getChild("lamp");
        for (int i = 0; i < 4; i++) leg[i] = body.getChild("leg_" + LEGS[i]);
        for (int i = 0; i < BEDS; i++) plant[i] = body.getChild("plant" + i);
        roots = Strips.hung(body, "root", 18);
        beard = Strips.hung(head, "beard", 5);
        for (String s : new String[]{"ear_r", "ear_l"}) {
            ModelPart a = head.getChild(s).getChild(s + "_a");
            ears.add(a, a.getChild(s + "_tip"));
        }
    }

    public static LayerDefinition createBodyLayer() {
        return HillockMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(HillockEntity e, float limbSwing, float limbAmount, float partial) {
        rest = e.restAmount(partial);
    }

    @Override
    public void setupAnim(HillockEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 29, walk = Math.min(1, limbAmount * 5) * (1 - rest), breath = Mth.sin(t * 0.035F);

        // One leg at a time; the whole hill leans over the three that stand.
        float w = limbSwing * 0.8F;
        for (int i = 0; i < 4; i++) {
            float p = w + i * Mth.PI * 0.5F, up = Math.max(0, Mth.cos(p));
            leg[i].xRot += Mth.sin(p) * walk * 0.34F;
            leg[i].y -= up * walk * 2.2F + rest * 6.5F;
            leg[i].x += (LEGS[i].endsWith("r") ? -1 : 1) * rest * 1.5F;
        }
        body.y += rest * 7 - breath * (0.15F + rest * 0.25F);
        body.zRot += Mth.sin(w * 0.5F) * walk * 0.045F;
        body.xRot += Mth.sin(w) * walk * 0.02F;
        body.yScale = 1 + breath * rest * 0.012F;

        // Asleep, the head lies on the ground and is one more stone in the grass.
        neck.xRot += rest * 0.10F + Mth.sin(w - 0.7F) * walk * 0.05F;
        neck.z += rest * 4;
        head.xRot += rest * 0.05F + (1 - rest) * (pitch * Mth.DEG_TO_RAD * 0.3F + breath * 0.02F);
        head.yRot += (1 - rest * 0.7F) * Mth.clamp(Mth.wrapDegrees(yaw), -45, 45) * Mth.DEG_TO_RAD * 0.6F;
        head.zRot += Mth.sin(t * 0.017F) * 0.04F * (1 - rest);
        float blink = Math.max(0, Mth.sin(t * 0.041F) - 0.97F) * 33, shut = Math.min(1, 0.16F + rest * 0.84F + blink);
        lidR.yScale = lidL.yScale = shut;
        tail.yRot += Mth.sin(t * 0.05F) * 0.12F + Mth.sin(w) * walk * 0.2F;

        float wind = Mth.sin(t * 0.027F) * 0.03F, lag = Mth.sin(w - 1.1F) * walk;
        tree.zRot += wind + lag * 0.05F;
        tree2.zRot += wind + lag * 0.04F;
        bough.zRot += wind * 0.6F;
        crown0.zRot += wind * 1.4F;
        crown1.zRot += wind * 1.4F;
        crown0.yScale = 1 + 0.015F * Mth.sin(t * 0.05F);
        // the lamp hangs straight down whatever the bough does
        lamp.zRot -= tree.zRot + bough.zRot;
        lamp.zRot += Mth.sin(t * 0.06F) * 0.06F + lag * 0.22F;
        lamp.xRot += Mth.cos(t * 0.049F) * 0.05F - tree.xRot;

        for (int i = 0; i < BEDS; i++) {
            plant[i].visible = (e.garden() >> i & 1) != 0;
            plant[i].zRot += Mth.sin(t * 0.05F + i * 1.3F) * 0.07F + lag * 0.06F;
        }
        roots.sway(t, 0.02F + walk * 0.06F, 0.05F);
        beard.sway(t, 0.04F + walk * 0.05F, 0.05F);
        ears.sway(t, 0.07F, 0.045F);
    }
}
