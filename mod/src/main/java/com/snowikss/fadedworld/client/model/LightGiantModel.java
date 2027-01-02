package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightGiantMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/** The Light when it stands up. Heavy: it starts every blow late and comes back slowly. To be drawn 1.65 times as large. */
public class LightGiantModel<T extends Entity & LightGiant> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_giant"), "main");
    public static final float SCALE = 1.65F, SKY_SCALE = 2.05F;           // on the ground and, in the third phase, in the sky
    private static final float LEGS = 1.16F, TALL = 4.4F, THIGH = 15.1F * LEGS, SHIN = 12.7F * LEGS;
    private static final float STRIDE = 12.5F, STEP = 16.6F;      // half a stride in pixels; the way of two steps as the game counts it, so that the feet do not slide
    private static final float HEAD = 0.88F;
    private static final float DEEP = 74;                         // pixels under the ground before it gets up
    private final Turn[] slamUp, slamDown, sweepBack, sweepOver, gather, burst, push, slump, call2, shoulder, smashUp, smashDown, swingBack, swingOver, hover, lanceUp, lanceOut, rayIn, rayOut;
    private final ModelPart[] sheets, cape, loose, spark, armour, pieces, rest, flames;
    private final ModelPart[] lances = new ModelPart[12], coverts = new ModelPart[12], tail = new ModelPart[7], gyres = new ModelPart[7];
    private int lostRight, lostLeft;
    private final ModelPart[][] cloth = new ModelPart[9][5];
    private final ModelPart[] hems = new ModelPart[13], fingers = new ModelPart[16], hoops;
    private final ModelPart[] high, low, side;                    // stones of the head: two belts that turn, and those that only drift
    private final Map<ModelPart, Float> late = new IdentityHashMap<>();
    private int move;
    private float rise, broken, phase, bare;

    public LightGiantModel(ModelPart root) {
        super(root);
        know("hips/loin", "torso/heart", "torso/neck/head/crown", "torso/neck/head/ball", "torso/neck/head/orbit0/orbit0_spin", "torso/neck/head/orbit1/orbit1_spin");
        for (String s : new String[]{"r", "l"}) know("torso/arm_" + s + "/fore_" + s + "/hand_" + s, "torso/breast_" + s, "torso/flank_" + s, "torso/rib_" + s, "torso/back_" + s, "torso/pad_" + s + "/horn_" + s,
            "leg_" + s + "/shin_" + s + "/foot_" + s, "hips/tasset_" + s, "torso/neck/head/brow_" + s, "torso/neck/head/temple_" + s, "torso/neck/head/cheek_r", "torso/neck/head/jaw_l", "torso/neck/head/top_" + s);
        for (int i = 0; i < 8; i++) know("torso/collar" + i, "torso/neck/head/back_plate" + i);
        sheets = row("hips", "sheet", 13);
        cape = row("torso", "cape", 9);
        loose = row("head", "loose", 6);
        spark = row("head", "spark", 6);
        know("torso/arm_r/fore_r/hand_r/hammer");
        String[] parts = {"haft_a", "haft_b", "core", "band_a", "band_b", "face_a", "face_b", "cheek_a", "cheek_b", "rib_ha", "rib_hb", "thorn"};
        pieces = new ModelPart[parts.length];
        for (int i = 0; i < parts.length; i++) pieces[i] = part("hammer").getChild(parts[i]);
        // in the order in which they fall
        String[] fall = {"horn_r", "pad_l", "brow_l", "flank_l", "collar3", "breast_l", "tasset_r", "top_r", "rib_r", "collar0", "horn_l", "cheek_r", "back_plate1", "collar5", "back_r", "temple_l", "back_plate4", "flank_r"};
        armour = new ModelPart[fall.length];
        for (int i = 0; i < fall.length; i++) armour[i] = part(fall[i]);
        for (int i = 0; i < 9; i++) for (int j = 0; j < 5; j++) cloth[i][j] = j == 0 ? cape[i] : cloth[i][j - 1].getChild(j < 4 ? "cape" + i + "_" + j : "cape_hem" + i);
        for (int i = 0; i < 13; i++) hems[i] = sheets[i].getChild("sheet_hem" + i);
        for (int i = 0; i < 4; i++) for (int k = 0; k < 2; k++) { String n = "finger_" + (k == 0 ? "r" : "l") + i; fingers[i + 4 * k] = find(root, n); fingers[8 + i + 4 * k] = find(root, n + "b"); }
        high = all("top_r top_l back_plate3 back_plate4 back_plate7"); low = all("cheek_r cheek_r2 jaw_l jaw_l2 back_plate5 back_plate6"); side = all("temple_r temple_l back_plate0 back_plate1 back_plate2");
        hoops = all("hoop0 hoop1 hoop3 hoop4 hoop5 hoop6 hoop7 hoop8 hoop9 hoop11");
        String[] chain = {"torso", "neck", "head", "arm_r", "arm_l", "fore_r", "fore_l", "hand_r"};
        float[] delay = {-0.030F, 0.01F, 0.03F, 0, 0.012F, 0.022F, 0.034F, 0.036F};
        for (int i = 0; i < chain.length; i++) late.put(part(chain[i]), delay[i]);
        slamUp = pose("torso -15 0 0; neck -6 0 0; head -6 0 0; arm_r -138 0 -7; fore_r -24 0 12; arm_l -138 0 7; fore_l -24 0 -12");
        slamDown = pose("torso 44 0 0; neck -20 0 0; head -14 0 0; arm_r -74 0 9; fore_r -12 0 0; arm_l -74 0 -9; fore_l -12 0 0");
        sweepBack = pose("torso 6 -34 0; neck 0 22 0; head 4 8 0; arm_r -24 -20 82; fore_r -34 0 -10; arm_l -30 0 -8; fore_l -50 0 0");
        sweepOver = pose("torso 26 38 0; neck -10 -24 0; head -6 -8 0; arm_r -66 -52 24; fore_r -14 0 0; arm_l 26 0 -22; fore_l -24 0 0");
        gather = pose("torso 10 0 0; neck 8 0 0; head 12 0 0; arm_r -46 30 20; fore_r -62 0 -26; arm_l -46 -30 -20; fore_l -62 0 26");
        burst = pose("torso -16 0 0; neck -12 0 0; head -16 0 0; arm_r 14 0 66; fore_r -20 0 0; arm_l 14 0 -66; fore_l -20 0 0");
        String[] last = ("shell0 shell1 shell2 shell3 shell4 shell5 shell6 shell7 shell8 shell9 glove_r glove_l foot_r foot_l loin tasset_l spine0 spine1 spine2 spine3 spine4 pad_r breast_r rib_l back_l "
            + "collar1 collar2 collar4 collar6 collar7 brow_r temple_r cheek_r2 jaw_l jaw_l2 top_l back_plate0 back_plate2 back_plate3 back_plate5 back_plate6 back_plate7 fin_r fin_l").split(" ");
        rest = new ModelPart[last.length + sheets.length + cape.length];
        for (int i = 0; i < last.length; i++) rest[i] = find(root, last[i]);
        System.arraycopy(sheets, 0, rest, last.length, sheets.length);
        System.arraycopy(cape, 0, rest, last.length + sheets.length, cape.length);
        know("torso/mantle", "skirt", "torso/wing_r", "torso/wing_l", "torso/arm_r/brawn_r", "torso/arm_l/brawn_l", "torso/arm_r/fore_r/brace_r", "torso/arm_l/fore_l/brace_l", "torso/arm_r/fore_r/hand_r/rays_r", "torso/arm_l/fore_l/hand_l/rays_l");
        flames = new ModelPart[6];
        for (int i = 0; i < 6; i++) flames[i] = find(root, "flame" + i);
        for (int i = 0; i < 12; i++) { lances[i] = find(root, "lance" + i); coverts[i] = find(root, "covert" + i); }
        for (int i = 0; i < 7; i++) { tail[i] = find(root, "tail" + i); gyres[i] = find(root, "gyre" + i); }
        hover = pose("torso 9 0 0; neck 2 0 0; head 4 0 0; arm_r -14 0 34; fore_r -34 0 -8; arm_l -14 0 -34; fore_l -34 0 8");
        lanceUp = pose("torso -12 0 0; neck -6 0 0; head -8 0 0; arm_r -12 0 88; fore_r -10 0 22; arm_l -12 0 -88; fore_l -10 0 -22");
        lanceOut = pose("torso 20 0 0; neck -10 0 0; head -4 0 0; arm_r -84 18 0; fore_r 4 0 0; arm_l -84 -18 0; fore_l 4 0 0");
        rayIn = pose("torso 14 0 0; neck 6 0 0; head 10 0 0; arm_r -52 42 0; fore_r -66 0 -20; arm_l -52 -42 0; fore_l -66 0 20");
        rayOut = pose("torso -10 0 0; neck 8 0 0; head 4 0 0; arm_r 22 0 34; fore_r -8 0 0; arm_l 22 0 -34; fore_l -8 0 0");
        slump = pose("torso 40 0 4; neck 14 0 0; head 16 0 -6; arm_r -34 0 6; fore_r -12 0 0; arm_l -40 0 -4; fore_l -16 0 0");
        call2 = pose("torso -12 12 0; neck -8 -6 0; head -12 -6 0; arm_r -158 0 -16; fore_r -8 0 0; hand_r 84 0 0; arm_l 12 0 -34; fore_l -34 0 0");
        shoulder = pose("torso 9 -7 0; neck -3 5 0; head -2 2 0; arm_r -12 0 20; fore_r -62 0 -4; hand_r -6 26 0; arm_l -8 0 -12; fore_l -44 0 0");
        smashUp = pose("torso -18 -12 0; neck -2 8 0; head -6 4 0; arm_r -146 0 -4; fore_r -22 0 0; hand_r -4 0 0; arm_l -58 0 -16; fore_l -40 0 0");
        smashDown = pose("torso 42 -14 0; neck -18 -6 0; head -14 -4 0; arm_r -78 -12 2; fore_r -6 0 0; hand_r 54 0 0; arm_l 24 0 -38; fore_l -30 0 0");
        swingBack = pose("torso 4 48 0; neck 0 -30 0; head 2 -14 0; arm_r -14 -22 74; fore_r -18 0 0; hand_r 62 0 0; arm_l -52 0 -4; fore_l -58 0 0");
        swingOver = pose("torso 20 -56 0; neck -8 36 0; head -4 14 0; arm_r -74 -34 20; fore_r -4 0 0; hand_r 72 0 0; arm_l 30 0 -34; fore_l -26 0 0");
        push = pose("torso 30 0 0; neck -14 0 0; head -6 0 0; arm_r -92 0 16; fore_r -30 0 0; arm_l -92 0 -16; fore_l -30 0 0");
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        super.prepareMobModel(e, limbSwing, limbAmount, partial);
        move = e.move();
        lostRight = e.feathersLost(true); lostLeft = e.feathersLost(false);
        rise = e.riseAmount(partial);
        phase = Math.min(1, e.phaseAmount(partial));
        bare = Mth.clamp(e.phaseAmount(partial) - 1, 0, 1);
        broken = Math.max(e.brokenAmount(partial), smooth(phase / 0.30F));
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.10F), q0 = swing / STEP, w = q0 * Mth.TWO_PI, breath = Mth.sin(t * 0.07F);
        float p2 = q0 * 2; p2 -= Mth.floor(p2);                     // from one footfall to the next
        float load = smooth(p2 / 0.22F) * (1 - smooth((p2 - 0.22F) / 0.78F)), jolt = walk * (float) Math.exp(-p2 * 8) * Mth.sin(p2 * 34);
        float up = lift(), down = hit(), shock = shock() * (move == LightGiant.GATHER ? 0 : 1);
        float slam = move == LightGiant.SLAM ? 1 : 0, sweep = move == LightGiant.SWEEP ? 1 : 0, call = move == LightGiant.GATHER ? 1 : 0;
        float smash = move == LightGiant.SMASH ? 1 : 0, swingM = move == LightGiant.SWING ? 1 : 0;
        float fall = smooth(phase / 0.20F) * (1 - smooth((phase - 0.36F) / 0.14F)), reachUp = smooth((phase - 0.38F) / 0.14F) * (1 - smooth((phase - 0.82F) / 0.16F)), ready = smooth((phase - 0.82F) / 0.18F) * (1 - smooth((bare - 0.05F) / 0.2F));
        float crouch = smooth(bare / 0.18F) * (1 - smooth((bare - 0.26F) / 0.10F)), open = smooth((bare - 0.28F) / 0.08F) * (1 - smooth((bare - 0.55F) / 0.3F)), light = smooth((bare - 0.45F) / 0.45F);
        float spears = move == LightGiant.LANCES ? 1 : 0, ray = move == LightGiant.RAY ? 1 : 0;
        float under = 1 - smooth(rise), lean = smooth(rise * 5) * (1 - smooth((rise - 0.55F) / 0.45F));
        float drop = DEEP * under + down * (13 * slam + 6 * sweep + 12 * smash + 7 * swingM) + 15 * fall + 2.5F * ready * (1 - up) - 1.5F * reachUp + 9 * crouch - light * (11 + 1.6F * Mth.sin(t * 0.09F)) + up * call * 4 + 0.5F * breath + walk * (3.4F + 2.8F * load) + 9 * lean * (1 - under);
        float ahead = -down * (6 * slam + 2 * sweep + 7 * smash + 4 * swingM) + 2.5F * up;
        ModelPart hips = part("hips"), torso = part("torso");
        hips.y += drop - TALL; torso.y += drop - TALL; hips.z += ahead; torso.z += ahead;
        part("skirt").y += drop - TALL; part("skirt").z += ahead;
        // ---- the weight goes over the foot that stands; the shoulders turn against the hips, the head stays on its target
        float still = (1 - walk) * (1 - up) * (1 - down) * smooth(rise), over = -2.4F * Mth.sin(w - 0.25F) * walk + 1.3F * Mth.sin(t * 0.031F) * still, turn = Mth.cos(w - 0.2F) * walk;
        hips.x += over; torso.x += over; part("skirt").x += over;
        hips.zRot += 0.055F * Mth.sin(w) * walk; torso.zRot += -0.03F * Mth.sin(w - 0.5F) * walk + 0.018F * Mth.sin(t * 0.031F - 0.6F) * still;
        hips.yRot -= 0.11F * turn; torso.yRot += 0.19F * turn + 0.05F * Mth.sin(t * 0.023F) * still;
        float stoop = walk * (0.10F + 0.06F * smooth((p2 - 0.06F) / 0.22F) * (1 - smooth((p2 - 0.3F) / 0.7F))) + 0.022F * breath;
        torso.xRot += stoop;
        part("neck").yRot += yaw * 0.6F - 0.17F * turn; part("neck").xRot -= stoop * 0.5F;
        part("head").xRot += pitch * 0.7F - stoop * 0.35F + 0.05F * jolt + 0.03F * Mth.sin(t * 0.07F - 0.9F);
        part("head").yRot += 0.16F * smooth(Mth.sin(t * 0.021F) * 1.6F + 0.5F) * still - 0.08F * still; part("head").zRot += 0.03F * Mth.sin(w - 0.9F) * walk;
        ModelPart skull = part("head"); skull.xScale = skull.yScale = skull.zScale = HEAD;
        for (int i = 0; i < 2; i++) {
            String n = i == 0 ? "r" : "l";
            float side = i == 0 ? 1 : -1;
            // ---- a step: torn off the ground, carried low, put down with all the weight
            float q = q0 + i * 0.5F; q -= Mth.floor(q);
            float fz, fy, toe;
            if (q < 0.62F) {
                float heel = smooth((q - 0.46F) / 0.16F);
                fz = STRIDE * (2 * q / 0.62F - 1); fy = 2.4F * heel; toe = -0.30F * (1 - smooth(q / 0.07F)) + 0.42F * heel;
            } else {
                float k = (q - 0.62F) / 0.38F;
                fz = STRIDE * (1 - 2 * smooth(k / 0.9F)); fy = 2.4F * (1 - smooth(k / 0.3F)) + 6.5F * smooth(k / 0.5F) * (1 - smooth((k - 0.66F) / 0.34F)); toe = 0.42F * (1 - smooth(k / 0.45F)) - 0.30F * smooth((k - 0.5F) / 0.4F);
            }
            ModelPart leg = part("leg_" + n), foot = part("foot_" + n);
            leg.xScale = leg.yScale = leg.zScale = LEGS;
            leg.y += drop - TALL; leg.z += ahead; leg.x += over;
            float stand = (i == 0 ? 5 : -5) * (down * (slam + sweep + 1.3F * smash + 1.5F * swingM) + 0.5F * lean + 0.9F * fall + (0.45F * ready + 0.25F * still) * (1 - walk));
            float[] a = reach(20.0F + DEEP * under - light * 11 - fy * walk - leg.y, 0.5F + fz * walk + stand - leg.z, THIGH, SHIN, -1);
            float u = a[0] + 0.0997F, l = a[1] - 0.1588F, lay = (float) Math.atan2(over, 31);
            leg.xRot += u; part("shin_" + n).xRot += l - u; foot.xRot += -l + toe * walk;
            leg.zRot += side * 0.14F * down * (slam + sweep) + lay; foot.zRot -= lay;
            // ---- arms: the shoulder goes first, the elbow is dragged after it
            float free = i == 0 ? 1 - 0.75F * ready : 1;
            part("arm_" + n).xRot += side * 0.34F * Mth.cos(w - 0.55F) * walk * free + 0.035F * Mth.sin(t * 0.07F - 0.5F);
            part("fore_" + n).xRot -= (0.24F - side * 0.16F * Mth.cos(w - 1.25F)) * walk * free + 0.05F * Mth.sin(t * 0.07F - 1.1F) + 0.05F;
            part("arm_" + n).zRot += side * (0.07F + 0.02F * breath + 0.05F * walk * load);
            part("arm_" + n).y -= 0.5F * breath - 0.9F * walk * load;
            // ---- no plate is nailed on: each one hangs by itself and answers a little later than the last
            ModelPart pad = part("pad_" + n), chest = part("breast_" + n), flank = part("flank_" + n), rib = part("rib_" + n), back = part("back_" + n), tasset = part("tasset_" + n);
            pad.y += -1.1F * Mth.sin(t * 0.07F - 0.3F) + 1.6F * jolt - 1.4F * walk * load + shock * Mth.sin(t * 2.1F + i) * 0.5F;
            pad.zRot += side * (0.05F * Mth.sin(t * 0.05F + i) + 0.10F * jolt); pad.xRot += 0.35F * part("arm_" + n).xRot * walk;
            chest.z -= 0.55F + 0.6F * Mth.sin(t * 0.07F - 0.2F) + 2.5F * up * call; chest.yRot -= side * (0.05F * breath + 0.62F * (up * call + down * call * 0.7F));      // it has to open its armour for that
            flank.x -= side * (0.5F + 0.6F * Mth.sin(t * 0.07F - 0.7F)); flank.y += 0.9F * jolt;
            rib.z -= 0.4F + 0.5F * Mth.sin(t * 0.09F + i * 2); rib.zRot += side * 0.06F * Mth.sin(t * 0.06F + i);
            back.z += 0.5F + 0.6F * Mth.sin(t * 0.07F - 1); back.y += 0.8F * jolt;
            tasset.xRot += -0.05F + 0.05F * Mth.sin(t * 0.06F + i) + Math.min(0, leg.xRot) * 0.55F;
        }
        for (int i = 0; i < 8; i++) {                               // and the fingers never rest
            float a = (i < 4 ? -1 : 1) * (0.10F * Mth.sin(t * 0.06F + i * 0.7F) + 0.22F * up) * (i < 4 ? 1 - Math.max(ready, reachUp) : 1);
            fingers[i].zRot += a; fingers[8 + i].zRot += a * 1.3F;
        }
        late(slamUp, false, slam); late(slamDown, true, slam);
        late(sweepBack, false, sweep); late(sweepOver, true, sweep);
        late(gather, false, call); late(burst, true, call);
        add(push, lean);
        add(slump, fall); add(call2, reachUp); add(shoulder, ready * (1 - up * (smash + swingM)) * (1 - down * (smash + swingM)));
        late(smashUp, false, smash); late(smashDown, true, smash);
        late(swingBack, false, swingM); late(swingOver, true, swingM);
        add(slump, crouch * 0.6F); add(burst, open);
        float held = light * (1 - up * (spears + ray)) * (1 - down * (spears + ray));
        add(hover, held); late(lanceUp, false, spears); late(lanceOut, true, spears); late(rayIn, false, ray); late(rayOut, true, ray);
        hammer(t);
        // ---- up there the wind always blows: gusts run down the cape and across it
        float gust = 0.5F + 0.35F * Mth.sin(t * 0.045F) + 0.15F * Mth.sin(t * 0.117F + 1), bow = Math.max(0, torso.xRot - 0.1F);
        for (int i = 0; i < 9; i++) for (int j = 0; j < 5; j++) {
            float run = t * 0.19F - j * 1.05F + i * 0.42F, far = 0.35F + 0.2F * j;
            ModelPart c = cloth[i][j];
            c.xRot += (0.055F + 0.05F * gust) * (j < 3 ? 1 : 0.4F) + (0.07F + 0.10F * gust) * far * Mth.sin(run) + walk * (0.035F + 0.03F * Mth.sin(w * 2 - 0.8F - j * 0.6F)) + jolt * 0.03F
                - (j > 1 ? 0.14F * bow : 0) + down * (slam + smash + sweep + swingM) * 0.09F * (j + 1) * 0.4F + (up * call * 0.06F + 0.22F * down * call);
            c.zRot -= (0.030F + 0.045F * gust) * (j == 0 ? 0.6F : 1) + 0.02F * Mth.sin(run * 0.6F) + 0.25F * (torso.yRot) * (j > 0 ? 0.3F : 0);
        }
        for (int i = 0; i < sheets.length; i++) {
            float run = t * 0.15F + i * 0.55F, out = 0.22F * (down * (slam + sweep + smash + swingM) + lean) + 0.35F * down * call;
            sheets[i].xRot += (0.04F + 0.04F * gust) * Mth.sin(run) + walk * 0.07F * Mth.sin(w * 2 + i * 0.5F) + out;
            hems[i].xRot += (0.08F + 0.12F * gust) * Mth.sin(run - 1.1F) + 0.05F * gust + walk * 0.08F * Mth.sin(w * 2 - 1 + i * 0.5F) + 0.6F * out;
            hems[i].zRot -= 0.05F + 0.07F * gust;
        }
        part("loin").xRot += Math.min(0, Math.min(part("leg_r").xRot, part("leg_l").xRot)) * 0.45F + 0.05F * Mth.sin(t * 0.12F);
        for (int i = 0; i < 8; i++) { ModelPart c = part("collar" + i); c.yRot += t * 0.012F; c.y += 0.6F * Mth.sin(t * 0.06F + i * 1.9F) + jolt; }
        // ---- what floats around the head
        float fever = 1 + 4 * up * (call + ray) + 1.5F * broken, pull = up * (call + ray), blow = Math.max(down * (call + ray), open);
        part("orbit0_spin").yRot += t * 0.05F + pull * pull * 5; part("orbit1_spin").yRot -= t * 0.04F + pull * pull * 5;
        part("orbit0").xRot += 0.05F * Mth.sin(t * 0.05F); part("orbit1").zRot += 0.08F * Mth.sin(t * 0.04F);
        part("orbit0").xScale = part("orbit0").zScale = part("orbit1").xScale = part("orbit1").zScale = 1 - 0.22F * pull + 0.55F * blow + 0.35F * light;
        part("crown").y += 0.4F * Mth.sin(t * 0.08F) - 2.5F * blow + 1.5F * shock;
        part("crown").zRot += 0.02F * Mth.sin(t * 0.05F) + 0.10F * broken + 0.10F * ready; part("crown").y += 2.5F * ready;
        float beat = 1 + 0.05F * Mth.sin(t * 0.22F * fever + phase * 9) + 0.35F * pull + 0.2F * blow;
        part("heart").xScale = part("heart").yScale = beat; part("heart").z -= 1.5F * pull;
        float ball = 1 + 0.012F * Mth.sin(t * 0.15F * fever) + 0.05F * blow;
        part("ball").xScale = part("ball").yScale = part("ball").zScale = ball;
        // ---- the stones of the head go round it like the rings of a lock: the upper belt one way, the lower one against it, never over the eyes
        float spin = 2.6F * pull * pull + 1.2F * blow;
        belt(high, t, 0.034F, spin, -0.14F, pull, blow); belt(low, t, -0.027F, -spin, 0.10F, pull, blow);
        for (int i = 0; i < side.length; i++) {
            ModelPart p = side[i], stone = child(p);
            p.yRot += (i < 2 ? 0.16F : 0.34F) * Mth.sin(t * 0.027F + i * 1.7F) * (i < 2 ? Math.signum(p.yRot) * 0.6F : 1); p.xRot += 0.10F * Mth.sin(t * 0.033F + i * 2.3F);
            stone.z -= 0.5F + 0.7F * Mth.sin(t * 0.05F + i * 2) + 2.5F * blow; stone.zRot += notch(t * 0.018F + i * 0.37F) * Mth.HALF_PI;
        }
        part("brow_r").xRot += 0.05F * Mth.sin(t * 0.04F) + 0.10F * up; part("brow_l").xRot += 0.05F * Mth.sin(t * 0.04F + 1) + 0.10F * up;
        for (ModelPart h : hoops) h.yRot -= t * 0.011F + spin * 0.5F;
        for (int i = 0; i < loose.length; i++) {
            float way = i % 2 == 0 ? 1 : -1;
            loose[i].yRot += way * (t * (0.022F + 0.005F * i) + spin); loose[i].xRot += 0.16F * Mth.sin(t * 0.037F + i * 1.1F);
            loose[i].xRot += (i == 2 || i == 5 ? 0.45F : -0.75F) * smooth((Mth.cos(loose[i].yRot) - 0.45F) / 0.35F);       // round the eyes, not over them
            ModelPart stone = child(loose[i]); stone.xRot += t * 0.05F * way; stone.zRot += t * 0.037F;
            spark[i].yRot -= way * t * 0.045F; spark[i].xRot += 0.3F * Mth.sin(t * 0.05F + i);
            loose[i].xScale = loose[i].yScale = loose[i].zScale = 1 - 0.14F * pull + 0.45F * blow;
        }
        // ---- pieces of armour come off one after another
        for (int i = 0; i < armour.length; i++) {
            float k = Mth.clamp(broken * (armour.length + 5) / 5 - i / 5F, 0, 1);
            ModelPart p = armour[i];
            p.visible = k < 1;
            if (k <= 0 || k >= 1) continue;
            float away = Math.signum(p.x) * 9 * k;
            p.x += away; p.y += 34 * k * k - 12 * k; p.z -= 7 * k * (i % 3 - 0.6F);
            p.xRot += 2.6F * k * (i % 2 == 0 ? 1 : -1); p.zRot += 1.8F * k;
            p.xScale = p.yScale = p.zScale = 1 - 0.75F * k * k * k;
        }
        undress(t, up * spears, spears * smooth((strike - 0.47F) / 0.05F) * (1 - smooth((strike - 0.86F) / 0.14F)));
    }

    private ModelPart[] all(String names) {
        return Arrays.stream(names.split(" ")).map(n -> find(root, n)).toArray(ModelPart[]::new);
    }

    private static ModelPart child(ModelPart p) {
        return p.getAllParts().skip(1).findFirst().orElse(p);
    }

    /** Stands still, then turns by one: a slow lock. */
    private static float notch(float v) {
        int n = Mth.floor(v);
        return n + smooth((v - n - 0.62F) / 0.38F);
    }

    private static void belt(ModelPart[] stones, float t, float speed, float spin, float tilt, float pull, float blow) {
        for (int i = 0; i < stones.length; i++) {
            ModelPart p = stones[i], stone = child(p);
            p.yRot += t * speed + spin; p.xRot += tilt + 0.05F * Mth.sin(t * 0.05F + i * 2.1F);
            stone.z -= 0.4F + 0.8F * Mth.sin(t * 0.06F + i * 1.3F) - 0.6F * pull + 3 * blow;
            stone.zRot += notch(t * 0.02F + i * 0.29F) * Mth.HALF_PI * (i % 2 == 0 ? 1 : -1);
        }
    }

    /** A blow runs from the waist to the fist: the trunk is already on its way when the hand still hangs back; it goes a little too far and settles. */
    private void late(Turn[] pose, boolean down, float k) {
        if (k == 0) return;
        for (Turn a : pose) {
            float s = strike - late.getOrDefault(a.part(), 0F), v;
            if (strike <= 0 || strike >= 1) v = 0;
            else if (down) {
                float since = Math.max(0, s - 0.53F);
                v = smooth((s - 0.44F) / 0.09F) * (1 - smooth((strike - 0.68F) / 0.32F)) + 0.13F * Mth.sin(since * 34) * (float) Math.exp(-since * 16);
            } else v = (0.88F * smooth(s / 0.30F) + 0.12F * smooth(s / 0.46F)) * (1 - smooth((s - 0.44F) / 0.09F));
            a.part().xRot += a.x() * k * v * Mth.DEG_TO_RAD; a.part().yRot += a.y() * k * v * Mth.DEG_TO_RAD; a.part().zRot += a.z() * k * v * Mth.DEG_TO_RAD;
        }
    }

    private static ModelPart find(ModelPart in, String name) {
        ModelPart[] hit = {null};
        in.getAllParts().forEach(p -> { if (hit[0] == null && p.hasChild(name)) hit[0] = p.getChild(name); });
        if (hit[0] == null) throw new IllegalArgumentException("Unknown part " + name);
        return hit[0];
    }

    /** The last stone is thrown off; what was under it has claws and spurs of light, and spears at its back. */
    private void undress(float t, float aim, float thrown) {
        for (int i = 0; i < rest.length; i++) {
            float k = Mth.clamp((bare - 0.27F - (i * 7 % 10) * 0.008F) / 0.25F, 0, 1);
            ModelPart p = rest[i];
            p.visible = k < 1;
            if (k <= 0 || k >= 1) continue;
            float a = i * 2.4F, far = 1 - (1 - k) * (1 - k);
            p.x += Mth.cos(a) * 44 * far; p.z += Mth.sin(a) * 44 * far; p.y += (Mth.sin(i * 1.7F) * 16 - 8) * far + 20 * k * k;
            p.xRot += 3 * k * (i % 2 == 0 ? 1 : -1); p.zRot += 2.4F * k;
            p.xScale = p.yScale = p.zScale = 1 - k * k;
        }
        float show = smooth((bare - 0.34F) / 0.16F);
        for (String n : new String[]{"rays_r", "rays_l", "brawn_r", "brawn_l", "brace_r", "brace_l", "mantle"}) {
            ModelPart p = part(n);
            p.visible = show > 0; p.xScale = p.zScale = 0.45F + 0.55F * show + 0.015F * Mth.sin(t * 0.16F);
        }
        part("rays_r").yScale = part("rays_l").yScale = Math.max(0.01F, show) * (1 + 0.05F * Mth.sin(t * 0.3F));
        // ---- from the waist down it is a whirl: each ring turns in its own time, the whole swings like a rope in the wind
        float whirl = smooth((bare - 0.36F) / 0.3F);
        part("skirt").visible = whirl > 0;
        part("leg_r").visible = part("leg_l").visible = whirl < 0.35F;
        for (int i = 0; i < tail.length; i++) {
            tail[i].xRot += (0.03F + 0.05F * Mth.sin(t * 0.07F - i * 0.7F)) * (i == 0 ? 0.5F : 1); tail[i].zRot += 0.06F * Mth.sin(t * 0.055F - i * 0.8F);
            if (i == 0) { tail[i].yScale = Math.max(0.01F, whirl); tail[i].xScale = tail[i].zScale = 0.4F + 0.6F * whirl; }
            gyres[i].yRot += t * (0.10F + 0.025F * i) + (1 - whirl) * 6 + 3 * aim * aim;
            float wide = 1.16F + 0.09F * Mth.sin(t * 0.13F - i * 0.9F) + 0.12F * aim;
            gyres[i].xScale = gyres[i].zScale = wide;
        }
        for (int i = 0; i < flames.length; i++) {
            ModelPart p = flames[i];
            p.yScale = 1 + 0.10F * Mth.sin(t * 0.21F + i * 1.9F);
            p.xRot += 0.10F * Mth.sin(t * 0.13F + i * 1.3F) + 0.08F; p.zRot += 0.06F * Mth.sin(t * 0.11F + i * 2.1F);
        }
        // ---- wings: a slow heavy beat, the long feathers come after the short ones
        float beat = t * 0.13F;
        for (int k = 0; k < 2; k++) {
            float side = k == 0 ? 1 : -1;
            ModelPart wing = part(k == 0 ? "wing_r" : "wing_l");
            wing.xScale = wing.yScale = 1.42F;
            wing.zRot += side * (0.13F * Mth.sin(beat) + 0.16F * aim - 0.30F * thrown); wing.yRot += side * (0.16F * Mth.cos(beat) - 0.45F * thrown + 0.15F * aim);
            for (int i = 0; i < 6; i++) {
                ModelPart p = lances[i + 6 * k], c = coverts[i + 6 * k];
                float open = smooth((bare - 0.55F - i * 0.035F) / 0.20F), fold = (1 - open) * (1.9F - 0.3F * i), lag = 0.07F * Mth.sin(beat - 0.5F - i * 0.25F) + 0.03F * Mth.sin(t * 0.31F + i * 1.7F);
                boolean gone = i < (k == 0 ? lostRight : lostLeft);
                float here = open * (1 - thrown);
                p.visible = !gone && here > 0.02F; c.visible = open > 0.02F;
                p.zRot += side * (lag - fold); c.zRot += side * (lag * 0.6F - fold);
                p.yScale = Math.max(0.01F, here) * (1 + 0.10F * aim); p.xScale = Math.max(0.01F, here); p.zScale = 1 + aim;
                c.xScale = c.yScale = Math.max(0.01F, open);
            }
        }
    }

    /** The pieces come from all around, each in its own time, and lock. */
    private void hammer(float t) {
        ModelPart hammer = part("hammer");
        hammer.visible = phase > 0.44F && bare < 0.55F;
        if (!hammer.visible) return;
        for (int i = 0; i < pieces.length; i++) {
            float k = smooth((phase - 0.44F - i * 0.018F) / 0.15F) * (1 - smooth((bare - 0.28F) / 0.26F)), far = 1 - k, a = i * 2.4F + far * 3.5F;
            ModelPart p = pieces[i];
            p.x += Mth.cos(a) * 52 * far; p.y += (Mth.sin(i * 1.7F) * 30 + 14) * far; p.z += Mth.sin(a) * 46 * far;
            p.xRot += far * (3 + i % 3); p.yRot += far * 4;
            p.xScale = p.yScale = p.zScale = (0.45F + 0.55F * k) * (i == 2 ? 1 + 0.04F * Mth.sin(t * 0.5F) : 1);
        }
    }

    public static LayerDefinition createBodyLayer() {
        return LightGiantMesh.create();
    }
}
