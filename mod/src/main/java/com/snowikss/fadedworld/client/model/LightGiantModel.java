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
    private final Turn[] slamUp, slamDown, sweepBack, sweepOver, gather, burst, push;
    private final ModelPart[] sheets, cape, loose, spark, armour;
    private int move;
    private float rise, broken;

    public LightGiantModel(ModelPart root) {
        super(root);
        know("hips/loin", "torso/heart", "torso/neck/head/crown", "torso/neck/head/ball", "torso/neck/head/orbit0/orbit0_spin", "torso/neck/head/orbit1/orbit1_spin");
        for (String s : new String[]{"r", "l"}) know("torso/arm_" + s + "/fore_" + s + "/hand_" + s + "/thumb_" + s, "torso/breast_" + s, "torso/flank_" + s, "torso/rib_" + s, "torso/back_" + s, "torso/pad_" + s + "/horn_" + s,
            "leg_" + s + "/shin_" + s + "/foot_" + s, "hips/tasset_" + s, "torso/neck/head/brow_" + s, "torso/neck/head/temple_" + s, "torso/neck/head/cheek_r", "torso/neck/head/jaw_l", "torso/neck/head/top_" + s);
        for (int i = 0; i < 8; i++) know("torso/collar" + i, "torso/neck/head/back_plate" + i);
        sheets = row("hips", "sheet", 13);
        cape = row("torso", "cape", 9);
        loose = row("head", "loose", 6);
        spark = row("head", "spark", 6);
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
        push = pose("torso 30 0 0; neck -14 0 0; head -6 0 0; arm_r -92 0 16; fore_r -30 0 0; arm_l -92 0 -16; fore_l -30 0 0");
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        super.prepareMobModel(e, limbSwing, limbAmount, partial);
        move = e.move();
        rise = e.riseAmount(partial);
        broken = e.brokenAmount(partial);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float walk = smooth(amount / 0.10F), w = swing / STEP * Mth.TWO_PI, breath = Mth.sin(t * 0.07F);
        float up = lift(), down = hit(), shock = shock() * (move == LightGiant.GATHER ? 0 : 1);
        float slam = move == LightGiant.SLAM ? 1 : 0, sweep = move == LightGiant.SWEEP ? 1 : 0, call = move == LightGiant.GATHER ? 1 : 0;
        float under = 1 - smooth(rise), lean = smooth(rise * 5) * (1 - smooth((rise - 0.55F) / 0.45F));
        float drop = DEEP * under + down * (13 * slam + 6 * sweep) + up * call * 4 + 0.5F * breath + walk * 1.6F * Math.abs(Mth.cos(w)) + 9 * lean * (1 - under);
        float ahead = -down * (6 * slam + 2 * sweep) + 2.5F * up;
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
            float stand = (i == 0 ? 5 : -5) * (down * (slam + sweep) + 0.5F * lean);
            float[] a = reach(20.5F + DEEP * under - fy * walk - leg.y, 0.5F + fz * walk + stand - leg.z, THIGH, SHIN, -1);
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
        // ---- cloth of stone: it lags behind
        for (int i = 0; i < cape.length; i++) {
            cape[i].xRot += 0.03F * Mth.sin(t * 0.06F + i * 0.8F) + walk * (0.07F + 0.04F * Mth.sin(w * 2 - 1 + i * 0.5F)) + 0.10F * (down * slam + up * call) + 0.55F * down * call;
        }
        for (int i = 0; i < sheets.length; i++) sheets[i].xRot += 0.025F * Mth.sin(t * 0.06F + i * 1.3F) + walk * 0.05F * Mth.sin(w * 2 + i) + 0.22F * (down * (slam + sweep) + lean) + 0.35F * down * call;
        // ---- what floats around the head
        float fever = 1 + 4 * up * call + 1.5F * broken, pull = up * call, blow = down * call;
        part("orbit0_spin").yRot += t * 0.05F + pull * pull * 5; part("orbit1_spin").yRot -= t * 0.04F + pull * pull * 5;
        part("orbit0").xRot += 0.05F * Mth.sin(t * 0.05F); part("orbit1").zRot += 0.08F * Mth.sin(t * 0.04F);
        part("orbit0").xScale = part("orbit0").zScale = part("orbit1").xScale = part("orbit1").zScale = 1 - 0.22F * pull + 0.55F * blow;
        part("crown").y += 0.4F * Mth.sin(t * 0.08F) - 2.5F * blow + 1.5F * shock;
        part("crown").zRot += 0.02F * Mth.sin(t * 0.05F) + 0.10F * broken;
        float beat = 1 + 0.05F * Mth.sin(t * 0.22F * fever) + 0.35F * pull + 0.2F * blow;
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
    }

    public static LayerDefinition createBodyLayer() {
        return LightGiantMesh.create();
    }
}
