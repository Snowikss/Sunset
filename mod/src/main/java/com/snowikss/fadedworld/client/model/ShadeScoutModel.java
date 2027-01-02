package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShadeScoutMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** A trot, a nose to the ground, goggles on and one hand lifted when there is something to see. The tail tells how he feels. */
public class ShadeScoutModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shade_scout"), "main");
    private final ModelPart root, body, chest, neck, head, tail, tailTip, scarf;
    private final ModelPart[][] front = new ModelPart[2][], back = new ModelPart[2][];
    private final ModelPart[] ear = new ModelPart[2], glass = new ModelPart[2], bag = new ModelPart[2], end = new ModelPart[2];
    private float look, sniff;

    public ShadeScoutModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        tail = body.getChild("tail");
        tailTip = tail.getChild("tail_tip");
        scarf = chest.getChild("scarf");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            front[i] = chain(chest, "arm_" + s, "fore_" + s, "hand_" + s, "palm_" + s);
            back[i] = chain(body, "leg_" + s, "shin_" + s, "foot_" + s);
            ear[i] = head.getChild("ear_" + s);
            glass[i] = head.getChild("glass_" + s);
            bag[i] = body.getChild("bag_" + s);
            end[i] = scarf.getChild("end" + i);
        }
    }

    private static ModelPart[] chain(ModelPart from, String... names) {
        ModelPart[] out = new ModelPart[names.length];
        for (int i = 0; i < names.length; i++) out[i] = from = from.getChild(names[i]);
        return out;
    }

    public static LayerDefinition createBodyLayer() {
        return ShadeScoutMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        look = e.workAmount(partial);
        sniff = e.loadAmount(partial);
    }

    /** The mesh stands with its left side in the middle of a step; k puts it into the mirrored stance of the right one. */
    private static void mirror(ModelPart[] right, ModelPart[] left, float k) {
        for (int i = 0; i < right.length; i++) {
            left[i].y = Mth.lerp(k, left[i].y, right[i].y);
            left[i].z = Mth.lerp(k, left[i].z, right[i].z);
            left[i].xRot = Mth.lerp(k, left[i].xRot, right[i].xRot);
            left[i].yRot = Mth.lerp(k, left[i].yRot, -right[i].yRot);
            left[i].zRot = Mth.lerp(k, left[i].zRot, -right[i].zRot);
        }
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 31, run = Math.min(1, limbAmount * 1.8F), still = 1 - run, w = limbSwing * 0.85F;
        float point = look * still;
        mirror(front[0], front[1], 1 - point);
        mirror(back[0], back[1], run);

        // A trot: the hand of one side goes with the foot of the other.
        body.y -= Math.abs(Mth.sin(w)) * run * 1.1F;
        body.zRot += Mth.sin(w) * run * 0.035F;
        body.yRot += Mth.cos(w) * run * 0.05F;
        chest.yRot -= Mth.cos(w) * run * 0.08F;
        chest.xRot += sniff * 0.10F - point * 0.07F + 0.015F * Mth.sin(t * 0.08F);
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1, a = Mth.sin(w) * s, up = Math.max(0, Mth.cos(w) * s), b = -a, upB = Math.max(0, -Mth.cos(w) * s);
            front[i][0].xRot += a * run * 0.44F - up * run * 0.16F;
            front[i][1].xRot -= up * run * 0.30F;
            front[i][2].xRot += up * run * 0.60F;
            back[i][0].xRot += b * run * 0.46F - upB * run * 0.20F;
            back[i][1].xRot += upB * run * 0.50F;
            back[i][2].xRot += upB * run * 0.35F;
            bag[i].zRot += s * (0.02F + 0.06F * Math.abs(Mth.sin(w))) * run;
        }
        front[1][3].xRot += point * (0.12F + 0.10F * Mth.sin(t * 0.13F));          // the lifted fingers feel the air

        float nose = sniff * (Mth.sin(t * 0.9F) * 0.05F);
        neck.xRot += sniff * 0.42F - point * 0.30F - run * 0.10F;
        neck.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -60, 60) * Mth.DEG_TO_RAD * 0.4F + sniff * 0.30F * Mth.sin(t * 0.07F) + point * turn(t / 26) * 0.38F;
        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -60, 60) * Mth.DEG_TO_RAD * 0.4F + point * turn(t / 26) * 0.22F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.4F - sniff * 0.22F + nose + run * 0.08F;
        // Curious: now and then the head tips over to the other side.
        head.zRot += turn(t / 34 + 5) * 0.26F * still * (1 - sniff) - (run * 0.18F + sniff * 0.15F);

        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1, tick = Math.max(0, Mth.sin(t * 0.05F + i * 2.4F) - 0.93F) * 9 * Mth.sin(t * 1.4F);
            ear[i].zRot += s * (tick * 0.5F + run * 0.20F * Mth.sin(w * 2) - point * 0.22F);
            ear[i].xRot -= run * 0.45F;
            // The goggles slide down from the forehead to the eyes.
            glass[i].y += look * 5.5F;
            glass[i].z -= look * 0.35F;
            glass[i].xRot = Mth.lerp(look, glass[i].xRot, 0);
            end[i].xRot += run * (0.55F + 0.14F * Mth.sin(w * 2 + i)) + sniff * 0.25F + 0.03F * Mth.sin(t * 0.06F + i);
        }

        float wag = 0.10F + 0.30F * sniff + 0.12F * run + 0.05F * look;
        float fast = Mth.sin(t * 0.55F) * wag;
        tail.yRot += fast;
        tailTip.zRot += fast * 0.9F;
        tail.xRot += point * 0.12F - run * 0.10F;
    }

    /** Rests at one angle, then goes quickly to the next. */
    private static float turn(float at) {
        int n = Mth.floor(at);
        float k = Math.min(1, (at - n) * 3.5F);
        return Mth.lerp(k * k * (3 - 2 * k), angle(n), angle(n + 1));
    }

    private static float angle(int n) {
        double v = Math.sin(n * 12.9898) * 43758.5453;
        return (n % 2 == 0 ? 1 : -1) * (0.4F + 0.6F * (float) (v - Math.floor(v)));
    }
}
