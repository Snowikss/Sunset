package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ExtinctMesh;
import com.snowikss.fadedworld.entity.ExtinctEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** SPOILERS. The one at the end of the Epoch: heavy, slow, with a sun in its ribs that breathes in and never out. */
public class ExtinctModel extends HierarchicalModel<ExtinctEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("extinct"), "main");
    public static final float SCALE = 1.7F;
    private final ModelPart root, body, chest, sun, halo, neck, head;
    private final ModelPart[] leg = new ModelPart[2], shin = new ModelPart[2], foot = new ModelPart[2];
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], cuff = new ModelPart[2];
    private final ModelPart[] rib = new ModelPart[12], claw = new ModelPart[12], finger = new ModelPart[8], hook = new ModelPart[3];
    private final Strips cloth = new Strips();
    private float raise, both, daze, draw, struck;

    public ExtinctModel(ModelPart root) {
        super(RenderType::entityCutout);
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        sun = chest.getChild("sun");
        halo = chest.getChild("halo");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            leg[i] = root.getChild("leg_" + s);
            shin[i] = leg[i].getChild("shin_" + s);
            foot[i] = shin[i].getChild("foot_" + s);
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            cuff[i] = fore[i].getChild("cuff_" + s);
            for (int j = 0; j < 6; j++) {
                rib[i * 6 + j] = chest.getChild("rib_" + s + j);
                claw[i * 6 + j] = rib[i * 6 + j].getChild("claw_" + s + j);
            }
            for (int j = 0; j < 4; j++) finger[i * 4 + j] = hand[i].getChild("finger_" + s + j);
            for (int j = 0; j < 3; j++) hang(chest, "cape_" + s + j);
        }
        for (int i = 0; i < 3; i++) {
            hook[i] = halo.getChild("hook" + i);
            hang(head, "veil" + i);
        }
        for (int i = 0; i < 13; i++) hang(body, "hem" + i);
    }

    private void hang(ModelPart from, String name) {
        ModelPart a = from.getChild(name).getChild(name + "_a");
        cloth.add(a, a.getChild(name + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return ExtinctMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(ExtinctEntity e, float limbSwing, float limbAmount, float partial) {
        raise = e.raiseAmount(partial);
        both = e.bothAmount(partial);
        daze = e.dazeAmount(partial);
        draw = e.drawAmount(partial);
        struck = e.struckAmount(partial);
    }

    @Override
    public void setupAnim(ExtinctEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age, walk = Math.min(1, limbAmount * 2.6F), breath = Mth.sin(t * 0.04F);
        float w = limbSwing * 0.42F, step = Mth.sin(w) * walk;

        // On its knees the thighs stay upright and the shins lie behind it.
        body.y += Math.abs(Mth.sin(w)) * -0.9F * walk + daze * 13;
        body.zRot += Mth.cos(w) * walk * 0.04F;
        chest.xRot += 0.02F * breath + 0.05F * walk + daze * 0.30F - both * (0.30F - struck * 0.75F) - draw * 0.32F;
        chest.yRot += step * 0.07F + raise * (0.45F - struck * 1.0F);
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            leg[i].xRot += step * s * 0.42F * (1 - daze) + daze * 0.2F;
            leg[i].y += daze * 13;
            shin[i].xRot += Math.max(0, Mth.cos(w) * s) * walk * 0.5F + daze * 0.95F;
            foot[i].xRot += daze * 0.6F;
            arm[i].xRot -= step * s * 0.22F;
            arm[i].zRot += s * 0.03F * breath;
            // both hands above the head, then into the ground
            arm[i].xRot -= both * (2.3F - struck * 1.5F) - daze * 0.35F;
            arm[i].zRot += s * (both * -0.10F + draw * 0.95F);
            fore[i].xRot += both * 0.25F - daze * 0.25F + draw * 0.35F;
            cuff[i].xRot -= arm[i].xRot + fore[i].xRot + chest.xRot - 0.12F * Mth.sin(t * 0.06F + i);
            for (int j = 0; j < 4; j++) finger[i * 4 + j].xRot += 0.10F * Mth.sin(t * 0.05F + j * 0.6F + i) - draw * 0.5F + both * 0.2F;
        }
        arm[0].xRot -= raise * (1.75F - struck * 0.6F);
        arm[0].zRot += raise * (0.75F - struck * 1.2F);
        fore[0].xRot += raise * 0.3F;

        // The ribs open when it draws in, and the sun swells between them.
        for (int i = 0; i < 12; i++) {
            float s = i < 6 ? 1 : -1;
            rib[i].yRot += s * draw * 0.30F;
            claw[i].yRot += s * draw * 0.75F;
        }
        float swell = 1 + 0.02F * breath + draw * (0.20F + 0.05F * Mth.sin(t * 0.8F)) + daze * 0.03F * Mth.sin(t * 0.5F);
        sun.xScale = sun.yScale = sun.zScale = swell;
        sun.yRot += t * 0.006F;

        neck.xRot += daze * 0.55F - both * 0.2F;
        neck.yRot += Mth.clamp(yaw, -50, 50) * Mth.DEG_TO_RAD * 0.7F * (1 - daze);
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F * (1 - daze);
        head.zRot += 0.04F * Mth.sin(t * 0.021F);
        halo.zRot += 0.03F * Mth.sin(t * 0.017F) + struck * 0.05F * Mth.sin(t * 1.3F) + daze * 0.12F;
        halo.xRot -= daze * 0.15F;
        for (int i = 0; i < 3; i++) hook[i].zRot -= halo.zRot + chest.yRot * 0.3F - 0.10F * Mth.sin(t * 0.05F + i * 1.9F) - step * 0.08F;
        cloth.sway(t, 0.03F + 0.05F * walk + 0.10F * draw, 0.06F);
        for (int i = 0; i < 13; i++) body.getChild("hem" + i).getChild("hem" + i + "_a").xRot -= daze * 0.75F;
    }
}
