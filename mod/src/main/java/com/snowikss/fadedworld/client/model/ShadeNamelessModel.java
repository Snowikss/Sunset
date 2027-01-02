package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShadeNamelessMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The little one without a name. workAmount: it bends and picks something up; loadAmount: it hugs what it has found. */
public class ShadeNamelessModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shade_nameless"), "main");
    private final ModelPart root, body, head, tag, gift;
    private final ModelPart[] tip = new ModelPart[3], hem = new ModelPart[12], lid = new ModelPart[2], arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2];
    private float work, load;

    public ShadeNamelessModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        tag = body.getChild("tag");
        gift = body.getChild("gift");
        tip[0] = head.getChild("tip");
        tip[1] = tip[0].getChild("tip1");
        tip[2] = tip[1].getChild("tip2");
        for (int i = 0; i < 12; i++) hem[i] = body.getChild("hem" + i).getChild("hemt" + i);
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            lid[i] = head.getChild("lid_" + s);
            arm[i] = body.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
        }
    }

    public static LayerDefinition createBodyLayer() {
        return ShadeNamelessMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        work = e.workAmount(partial);
        load = e.loadAmount(partial);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 37, walk = Math.min(1, limbAmount * 2.5F), calm = (1 - walk) * (1 - work);
        // it hops: slowly up, a moment in the air, soft and wide where it lands
        float w = limbSwing * 1.1F, hop = Math.abs(Mth.sin(w)) * walk, land = (1 - Math.abs(Mth.sin(w))) * walk, late = Math.abs(Mth.sin(w - 0.7F)) * walk, breath = Mth.sin(t * 0.07F);
        body.y -= 2.6F * hop;
        body.xScale = body.zScale = 1 + 0.10F * land - 0.04F * hop + 0.012F * breath + 0.10F * work;
        body.yScale = 1 - 0.12F * land + 0.05F * hop - 0.015F * breath - 0.14F * work;
        body.zRot += walk * 0.07F * Mth.sin(w * 0.5F);
        body.xRot += walk * 0.10F + work * 0.42F;

        head.yRot += Mth.clamp(yaw, -70, 70) * Mth.DEG_TO_RAD + calm * 0.30F * slow(Mth.sin(t * 0.023F));
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.6F + work * 0.10F + load * 0.16F * calm - 0.10F * walk;
        head.zRot += calm * 0.16F * slow(Mth.sin(t * 0.031F + 1)) + load * 0.06F * Mth.sin(t * 0.09F);
        for (int i = 0; i < 3; i++) {
            tip[i].xRot += 0.10F * (late - hop) * (i + 1) - 0.16F * walk + 0.03F * Mth.sin(t * 0.06F - i);
            tip[i].zRot += (0.05F + 0.06F * walk) * Mth.sin(t * 0.05F - i * 0.8F);
        }
        float blink = Math.max(0, 1 - Math.abs(t % 74 - 3) / 2.5F);
        for (ModelPart l : lid) {
            l.yScale = blink;
            l.visible = blink > 0.05F;
        }
        for (int i = 0; i < 12; i++) hem[i].xRot += 0.06F * Mth.sin(t * 0.08F + i * 1.9F) + 0.45F * hop - 0.10F * land;
        tag.xRot -= work * 0.42F + walk * (0.12F + 0.25F * late);
        tag.zRot += 0.07F * Mth.sin(t * 0.05F) + 0.15F * walk * Mth.sin(w * 0.5F - 0.8F);

        float reach = work * (1 - load);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? -1 : 1;
            Arms.bring(arm[i], fore[i], hand[i], reach, -s * 1.2F, 3.9F, -3.2F, s, 0, 0.3F, 0, 1, -0.5F, -s, 0, 0.2F);
            arm[i].zRot -= s * walk * 0.22F * hop;                          // the sleeves fly up a little in the air
            arm[i].xRot += 0.03F * breath;
        }
        gift.visible = load > 0.05F;
        gift.xScale = gift.yScale = gift.zScale = Math.max(0.05F, load);
        gift.y += 0.15F * breath;
        gift.yRot += 0.05F * Mth.sin(t * 0.04F);
    }

    /** Stays long at its ends: it looks somewhere, and then somewhere else. */
    private static float slow(float v) {
        return Mth.clamp(v * 2.2F, -1, 1);
    }
}
