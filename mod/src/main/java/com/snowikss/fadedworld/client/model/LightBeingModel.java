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

    /** Brings a hand (arm_, fore_, hand_ + side, made by limb() of tools/models/workers.py) to a place measured from its shoulder
     * in the frame of the torso; e: where the elbow points, f: where the fingers go, p: where the palm looks. The elbow stays a
     * plain hinge on the way, so the arm is never wrung, which adding angles part by part cannot promise. */
    protected final void bring(String side, float k, float x, float y, float z, float ex, float ey, float ez, float fx, float fy, float fz, float px, float py, float pz) {
        Arms.bring(part("arm_" + side), part("fore_" + side), part("hand_" + side), k, x, y, z, ex, ey, ez, fx, fy, fz, px, py, pz);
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
