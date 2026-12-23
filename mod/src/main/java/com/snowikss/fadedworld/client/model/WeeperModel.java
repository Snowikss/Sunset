package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.WeeperMesh;
import com.snowikss.fadedworld.entity.WeeperEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/**
 * A gaunt hunched figure in a torn burial dress, face behind wet hair. Sobs while it stands, reaches out and opens its jaw
 * when it runs, hides its face in its hands when light holds it.
 */
public class WeeperModel extends HierarchicalModel<WeeperEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("weeper"), "main");
    private final ModelPart root, upper, chest, neck, head, jaw, crown, heart;
    private final ModelPart[] spikes = new ModelPart[4];
    private final Limbs right, left;
    private final Strips hair, skirt;
    private float hide, lunge;

    public WeeperModel(ModelPart root) {
        this.root = root;
        this.upper = root.getChild("upper");
        this.chest = upper.getChild("chest");
        this.neck = chest.getChild("neck");
        this.head = neck.getChild("head");
        this.jaw = head.getChild("jaw");
        this.crown = head.getChild("crown");
        this.heart = chest.getChild("heart");
        for (int i = 0; i < 4; i++) spikes[i] = chest.getChild("spike" + i);
        this.right = new Limbs(root, chest, "r");
        this.left = new Limbs(root, chest, "l");
        this.hair = Strips.hung(head, "hair", 11);
        this.skirt = Strips.hung(root.getChild("hips"), "skirt", 10);
    }

    public static LayerDefinition createBodyLayer() {
        return WeeperMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(WeeperEntity e, float limbSwing, float limbAmount, float partial) {
        hide = e.hideAmount(partial);
        lunge = e.lungeAmount(partial);
    }

    @Override
    public void setupAnim(WeeperEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean guardian = e.isGuardian();
        crown.visible = guardian;
        heart.visible = guardian;
        for (ModelPart s : spikes) s.visible = guardian;

        float t = age + e.getId() * 23;
        // Following it only leans forward; the open mouth and the reaching arms belong to the rush.
        float run = Math.max(lunge, 0.3F * Math.min(1, limbAmount * 1.6F)) * (1 - hide), calm = 1 - Math.max(run, hide);
        float strike = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) : 0;

        // Sobbing: the shoulders shake in short fits.
        float fit = Math.max(0, Mth.sin(t * 0.05F));
        float sob = Mth.sin(t * 0.75F) * fit * calm;
        upper.xRot += Mth.sin(t * 0.05F) * 0.03F + sob * 0.03F + run * 0.22F;
        chest.xRot += sob * 0.035F + run * 0.1F;

        // Now and then the head turns to a new angle: quickly, but without skipping frames.
        float twitch = twitch(t / 16) * (1 - hide);
        neck.yRot += yaw * Mth.DEG_TO_RAD * 0.3F * (1 - hide);
        head.yRot += yaw * Mth.DEG_TO_RAD * 0.4F * (1 - hide);
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F * (1 - hide) - run * 0.30F + hide * 0.42F + calm * 0.10F;
        head.zRot += twitch * (0.16F + 0.2F * run) + calm * 0.12F;
        jaw.xRot += run * 0.62F + strike * 0.5F + calm * fit * 0.12F;

        for (Limbs l : new Limbs[]{right, left}) {
            float s = l == right ? 1 : -1;
            float step = Mth.cos(limbSwing * 0.55F) * s;
            // walking and reaching
            l.arm.xRot += run * (-0.72F + 0.22F * step) + sob * 0.05F - strike * 0.7F;
            l.arm.zRot += s * (0.05F + run * 0.10F);
            l.fore.xRot += run * 0.05F - strike * 0.35F;
            l.hand.xRot += run * 0.55F;
            l.fingers(t + s * 20, 0.08F + run * 0.10F, 0.12F * calm - 0.22F * run);
            // hands over the face
            if (hide > 0) {
                l.arm.xRot = Mth.lerp(hide, l.arm.xRot, -0.88F);
                l.arm.zRot = Mth.lerp(hide, l.arm.zRot, s * 0.06F);
                l.arm.yRot = Mth.lerp(hide, l.arm.yRot, s * -0.10F);
                l.fore.xRot = Mth.lerp(hide, l.fore.xRot, -2.32F);
                l.fore.zRot = Mth.lerp(hide, l.fore.zRot, s * 0.27F);
                l.hand.xRot = Mth.lerp(hide, l.hand.xRot, 0.05F);
            }
            l.leg.xRot -= step * 0.75F * limbAmount;
            l.shin.xRot += Math.max(0, Mth.sin(limbSwing * 0.55F) * s) * 0.9F * limbAmount;
        }
        hair.sway(t, 0.035F + run * 0.16F, 0.08F + run * 0.2F);
        hair.lean(-0.38F * run);
        skirt.sway(t, 0.04F + run * 0.20F, 0.06F + run * 0.25F);
        if (guardian) {
            float b = 1 + 0.18F * (float) Math.pow(Math.max(0, Mth.sin(t * 0.16F)), 4);
            heart.xScale = heart.yScale = heart.zScale = b;
        }
    }

    private static float twitch(float at) {
        int n = Mth.floor(at);
        float k = Math.min(1, (at - n) * 3);
        return Mth.lerp(k * k * (3 - 2 * k), jerk(n - 1), jerk(n));
    }

    private static float jerk(int step) {
        double v = Math.sin(step * 12.9898) * 43758.5453;
        float f = (float) (v - Math.floor(v)) * 2 - 1;
        return Math.abs(f) < 0.45F ? 0 : f;
    }
}
