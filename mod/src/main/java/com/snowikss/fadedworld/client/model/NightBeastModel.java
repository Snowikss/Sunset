package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.client.model.mesh.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/** The five beasts of the night side, tools/models/nightbeasts.py. Feet are set on the ground first, the legs bend to reach them. */
public class NightBeastModel<T extends Entity & NightBeast> extends LightBeingModel<T> {
    public enum Kind {
        SNAIL("dusk_snail"), HERON("dusk_heron"), TOAD("dusk_toad"), FOX("dusk_fox"), PUFF("dusk_puff");

        /** textures/entity/NAME.png, NAME_eyes.png (glow), NAME_burnt.png, NAME_burnt_eyes.png. */
        public final String texture;

        Kind(String texture) { this.texture = texture; }

        public LayerDefinition layer() {
            return switch (this) {
                case SNAIL -> DuskSnailMesh.create();
                case HERON -> DuskHeronMesh.create();
                case TOAD -> DuskToadMesh.create();
                case FOX -> DuskFoxMesh.create();
                case PUFF -> DuskPuffMesh.create();
            };
        }
    }

    private static final String[] SIDES = {"r", "l"};
    private final Kind kind;
    private final List<Leg> fore = new ArrayList<>(2), hind = new ArrayList<>(2);
    private float air;

    public NightBeastModel(ModelPart root, Kind kind) {
        super(root);
        this.kind = kind;
        switch (kind) {
            case SNAIL -> {
                know("body/shell/garden/tree/crown/hang0", "body/neck/head");
                for (int i = 0; i < 7; i++) know("body/seg" + i);
                for (int i = 0; i < 6; i++) know("body/shell/drape" + i);
                for (String s : SIDES) know("body/neck/head/stalk_" + s + "/stalk2_" + s, "body/neck/head/feel_" + s);
            }
            case HERON -> {
                know("body/rump", "body/neck0/neck1/neck2/neck3/head");
                for (int i = 0; i < 3; i++) know("body/neck0/neck1/neck2/neck3/head/crest" + i);
                for (int i = 0; i < 4; i++) know("body/plume" + i);
                for (int j = 0; j < 2; j++) {
                    String s = SIDES[j];
                    for (int i = 0; i < 4; i++) know("body/wing_" + s + "/quill_" + s + i);
                    know("body/hind_" + s + "0/hind_" + s + "1/hind_" + s + "f");
                    hind.add(new Leg(s, "hind_", 2, 1, null));
                }
            }
            case TOAD -> {
                know("body/head/jaw", "body/head/throat", "body/leaf");
                for (String s : SIDES) know("body/head/eye_" + s + "/lid_" + s, "body/fore_" + s + "0/fore_" + s + "1/fore_" + s + "f", "body/hind_" + s + "0/hind_" + s + "1/hind_" + s + "f");
            }
            case FOX -> {
                know("body/chest/neck/head/face", "body/tail0/tail1/tail2/tail3/tail4");
                for (int j = 0; j < 2; j++) {
                    String s = SIDES[j];
                    know("body/chest/neck/head/face/ear_" + s, "body/chest/fore_" + s + "0/fore_" + s + "1/fore_" + s + "f", "body/hind_" + s + "0/hind_" + s + "1/hind_" + s + "2/hind_" + s + "f");
                    fore.add(new Leg(s, "fore_", 2, 1, part("chest")));
                    hind.add(new Leg(s, "hind_", 3, -1, null));
                }
            }
            case PUFF -> {
                know("body/tuft", "body/tailf");
                for (String s : SIDES) know("body/wing_" + s, "body/hind_" + s);
            }
        }
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        super.prepareMobModel(e, limbSwing, limbAmount, partial);
        air = e.airAmount(partial);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        switch (kind) {
            case SNAIL -> snail(t, swing, amount, yaw, pitch);
            case HERON -> heron(t, swing, amount, yaw, pitch);
            case TOAD -> toad(t, swing, amount, yaw, pitch);
            case FOX -> fox(t, swing, amount, yaw, pitch);
            case PUFF -> puff(t, swing, amount, yaw, pitch);
        }
    }

