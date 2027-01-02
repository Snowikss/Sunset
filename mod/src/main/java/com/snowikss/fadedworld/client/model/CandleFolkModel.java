package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.CandleBoyMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleElderMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleLadyMesh;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/** The people of the Light's village, living candles. alertAmount: one of them has noticed something; strikeAmount: it raises
 * the alarm (held at 1 as long as it lasts). No mark over the head is needed, the flame on the crown says it. */
public class CandleFolkModel<T extends Entity & LightBeing> extends LightBeingModel<T> {
    public static final int LADY = 0, ELDER = 1, BOY = 2;
    public static final ModelLayerLocation[] LAYERS = {layer("candle_lady"), layer("candle_elder"), layer("candle_boy")};
    private static final float[] PACE = {5.2F, 3.6F, 3.4F};       // limbSwing of two steps
    private final int kind;
    private final ModelPart[] pleats, coat, cape, capeHem, folds, back;
    private Turn[] look, alarm;
    private final ModelPart staff;
    private final float[] staffRest;

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(FadedWorld.id(name), "main");
    }

    public static LayerDefinition createBodyLayer(int kind) {
        return kind == LADY ? CandleLadyMesh.create() : kind == ELDER ? CandleElderMesh.create() : CandleBoyMesh.create();
    }

    public CandleFolkModel(ModelPart root, int kind) {
        super(root);
        this.kind = kind;
        String up = kind == ELDER ? "lid" : "tower";
        know("hips", "torso/neck/head/" + up + "/wick/flame/flame_mid/flame_tip");
        for (String s : new String[]{"r", "l"}) know("leg_" + s + "/foot_" + s, "torso/arm_" + s + "/fore_" + s + "/hand_" + s + "/palm_" + s);
        pleats = some(part("hips"), "pleat"); coat = some(part("hips"), "coat");
        if (kind == ELDER) {
            know("torso/cape", "torso/neck/head/horn", "torso/neck/head/beard", "torso/neck/head/brow_r", "torso/neck/head/brow_l", "torso/arm_r/fore_r/hand_r/cane/bell_string");
            cape = some(part("cape"), "cape"); capeHem = new ModelPart[cape.length];
            for (int i = 0; i < cape.length; i++) capeHem[i] = cape[i].getChild("cape_hem" + i);
            look = pose("torso -8 14 0; neck 4 0 0; head 2 16 14");
            alarm = pose("torso -14 0 0; neck 6 0 0; head -4 0 0");
        } else cape = capeHem = new ModelPart[0];
        back = kind == ELDER ? new ModelPart[0] : some(part("head"), "back");
        if (kind == LADY) {
            know("torso/shawl", "torso/arm_r/fore_r/hand_r/pole/glass/chain_r", "torso/arm_r/fore_r/hand_r/pole/glass/chain_l");
            look = pose("torso 9 8 0; neck 4 0 0; head 2 6 4");
            alarm = pose("torso -8 0 0; neck -4 0 0; head -6 0 0");
        } else if (kind == BOY) {
            know("torso/arm_r/fore_r/hand_r/crook", "torso/scarf/end0", "torso/scarf/end1", "torso/bag", "goose/goose_body/goose_neck/goose_neck2/goose_head/goose_jaw", "goose/goose_body/goose_neck/goose_bell", "goose/goose_body/goose_tail", "goose/goose_body/wing_r", "goose/goose_body/wing_l", "goose/paw_r", "goose/paw_l");
            look = pose("torso 12 -10 0; neck 2 0 0; head 4 -8 -8");
            alarm = pose("torso -6 0 0; head -14 0 0");
        }
        staff = part(kind == LADY ? "pole" : kind == ELDER ? "cane" : "crook");
        staffRest = Arms.times(grip(), Arms.turn(staff));
        folds = kind == LADY ? some(part("shawl"), "fold") : new ModelPart[0];
    }

    /** All children name0, name1 and so on, as many as there are; holes in the row are left out. */
    private static ModelPart[] some(ModelPart parent, String name) {
        List<ModelPart> out = new ArrayList<>();
        for (int i = 0; i < 24; i++) if (parent.hasChild(name + i)) out.add(parent.getChild(name + i));
        return out.toArray(ModelPart[]::new);
    }

    @Override
    protected void animate(float t, float swing, float amount, float yaw, float pitch) {
        float call = smooth(strike), see = smooth(alert) * (1 - call), calm = 1 - Math.max(see, call);
        float walk = smooth(amount / 0.12F), w = swing / PACE[kind] * Mth.TWO_PI, still = 1 - walk, breath = Mth.sin(t * 0.075F);
        float stride = kind == ELDER ? 0.42F : kind == BOY ? 0.72F : 0.50F, hurry = 1 + 0.5F * call;
        // ---- legs, hips, the sway of the whole
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1, c = Mth.cos(w) * s;
            String n = i == 0 ? "r" : "l";
            ModelPart leg = part("leg_" + n), foot = part("foot_" + n);
            leg.xRot += stride * hurry * c * walk; leg.y -= Math.max(0, -Mth.sin(w) * s) * 1.3F * walk;
            foot.xRot -= leg.xRot * 0.6F;
            ModelPart arm = part("arm_" + n), fore = part("fore_" + n);
            float free = i == 0 ? 0.18F : 1;                       // the right hand holds the staff
            arm.xRot += -stride * 0.8F * Mth.cos(w - 0.35F) * s * walk * free * calm + 0.03F * Mth.sin(t * 0.075F - 0.5F);
            fore.xRot -= (0.16F + 0.14F * Mth.sin(w * s)) * walk * free * calm + 0.03F * Mth.sin(t * 0.075F - 1);
            arm.zRot += s * 0.02F * breath;
        }
        float bob = Math.abs(Mth.cos(w)) * (kind == BOY ? 1.0F : 0.6F) * walk, sway = Mth.sin(w) * walk, shift = Mth.sin(t * 0.027F) * still * calm;
        ModelPart hips = part("hips"), torso = part("torso");
        hips.y += 0.7F * walk - bob; torso.y += 0.7F * walk - bob - 0.15F * breath;
        torso.zRot += (kind == ELDER ? 0.07F : 0.035F) * sway + 0.022F * shift; torso.yRot += 0.09F * Mth.cos(w) * walk; torso.xRot += 0.06F * walk * hurry + 0.012F * breath;
        hips.yRot -= 0.07F * Mth.cos(w) * walk; hips.zRot -= 0.025F * sway;
        ModelPart neck = part("neck"), head = part("head");
        neck.yRot += yaw * 0.4F - 0.05F * Mth.cos(w) * walk; neck.xRot += pitch * 0.4F - 0.04F * walk;
        float glance = smooth(Mth.sin(t * 0.019F + kind) * 2.2F) - smooth(-Mth.sin(t * 0.023F + kind * 2) * 2.2F);
        head.yRot += yaw * 0.6F + 0.34F * glance * still * calm; head.xRot += pitch * 0.6F + 0.02F * Mth.sin(t * 0.075F - 0.8F); head.zRot += 0.03F * Mth.sin(t * 0.031F) - 0.03F * sway;
        add(look, see); add(alarm, call);
        // the arms go to a place (from the shoulder), elbow and palm follow as they do in a body
        if (kind == LADY) {
            bring("l", see, 1.4F, -7.9F, -5.6F, 1, .7F, 0, -1, -.1F, -.25F, 0, 1, -.35F);                 // shades her eyes
            bring("l", call, 4.5F, -2.5F, -9, .7F, 1, .4F, .15F, -1, -.15F, 0, -.1F, -1);                  // stop!
            bring("r", call, -3.2F, -1.5F, -7.6F, -.8F, 1, .5F, .1F, 0, -1, 1, 0, .1F);
        } else if (kind == ELDER) {
            bring("l", see, 2.2F, -3.2F, -4.4F, 1, .8F, .2F, -.25F, -1, .1F, -.5F, 0, -1);                // a palm behind the ear
            bring("l", call, 8.0F, -5.4F + 1.2F * Mth.sin(t * .5F), -4.5F, 1, .2F, .3F, .25F, -1, 0, 0, 0, -1);
        } else {
            bring("l", see, -.6F, -1.2F, -6.4F, .8F, 1, .2F, -.9F, -.5F, -.1F, -.1F, 0, 1);                // a hand to his mouth
            bring("l", call, 4.6F + 1.6F * Mth.sin(t * .7F), -6.6F, -2.6F, 1, .1F, .2F, .3F * Mth.sin(t * .7F - .6F), -1, 0, 0, 0, -1);   // waves for help
            bring("r", call, -1.8F, -1.2F, -6.2F, -.8F, 1, .5F, .1F, 0, -1, 1, 0, .1F);
        }
        // ---- cloth
        float gust = 0.5F + 0.5F * Mth.sin(t * 0.033F);
        for (int i = 0; i < pleats.length; i++) pleats[i].xRot += cloth(i, pleats.length, w, walk, t) * 0.8F + 0.012F * gust;
        for (int i = 0; i < coat.length; i++) coat[i].xRot += cloth(i, coat.length, w - 0.4F, walk, t) + 0.05F * walk + 0.02F * gust;
        for (int i = 0; i < cape.length; i++) {
            cape[i].xRot += 0.03F * Mth.sin(t * 0.07F + i * 0.7F) + walk * (0.07F + 0.04F * Mth.sin(w * 2 + i * 0.6F)) + 0.16F * call;
            capeHem[i].xRot += 0.06F * Mth.sin(t * 0.07F + i * 0.7F - 0.9F) + walk * 0.08F * Mth.sin(w * 2 + i * 0.6F - 0.8F);
        }
        for (int i = 0; i < folds.length; i++) {
            folds[i].xRot += 0.03F * breath + 0.05F * walk * Math.abs(Mth.sin(w + i)) + 0.12F * call;
            if (folds[i].hasChild("glass" + i)) { ModelPart g = folds[i].getChild("glass" + i); g.zRot += 0.16F * Mth.sin(t * 0.11F + i * 1.7F) + 0.24F * walk * Mth.sin(w * 2 + i); g.xRot += 0.10F * Mth.sin(t * 0.09F + i) - 0.3F * walk; }
        }
        for (int i = 0; i < back.length; i++) { back[i].xRot += 0.025F * Mth.sin(t * 0.06F + i) + walk * 0.06F * (1 + Mth.sin(w * 2 - i * 0.5F)) - Math.min(0, head.xRot) * 0.5F; back[i].zRot += 0.02F * Mth.sin(t * 0.05F + i * 1.4F); }
        // ---- the flame: small and lazy, then it stretches, then it stands white and high
        ModelPart flame = part("flame"), mid = part("flame_mid"), tip = part("flame_tip");
        float haste = 1 + 1.2F * see + 2.2F * call, flick = 0.06F * Mth.sin(t * 0.55F * haste) + 0.05F * Mth.sin(t * 0.91F * haste + 2), lean = -0.35F * walk * (1 - 0.4F * call);
        flame.yScale = 1 + flick + 0.55F * see + 1.15F * call; flame.xScale = flame.zScale = 1 - 0.5F * flick - 0.14F * see + 0.42F * call;
        flame.zRot += 0.07F * Mth.sin(t * 0.17F) ; flame.xRot += lean;
        mid.zRot += 0.13F * Mth.sin(t * 0.23F - 0.8F); mid.xRot += lean * 0.7F + 0.07F * Mth.sin(t * 0.19F); tip.zRot += 0.2F * Mth.sin(t * 0.31F - 1.6F); tip.xRot += lean * 0.7F;
        if (kind == LADY) lady(t, w, walk, see, call); else if (kind == ELDER) elder(t, w, walk, see, call); else boy(t, w, walk, see, call);
    }

    private float[] grip() {
        return Arms.times(Arms.times(Arms.turn(part("torso")), Arms.turn(part("arm_r"))), Arms.times(Arms.turn(part("fore_r")), Arms.turn(part("hand_r"))));
    }

    /** The staff stands as it stood, tilted by so much, whatever the arm does. */
    private void stand(float forward, float aside) {
        float a = Mth.cos(forward), b = Mth.sin(forward), c = Mth.cos(aside), d = Mth.sin(aside);
        float[] g = grip(), back = {g[0], g[3], g[6], g[1], g[4], g[7], g[2], g[5], g[8]};
        Arms.set(staff, Arms.times(back, Arms.times(Arms.times(new float[]{1, 0, 0, 0, a, -b, 0, b, a}, new float[]{c, -d, 0, d, c, 0, 0, 0, 1}), staffRest)));
    }

    /** A skirt: the knee pushes the front out, the back swings after it, the sides only breathe. */
    private static float cloth(int i, int n, float w, float walk, float t) {
        float a = (i + 0.5F) / n * Mth.TWO_PI, front = -Mth.cos(a), side = Mth.sin(a);
        float leg = Mth.cos(w) * (side < 0 ? 1 : -1);
        return walk * (front > 0 ? 0.20F * Math.max(0, -leg) * front : 0.16F * Math.max(0, leg) * -front + 0.02F) + 0.014F * Mth.sin(t * 0.06F + i * 0.9F);
    }

    private void lady(float t, float w, float walk, float see, float call) {
        ModelPart pole = part("pole"), glass = part("glass");
        stand(0.05F * walk * Mth.cos(w) - 0.10F * see, 0.10F * call * Mth.sin(t * 0.35F));
        pole.y -= 1.1F * walk * Math.max(0, Mth.sin(w));
        glass.yRot += 0.10F * Mth.sin(t * 0.04F) + 0.55F * see * Mth.sin(t * 0.09F) + call * 0.25F * Mth.sin(t * 0.8F);
        glass.xRot += 0.05F * Mth.sin(t * 0.05F) + 0.16F * see + 0.20F * call;
        for (String n : new String[]{"chain_r", "chain_l"}) part(n).zRot += 0.14F * Mth.sin(t * 0.1F + n.hashCode() % 7) + 0.3F * walk * Mth.sin(w * 2) + 0.3F * call * Mth.sin(t * 0.9F);
    }

    private void elder(float t, float w, float walk, float see, float call) {
        // he strikes the stones with his cane: lifted slowly, down at once
        float beat = t * 0.11F - Mth.floor(t * 0.11F), lift = smooth(beat / 0.55F) * (1 - smooth((beat - 0.60F) / 0.10F)), knock = (float) Math.exp(-Math.max(0, beat - 0.68F) * 14) * (beat > 0.68F ? 1 : 0);
        ModelPart cane = part("cane"), arm = part("arm_r");
        arm.xRot -= call * 0.55F * lift; stand(0.10F * walk * Mth.cos(w) + 0.15F * call * lift, 0);
        cane.y -= 1.4F * walk * Math.max(0, Mth.sin(w)) * (1 - call);
        part("torso").y += 0.5F * knock * call;
        part("bell_string").zRot += 0.1F * Mth.sin(t * 0.12F) + 0.4F * walk * Mth.sin(w * 2) + 0.9F * call * Mth.sin(t * 1.1F) * (0.3F + knock);
        part("horn").yRot += 0.06F * Mth.sin(t * 0.035F) - 0.45F * see * Mth.sin(t * 0.07F); part("horn").zRot += 0.05F * Mth.sin(t * 0.05F) - 0.14F * see;
        part("beard").xRot += 0.03F * Mth.sin(t * 0.075F - 0.6F) + 0.06F * walk * Mth.sin(w * 2) - Math.min(0, part("head").xRot) + 0.10F * knock * call;
        part("brow_r").y -= 0.5F * see + 0.8F * call; part("brow_l").y -= 0.5F * see + 0.8F * call;
    }

    private void boy(float t, float w, float walk, float see, float call) {
        for (int i = 0; i < 2; i++) { ModelPart e = part("end" + i); e.xRot += 0.06F * Mth.sin(t * 0.08F + i) + walk * (0.5F + 0.2F * Mth.sin(w * 2 + i)) + 0.2F * call; e.zRot += 0.05F * Mth.sin(t * 0.07F + i * 2); }
        stand(0.12F * walk * Mth.cos(w), 0.22F * call * Mth.sin(t * 0.64F));
        part("bag").zRot += 0.06F * Mth.sin(w * 2) * walk;
        ModelPart torso = part("torso"); torso.y -= 1.6F * call * Math.abs(Mth.sin(t * 0.32F)) * (1 - walk);          // he hops with fright
        // ---- the goose: waddles after him, looks round, then up goes her neck, and then she is all wings and noise
        ModelPart goose = part("goose"), body = part("goose_body"), n1 = part("goose_neck"), n2 = part("goose_neck2"), head = part("goose_head");
        float g = w * 1.5F, peck = smooth((Mth.sin(t * 0.017F + 2) - 0.72F) / 0.12F) * (1 - walk) * (1 - see) * (1 - call), flap = call * Mth.sin(t * 1.15F);
        goose.zRot += 0.12F * Mth.sin(g) * walk; body.zRot += 0.02F * Mth.sin(t * 0.05F);
        part("paw_r").xRot += 0.6F * Mth.cos(g) * walk; part("paw_l").xRot -= 0.6F * Mth.cos(g) * walk;
        body.y -= 0.9F * call * Math.abs(Mth.sin(t * 0.58F)); body.xRot -= 0.32F * call;
        n1.xRot += 0.08F * Mth.sin(t * 0.06F) + 0.12F * walk * Mth.sin(g * 2) + 1.15F * peck - 0.06F * see - 0.05F * call; n2.xRot += 0.05F * Mth.sin(t * 0.06F - 0.7F) + 1.0F * peck - 0.10F * see - 0.12F * call;
        n1.yScale = 1 + 0.28F * see + 0.18F * call;                                                                     // she makes herself long
        head.xRot += -0.35F * peck + 0.12F * walk * Mth.sin(g * 2 + 1) - 0.30F * call; n1.yRot += 0.5F * Mth.sin(t * 0.021F) * (1 - peck) * (1 - see) * (1 - call) + 0.25F * see * Mth.sin(t * 0.25F);
        part("goose_jaw").xRot += 0.04F + 0.5F * call * Math.max(0, Mth.sin(t * 0.75F)) + 0.10F * peck * Math.abs(Mth.sin(t * 0.8F));
        part("goose_bell").zRot += 0.2F * walk * Mth.sin(g * 2) + 0.5F * call * Mth.sin(t * 1.3F);
        part("goose_tail").yRot += 0.25F * Mth.sin(t * 0.3F) * smooth(Mth.sin(t * 0.04F) * 4 - 2.6F) + 0.3F * call * Mth.sin(t * 0.9F);
        part("wing_r").zRot += call * (1.55F + 0.60F * flap); part("wing_l").zRot -= call * (1.55F + 0.60F * flap);
        part("wing_r").yScale = part("wing_l").yScale = 1 + 1.3F * call;
        part("wing_r").yRot -= 0.35F * call; part("wing_l").yRot += 0.35F * call;
    }
}
