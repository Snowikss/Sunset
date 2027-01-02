package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.WarmlingMesh;
import com.snowikss.fadedworld.entity.Warmling;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** A knee-high creature: one body, eight hats and scarves. */
public class WarmlingModel extends HierarchicalModel<Warmling> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("warmling"), "main");
    private static final int KINDS = 8;
    private final ModelPart pot, helm, cuirass, plateR, plateL, ladle, sword, hammer, snack;
    private final ModelPart root, body, head, armR, armL, legR, legL;
    private static final float[][] WALK = new float[6][6];
    private final ModelPart[] moving;
    private final ModelPart[] hats = new ModelPart[KINDS], scarves = new ModelPart[KINDS];

    public WarmlingModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        armR = body.getChild("arm_r");
        armL = body.getChild("arm_l");
        legR = root.getChild("leg_r");
        legL = root.getChild("leg_l");
        moving = new ModelPart[]{body, head, armR, armL, legR, legL};
        pot = head.getChild("pot");
        helm = head.getChild("helm");
        cuirass = body.getChild("cuirass");
        plateR = armR.getChild("plate_r");
        plateL = armL.getChild("plate_l");
        ladle = armR.getChild("ladle");
        sword = armR.getChild("sword");
        hammer = armR.getChild("hammer");
        snack = armR.getChild("snack");
        for (int i = 0; i < KINDS; i++) {
            hats[i] = head.getChild("hat" + i);
            scarves[i] = body.getChild("scarf" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        return WarmlingMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Warmling e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        int kind = e.kind();
        for (int i = 0; i < KINDS; i++) hats[i].visible = scarves[i].visible = i == kind;
        float t = age + e.getId() * 17;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        head.zRot = Mth.sin(t * 0.045F) * 0.06F;
        walk(kind, limbSwing, limbAmount);
        armR.zRot += Mth.sin(t * 0.08F) * 0.05F;
        armL.zRot -= Mth.sin(t * 0.08F) * 0.05F;
        for (int i = 0; i < moving.length; i++) keep(moving[i], WALK[i]);
        switch (e.mood()) {
            case Warmling.SIT, Warmling.EAT -> {
                legR.xRot = legL.xRot = -1.45F;
                legR.y = legL.y = 22.6F;
                body.y += 1.8F;
                body.zRot = Mth.sin(t * 0.09F) * 0.1F;      // sways to the tune
                head.zRot = -body.zRot * 0.8F;
                armR.xRot = armL.xRot = -0.7F;
                if (e.mood() == Warmling.EAT) {
                    // a bite, then it chews with its whole head
                    float bite = Math.max(0, Mth.sin(t * 0.16F));
                    body.zRot = head.zRot = 0;
                    armR.xRot = -1.0F - bite * 1.25F;
                    armR.zRot = -bite * 0.55F;
                    head.xRot = 0.12F + bite * 0.12F;
                    if (bite == 0) head.y += Math.abs(Mth.sin(t * 0.7F)) * 0.45F;
                }
            }
            case Warmling.SORRY -> {
                // looks at its own feet, wrings its hands, sobs, digs the ground with one toe
                float sob = Math.max(0, Mth.sin(t * 0.11F)) * Math.abs(Mth.sin(t * 0.55F));
                head.xRot = 0.62F + sob * 0.1F;
                head.yRot = Mth.sin(t * 0.06F) * 0.18F;
                head.zRot = 0.14F;
                body.xRot = 0.14F;
                body.y += 0.5F - sob * 0.5F;
                armR.xRot = -0.95F + Mth.sin(t * 0.3F) * 0.12F;
                armL.xRot = -0.95F - Mth.sin(t * 0.3F) * 0.12F;
                armR.zRot = -0.62F;
                armL.zRot = 0.62F;
                legR.yRot = -0.25F;
                legL.yRot = 0.25F;
                legL.xRot = Math.max(0, Mth.sin(t * 0.14F)) * -0.35F;
            }
            case Warmling.WAIT -> {
                // on tiptoe before a big door, hands together, peeks to one side and then to the other
                float up = Math.max(0, Mth.sin(t * 0.13F));
                body.y -= up * 0.9F;
                head.xRot = -0.22F - up * 0.12F;
                head.yRot += Mth.sin(t * 0.065F) * 0.35F;
                head.zRot = Mth.sin(t * 0.065F) * 0.12F;
                armR.xRot = armL.xRot = -0.8F;
                armR.zRot = -0.55F + Mth.sin(t * 0.4F) * 0.05F;
                armL.zRot = 0.55F - Mth.sin(t * 0.4F) * 0.05F;
            }
            case Warmling.WONDER -> {
                // so big! hands go up to the cheeks, the head turns to take it all in
                float in = 0.5F + 0.5F * Mth.sin(t * 0.09F);
                head.xRot -= 0.25F + in * 0.12F;
                head.zRot = Mth.sin(t * 0.07F) * 0.2F;
                body.xRot = 0.1F + in * 0.08F;
                armR.xRot = armL.xRot = -1.5F - in * 0.35F;
                armR.zRot = -0.35F;
                armL.zRot = 0.35F;
            }
            case Warmling.PURR -> {
                // leans into the hand
                head.xRot = -0.18F + Mth.sin(t * 0.42F) * 0.06F;
                head.zRot = Mth.sin(t * 0.42F) * 0.2F;
                body.zRot = Mth.sin(t * 0.42F) * 0.08F;
                body.y += 0.6F;
                armR.zRot = 0.5F;
                armL.zRot = -0.5F;
            }
            case Warmling.COOK -> {
                body.xRot = 0.2F;
                head.xRot = 0.35F;
                armR.xRot = -1.25F + Mth.cos(t * 0.3F) * 0.25F;     // round and round in the pot
                armR.zRot = Mth.sin(t * 0.3F) * 0.4F;
                armL.xRot = -0.4F;
                body.zRot = Mth.sin(t * 0.3F) * 0.05F;
            }
            case Warmling.BUILD -> {
                float hit = (t * 0.0714F) % 1;                        // one blow in 14 ticks: slowly up, quickly down
                float up = hit < 0.7F ? hit / 0.7F : 1 - (hit - 0.7F) / 0.3F;
                armR.xRot = -0.7F - up * 1.7F;
                armL.xRot = -0.9F;
                body.xRot = 0.28F - up * 0.22F;
                head.xRot = 0.35F;
                body.y -= up * 0.5F;
            }
            case Warmling.TEND -> {
                body.xRot = 0.75F;
                head.xRot = 0.1F;
                armR.xRot = -1.3F + Mth.sin(t * 0.22F) * 0.35F;
                armL.xRot = -1.3F - Mth.sin(t * 0.22F) * 0.35F;
            }
            case Warmling.JOY -> {
                body.y -= Math.abs(Mth.sin(t * 0.35F)) * 3;
                legR.y -= Math.abs(Mth.sin(t * 0.35F)) * 3;
                legL.y -= Math.abs(Mth.sin(t * 0.35F)) * 3;
                armR.zRot = 2.4F + Mth.sin(t * 0.7F) * 0.35F;
                armL.zRot = -2.4F - Mth.sin(t * 0.7F) * 0.35F;
            }
            case Warmling.SULK -> {
                head.xRot = 0.45F;
                armR.xRot = armL.xRot = -0.9F;
                armR.zRot = -0.5F;
                armL.zRot = 0.5F;
            }
            case Warmling.POINT -> {
                head.xRot = -0.65F;
                armR.xRot = -2.5F + Mth.sin(t * 0.1F) * 0.08F;
            }
            default -> { }
        }
        // Whoever goes somewhere, goes: hands are not carried stiffly in front from what was done a moment ago. Joy may wave on the run.
        if (e.mood() != Warmling.JOY) {
            float going = ease(limbAmount, 0.02F, 0.14F);
            for (int i = 0; i < moving.length; i++) blend(moving[i], WALK[i], going);
        }
        // it copies somebody who crouches, or swings an empty hand
        if (e.isShiftKeyDown()) {
            body.y += 2.6F;
            body.xRot += 0.35F;
            head.xRot -= 0.2F;
            legR.z += 1;
            legL.z += 1;
        }
        if (attackTime > 0 && !e.isArmed()) {
            armR.xRot -= Mth.sin(attackTime * Mth.PI) * 1.9F;
            body.yRot -= Mth.sin(attackTime * Mth.TWO_PI) * 0.35F;
        }
        gear(e, e.armed(age - (int) age), t, limbAmount);
        hammer.visible = e.mood() == Warmling.BUILD;
        snack.visible = e.mood() == Warmling.EAT;
        if (e.mood() == Warmling.COOK) ladle.visible = true;
    }

    /**
     * Short legs, many small steps: every foot is lifted, the weight rolls over the other one, the head stays level and nods a little.
     * In a run it leans forward and the arms trail behind.
     */
    private void walk(int kind, float swing, float amount) {
        float amp = Math.min(1, amount * 2.6F), run = ease(amount, 0.55F, 0.95F);
        float step = swing * (2.0F - run * 0.2F), s = Mth.sin(step), c = Mth.cos(step);
        legR.xRot = c * (0.8F + run * 0.25F) * amp;
        legL.xRot = -c * (0.8F + run * 0.25F) * amp;
        legR.y -= Math.max(0, s) * 1.3F * amp;
        legL.y -= Math.max(0, -s) * 1.3F * amp;
        body.y -= Math.abs(s) * (kind == 4 ? 1.5F : 0.8F) * amp;
        body.zRot = s * 0.12F * amp * (1 - run * 0.4F);
        body.yRot = c * 0.12F * amp;
        body.xRot = amp * 0.05F + run * 0.2F;
        head.yRot -= body.yRot;
        head.zRot -= body.zRot * 0.75F;
        head.xRot += -body.xRot * 0.8F + Mth.cos(step * 2) * 0.05F * amp;
        armR.xRot = Mth.lerp(run, -c * 0.6F * amp, 0.95F + s * 0.18F);
        armL.xRot = Mth.lerp(run, c * 0.6F * amp, 0.95F - s * 0.18F);
        armR.zRot += amp * 0.22F + run * 0.2F + Math.abs(s) * 0.08F * amp;
        armL.zRot -= amp * 0.22F + run * 0.2F + Math.abs(s) * 0.08F * amp;
    }

    private static void keep(ModelPart p, float[] to) {
        to[0] = p.x;
        to[1] = p.y;
        to[2] = p.z;
        to[3] = p.xRot;
        to[4] = p.yRot;
        to[5] = p.zRot;
    }

    private static void blend(ModelPart p, float[] to, float k) {
        p.x = Mth.lerp(k, p.x, to[0]);
        p.y = Mth.lerp(k, p.y, to[1]);
        p.z = Mth.lerp(k, p.z, to[2]);
        p.xRot = Mth.lerp(k, p.xRot, to[3]);
        p.yRot = Mth.lerp(k, p.yRot, to[4]);
        p.zRot = Mth.lerp(k, p.zRot, to[5]);
    }

    /**
     * Getting ready for a fight, one thing after another. a = ticks since the alarm: a start, a rummage behind the back,
     * the helmet (over the ears, then straightened), the cuirass, the weapon with a flourish. Backwards when it is over.
     */
    private void gear(Warmling e, float a, float t, float walk) {
        boolean forged = e.gear() == Warmling.FORGED;
        ModelPart hat = hats[e.kind()], top = forged ? helm : pot, weapon = forged ? sword : ladle;
        pot.visible = helm.visible = ladle.visible = sword.visible = cuirass.visible = plateR.visible = plateL.visible = false;
        if (a <= 0) return;

        float start = bump(a, 0, 9);
        body.y -= start * 3.5F;
        legR.y -= start * 3.5F;
        legL.y -= start * 3.5F;
        head.xRot -= start * 0.35F;
        armR.zRot += start * 1.1F;
        armL.zRot -= start * 1.1F;

        float rummage = ease(a, 9, 14) * (1 - ease(a, 21, 25));
        body.xRot += rummage * 0.55F;
        head.xRot += rummage * 0.35F;
        head.yRot *= 1 - rummage;
        armR.xRot += rummage * (-0.7F + Mth.sin(a * 1.9F) * 0.45F);
        armL.xRot += rummage * (-0.7F - Mth.sin(a * 1.9F) * 0.45F);

        // the helmet comes up in both hands and drops
        float lift = ease(a, 21, 27) * (1 - ease(a, 34, 38));
        armR.xRot += lift * -2.75F;
        armL.xRot += lift * -2.75F;
        armR.x -= lift * 1.9F;
        armL.x += lift * 1.9F;
        armR.y -= lift * 1.5F;
        armL.y -= lift * 1.5F;
        if (a > 21) {
            float fall = ease(a, 30, 33);
            top.visible = true;
            float grow = ease(a, 21, 25);
            top.xScale = top.yScale = top.zScale = Math.max(0.01F, grow);
            top.y += (1 - fall * fall) * -5.5F + bump(a, 32, 40) * 1.6F;       // slides over the eyes
            top.zRot += bump(a, 32, 41) * 0.22F;
            hat.y += fall * (e.kind() == 0 ? -0.9F : 0);
            hat.visible = fall < 0.6F || e.kind() == 0;                         // the candle stays lit on top
            float squash = bump(a, 32, 37);
            head.yScale = 1 - squash * 0.16F;
            head.xScale = head.zScale = 1 + squash * 0.1F;
        }

        if (forged && a > 40) {
            float on = ease(a, 40, 46);
            cuirass.visible = plateR.visible = plateL.visible = true;
            float s = Math.max(0.01F, on * (1 + bump(a, 43, 49) * 0.25F));
            cuirass.xScale = cuirass.yScale = cuirass.zScale = s;
            plateR.xScale = plateR.yScale = plateR.zScale = plateL.xScale = plateL.yScale = plateL.zScale = s;
            body.yRot += (1 - on) * Mth.TWO_PI;                                  // spins into it
            head.yRot -= (1 - on) * Mth.TWO_PI;
            float hop = bump(a, 40, 47) * 2.2F;
            body.y -= hop;
            legR.y -= hop;
            legL.y -= hop;
        }

        // the weapon: from behind the back, a circle in the air, then on guard
        if (a > 48) {
            float reach = bump(a, 48, 56), circle = ease(a, 54, 64), guard = ease(a, 50, 60);
            weapon.visible = a > 51;
            armR.xRot += (1 - Math.min(1, walk * 2) * 0.7F) * guard * -1.15F - reach * 1.9F;
            armR.zRot += reach * 0.5F + Mth.sin(circle * Mth.TWO_PI) * 0.9F;
            weapon.xRot += circle * Mth.TWO_PI;
            armL.zRot -= guard * 0.35F;
            body.yRot += guard * 0.22F;
            head.yRot -= guard * 0.22F;
            body.y += Mth.sin(t * 0.3F) * 0.25F * guard;                          // cannot stand still
        }

        if (attackTime > 0) {
            float s = Mth.sin(Mth.sqrt(attackTime) * Mth.PI), wind = Mth.sin(attackTime * Mth.PI);
            armR.xRot += -1.5F * wind + 2.0F * s * attackTime;
            armR.zRot -= s * 0.5F;
            body.yRot -= Mth.sin(attackTime * Mth.TWO_PI) * 0.7F;
            body.xRot += s * 0.35F;
            body.y -= wind * 2;
            legR.y -= wind * 2;
            legL.y -= wind * 2;
        }
    }

    private static float ease(float a, float from, float to) {
        float k = Math.max(0, Math.min(1, (a - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    /** 0, up to 1 and back to 0 between two moments. */
    private static float bump(float a, float from, float to) {
        return a <= from || a >= to ? 0 : Mth.sin((a - from) / (to - from) * Mth.PI);
    }
}
