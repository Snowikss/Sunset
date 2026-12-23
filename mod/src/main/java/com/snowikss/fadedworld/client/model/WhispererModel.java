package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.WhispererMesh;
import com.snowikss.fadedworld.entity.WhispererEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A very tall shadow with bare ribs, a hanging jaw and hands that nearly reach the ground. The body itself hardly moves. */
public class WhispererModel extends HierarchicalModel<WhispererEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("whisperer"), "main");
    private final ModelPart root, body, chest, neck, head, jaw;
    private final Limbs right, left;
    private final Strips cloth, cape, smoke;

    public WhispererModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
        this.body = root.getChild("body");
        this.chest = body.getChild("chest");
        this.neck = chest.getChild("neck");
        this.head = neck.getChild("head");
        this.jaw = head.getChild("jaw");
        this.right = new Limbs(root, chest, "r");
        this.left = new Limbs(root, chest, "l");
        this.cloth = Strips.hung(body, "cloth", 9);
        this.cape = new Strips();
        for (String s : new String[]{"cape_r0", "cape_r1", "cape_l0", "cape_l1"}) cape.add(chest.getChild(s), chest.getChild(s).getChild(s + "_tip"));
        this.smoke = new Strips();
        for (int i = 0; i < 6; i++) smoke.add(head.getChild("strand" + i), head.getChild("strand" + i).getChild("strand" + i + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return WhispererMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WhispererEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 37;
        // The face follows you; the tilt grows slowly and then quickly goes back.
        float round = t % 170, back = Math.min(1, round / 9);
        float tilt = round < 9 ? 1 - back * back * (3 - 2 * back) : (round - 9) / 161F;
        neck.yRot += yaw * Mth.DEG_TO_RAD * 0.4F;
        head.yRot += yaw * Mth.DEG_TO_RAD * 0.6F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.7F;
        head.zRot += (e.getId() % 2 == 0 ? 1 : -1) * (0.1F + 0.42F * tilt * tilt);
        jaw.xRot += 0.10F + 0.10F * Mth.sin(t * 0.9F) * Math.max(0, Mth.sin(t * 0.06F));   // whispering
        chest.xRot += Mth.sin(t * 0.045F) * 0.03F;
        body.zRot += Mth.sin(t * 0.03F) * 0.02F;
        for (Limbs l : new Limbs[]{right, left}) {
            float s = l == right ? 1 : -1;
            l.arm.xRot += Mth.cos(limbSwing * 0.45F) * 0.25F * limbAmount * s;
            l.arm.zRot += s * (0.02F + Mth.sin(t * 0.04F + s) * 0.025F);
            l.fore.xRot -= 0.06F + Mth.sin(t * 0.05F + s) * 0.05F;
            l.leg.xRot -= Mth.cos(limbSwing * 0.45F) * 0.45F * limbAmount * s;
            l.shin.xRot += Math.max(0, Mth.sin(limbSwing * 0.45F) * s) * 0.5F * limbAmount;
            l.fingers(t, 0.10F, 0.16F);
        }
        cloth.sway(t, 0.07F + limbAmount * 0.2F, 0.05F);
        cape.sway(t, 0.06F + limbAmount * 0.25F, 0.045F);
        smoke.sway(t, 0.16F, 0.08F);
    }
}
