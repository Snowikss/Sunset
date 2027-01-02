package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.RingerMesh;
import com.snowikss.fadedworld.entity.RingerEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A bell-ringer who wears his bell. White fingers hold its rim from the inside. */
public class RingerModel extends HierarchicalModel<RingerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("deaf_ringer"), "main");
    private final ModelPart root, body, chest, neck, bell, crack, tongue, leash, leash2;
    private final ModelPart[] leg = new ModelPart[2], arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2];
    private final ModelPart[] white = new ModelPart[8];
    private final Strips cloth = new Strips();
    private float raise, struck, daze, charge;

    public RingerModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        bell = neck.getChild("bell");
        crack = bell.getChild("crack");
        tongue = bell.getChild("tongue");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            leg[i] = root.getChild("leg_" + s);
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            hang(chest, "cape_" + s);
            for (int j = 0; j < 3; j++) hang(arm[i], "cuff_" + s + j);
            for (int j = 0; j < 4; j++) white[i * 4 + j] = bell.getChild("white_" + s + j);
        }
        leash = hand[1].getChild("leash");
        leash2 = leash.getChild("leash2");
        for (int i = 0; i < 14; i++) hang(body, "hem" + i);
    }

    private void hang(ModelPart from, String name) {
        ModelPart a = from.getChild(name).getChild(name + "_a");
        cloth.add(a, a.getChild(name + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return RingerMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(RingerEntity e, float limbSwing, float limbAmount, float partial) {
        raise = e.raiseAmount(partial);
        struck = e.struckAmount(partial);
        daze = e.dazeAmount(partial);
        charge = e.chargeAmount(partial);
    }

    @Override
    public void setupAnim(RingerEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age, walk = Math.min(1, limbAmount * 2.4F), breath = Mth.sin(t * 0.05F);
        float w = limbSwing * 0.55F, step = Mth.sin(w) * walk;

        body.y += Math.abs(Mth.sin(w)) * -0.8F * walk + daze * 6.5F;
        body.zRot += Mth.cos(w) * walk * 0.05F;
        chest.xRot += 0.02F * breath + 0.05F * walk + charge * 0.42F + daze * 0.42F - raise * 0.16F;
        chest.yRot += step * 0.06F - raise * 0.12F;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            leg[i].xRot += step * s * 0.55F - daze * (i == 0 ? 1.35F : 0.5F);
            leg[i].y += daze * (i == 0 ? 7 : 5) - Math.max(0, Mth.cos(w) * s) * walk * 1.1F;
            leg[i].z += daze * (i == 0 ? 2 : -3);
            arm[i].xRot -= step * s * 0.30F;
            arm[i].zRot += s * 0.02F * breath;
        }
        // The right arm brings the hammer up beside the bell and swings it in.
        arm[0].xRot += -raise * 2.35F + charge * 0.5F - daze * 0.15F;
        arm[0].zRot += raise * (-0.50F + struck * 0.55F);
        arm[0].yRot += raise * 0.15F;
        fore[0].xRot -= raise * 0.95F;
        fore[0].zRot += raise * struck * 0.35F;
        arm[1].xRot += charge * -1.1F - daze * 0.75F;
        fore[1].xRot -= charge * 0.3F + daze * 0.2F;

        // The bell hangs on the neck like on a yoke: every step and every blow sets it swinging.
        float ring = Mth.sin(t * 0.9F) * struck;
        neck.xRot += pitch * Mth.DEG_TO_RAD * 0.2F + charge * 0.25F;
        bell.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -45, 45) * Mth.DEG_TO_RAD * 0.6F;
        bell.zRot += Mth.sin(w - 0.9F) * walk * 0.09F + Mth.sin(t * 0.023F) * 0.04F + ring * 0.16F + daze * (0.30F + 0.10F * Mth.sin(t * 0.16F));
        bell.xRot += daze * 0.12F * Mth.cos(t * 0.13F);
        tongue.zRot += -bell.zRot * 1.4F + ring * 0.4F;
        tongue.xRot += Mth.sin(w - 1.4F) * walk * 0.10F;
        crack.visible = daze > 0.05F;
        crack.zScale = 1 + 0.02F * daze;
        // The fingers shift their hold now and then. When he falls, they let go of the rim.
        for (int i = 0; i < 8; i++) {
            float k = Math.max(0, Mth.sin(t * 0.06F + i * 0.8F + (i / 4) * 2.4F) - 0.72F) * 2.2F;
            white[i].xRot -= k * 0.7F;
            white[i].y += k * 0.6F + daze * 2.6F;
        }
        leash.xRot -= hand[1].xRot + fore[1].xRot + arm[1].xRot + chest.xRot - 0.1F * Mth.sin(t * 0.07F) - step * 0.12F;
        leash2.xRot += 0.10F * Mth.sin(t * 0.07F - 0.8F);
        cloth.sway(t, 0.02F + 0.05F * walk + 0.05F * charge, 0.07F);
    }
}
