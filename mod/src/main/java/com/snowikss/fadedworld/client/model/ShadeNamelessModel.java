package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShadeNamelessMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The little one without a name, tools/models/smallfolk.py. Without a job workAmount means that it bends and picks something up; loadAmount:
 * it hugs what it has found. With a job it wears the clothes of it, carries the tool, and workAmount means that it is at it. */
public class ShadeNamelessModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shade_nameless"), "main");
    private final ModelPart root, body, head, tag, gift;
    private final ModelPart[] tip = new ModelPart[3], hem = new ModelPart[12], lid = new ModelPart[2], arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2];
    private final ModelPart[] tool = new ModelPart[7], wear = new ModelPart[7], hat = new ModelPart[7], drop = new ModelPart[6];
    private final ModelPart drops, lamp, tail;
    private float work, load, idle;
    private int job, rest;

    public ShadeNamelessModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        tag = body.getChild("tag");
        gift = body.getChild("gift");
        tip[0] = head.getChild("tip");
        tip[1] = tip[0].getChild("tip1");
        tip[2] = tip[1].getChild("tip2");
        for (int i = 0; i < 12; i++) hem[i] = body.getChild("hem" + i).getChild("hemt" + i);
        for (int i = 1; i < 7; i++) {
            wear[i] = body.getChild("wear" + i);
            if (i > 1) tool[i] = body.getChild("tool" + i);
            if (i != 1 && i != 5) hat[i] = head.getChild("hat" + i);
        }
        drops = body.getChild("drops");
        for (int i = 0; i < 6; i++) drop[i] = drops.getChild("drop" + i);
        lamp = tool[5].getChild("lampat");
        tail = wear[5].getChild("tail5");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            lid[i] = head.getChild("lid_" + s);
            arm[i] = body.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
        }
    }

    public static LayerDefinition createBodyLayer() {
        return ShadeNamelessMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        work = e.workAmount(partial);
        load = e.loadAmount(partial);
        idle = e.idleAmount(partial);
        job = Math.max(0, Math.min(6, e.jobKind()));
        rest = e.idleKind();
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        for (int i = 1; i < 7; i++) {
            wear[i].visible = i == job;
            if (tool[i] != null) tool[i].visible = i == job && load < 0.5F && idle < 0.5F;
            if (hat[i] != null) hat[i].visible = i == job;
        }
        tip[0].visible = hat[job] == null || job == 2;
        float t = age + e.getId() * 37, walk = Math.min(1, limbAmount * 2.5F), calm = (1 - walk) * (1 - work) * (1 - idle);
        float c1 = t / 70 - Mth.floor(t / 70), pick = job == 1 ? work * rise(c1, 0.02F, 0.20F) * (1 - rise(c1, 0.34F, 0.50F)) : 0, bend = job == 0 ? work : pick;
        float c2 = t / 30 - Mth.floor(t / 30), blow = rise(c2, 0.46F, 0.58F) * (1 - rise(c2, 0.70F, 1)), strike = job == 2 ? work * blow : 0;
        float sit = idle * (rest == 2 ? 0.5F : 1), nap = rest == 1 ? idle : 0, play = rest == 2 ? idle : 0;
        // it hops: slowly up, a moment in the air, soft and wide where it lands
        float w = limbSwing * 1.1F, hop = Math.abs(Mth.sin(w)) * walk, land = (1 - Math.abs(Mth.sin(w))) * walk, late = Math.abs(Mth.sin(w - 0.7F)) * walk, breath = Mth.sin(t * (0.07F - 0.02F * nap)) * (1 + 1.6F * nap);
        body.y -= 2.6F * hop;
        body.xScale = body.zScale = 1 + 0.10F * land - 0.04F * hop + 0.012F * breath + 0.10F * bend + 0.07F * sit;
        body.yScale = 1 - 0.12F * land + 0.05F * hop - 0.015F * breath - 0.14F * bend - 0.10F * sit;
        body.zRot += walk * 0.07F * Mth.sin(w * 0.5F) + nap * 0.13F + sit * (1 - nap) * 0.05F * Mth.sin(t * 0.05F);
        body.xRot += walk * 0.10F + bend * 0.42F + 0.20F * strike - (job == 5 ? 0.10F * work : 0) - 0.10F * nap;

        head.yRot += Mth.clamp(yaw, -70, 70) * Mth.DEG_TO_RAD * (1 - nap) + (calm + sit * (1 - nap)) * 0.30F * slow(Mth.sin(t * 0.023F)) + (job == 6 ? 0.55F * work * slow(Mth.sin(t * 0.03F)) : 0);
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.6F * (1 - nap) + bend * 0.10F + load * 0.16F * calm - 0.10F * walk + nap * (0.34F + 0.03F * breath) + (job == 3 || job == 4 ? 0.20F * work : job == 5 ? -0.34F * work : 0);
        head.zRot += calm * 0.16F * slow(Mth.sin(t * 0.031F + 1)) + load * 0.06F * Mth.sin(t * 0.09F) + nap * 0.18F;
        for (int i = 0; i < 3; i++) {
            tip[i].xRot += 0.10F * (late - hop) * (i + 1) - 0.16F * walk + 0.03F * Mth.sin(t * 0.06F - i) - 0.16F * nap;
            tip[i].zRot += (0.05F + 0.06F * walk) * Mth.sin(t * 0.05F - i * 0.8F) + 0.10F * nap;
        }
        float blink = Math.max(nap, Math.max(0, 1 - Math.abs(t % 74 - 3) / 2.5F));
        for (ModelPart l : lid) {
            l.yScale = blink;
            l.visible = blink > 0.05F;
        }
        for (int i = 0; i < 12; i++) hem[i].xRot += 0.06F * Mth.sin(t * 0.08F + i * 1.9F) + 0.45F * hop - 0.10F * land + 0.42F * sit;
        tag.visible = job != 2 && job != 5;                              // the kerchief and the scarf lie over it
        tag.xRot -= bend * 0.42F + walk * (0.12F + 0.25F * late);
        tag.zRot += 0.07F * Mth.sin(t * 0.05F) + 0.15F * walk * Mth.sin(w * 0.5F - 0.8F);
        tail.xRot += 0.05F * Mth.sin(t * 0.07F) + 0.5F * hop + 0.2F * walk;

        float reach = bend * (1 - load);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? -1 : 1;
            Arms.bring(arm[i], fore[i], hand[i], reach, -s * 1.2F, 3.9F, -3.2F, s, 0, 0.3F, 0, 1, -0.5F, -s, 0, 0.2F);
            if (!(busy(i) && job > 1)) arm[i].zRot -= s * walk * 0.22F * hop; // the sleeves fly up a little in the air
            arm[i].xRot += 0.03F * breath;
        }
        drops.visible = false;
        float scale = load, free = (1 - load) * (1 - idle);
        ModelPart q = tool[job];
        switch (job) {
            case 1 -> {                                                     // what it picks up flies over its head into the basket
                float up = work * rise(c1, 0.36F, 0.50F) * (1 - rise(c1, 0.72F, 0.90F)), f = Mth.clamp((c1 - 0.50F) / 0.20F, 0, 1);
                for (int i = 0; i < 2; i++) {
                    int s = i == 0 ? -1 : 1;
                    Arms.bring(arm[i], fore[i], hand[i], up * free, -s * 0.9F, -3.0F, -3.6F, s, 0.6F, 0, 0, -1, -0.2F, -s, -0.3F, 0);
                }
                if (load < 0.05F && work > 0.5F && c1 > 0.20F && c1 < 0.70F) {
                    scale = rise(c1, 0.20F, 0.26F) * (1 - 0.3F * f);
                    float k = rise(c1, 0.34F, 0.50F);
                    gift.y += Mth.lerp(k, 2.2F, -4.6F) - 15 * f * (1 - f) + 2.4F * f;
                    gift.z += 9.6F * f;
                    gift.xRot -= 5 * f;
                }
            }
            case 2 -> {
                float raise = rise(c2, 0, 0.42F) * (1 - rise(c2, 0.46F, 0.58F));
                put(q, work, -3.9F, -4.4F, -2.6F, -38, 0, -6, -1.5F, -5.9F - 1.7F * raise + 1.7F * blow, -4.9F - 0.4F * blow, 30 - 44 * raise + 72 * blow, 8, 0);
                hold(0, q, 0, free, 0, -1, 0, 1, 0, -0.2F);
                hold(1, q, 2.1F, free * work, 0, -1, 0, -1, 0, -0.2F);
            }
            case 3 -> {
                float pour = work * rise(Mth.sin(t * 0.045F), -0.7F, -0.1F);
                put(q, work, -4.0F, -4.3F, -2.0F, 6 * Mth.sin(w - 0.6F) * walk, 0, 0, -2.0F, -7.0F + 0.2F * Mth.sin(t * 0.1F), -5.0F, 44 * pour, -12 + 12 * Mth.sin(t * 0.045F), 0);
                hold(0, q, 0, free, 0, 0, -1, 1, 0.3F, 0);
                drops.visible = q.visible && pour > 0.6F;
                drops.x = q.x - 2.6F * Mth.sin(q.yRot); drops.y = q.y + 3.9F; drops.z = q.z - 2.6F;
                for (int i = 0; i < 6; i++) {
                    float f = t * 0.09F + i * 0.381F;
                    f -= Mth.floor(f);
                    drop[i].y = 3.0F * f * f; drop[i].z -= 1.2F * f;
                }
            }
            case 4 -> {
                float c = t / 17 - Mth.floor(t / 17), tap = rise(c, 0.30F, 0.46F) * (1 - rise(c, 0.56F, 1));
                put(q, work, -3.9F, -4.4F, -2.6F, -32, 0, -6, -1.9F, -6.4F + 1.6F * tap, -4.9F, 12 + 70 * tap, 6, 0);
                hold(0, q, 0.6F, free, 0, -1, 0, 1, 0, -0.2F);
                Arms.bring(arm[1], fore[1], hand[1], free * work, -1.1F, 2.9F, -3.9F, 1, 0.3F, 0, -0.5F, 0.2F, -0.8F, 0, 1, 0);
            }
            case 5 -> {
                float dab = Mth.sin(t * 0.11F);
                put(q, work, -3.7F, -5.4F, -3.2F, 3 * walk * Mth.sin(w - 0.5F), 0, 0, -1.9F, -7.6F + 0.5F * dab, -4.4F, 16 + 3 * dab, 0, 3 * Mth.sin(t * 0.05F));
                hold(0, q, 0, free, 0, -1, 0, 1, 0, -0.3F);
                hold(1, q, 2.2F, free * work, 0, -1, 0, -1, 0, -0.3F);
                lamp.xRot -= q.xRot + body.xRot - 0.10F * Mth.sin(t * 0.09F) - 0.25F * late;
            }
            case 6 -> {
                float c = t / 130 - Mth.floor(t / 130), blown = work * rise(c, 0.10F, 0.22F) * (1 - rise(c, 0.62F, 0.74F));
                put(q, blown, 3.5F, -3.6F, -1.6F, 64, 0, -8, 0, -9.0F, -3.5F, -8 + 0.8F * Mth.sin(t * 0.9F), 0, 0);
                hold(0, q, 0, free * blown, 0, 0, 1, 1, 0.5F, 0);
                head.yRot *= 1 - blown;
                head.xRot -= 0.12F * blown;
                body.yScale += 0.03F * blown;
            }
            default -> { }
        }
        if (play > 0) {                                                     // up and down between its hands
            float up = Math.abs(Mth.sin(t * 0.14F));
            scale = Math.max(scale, play);
            gift.y += play * (-0.6F - 4.6F * up);
            gift.zRot += t * 0.09F * play; gift.xRot += t * 0.06F * play;
            head.xRot -= play * (0.05F + 0.26F * up);
            for (int i = 0; i < 2; i++) {
                int s = i == 0 ? -1 : 1;
                Arms.bring(arm[i], fore[i], hand[i], play, -s * 1.0F, 1.9F - 0.7F * (1 - up), -3.7F, s, 0.7F, 0, -s * 0.5F, 0, -1, 0, -1, 0);
            }
        }
        gift.visible = scale > 0.05F;
        gift.xScale = gift.yScale = gift.zScale = Math.max(0.05F, scale);
        gift.y += 0.15F * breath;
        gift.yRot += 0.05F * Mth.sin(t * 0.04F);
    }

    private boolean busy(int side) { return side == 0 || work > 0.1F; }

    /** A tool between two places, carried and used (pixels from the body, degrees). */
    private static void put(ModelPart q, float k, float x, float y, float z, float a, float b, float c, float x1, float y1, float z1, float a1, float b1, float c1) {
        q.x = Mth.lerp(k, x, x1); q.y = Mth.lerp(k, y, y1); q.z = Mth.lerp(k, z, z1);
        q.xRot = Mth.lerp(k, a, a1) * Mth.DEG_TO_RAD; q.yRot = Mth.lerp(k, b, b1) * Mth.DEG_TO_RAD; q.zRot = Mth.lerp(k, c, c1) * Mth.DEG_TO_RAD;
    }

    /** A hand on the tool, at a place along its handle; d: where the thumb points and p: where the palm looks, d in the frame of the tool. */
    private void hold(int i, ModelPart q, float at, float k, float dx, float dy, float dz, float px, float py, float pz) {
        float[] m = Arms.turn(q);
        float s = i == 0 ? -1 : 1;
        float[] g = {q.x + m[1] * at - arm[i].x, q.y + m[4] * at - arm[i].y, q.z + m[7] * at - arm[i].z};
        float[] d = {m[0] * dx + m[1] * dy + m[2] * dz, m[3] * dx + m[4] * dy + m[5] * dz, m[6] * dx + m[7] * dy + m[8] * dz};
        Arms.grip(i == 0, arm[i], fore[i], hand[i], k, g, d, new float[]{px, py, pz}, new float[]{s, 0.6F, 0.2F}, 0.75F, 0.9F);
    }

    private static float rise(float v, float from, float to) {
        float k = Mth.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Stays long at its ends: it looks somewhere, and then somewhere else. */
    private static float slow(float v) {
        return Mth.clamp(v * 2.2F, -1, 1);
    }
}