    // ---- the fox: a light trot, a bound when it runs, a pounce with both paws
    private void fox(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.12F), run = smooth((amount - 0.5F) / 0.35F), calm = (1 - walk) * (1 - alert) * (strike > 0 ? 0 : 1);
        float step = Mth.lerp(run, 4.6F, 7), w = swing / step * Mth.TWO_PI, crouch = lift(), leap = hit(), fly = strike <= 0 ? 0 : bump(strike, 0.40F, 0.62F);
        ModelPart body = part("body"), chest = part("chest");
        float rock = Mth.sin(w - 0.9F) * run;
        body.y += 0.10F * Mth.sin(t * 0.13F) + 0.35F * Mth.cos(w * 2) * walk * (1 - run) - 1.3F * Math.max(0, Mth.sin(w + 0.6F)) * run + 2.4F * crouch + 1.3F * alert - 3.4F * fly;
        body.z += 2.2F * crouch - 3.2F * leap;
        body.xRot += (9 * rock - 5 * crouch + 4 * alert - 16 * fly) * Mth.DEG_TO_RAD;
        chest.xRot += (-13 * rock + 7 * crouch + 6 * alert) * Mth.DEG_TO_RAD;
        body.yRot += 3 * Mth.sin(w) * walk * (1 - run) * Mth.DEG_TO_RAD;
        chest.yRot -= 5 * Mth.sin(w) * walk * (1 - run) * Mth.DEG_TO_RAD;
        for (int i = 0; i < 2; i++) {
            float[] f = gait(swing / step + Mth.lerp(run, i * 0.5F, i * 0.14F), step, run, 2.6F), h = gait(swing / step + Mth.lerp(run, 0.5F - i * 0.5F, 0.52F + i * 0.10F), step, run, 2.4F);
            fore.get(i).to(-f[1] * walk - 6.5F * fly, f[0] * walk - 4.5F * leap - 2.5F * fly, 0.8F * Math.min(1, f[1] / 2) * walk + 0.5F * fly, 0);
            hind.get(i).to(-h[1] * walk - 1.6F * fly, h[0] * walk + 2.0F * fly, 0.5F * Math.min(1, h[1] / 2) * walk, 0.35F * Math.min(1, h[1] / 2) * walk + 0.5F * fly);
            float tick = Math.max(0, Mth.sin(t * 0.05F + i * 2.2F) - 0.9F) * 6 * Mth.sin(t * 1.2F);
            part("ear_" + SIDES[i]).xRot += (-38 * alert - 24 * run - 30 * crouch) * Mth.DEG_TO_RAD + tick * 0.5F;
            part("ear_" + SIDES[i]).zRot += (i == 0 ? -1 : 1) * 0.3F * alert;
        }
        float sniff = calm * smooth(Mth.sin(t * 0.021F) * 3 - 1.6F);                        // now and then it smells the ground
        part("neck").xRot += (-58 * sniff - 30 * alert - 24 * run - 22 * crouch - 16 * leap) * Mth.DEG_TO_RAD - (body.xRot + chest.xRot) * 0.6F;
        part("neck").yRot -= yaw * 0.4F;
        part("face").xRot += (34 * sniff + 6 * Mth.sin(t * 0.9F) * sniff - 14 * alert - 12 * run + 4 * crouch + 10 * leap) * Mth.DEG_TO_RAD + pitch * 0.5F;
        part("face").yRot += yaw * 0.5F + calm * (1 - sniff) * 0.35F * Mth.sin(t * 0.031F);
        part("face").zRot += calm * (1 - sniff) * 0.16F * Mth.sin(t * 0.017F + 1);
        for (int i = 0; i < 5; i++) {
            part("tail" + i).xRot += (5 * Mth.sin(t * 0.07F - i * 0.7F) * (1 - run) + 5 * Mth.sin(w - i * 0.6F) * walk * (1 - run) + 9 * Mth.sin(t * 0.25F - i * 0.5F) * crouch) * Mth.DEG_TO_RAD;
            part("tail" + i).zRot += ((i == 0 ? -16 : -11) * run - 9 * alert - 7 * fly + 5 * Mth.sin(w - i * 0.5F) * run + 1.6F * Mth.sin(t * 0.05F - i)) * Mth.DEG_TO_RAD;
        }
    }

    // ---- the heron: slow high steps, one leg drawn up when it rests, a stab with the whole neck
    private void heron(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.12F), step = 6.4F, w = swing / step * Mth.TWO_PI, back = lift(), stab = hit(), open = Math.max(alert, air), calm = (1 - walk) * (1 - open) * (strike > 0 ? 0 : 1);
        ModelPart body = part("body");
        float beat = Mth.sin(t * 0.55F);
        body.y += 0.5F * Mth.cos(w * 2) * walk + 0.10F * Mth.sin(t * 0.08F) + 1.4F * stab - 0.8F * beat * air;
        body.z += 1.0F * back - 1.6F * stab;
        body.xRot += (-6 * back + 14 * stab + 8 * alert * (1 - air) + 12 * air) * Mth.DEG_TO_RAD;
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1 : -1, up = i == 0 ? calm * smooth(Mth.sin(t * 0.012F) * 4 + 1) : 0;
            float[] f = gait(swing / step + i * 0.5F, step, 0, 4.6F);
            float raise = f[1] * walk * (1 - air) + 7.5F * up;
            hind.get(i).to(-raise, (f[0] * walk) * (1 - air) + 1.2F * up + 9 * air, 1.0F * Math.min(1, f[1] / 3) * walk + 1.1F * up + 1.2F * air, 0);
            part("wing_" + SIDES[i]).zRot += side * ((62 + 14 * Mth.sin(t * 0.3F)) * alert * (1 - air) + (86 + 46 * beat) * air + 3 * Mth.sin(t * 0.08F)) * Mth.DEG_TO_RAD;
            part("wing_" + SIDES[i]).xRot += 10 * open * Mth.DEG_TO_RAD;
            for (int j = 0; j < 4; j++) part("quill_" + SIDES[i] + j).xRot += (-13 * j * open + (1.5F * Mth.sin(t * 0.08F - j)) * (1 - open)) * Mth.DEG_TO_RAD;
        }
        // the neck: an S that closes before the stab and shoots straight; + lays a piece back, - forward
        float nod = 7 * Mth.sin(w * 2 - 0.8F) * walk;
        float[] fold = {26, -34, 30, -18}, shoot = {-18, -46, -34, -14}, threat = {16, -26, 12, -6}, flight = {24, -40, 26, -12};
        float all = 0;
        for (int i = 0; i < 4; i++) {
            float a = fold[i] * back + shoot[i] * stab + threat[i] * alert * (1 - back) * (1 - stab) + flight[i] * air + (i % 2 == 0 ? nod : -nod) + 2 * Mth.sin(t * 0.045F - i);
            all += a;
            part("neck" + i).xRot += a * Mth.DEG_TO_RAD;
            part("neck" + i).yRot -= yaw * 0.12F;
        }
        ModelPart head = part("head");
        head.xRot += (all + 18 * stab) * Mth.DEG_TO_RAD - body.xRot + pitch * 0.5F + calm * 0.10F * Mth.sin(t * 0.026F);
        head.yRot += yaw * 0.5F + calm * 0.45F * Mth.sin(t * 0.023F);
        for (int i = 0; i < 3; i++) part("crest" + i).xRot += (26 - 8 * i) * alert * Mth.DEG_TO_RAD + 0.05F * Mth.sin(t * 0.1F + i) - 0.1F * nod * Mth.DEG_TO_RAD;
        for (int i = 0; i < 4; i++) part("plume" + i).xRot += 0.07F * Mth.sin(t * 0.07F + i * 1.3F) - 0.12F * walk - body.xRot;
        part("rump").xRot += (-10 * alert + 14 * air) * Mth.DEG_TO_RAD;
    }

    // ---- the toad: sits and swells with light, goes by hops, strikes by falling on you
    private void toad(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.12F), q = swing / 5.2F - Mth.floor(swing / 5.2F);
        float gather = bump(q, -0.25F, 0.30F) * walk + lift(), air = Math.max(bump(q, 0.16F, 0.78F) * walk, strike <= 0 ? 0 : 1.5F * bump(strike, 0.38F, 0.62F)), land = Math.max(bump(q, 0.72F, 1.04F) * walk, 1.3F * shock());
        float swell = smooth(0.5F + 0.5F * Mth.sin(t * 0.11F)) * (1 - 0.7F * walk) + 0.9F * alert + 0.9F * lift();
        ModelPart body = part("body"), head = part("head");
        float fall = q > 0.45F || strike > 0.5F ? 1 : -1;
        body.y += 1.3F * gather - 7.5F * air + 1.1F * land - 0.25F * swell;
        body.xRot += (-16 * gather + 13 * air * fall + 5 * land - 6 * alert) * Mth.DEG_TO_RAD;
        for (int i = 0; i < 2; i++) {
            String s = SIDES[i];
            float side = i == 0 ? 1 : -1, blink = Math.max(0, 1 - Math.abs((t + 9 * i) % 97 - 4) / 3);
            float far = smooth(air * 1.3F);                                                            // the long legs trail behind in the air
            toward(part("hind_" + s + "0"), far, 66, side * -14, side * 24);
            toward(part("hind_" + s + "1"), far, 12, 0, 0);
            toward(part("hind_" + s + "f"), far, 10, 0, 0);
            part("fore_" + s + "0").xRot += (fall > 0 ? -44 : 30) * Math.min(1, air) * Mth.DEG_TO_RAD;
            part("fore_" + s + "0").y -= 1.2F * gather + 1.0F * land;
            part("lid_" + s).yScale = 0.25F + 0.75F * Math.max(blink, 0.5F * land);
            part("eye_" + s).y += 0.9F * blink + 0.7F * land;
        }
        head.xRot += (-6 * swell + 9 * gather + 8 * land) * Mth.DEG_TO_RAD - body.xRot * 0.5F + pitch * 0.4F;
        head.yRot += yaw * 0.35F;
        ModelPart throat = part("throat");
        throat.xScale = 1 + 0.28F * swell; throat.yScale = 1 + 0.45F * swell; throat.zScale = 1 + 0.28F * swell;
        throat.y -= 0.4F * swell;
        part("jaw").xRot += 16 * hit() * Mth.DEG_TO_RAD;
        part("leaf").xRot += (10 * air - 8 * land) * Mth.DEG_TO_RAD + 0.05F * Mth.sin(t * 0.06F);
    }

    // ---- the snail: waves run along its foot, the garden sways; it draws in its horns and then leans on you with the whole shell
    private void snail(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.10F), hide = Math.max(lift(), 0.55F * alert), ram = hit();
        for (int i = 0; i < 7; i++) {
            float v = Mth.sin(swing * 1.1F + i * 0.95F) * walk;
            part("seg" + i).yScale = 1 + 0.13F * v + 0.02F * Mth.sin(t * 0.06F + i);
            part("seg" + i).xScale = 1 - 0.05F * v + 0.06F * ram;
            part("seg" + i).z += 0.5F * v;
        }
        float shellAt = part("shell").xRot;
        ModelPart shell = part("shell"), neck = part("neck"), head = part("head");
        shell.xRot += (2.5F * Mth.sin(swing * 0.55F) * walk - 13 * lift() + 20 * ram) * Mth.DEG_TO_RAD;
        shell.zRot += (2.2F * Mth.sin(swing * 0.28F) * walk + 0.8F * Mth.sin(t * 0.03F)) * Mth.DEG_TO_RAD;
        shell.y += 0.3F * Mth.sin(t * 0.06F) - 1.5F * ram;
        shell.z += 2.2F * lift() - 5.5F * ram;
        neck.xRot += (-16 * hide - 20 * ram + 4 * Mth.sin(t * 0.05F) + 4 * Mth.sin(swing * 0.55F) * walk) * Mth.DEG_TO_RAD;
        neck.z += 5.0F * hide;
        neck.y += 1.6F * hide;
        neck.yRot -= yaw * 0.35F + 0.14F * Mth.sin(t * 0.021F) * (1 - hide);
        head.xRot += (-16 * hide - 20 * ram) * Mth.DEG_TO_RAD + pitch * 0.4F;
        head.yRot += yaw * 0.4F;
        for (int i = 0; i < 2; i++) {
            String s = SIDES[i];
            float side = i == 0 ? 1 : -1, in = Mth.clamp(hide * 1.1F + 0.5F * ram, 0, 0.8F);
            part("stalk_" + s).yScale = 1 - 0.45F * in; part("stalk2_" + s).yScale = 1 - 0.30F * in;
            part("stalk_" + s).xRot += 0.16F * Mth.sin(t * 0.043F + i * 1.9F) - 0.7F * in;
            part("stalk_" + s).zRot += side * 0.12F * Mth.sin(t * 0.037F + i);
            part("stalk2_" + s).xRot += 0.2F * Mth.sin(t * 0.06F + i * 2.3F);
            part("feel_" + s).xRot += 0.22F * Mth.sin(t * 0.12F + i * 1.5F);
        }
        part("tree").zRot -= shell.zRot * 0.8F - 0.03F * Mth.sin(t * 0.05F);
        part("tree").xRot -= shell.xRot * 0.35F + 0.04F * Mth.sin(t * 0.045F);
        part("hang0").xRot -= (shell.xRot - shellAt) * 0.9F - 0.10F * Mth.sin(t * 0.08F);
        part("hang0").zRot -= shell.zRot * 0.9F;
        for (int i = 0; i < 6; i++) part("drape" + i).xRot -= (shell.xRot - shellAt) * 0.9F - 0.05F * Mth.sin(t * 0.07F + i);
    }

    // ---- the round birds: hops on the ground, a whirr of wings in the air
    private void puff(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.12F) * (1 - air), hop = Math.abs(Mth.sin(swing * 1.25F)) * walk, calm = (1 - walk) * (1 - air) * (1 - alert) * (strike > 0 ? 0 : 1), peck = calm * smooth(Mth.sin(t * 0.045F) * 4 - 2.4F);
        ModelPart body = part("body");
        float soft = 0.03F * Mth.sin(t * 0.14F) + 0.10F * alert;
        body.y += -2.2F * hop - 0.6F * air * Mth.sin(t * 2.1F) + 0.8F * peck;
        body.yScale = 1 + 0.08F * hop + soft - 0.06F * (1 - hop) * walk; body.xScale = body.zScale = 1 - 0.04F * hop + soft;
        body.xRot += (38 * peck * (0.75F + 0.25F * Mth.sin(t * 1.1F)) - 8 * hop + 14 * air + 30 * hit() - 20 * lift()) * Mth.DEG_TO_RAD + pitch * 0.4F;
        body.z -= 2.5F * hit();
        body.yRot += yaw * 0.6F + calm * (1 - peck) * 0.3F * Mth.sin(t * 0.05F);
        body.zRot += calm * 0.14F * Mth.sin(t * 0.037F) + 0.12F * air * Mth.sin(t * 0.21F);
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1 : -1;
            part("wing_" + SIDES[i]).zRot += side * ((88 + 52 * Mth.sin(t * 2.1F)) * air + 26 * hop + (30 + 18 * Mth.sin(t * 1.6F)) * alert * (1 - air)) * Mth.DEG_TO_RAD;
            part("hind_" + SIDES[i]).xRot += (70 * air + 34 * hop) * Mth.DEG_TO_RAD - body.xRot * (1 - air) * 0.8F;
        }
        part("tuft").xRot += (26 * alert - 18 * air - 10 * hop) * Mth.DEG_TO_RAD + 0.08F * Mth.sin(t * 0.13F);
        part("tailf").xRot += (16 * hop - 14 * air + 10 * peck) * Mth.DEG_TO_RAD;
    }

    /** Turns a part from where it lies to these angles, each the short way round. */
    private static void toward(ModelPart p, float k, float x, float y, float z) {
        p.xRot += near(x * Mth.DEG_TO_RAD - p.xRot) * k;
        p.yRot += near(y * Mth.DEG_TO_RAD - p.yRot) * k;
        p.zRot += near(z * Mth.DEG_TO_RAD - p.zRot) * k;
    }

    private static float near(float a) { return a - Mth.TWO_PI * Mth.floor(a / Mth.TWO_PI + 0.5F); }

    /** 0 at both ends, 1 in the middle. */
    private static float bump(float v, float from, float to) {
        float k = (v - from) / (to - from);
        return k <= 0 || k >= 1 ? 0 : Mth.sin(k * Mth.PI);
    }

    /** Pixels behind its place and above the ground. One round covers step units of limbSwing, 4 pixels each. */
    private static float[] gait(float round, float step, float run, float high) {
        float q = round - Mth.floor(round), stand = Mth.lerp(run, 0.60F, 0.36F), half = step * 2 * stand;
        if (q < stand) return new float[]{half * (2 * q / stand - 1), 0};
        float k = (q - stand) / (1 - stand);
        return new float[]{half * (1 - 2 * smooth(k)), high * (1 + 0.4F * run) * Mth.sin(k * Mth.PI)};
    }

    /** A leg of two or three bones and a foot; what it is at rest is read from the model itself. */
    private final class Leg {
        private final ModelPart upper, lower, third, foot, chest;
        private final float a, b, c, upAt, lowAt, thirdAt, footY, footZ;
        private final int knee;

        Leg(String side, String name, int bones, int knee, ModelPart chest) {
            this.knee = knee;
            this.chest = chest;
            upper = part(name + side + "0");
            lower = part(name + side + "1");
            third = bones == 3 ? part(name + side + "2") : null;
            foot = part(name + side + "f");
            float[] r = turn(null, upper), one = {r[1] * lower.y, r[2] * lower.y};
            ModelPart end = third == null ? foot : third;
            r = turn(r, lower);
            float[] two = {r[1] * end.y, r[2] * end.y}, three = {0, 0};
            if (third != null) { r = turn(r, third); three = new float[]{r[1] * foot.y, r[2] * foot.y}; }
            a = len(one); b = len(two); c = len(three);
            upAt = (float) Math.atan2(one[1], one[0]);
            lowAt = (float) Math.atan2(two[1], two[0]);
            thirdAt = third == null ? 0 : (float) Math.atan2(three[1], three[0]);
            ModelPart body = part("body");
            footY = body.y + (chest == null ? 0 : chest.y) + upper.y + one[0] + two[0] + three[0];
            footZ = body.z + (chest == null ? 0 : chest.z) + upper.z + one[1] + two[1] + three[1];
        }

        /** dy, dz: how far the foot is from where it rests; flop turns the foot, hock the third bone. */
        void to(float dy, float dz, float flop, float hock) {
            ModelPart body = part("body");
            float cos = Mth.cos(body.xRot), sin = Mth.sin(body.xRot), all = body.xRot, y = body.y, z = body.z;
            if (chest != null) {
                y += chest.y * cos - chest.z * sin; z += chest.y * sin + chest.z * cos;
                all += chest.xRot; cos = Mth.cos(all); sin = Mth.sin(all);
            }
            y += upper.y * cos - upper.z * sin; z += upper.y * sin + upper.z * cos;
            float ty = footY + dy - c * Mth.cos(thirdAt + hock), tz = footZ + dz - c * Mth.sin(thirdAt + hock);
            float[] q = reach(ty - y, tz - z, a, b, knee);
            float up = q[0] - upAt, low = q[1] - lowAt;
            upper.xRot += up - all;
            lower.xRot += low - up;
            if (third != null) { third.xRot += hock - low; foot.xRot += flop - hock; }
            else foot.xRot += flop - low;
        }
    }

    /** The y axis of a part in the frame of the body, kept with the rest of the matrix: x y z of the axis, then the other two. */
    private static float[] turn(float[] m, ModelPart p) {
        float cx = Mth.cos(p.xRot), sx = Mth.sin(p.xRot), cy = Mth.cos(p.yRot), sy = Mth.sin(p.yRot), cz = Mth.cos(p.zRot), sz = Mth.sin(p.zRot);
        float[][] r = {{cz * sy * sx - sz * cx, sz * sy * sx + cz * cx, cy * sx}, {cz * cy, sz * cy, -sy}, {cz * sy * cx + sz * sx, sz * sy * cx - cz * sx, cy * cx}};
        float[] out = new float[9];
        for (int k = 0; k < 3; k++) for (int i = 0; i < 3; i++) out[k * 3 + i] = m == null ? r[k][i] : m[3 + i] * r[k][0] + m[i] * r[k][1] + m[6 + i] * r[k][2];
        return out;
    }

    private static float len(float[] v) { return (float) Math.sqrt(v[0] * v[0] + v[1] * v[1]); }
}
