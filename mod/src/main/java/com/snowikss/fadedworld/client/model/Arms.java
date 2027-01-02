package com.snowikss.fadedworld.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Arms built by limb() and palm() of tools/models/workers.py: the elbow is a plain hinge, a hand goes to a place and the elbow follows. */
final class Arms {
    static float[] turn(ModelPart p) {
        float a = Mth.cos(p.zRot), b = Mth.sin(p.zRot), c = Mth.cos(p.yRot), d = Mth.sin(p.yRot), e = Mth.cos(p.xRot), f = Mth.sin(p.xRot);
        return new float[]{a * c, a * d * f - b * e, a * d * e + b * f, b * c, b * d * f + a * e, b * d * e - a * f, -d, c * f, c * e};
    }

    static float[] times(float[] p, float[] q) {
        float[] o = new float[9];
        for (int i = 0; i < 9; i++) o[i] = p[i / 3 * 3] * q[i % 3] + p[i / 3 * 3 + 1] * q[i % 3 + 3] + p[i / 3 * 3 + 2] * q[i % 3 + 6];
        return o;
    }

    static void set(ModelPart p, float[] m) {
        p.xRot = (float) Math.atan2(m[7], m[8]); p.yRot = (float) Math.asin(Mth.clamp(-m[6], -1, 1)); p.zRot = (float) Math.atan2(m[3], m[0]);
    }

    static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static float[] unit(float[] a) {
        float d = Math.max(1e-5F, Mth.sqrt(dot(a, a)));
        return new float[]{a[0] / d, a[1] / d, a[2] / d};
    }

    static float[] mix(float[] a, float x, float y, float z, float k) {
        return new float[]{a[0] + (x - a[0]) * k, a[1] + (y - a[1]) * k, a[2] + (z - a[2]) * k};
    }

    /** The frame of a bone: x its hinge, y along it. */
    static float[] frame(float[] x, float[] y) {
        float[] z = cross(x, y);
        return new float[]{x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]};
    }

    static float[] back(float[] m) {
        return new float[]{m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]};
    }

    static float[] column(float[] m, int i) {
        return new float[]{m[i], m[i + 3], m[i + 6]};
    }

    /** See LightBeingModel.bring. */
    static void bring(ModelPart arm, ModelPart fore, ModelPart hand, float k, float x, float y, float z, float ex, float ey, float ez, float fx, float fy, float fz, float px, float py, float pz) {
        if (k <= 0) return;
        float a = fore.y, b = hand.y;
        float[] A = turn(arm), F = times(A, turn(fore)), H = times(F, turn(hand)), u = column(A, 1), f = column(F, 1), palm = column(H, 2);
        float[] wrist = mix(new float[]{u[0] * a + f[0] * b, u[1] * a + f[1] * b, u[2] * a + f[2] * b}, x, y, z, k), to = unit(wrist);
        float d = Mth.clamp(Mth.sqrt(dot(wrist, wrist)), Math.abs(a - b) + 0.5F, a + b - 0.05F);
        float[] hint = mix(unit(new float[]{u[0] - f[0], u[1] - f[1], u[2] - f[2]}), ex, ey, ez, k);
        float h = dot(hint, to), along = (a * a + d * d - b * b) / (2 * d), out = Mth.sqrt(Math.max(0, a * a - along * along));
        hint = unit(new float[]{hint[0] - to[0] * h, hint[1] - to[1] * h, hint[2] - to[2] * h});
        float[] up = new float[3], low = new float[3];
        for (int i = 0; i < 3; i++) { up[i] = (to[i] * along + hint[i] * out) / a; low[i] = (to[i] * d - up[i] * a) / b; }
        float[] hinge = unit(cross(low, up)), fingers = unit(mix(column(H, 1), fx, fy, fz, k)), rear = mix(palm, -px, -py, -pz, k);
        float[] A2 = frame(hinge, unit(up)), F2 = frame(hinge, unit(low)), H2 = frame(unit(cross(fingers, rear)), fingers);
        set(arm, A2); set(fore, times(back(A2), F2)); set(hand, times(back(F2), H2));
    }

    /** The hand closes round a handle at g (from the shoulder); d: where the handle goes on the side of the thumb, p: where the palm
     * looks, both roughly; e: the elbow. deep and long: from the wrist to the middle of the handle, as in palm(). */
    static void grip(boolean right, ModelPart arm, ModelPart fore, ModelPart hand, float k, float[] g, float[] d, float[] p, float[] e, float deep, float along) {
        d = unit(d); float q = dot(p, d); p = unit(new float[]{p[0] - d[0] * q, p[1] - d[1] * q, p[2] - d[2] * q});
        float[] f = right ? cross(p, d) : cross(d, p);
        bring(arm, fore, hand, k, g[0] - f[0] * along - p[0] * deep, g[1] - f[1] * along - p[1] * deep, g[2] - f[2] * along - p[2] * deep, e[0], e[1], e[2], f[0], f[1], f[2], p[0], p[1], p[2]);
    }

    private Arms() {}
}
