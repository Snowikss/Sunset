package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.LightGiantMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The Light when it stands up. Heavy: it starts every blow late and comes back slowly. To be drawn 1.65 times as large. */
public class LightGiantModel<T extends Entity & LightGiant> extends LightBeingModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("light_giant"), "main");
    public static final float SCALE = 1.65F;
    private static final float THIGH = 15.1F, SHIN = 12.7F, STEP = 7;
    private static final float DEEP = 74;                         // pixels under the ground before it gets up
    private final Turn[] slamUp, slamDown, sweepBack, sweepOver, gather, burst, push, slump, call2, shoulder, smashUp, smashDown, swingBack, swingOver, hover, lanceUp, lanceOut, rayIn, rayOut;
    private final ModelPart[] sheets, cape, loose, spark, armour, pieces, rest, lances, flames;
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
        know("torso/mantle", "skirt", "torso/fan", "torso/arm_r/fore_r/hand_r/rays_r", "torso/arm_l/fore_l/hand_l/rays_l", "leg_r/shin_r/spur_r", "leg_l/shin_l/spur_l");
        flames = new ModelPart[18];
        for (int i = 0; i < 18; i++) flames[i] = find(root, "flame" + i);
        lances = row("fan", "lance", 9);
        hover = pose("torso 5 0 0; neck -2 0 0; arm_r -6 0 20; fore_r -26 0 0; arm_l -6 0 -20; fore_l -26 0 0; leg_r 10 0 4; shin_r 24 0 0; leg_l 18 0 -4; shin_l 34 0 0");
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
        rise = e.riseAmount(partial);
        phase = Math.min(1, e.phaseAmount(partial));
        bare = Mth.clamp(e.phaseAmount(partial) - 1, 0, 1);
        broken = Math.max(e.brokenAmount(partial), smooth(phase / 0.30F));
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.10F), w = swing / STEP * Mth.TWO_PI, breath = Mth.sin(t * 0.07F);
        float up = lift(), down = hit(), shock = shock() * (move == LightGiant.GATHER ? 0 : 1);
        float slam = move == LightGiant.SLAM ? 1 : 0, sweep = move == LightGiant.SWEEP ? 1 : 0, call = move == LightGiant.GATHER ? 1 : 0;
        float smash = move == LightGiant.SMASH ? 1 : 0, swingM = move == LightGiant.SWING ? 1 : 0;
        float fall = smooth(phase / 0.20F) * (1 - smooth((phase - 0.36F) / 0.14F)), reachUp = smooth((phase - 0.38F) / 0.14F) * (1 - smooth((phase - 0.82F) / 0.16F)), ready = smooth((phase - 0.82F) / 0.18F) * (1 - smooth((bare - 0.05F) / 0.2F));
        float crouch = smooth(bare / 0.18F) * (1 - smooth((bare - 0.26F) / 0.10F)), open = smooth((bare - 0.28F) / 0.08F) * (1 - smooth((bare - 0.55F) / 0.3F)), light = smooth((bare - 0.45F) / 0.45F);
        float spears = move == LightGiant.LANCES ? 1 : 0, ray = move == LightGiant.RAY ? 1 : 0;
        float under = 1 - smooth(rise), lean = smooth(rise * 5) * (1 - smooth((rise - 0.55F) / 0.45F));
        float drop = DEEP * under + down * (13 * slam + 6 * sweep + 12 * smash + 7 * swingM) + 15 * fall + 2.5F * ready * (1 - up) - 1.5F * reachUp + 9 * crouch - light * (11 + 1.6F * Mth.sin(t * 0.09F)) + up * call * 4 + 0.5F * breath + walk * 1.6F * Math.abs(Mth.cos(w)) + 9 * lean * (1 - under);
        float ahead = -down * (6 * slam + 2 * sweep + 7 * smash + 4 * swingM) + 2.5F * up;
        ModelPart hips = part("hips"), torso = part("torso");
        hips.y += drop; torso.y += drop; hips.z += ahead; torso.z += ahead;
        float roll = Mth.sin(w) * walk;
        torso.zRot += 0.055F * roll; torso.yRot += 0.10F * Mth.cos(w) * walk; hips.yRot -= 0.06F * Mth.cos(w) * walk;
        hips.x += 1.3F * roll; torso.x += 1.3F * roll;
        part("neck").yRot += yaw * 0.6F - 0.07F * Mth.cos(w) * walk;
        part("head").xRot += pitch * 0.7F + 0.02F * breath;
        for (int i = 0; i < 2; i++) {
            String n = i == 0 ? "r" : "l";
            float side = i == 0 ? 1 : -1;
            // ---- the feet stay where they stand, the knees take the weight
            float q = swing / STEP + i * 0.5F; q -= Mth.floor(q);
            float fz = 0, fy = 0;
            if (q < 0.62F) fz = 8.5F * (2 * q / 0.62F - 1); else { float k = (q - 0.62F) / 0.38F; fz = 8.5F * (1 - 2 * smooth(k)); fy = 6 * Mth.sin(k * Mth.PI); }
            ModelPart leg = part("leg_" + n);
            leg.y += drop; leg.z += ahead; leg.x += roll;
            float stand = (i == 0 ? 5 : -5) * (down * (slam + sweep + 1.3F * smash + 1.5F * swingM) + 0.5F * lean + 0.9F * fall + 0.45F * ready);
            float[] a = reach(20.5F + DEEP * under - light * 11 - fy * walk - leg.y, 0.5F + fz * walk + stand - leg.z, THIGH, SHIN, -1);
            float u = a[0] + 0.0997F, l = a[1] - 0.1588F;
            leg.xRot += u; part("shin_" + n).xRot += l - u; part("foot_" + n).xRot += -l + 0.25F * fy / 6 * walk;
            leg.zRot += side * 0.14F * down * (slam + sweep);
            // ---- arms swing late and little, the fingers never rest
            part("arm_" + n).xRot += -side * 0.16F * Mth.cos(w - 0.5F) * walk + 0.02F * breath;
            part("fore_" + n).xRot -= 0.12F * walk + 0.03F * breath;
            part("arm_" + n).zRot += side * (0.05F + 0.015F * breath);
            part("pad_" + n).y -= 0.25F * breath + shock * Mth.sin(t * 2.1F + i) * 0.5F;
            part("breast_" + n).yRot -= side * 0.62F * (up * call + down * call * 0.7F);                 // it has to open its armour for that
            part("breast_" + n).z -= 2.5F * up * call;
        }
        add(slamUp, up * slam); add(slamDown, down * slam);
        add(sweepBack, up * sweep); add(sweepOver, down * sweep);
        add(gather, up * call); add(burst, down * call);
        add(push, lean);
        add(slump, fall); add(call2, reachUp); add(shoulder, ready * (1 - up * (smash + swingM)) * (1 - down * (smash + swingM)));
        add(smashUp, up * smash); add(smashDown, down * smash);
        add(swingBack, up * swingM); add(swingOver, down * swingM);
        add(slump, crouch * 0.6F); add(burst, open);
        float held = light * (1 - up * (spears + ray)) * (1 - down * (spears + ray));
        add(hover, held); add(lanceUp, up * spears); add(lanceOut, down * spears); add(rayIn, up * ray); add(rayOut, down * ray);
        hammer(t);
        // ---- cloth of stone: it lags behind
        for (int i = 0; i < cape.length; i++) {
            cape[i].xRot += 0.03F * Mth.sin(t * 0.06F + i * 0.8F) + walk * (0.07F + 0.04F * Mth.sin(w * 2 - 1 + i * 0.5F)) + 0.10F * (down * slam + up * call) + 0.55F * down * call;
        }
        for (int i = 0; i < sheets.length; i++) sheets[i].xRot += 0.025F * Mth.sin(t * 0.06F + i * 1.3F) + walk * 0.05F * Mth.sin(w * 2 + i) + 0.22F * (down * (slam + sweep) + lean) + 0.35F * down * call;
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
        for (int i = 0; i < loose.length; i++) {
            loose[i].yRot += 0.16F * Mth.sin(t * 0.03F + i * 2.3F); loose[i].xRot += 0.10F * Mth.sin(t * 0.037F + i * 1.1F);
            spark[i].yRot += t * 0.02F * (i % 2 == 0 ? 1 : -1); spark[i].xRot += 0.3F * Mth.sin(t * 0.05F + i);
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
        for (String n : new String[]{"rays_r", "rays_l", "spur_r", "spur_l"}) {
            ModelPart p = part(n);
            p.visible = show > 0; p.yScale = Math.max(0.01F, show) * (1 + 0.06F * Mth.sin(t * 0.3F + n.hashCode()));
        }
        part("mantle").visible = part("skirt").visible = show > 0;
        for (int i = 0; i < flames.length; i++) {                   // a robe of fire, longer where it was torn off last
            ModelPart p = flames[i];
            p.yScale = Math.max(0.01F, show) * (1 + 0.10F * Mth.sin(t * 0.21F + i * 1.9F));
            p.xRot += 0.07F * Mth.sin(t * 0.13F + i * 1.3F) + 0.05F; p.zRot += 0.05F * Mth.sin(t * 0.11F + i * 2.1F);
        }
        part("fan").zRot += 0.05F * Mth.sin(t * 0.05F);
        for (int i = 0; i < lances.length; i++) {
            float k = smooth((bare - 0.60F - Math.abs(i - 4) * 0.05F) / 0.18F) * (1 - thrown);
            lances[i].visible = k > 0.02F;
            lances[i].xScale = lances[i].zScale = k * (1 + 0.5F * aim);
            lances[i].yScale = Math.max(0.01F, k) * (1 + 0.16F * aim + 0.03F * Mth.sin(t * 0.12F + i));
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
