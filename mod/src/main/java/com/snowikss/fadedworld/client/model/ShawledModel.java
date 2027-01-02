package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShawledMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The Darkness at home, in her shawl. She stands with folded hands; "work" is a hand that opens as she speaks, "load" the head bent to listen. */
public class ShawledModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shawled"), "main");
    private final ModelPart root, chest, neck, head, face, halo;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], tail = new ModelPart[2];
    private final Strips skirt = new Strips(), hair = new Strips();
    private final ModelPart body, knit;
    private final ModelPart[] tool = new ModelPart[6], folds = new ModelPart[20];
    private final ModelPart[][] finger = new ModelPart[2][8];
    private float talk, listen, busy;
    private int chore;

    public ShawledModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        face = head.getChild("face");
        halo = neck.getChild("halo");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            tail[i] = chest.getChild("tail_" + s);
            for (int k = 0; k < 4; k++) {
                finger[i][k] = hand[i].getChild("palm_" + s).getChild("finger_" + s + k);
                finger[i][k + 4] = finger[i][k].getChild("finger_" + s + k + "b");
            }
            hair.add(head.getChild("lock_" + s), head.getChild("lock_" + s).getChild("lock_" + s + "_tip"));
        }
        knit = chest.getChild("knit");
        ModelPart r = hand[0].getChild("grip_r"), l = hand[1].getChild("grip_l");
        tool[0] = r.getChild("ladle"); tool[1] = r.getChild("broom"); tool[2] = r.getChild("kettle"); tool[3] = r.getChild("needle_r"); tool[4] = r.getChild("rag"); tool[5] = l.getChild("cup");
        for (int i = 0; i < 20; i++) {
            folds[i] = body.getChild("skirt" + i);
            ModelPart u = body.getChild("skirt" + i).getChild("hem_u" + i);
            skirt.add(u, u.getChild("hem_f" + i));
        }
        for (int i = 0; i < 9; i++) hair.add(head.getChild("hair" + i), head.getChild("hair" + i).getChild("hair" + i + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return ShawledMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        talk = e.workAmount(partial);
        listen = e.loadAmount(partial);
        chore = e.chore();
        busy = chore == 0 ? 0 : e.choreAmount(partial);
        busy = busy * busy * (3 - 2 * busy);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        face.xScale = face.yScale = face.zScale = 0.5F;             // painted twice as fine as the rest of her
        float t = age + e.getId() * 31, breath = Mth.sin(t * 0.04F), walk = Math.min(1, limbAmount * 2), word = Mth.sin(t * 0.13F) * talk;
        float turn = Mth.clamp(Mth.wrapDegrees(yaw), -70, 70) * Mth.DEG_TO_RAD;
        chest.xRot += breath * 0.008F + walk * 0.04F;
        neck.yRot += turn * 0.3F;
        head.yRot += turn * 0.6F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.6F + word * 0.03F;
        head.zRot += listen * 0.12F + Mth.sin(t * 0.021F) * 0.02F;
        halo.zRot += t * 0.0016F;
        halo.y += breath * 0.2F;
        for (int i = 0; i < 2; i++) {
            arm[i].xRot += breath * 0.012F;
            tail[i].xRot += Mth.sin(t * 0.03F + i) * 0.02F - walk * 0.06F;
        }
        for (ModelPart p : tool) p.visible = false;
        hand[1].getChild("grip_l").getChild("needle_l").visible = knit.visible = false;
        // the right hand leaves the left and opens while she speaks
        arm[0].xRot -= talk * (0.30F + word * 0.06F);
        arm[0].zRot += talk * 0.22F;
        fore[0].xRot -= talk * (0.10F + word * 0.05F);
        hand[0].yRot -= talk * 0.9F;
        skirt.sway(t, 0.022F + walk * 0.06F, 0.04F);
        hair.sway(t, 0.018F + walk * 0.05F, 0.035F);
        if (busy > 0) work(t);
    }

    // ---- what she does at home. Places are model units in front of her, as in tools/models/darkness.py: y down, feet at 24, z < 0 before her
    private static final float[] IN_R = {1, 0.15F, 0.1F}, IN_L = {-1, 0.15F, 0.1F}, OUT_R = {-1, 0.5F, 0.5F}, OUT_L = {1, 0.5F, 0.5F};

    private static float[] v(float x, float y, float z) {
        return new float[]{x, y, z};
    }

    private void right(float[] at, float[] up, float[] palm) {
        Arms.grip(true, arm[0], fore[0], hand[0], busy, v(at[0] + 3.9F, at[1] + 1.6F, at[2]), up, palm, OUT_R, 0.95F, 1.35F);
        close(0);
    }

    private void left(float[] at, float[] up, float[] palm) {
        Arms.grip(false, arm[1], fore[1], hand[1], busy, v(at[0] - 3.9F, at[1] + 1.6F, at[2]), up, palm, OUT_L, 0.95F, 1.35F);
        close(1);
    }

    private void close(int side) {
        for (int k = 0; k < 8; k++) finger[side][k].xRot -= busy * (k < 4 ? 0.55F : 1.35F);
    }

    /** 0..1..0 within from..to of a round of so many ticks, with soft ends. */
    private static float during(float t, float round, float from, float to, float soft) {
        float q = t % round, a = Mth.clamp((q - from) / soft, 0, 1), b = Mth.clamp((to - q) / soft, 0, 1);
        return a * a * (3 - 2 * a) * b * b * (3 - 2 * b);
    }

    private void work(float t) {
        boolean shown = busy > 0.35F;
        switch (chore) {
            case 1 -> {                                         // stirs, and every now and then she tries it
                float taste = during(t, 190, 120, 180, 14), c = Mth.cos(t * 0.13F) * (1 - taste), s = Mth.sin(t * 0.13F) * (1 - taste);
                right(v(-1.6F + 1.3F * c - 3.6F * taste, 0.2F + 0.2F * s - 3.4F * taste, -8.6F + 1.3F * s + 0.6F * taste), v(-0.10F * c - 0.95F * taste, -1 + 1.1F * taste, 0.10F * s + 0.25F - 0.55F * taste), IN_R);
                left(v(4.2F, 4.9F, -6.6F), v(0.9F, -0.2F, -0.4F), v(0, 1, -0.2F));
                tool[0].visible = shown;
                head.xRot += busy * (0.34F - 0.30F * taste);
                head.zRot += busy * 0.10F * taste;
                chest.yRot += busy * 0.05F * c;
            }
            case 2 -> {                                         // long even strokes
                float a = Mth.sin(t * 0.12F), b = Mth.sin(t * 0.12F - 0.5F);
                float[] top = v(-2.2F + 1.2F * a, -0.6F, -6.8F), foot = v(3.4F + 7.5F * b, 21.5F, -12.5F + 1.6F * b * b), d = v(top[0] - foot[0], top[1] - foot[1], top[2] - foot[2]);
                float l = Mth.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]) / 6.4F;
                right(top, d, IN_R);
                left(v(top[0] - d[0] / l, top[1] - d[1] / l, top[2] - d[2] / l), d, IN_L);
                tool[1].visible = shown;
                body.yRot += busy * 0.16F * b;
                body.zRot += busy * 0.02F * a;
                head.xRot += busy * 0.30F;
                head.yRot -= busy * 0.10F * b;
                skirt.sway(t * 1.6F, busy * 0.05F, 0.04F);
            }
            case 5 -> {                                         // pours, waits, smells it
                float pour = during(t, 170, 20, 90, 14), smell = during(t, 170, 105, 165, 14);
                right(v(-3.4F + 1.8F * pour, 2.6F - 2.6F * pour, -7.6F), v(0.35F + 0.35F * pour, 0.62F * pour, -1), v(1, 0.1F, 0.3F));
                left(v(2.9F - 1.6F * smell, 5.0F - 5.2F * smell, -9.4F + 1.6F * smell), v(0, -1, 0), IN_L);
                tool[2].visible = tool[5].visible = shown;
                tool[5].getChild("stream").visible = pour > 0.97F;
                head.xRot += busy * (0.30F - 0.12F * smell);
                head.zRot -= busy * 0.06F * pour;
            }
            case 3 -> {                                         // waters the flowers, bent over them
                float pour = during(t, 150, 15, 125, 16), a = Mth.sin(t * 0.07F);
                right(v(-1.2F + 1.8F * a * pour, 2.4F - 1.2F * pour, -9.2F - 1.0F * pour), v(0.10F + 0.2F * a * pour, 0.70F * pour, -1), v(1, 0.1F, 0.1F));
                left(v(4.4F, 7.2F, -4.6F), v(0.7F, 0.1F, -0.6F), v(-0.6F, 0.2F, 0.8F));
                tool[2].visible = shown;
                chest.xRot += busy * (0.08F + 0.16F * pour);
                chest.yRot -= busy * 0.10F * a * pour;
                head.xRot += busy * 0.34F;
                head.yRot -= busy * 0.12F * a * pour;
            }
            case 4 -> {                                         // in her chair: seat 9 units over the floor, she sits with her back to +z
                body.y += 9.2F * busy;
                for (int i = 0; i < 20; i++) {
                    float a = i / 20F * Mth.TWO_PI, front = Mth.clamp((Mth.cos(a) + 0.35F) / 0.9F, 0, 1), side = Mth.sin(a);
                    ModelPart u = folds[i].getChild("hem_u" + i), f = u.getChild("hem_f" + i);
                    // the folds before her go over the knees and down, those behind her gather on the seat
                    folds[i].yRot += busy * front * side * 0.9F;
                    u.xRot += busy * (-1.06F * front - 0.35F * (1 - front));
                    f.xRot += busy * (1.20F * front);
                    f.yScale = 1 - 0.75F * busy * (1 - front);
                    u.yScale = 1 - 0.45F * busy * (1 - front);
                }
                float a = Mth.sin(t * 0.33F), b = Mth.cos(t * 0.33F);
                right(v(-2.5F + 0.3F * a, 3.6F + 0.35F * b, -7.4F), v(0.75F, -0.62F - 0.12F * b, -0.25F + 0.1F * a), v(0.3F, 0.9F, 0));
                left(v(2.5F - 0.3F * a, 3.6F - 0.35F * b, -7.4F), v(-0.75F, -0.62F + 0.12F * b, -0.25F - 0.1F * a), v(-0.3F, 0.9F, 0));
                tool[3].visible = knit.visible = hand[1].getChild("grip_l").getChild("needle_l").visible = shown;
                knit.xRot -= 1.17F - 0.03F * a;
                knit.y -= 5.7F * busy;
                knit.z += 2.2F * busy;
                knit.getChild("knit_low").xRot += 1.02F;
                for (ModelPart p : tail) p.xRot -= busy * 0.85F;
                head.xRot += busy * (0.36F - 0.3F * during(t, 260, 200, 250, 16));
                chest.xRot += busy * 0.05F;
            }
            case 6 -> {                                         // on tiptoe, along the shelf and back
                float a = Mth.sin(t * 0.10F), rub = Mth.sin(t * 0.5F);
                Arms.bring(arm[0], fore[0], hand[0], busy, 0.2F + 3.4F * a, -6.4F + 0.5F * rub, -9.2F, -1, 0.7F, 0.1F, 0.2F * a, -1, -0.15F, 0, -0.1F, -1);
                left(v(4.6F, 7.0F, -3.4F), v(0.6F, 0, -0.8F), v(-0.6F, 0.2F, 0.8F));
                tool[4].visible = shown;
                body.y -= busy * 0.7F;
                chest.zRot -= busy * 0.05F * a;
                head.xRot -= busy * 0.30F;
                head.yRot -= busy * 0.16F * a;
            }
            default -> { }
        }
    }
}
