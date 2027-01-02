package com.snowikss.fadedworld.client.model;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/** Common ground of the creatures of the Light: parts by name and poses written as text, mixed in by weight. */
public abstract class LightBeingModel<T extends Entity & LightBeing> extends HierarchicalModel<T> {
    protected final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    protected float strike, alert;

    protected LightBeingModel(ModelPart root) {
        this.root = root;
    }

    /** "torso/arm_r/fore_r": every part on the way becomes known by its own name. */
    protected final void know(String... paths) {
        for (String path : paths) {
            ModelPart p = root;
            for (String n : path.split("/")) parts.put(n, p = p.getChild(n));
        }
    }

    protected final ModelPart part(String name) {
        ModelPart p = parts.get(name);
        if (p == null) throw new IllegalArgumentException("Unknown part " + name);
        return p;
    }

    protected final ModelPart[] row(String parent, String name, int count) {
        ModelPart[] out = new ModelPart[count];
        for (int i = 0; i < count; i++) out[i] = part(parent).getChild(name + i);
        return out;
    }

    /** One line of a pose: degrees added to the rest pose, or a shift in pixels ("body + 0 2 0"). */
    protected record Turn(ModelPart part, boolean move, float x, float y, float z) {}

    protected final Turn[] pose(String text) {
        String[] lines = text.split(";");
        Turn[] out = new Turn[lines.length];
        for (int i = 0; i < lines.length; i++) {
            String[] q = lines[i].trim().split(" +");
            boolean move = q[1].equals("+");
            int k = move ? 2 : 1;
            out[i] = new Turn(part(q[0]), move, Float.parseFloat(q[k]), Float.parseFloat(q[k + 1]), Float.parseFloat(q[k + 2]));
        }
        return out;
    }

    protected static void add(Turn[] pose, float k) {
        if (k == 0) return;
        for (Turn t : pose) {
            if (t.move) {
                t.part.x += t.x * k;
                t.part.y += t.y * k;
                t.part.z += t.z * k;
            } else {
                t.part.xRot += t.x * k * Mth.DEG_TO_RAD;
                t.part.yRot += t.y * k * Mth.DEG_TO_RAD;
                t.part.zRot += t.z * k * Mth.DEG_TO_RAD;
            }
        }
    }

    protected static float[] turn(ModelPart p) {
        float a = Mth.cos(p.zRot), b = Mth.sin(p.zRot), c = Mth.cos(p.yRot), d = Mth.sin(p.yRot), e = Mth.cos(p.xRot), f = Mth.sin(p.xRot);
        return new float[]{a * c, a * d * f - b * e, a * d * e + b * f, b * c, b * d * f + a * e, b * d * e - a * f, -d, c * f, c * e};
    }

    protected static float[] times(float[] p, float[] q) {
        float[] o = new float[9];
        for (int i = 0; i < 9; i++) o[i] = p[i / 3 * 3] * q[i % 3] + p[i / 3 * 3 + 1] * q[i % 3 + 3] + p[i / 3 * 3 + 2] * q[i % 3 + 6];
        return o;
    }

    protected static void set(ModelPart p, float[] m) {
        p.xRot = (float) Math.atan2(m[7], m[8]); p.yRot = (float) Math.asin(Mth.clamp(-m[6], -1, 1)); p.zRot = (float) Math.atan2(m[3], m[0]);
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float[] unit(float[] a) {
        float d = Math.max(1e-5F, Mth.sqrt(dot(a, a)));
        return new float[]{a[0] / d, a[1] / d, a[2] / d};
    }

    private static float[] mix(float[] a, float x, float y, float z, float k) {
        return new float[]{a[0] + (x - a[0]) * k, a[1] + (y - a[1]) * k, a[2] + (z - a[2]) * k};
    }

    /** The frame of a bone: x its hinge, y along it. */
    private static float[] frame(float[] x, float[] y) {
        float[] z = cross(x, y);
        return new float[]{x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]};
    }

    private static float[] back(float[] m) {
        return new float[]{m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]};
    }

    private static float[] column(float[] m, int i) {
        return new float[]{m[i], m[i + 3], m[i + 6]};
    }

    /** Brings a hand (arm_, fore_, hand_ + side, made by limb() of tools/models/workers.py) to a place measured from its shoulder
     * in the frame of the torso; e: where the elbow points, f: where the fingers go, p: where the palm looks. The elbow stays a
     * plain hinge on the way, so the arm is never wrung, which adding angles part by part cannot promise. */
    protected final void bring(String side, float k, float x, float y, float z, float ex, float ey, float ez, float fx, float fy, float fz, float px, float py, float pz) {
        if (k <= 0) return;
        ModelPart arm = part("arm_" + side), fore = part("fore_" + side), hand = part("hand_" + side);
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

    protected static float smooth(float v) {
        float k = Mth.clamp(v, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** The lift before the blow. */
    protected final float lift() {
        return smooth(strike / 0.40F) * (1 - smooth((strike - 0.45F) / 0.09F));
    }

    /** The blow itself and the slow way back. */
    protected final float hit() {
        return smooth((strike - 0.45F) / 0.09F) * (1 - smooth((strike - 0.70F) / 0.30F));
    }

    /** 1 right after the hit, then it dies away: for things that shake. */
    protected final float shock() {
        return strike < 0.53F || strike >= 1 ? 0 : (float) Math.pow(1 - (strike - 0.53F) / 0.47F, 2);
    }

    protected static void flicker(ModelPart[] flames, float t) {
        for (int i = 0; i < flames.length; i++) {
            flames[i].yScale = 1 + 0.16F * Mth.sin(t * 0.45F + i * 2.1F) + 0.08F * Mth.sin(t * 0.83F + i);
            flames[i].zRot += 0.06F * Mth.sin(t * 0.31F + i * 1.3F);
        }
    }

    protected static void wave(ModelPart[] cloth, float t, float speed, float amount, float out) {
        for (int i = 0; i < cloth.length; i++) cloth[i].xRot += out + amount * Mth.sin(t * speed + i * 1.1F);
    }

    /** Two bones from a joint to a point (down, back). Returns how each of them lies; the knee goes back for 1, forward for -1. */
    protected static float[] reach(float y, float z, float a, float b, int knee) {
        float d = Mth.clamp((float) Math.sqrt(y * y + z * z), 4, a + b - 0.05F), to = (float) Math.atan2(z, y);
        float u = (float) Math.acos((a * a + d * d - b * b) / (2 * a * d)), v = (float) Math.acos((b * b + d * d - a * a) / (2 * b * d));
        return new float[]{to + knee * u, to - knee * v};
    }

    @Override
    public final ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        strike = e.strikeAmount(partial);
        alert = e.alertAmount(partial);
    }

    @Override
    public final void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        animate(age + e.getId() * 27, limbSwing, limbAmount, Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD);
    }

    protected abstract void animate(float t, float swing, float amount, float yaw, float pitch);
}
