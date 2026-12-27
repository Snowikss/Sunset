package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.StillkinMesh;
import com.snowikss.fadedworld.entity.Stillkin;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** SPOILERS. A tall veiled figure that carries a bloom. Everything it does is slow. */
public class StillkinModel extends HierarchicalModel<Stillkin> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("stillkin"), "main");
    private final ModelPart root, body, chest, neck, head, front, frontTip, armR, armL, foreR, foreL, bloom;
    private final Strips robe, veil, skirt, mantle;

    public StillkinModel(ModelPart root) {
        super(RenderType::entityTranslucentCull);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        this.body = root.getChild("body");
        this.chest = body.getChild("chest");
        this.neck = chest.getChild("neck");
        this.head = neck.getChild("head");
        this.front = head.getChild("front");
        this.frontTip = front.getChild("front_tip");
        this.armR = chest.getChild("arm_r");
        this.armL = chest.getChild("arm_l");
        this.foreR = armR.getChild("fore_r");
        this.foreL = armL.getChild("fore_l");
        this.bloom = chest.getChild("bloom");
        this.robe = Strips.hung(body, "robe", 11);
        this.veil = Strips.petals(head, "veil", 8);
        this.skirt = Strips.hung(body, "skirt", 8);
        this.mantle = Strips.hung(chest, "mantle", 9);
    }

    public static LayerDefinition createBodyLayer() {
        return StillkinMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Stillkin e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - (float) Math.floor(age), t = age + e.getId() * 31;
        float tend = e.pose(Stillkin.TEND, partial), hide = e.pose(Stillkin.HIDE, partial), bow = e.pose(Stillkin.BOW, partial);
        neck.yRot += yaw * Mth.DEG_TO_RAD * 0.35F;
        head.yRot += yaw * Mth.DEG_TO_RAD * 0.45F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F;
        head.zRot += Mth.sin(t * 0.021F) * 0.06F;
        chest.xRot += Mth.sin(t * 0.04F) * 0.02F + limbAmount * 0.12F;
        // It glides: only the hem tells that it is walking.
        body.y += Mth.sin(t * 0.05F) * 0.25F;
        body.zRot += Mth.sin(limbSwing * 0.3F) * 0.04F * limbAmount;

        chest.xRot += tend * 0.85F + bow * 0.8F + hide * 0.15F;
        head.xRot += tend * 0.15F + bow * 0.35F + hide * 0.4F;
        front.xRot -= (tend * 0.85F + bow * 0.95F + hide * 0.35F) * 0.8F;       // the veil hangs straight down
        armR.xRot += tend * (-0.55F + Mth.sin(t * 0.12F) * 0.08F) - bow * 0.1F;
        foreR.xRot += tend * 0.75F;
        for (int i = 0; i < 2; i++) {
            ModelPart arm = i == 0 ? armR : armL, fore = i == 0 ? foreR : foreL;
            float s = i == 0 ? 1 : -1;
            arm.xRot -= hide * 0.62F;
            fore.xRot -= hide * 0.95F;
            fore.zRot += s * hide * 0.12F;
            arm.zRot += s * Mth.sin(t * 0.04F) * 0.015F;
        }
        bloom.visible = hide < 0.5F;
        bloom.y += Mth.sin(t * 0.04F) * 0.12F;
        robe.sway(t, 0.045F + limbAmount * 0.22F, 0.05F);
        skirt.sway(t, 0.04F + limbAmount * 0.16F, 0.045F);
        mantle.sway(t, 0.02F, 0.04F);
        veil.sway(t, 0.02F + limbAmount * 0.06F, 0.04F);
        frontTip.xRot += Mth.sin(t * 0.06F) * 0.06F;
    }
}
