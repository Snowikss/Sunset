package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShadeGardenerMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** She glides in short steps, hums to herself and bends over whatever she waters. */
public class ShadeGardenerModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shade_gardener"), "main");
    private final ModelPart root, hips, apron, torso, neck, head, hat, can, handL;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], leg = new ModelPart[2], bow = new ModelPart[2];
    private final ModelPart[] pleat = new ModelPart[30];
    private final Strips hair = new Strips();
    private float work;

    public ShadeGardenerModel(ModelPart root) {
        this.root = root;
        hips = root.getChild("hips");
        apron = hips.getChild("apron");
        torso = root.getChild("torso");
        neck = torso.getChild("neck");
        head = neck.getChild("head");
        hat = head.getChild("hat");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = torso.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            leg[i] = root.getChild("leg_" + s);
            bow[i] = torso.getChild("tail_" + s);
        }
        can = fore[0].getChild("hand_r").getChild("can");
        handL = fore[1].getChild("hand_l");
        for (int i = 0; i < 30; i++) pleat[i] = hips.getChild(i < 16 ? "pleat0_" + i : "pleat1_" + (i - 16));
        for (int i = 0; i < 12; i++) {
            ModelPart h = head.getChild("hair" + i);
            hair.add(h, h.getChild("hair" + i + "_tip"));
        }
    }

    public static LayerDefinition createBodyLayer() {
        return ShadeGardenerMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        work = e.workAmount(partial);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 23, walk = Math.min(1, limbAmount * 2.5F), calm = (1 - walk) * (1 - work);
        float w = limbSwing * 1.3F, step = Mth.sin(w), breath = Mth.sin(t * 0.06F), hum = Mth.sin(t * 0.045F);

        // Short quick steps; the long body stays upright above them.
        float lift = -Math.abs(Mth.cos(w)) * walk * 0.5F;
        hips.y += lift;
        torso.y += lift;
        hips.zRot += step * walk * 0.03F;
        leg[0].xRot += step * walk * 0.24F;
        leg[1].xRot -= step * walk * 0.24F;
        for (int i = 0; i < pleat.length; i++)
            pleat[i].xRot += 0.012F * Mth.sin(t * 0.05F + i * 1.3F) + walk * (0.03F + 0.035F * Mth.sin(w * 2 - i * 0.8F));
        apron.xRot -= walk * (0.05F + 0.05F * Math.abs(step)) - 0.01F * breath;

        torso.xRot += walk * 0.04F + work * 0.16F + breath * 0.01F;
        torso.zRot += hum * 0.03F * calm - step * walk * 0.03F;
        torso.yRot += step * walk * 0.06F - work * 0.12F;
        neck.xRot += work * 0.10F;
        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -60, 60) * Mth.DEG_TO_RAD * 0.8F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F + work * 0.20F;
        head.zRot += hum * 0.09F * calm + work * 0.05F * Mth.sin(t * 0.07F);
        hat.zRot += 0.015F * Mth.sin(t * 0.05F + 1) + step * walk * 0.02F;

        // The can hangs level whatever the arm does, and only then tips over.
        float pour = work * work * (0.78F + 0.10F * Mth.sin(t * 0.11F));
        float swing = step * walk * 0.16F - work * 0.62F, bend = -work * 0.42F;
        arm[0].xRot += swing;
        arm[0].zRot += work * 0.10F;
        fore[0].xRot += bend;
        can.xRot += -(swing + bend + torso.xRot - 0.07F) + pour + 0.10F * walk * Mth.sin(w - 0.8F);
        can.zRot += walk * 0.05F * Mth.cos(w);

        arm[1].xRot += -step * walk * 0.08F + breath * 0.02F;
        fore[1].xRot += 0.05F * hum * calm - work * 0.10F;
        handL.zRot += 0.10F * Mth.sin(t * 0.07F) * (calm + 0.4F);          // the flower nods in time with her humming
        bow[0].xRot -= walk * 0.10F * Math.abs(step);
        bow[1].xRot -= walk * 0.10F * Math.abs(Mth.cos(w));
        hair.lean(-work * 0.36F);                                           // it hangs straight down when she bends
        hair.sway(t, 0.018F + walk * 0.035F, 0.05F + walk * 0.12F);
    }
}
