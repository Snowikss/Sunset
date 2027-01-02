package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightHoundMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * It stalks low, head under its shoulders; it points with one paw when it has found something; it rakes right and left.
 * The paws are set on the ground first and the legs are bent to reach them, so they neither slide nor hang in the air.
 */
public class LightHoundModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_hound"), "main");
    private static final float STEP = 6;                          // one round of the legs in units of limbSwing, 4 pixels each
    private static final float UPPER = 7.53F, LOWER = 7.67F, THIGH = 7.62F, SHIN = 7.09F;
    private final ModelPart[] mane;

    public LightHoundModel(ModelPart root) {
        super(root);
        for (String s : new String[]{"r", "l"}) know("body/chest/arm_" + s + "/fore_" + s + "/hand_" + s + "/palm_" + s, "body/leg_" + s + "/shin_" + s + "/hock_" + s + "/foot_" + s, "body/chest/neck/head/skull/ear_" + s);
        know("body/chest/neck/head/skull/jaw", "body/tail/tail_b/tail_c");
        mane = row("body", "mane", 4);
    }

    private static float rise(float v, float from, float to) { return smooth((v - from) / (to - from)); }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.12F), run = smooth((amount - 0.45F) / 0.4F), stalk = walk * (1 - run);
        float w = swing / STEP * Mth.TWO_PI;
        // the two rakes: the right claw, then the left one
        float s = strike, wind = rise(s, 0, 0.36F) * (1 - rise(s, 0.45F, 0.53F)), calm = s <= 0 ? 0 : 1 - rise(s, 0.80F, 1);
        float sweepR = rise(s, 0.43F, 0.54F), sweepL = rise(s, 0.60F, 0.71F);
        float freeR = s <= 0 ? 0 : rise(s, 0.04F, 0.30F) * (1 - rise(s, 0.56F, 0.68F)), freeL = s <= 0 ? 0 : rise(s, 0.46F, 0.58F) * (1 - rise(s, 0.76F, 0.94F));
        float fight = rise(s, 0, 0.3F) * calm, lunge = rise(s, 0.43F, 0.54F) * calm;
        float twist = s <= 0 ? 0 : 24 * wind - 30 * sweepR * (1 - sweepL) + 30 * sweepL * calm;

        ModelPart body = part("body"), chest = part("chest");
        float breath = Mth.sin(t * 0.16F), push = Mth.sin(w - 0.9F);
        body.y += 2.6F * stalk + 1.2F * run + 0.12F * breath + 2.2F * fight + 0.8F * wind - 0.5F * alert + 0.25F * Mth.sin(w * 2) * stalk - 1.5F * push * run;
        body.z += 2.6F * wind - 3.2F * lunge + 0.8F * alert;
        float bend = 3 * stalk + 11 * push * run - 5 * alert - 7 * wind + 5 * lunge, arch = -17 * push * run + 4 * stalk - 3 * alert + 4 * wind;
        body.xRot += bend * Mth.DEG_TO_RAD;
        chest.xRot += arch * Mth.DEG_TO_RAD;
        body.yRot += (4 * Mth.sin(w) * stalk - twist * 0.35F) * -Mth.DEG_TO_RAD;
        chest.yRot += (-9 * Mth.sin(w) * stalk + twist * 0.65F) * Mth.DEG_TO_RAD;
        body.zRot += 3 * Mth.sin(w + 0.8F) * stalk * Mth.DEG_TO_RAD;

        for (int i = 0; i < 2; i++) {
            String n = i == 0 ? "r" : "l";
            float side = i == 0 ? 1 : -1;
            // ---- the paw in front
            float p = Mth.lerp(run, i == 0 ? 0.25F : 0.75F, i == 0 ? 0.50F : 0.62F);
            float[] f = paw(swing / STEP + p, run);
            float point = i == 0 ? alert : 0, free = i == 0 ? freeR : freeL;
            float wy = 21.6F - f[1] * walk - 9.5F * point, wz = -7.2F + f[0] * walk - 3.5F * fight * (1 - free) + 1.5F * fight - 5.5F * point;
            ModelPart arm = part("arm_" + n), fore = part("fore_" + n), hand = part("hand_" + n);
            arm.y -= 1.9F * stalk * Math.max(0, 1 - f[1] / 2) * (0.5F + 0.5F * Mth.cos(f[0] * 0.4F));     // the shoulder blade comes up over the standing leg
            float cos = Mth.cos(body.xRot), sin = Mth.sin(body.xRot), all = body.xRot + chest.xRot, c2 = Mth.cos(all), s2 = Mth.sin(all);
            float sy = body.y + chest.y * cos - chest.z * sin + arm.y * c2 - arm.z * s2, sz = body.z + chest.y * sin + chest.z * cos + arm.y * s2 + arm.z * c2;
            float[] a = reach(wy - sy, wz - sz, UPPER, LOWER, 1);
            float lean = (bend + arch) * Mth.DEG_TO_RAD, up = a[0] - 0.2966F, low = a[1] + 0.2640F;
            float flop = (0.9F * Math.min(1, f[1] / 3) * walk + 1.15F * point) * (1 - free);
            float sweep = i == 0 ? sweepR : sweepL;
            arm.xRot += Mth.lerp(free, up - lean, (-64 - 16 * Mth.sin(sweep * Mth.PI)) * Mth.DEG_TO_RAD);
            fore.xRot += Mth.lerp(free, low - up, (-46 + 40 * sweep) * Mth.DEG_TO_RAD);
            hand.xRot += Mth.lerp(free, -low + flop, (-8 + 46 * sweep) * Mth.DEG_TO_RAD);
            arm.yRot += side * free * (52 - 96 * sweep) * Mth.DEG_TO_RAD;
            arm.zRot += side * free * 16 * Mth.DEG_TO_RAD;
            part("palm_" + n).xRot -= free * 18 * Mth.DEG_TO_RAD;
            // ---- the paw behind
            p = Mth.lerp(run, i == 0 ? 0 : 0.5F, i == 0 ? 0 : 0.10F);
            f = paw(swing / STEP + p, run);
            ModelPart leg = part("leg_" + n);
            float hock = (0.55F * Math.min(1, f[1] / 3) + 0.03F * Math.max(0, f[0])) * walk + 0.12F * fight, hc = Mth.cos(hock), hs = Mth.sin(hock);
            wy = 22.4F - f[1] * walk - (3.8F * hc + 1.6F * hs);
            wz = 8.2F + f[0] * walk + (i == 0 ? 2.5F : -1) * fight - (3.8F * hs - 1.6F * hc);
            sy = body.y + leg.y * cos - leg.z * sin; sz = body.z + leg.y * sin + leg.z * cos;
            a = reach(wy - sy, wz - sz, THIGH, SHIN, -1);
            up = a[0] + 0.4049F; low = a[1] - 0.8652F;
            leg.xRot += up - bend * Mth.DEG_TO_RAD;
            part("shin_" + n).xRot += low - up;
            part("hock_" + n).xRot += hock - low;
            part("foot_" + n).xRot += -hock + 0.7F * Math.min(1, f[1] / 3) * walk;
            part("ear_" + n).xRot += (-22 * run - 26 * fight - 8 * stalk + 46 * alert) * Mth.DEG_TO_RAD + 0.05F * Mth.sin(t * 0.07F + i * 2);
        }

        // ---- the head stays level whatever the back does; "plus" lifts the neck and drops the nose
        float down = 46 * stalk + 30 * run + 34 * fight - 10 * alert - 12 * lunge, back = bend + arch;
        part("neck").xRot += (-down + back * 0.8F) * Mth.DEG_TO_RAD;
        part("skull").xRot += (-down * 0.86F + 10 * stalk - 6 * alert + 6 * wind - 16 * lunge) * Mth.DEG_TO_RAD + pitch * 0.5F + 0.04F * Mth.sin(t * 0.9F) * stalk;
        part("neck").yRot += -yaw * 0.5F + (7 * Mth.sin(t * 0.13F) * stalk + twist * 0.5F) * Mth.DEG_TO_RAD;
        part("skull").zRot += 0.16F * alert * Mth.sin(t * 0.10F);
        part("jaw").xRot += (-14 * (stalk + alert) * (1 - fight) + 26 * lunge + 10 * run + 8 * wind) * Mth.DEG_TO_RAD + 0.03F * breath;
        part("tail").xRot += (52 * stalk + 34 * run - 20 * alert + 18 * fight) * Mth.DEG_TO_RAD;
        part("tail").yRot += (14 * Mth.sin(w - 1) * stalk + 5 * Mth.sin(t * 0.11F) - twist) * Mth.DEG_TO_RAD;
        part("tail_b").yRot += (16 * Mth.sin(w - 2.2F) * stalk - twist * 0.6F) * Mth.DEG_TO_RAD;
        part("tail_c").yScale = 1 + 0.2F * Mth.sin(t * 0.5F);
        for (int i = 0; i < mane.length; i++) {                   // splinters that hang in the heat above its neck
            mane[i].y += 0.5F * Mth.sin(t * 0.08F + i * 1.7F) + down * 0.10F;
            mane[i].z -= down * 0.05F;
            mane[i].yRot += t * 0.03F * (i % 2 == 0 ? 1 : -1);
        }
    }

    /** Where a paw is in its round: pixels behind its place, and above the ground. It stands for most of the round, then swings through. */
    private static float[] paw(float round, float run) {
        float q = round - Mth.floor(round), stand = Mth.lerp(run, 0.64F, 0.42F), half = STEP * 2 * Mth.lerp(run, 0.64F, 0.60F);
        if (q < stand) return new float[]{half * (2 * q / stand - 1), 0};
        float k = (q - stand) / (1 - stand);
        return new float[]{half * (1 - 2 * smooth(k)), Mth.lerp(run, 3.2F, 4.5F) * Mth.sin(k * Mth.PI)};
    }

    /** Two bones from a joint to a point (down, back). Returns how each of them lies; the knee goes back for 1, forward for -1. */
    private static float[] reach(float y, float z, float a, float b, int knee) {
        float d = Mth.clamp((float) Math.sqrt(y * y + z * z), 4, a + b - 0.05F), to = (float) Math.atan2(z, y);
        float u = (float) Math.acos((a * a + d * d - b * b) / (2 * a * d)), v = (float) Math.acos((b * b + d * d - a * a) / (2 * b * d));
        return new float[]{to + knee * u, to - knee * v};
    }

    public static LayerDefinition createBodyLayer() {
        return LightHoundMesh.create();
    }
}
