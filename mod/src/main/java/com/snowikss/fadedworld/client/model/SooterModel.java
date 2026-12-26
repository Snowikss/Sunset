package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.SooterMesh;
import com.snowikss.fadedworld.entity.SooterEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** A stove pot with a fire in it, carried about by a heap of rags. */
public class SooterModel extends HierarchicalModel<SooterEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("sooter"), "main");
    private final ModelPart root, body, head, lid;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], leg = new ModelPart[2];
    private final Strips skirt, cape;
    private float aim, choke;

    public SooterModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        lid = head.getChild("lid");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = body.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            leg[i] = root.getChild("leg_" + s);
        }
        skirt = Strips.hung(body, "skirt", 12);
        cape = Strips.hung(body, "cape", 8);
    }

    public static LayerDefinition createBodyLayer() {
        return SooterMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(SooterEntity e, float limbSwing, float limbAmount, float partial) {
        aim = e.aimAmount(partial);
        choke = e.chokeAmount(partial);
    }

    @Override
    public void setupAnim(SooterEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 13, walk = Math.min(1, limbAmount * 1.6F), cough = choke * Mth.sin(t * 1.1F);
        body.xRot += 0.05F * Mth.sin(t * 0.06F) - aim * 0.22F + choke * 0.45F + cough * 0.08F;
        body.zRot += 0.07F * Mth.sin(limbSwing * 0.5F) * walk;         // it waddles
        head.yRot += yaw * Mth.DEG_TO_RAD * 0.7F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F - aim * 0.30F + cough * 0.12F;
        head.zRot += 0.06F * Mth.sin(t * 0.05F);
        // The lid rattles over the fire and stands up when a clot is ready.
        lid.xRot -= 0.05F + 0.05F * Math.abs(Mth.sin(t * 0.7F)) + aim * 1.35F + choke * (0.25F + 0.2F * Math.abs(Mth.sin(t * 1.3F)));
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1, step = Mth.cos(limbSwing * 0.6F) * s;
            leg[i].xRot += step * 0.6F * walk;
            arm[i].xRot += 0.05F * Mth.sin(t * 0.07F + i) + step * 0.12F * walk - aim * 2.25F - choke * 1.1F;
            arm[i].zRot += s * (aim * 0.25F - choke * 0.05F);
            fore[i].xRot -= aim * 0.45F + choke * 0.9F;
            hand[i].xRot -= aim * 0.35F;
        }
        skirt.sway(t, 0.04F + walk * 0.10F, 0.08F + walk * 0.12F);
        cape.sway(t, 0.04F + walk * 0.06F, 0.07F);
    }
}
