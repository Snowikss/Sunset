package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.UmbraMesh;
import com.snowikss.fadedworld.entity.UmbraEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** SPOILERS. A woman who stands still. Only her hair and the hem move, and as if under water. */
public class UmbraModel extends HierarchicalModel<UmbraEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("umbra"), "main");
    private final ModelPart root, body, chest, neck, head, face, halo;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], sleeve = new ModelPart[2];
    private final Strips skirt, hair;
    private float give, listen, fade;

    public UmbraModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        face = head.getChild("face");
        halo = chest.getChild("halo");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            sleeve[i] = fore[i].getChild("sleeve_" + s);
        }
        skirt = Strips.hung(body, "skirt", 16);
        hair = Strips.hung(head, "lock", 8);
    }

    public static LayerDefinition createBodyLayer() {
        return UmbraMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(UmbraEntity e, float limbSwing, float limbAmount, float partial) {
        give = e.amount(UmbraEntity.GIVE, partial);
        listen = e.amount(UmbraEntity.LISTEN, partial);
        fade = e.gone(partial);
    }

    @Override
    public void setupAnim(UmbraEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        // Painted twice as fine as the rest of her.
        face.xScale = face.yScale = face.zScale = 0.5F;
        float t = age + e.getId() * 31, breath = Mth.sin(t * 0.035F);
        neck.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -70, 70) * Mth.DEG_TO_RAD * 0.3F;
        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -70, 70) * Mth.DEG_TO_RAD * 0.6F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.6F;
        head.zRot += listen * 0.13F;
        chest.xRot += breath * 0.008F;
        halo.zRot += t * 0.0016F;
        halo.y += breath * 0.2F;
        // Hands lie one upon the other; what she gives lies on the open right palm.
        for (int i = 0; i < 2; i++) arm[i].xRot += breath * 0.012F;
        arm[0].xRot -= give * 0.45F;
        arm[0].zRot += give * 0.05F;
        fore[0].xRot -= give * 0.12F;
        fore[0].yRot += give * 0.55F;
        hand[0].yRot -= give * 1.45F;
        for (int i = 0; i < 2; i++) sleeve[i].xRot += Mth.sin(t * 0.03F + i) * 0.05F;
        sleeve[0].xRot += give * 0.4F;
        skirt.sway(t, 0.03F + limbAmount * 0.15F + fade * 0.3F, 0.04F);
        hair.sway(t, 0.045F + limbAmount * 0.1F + fade * 0.4F, 0.03F);
    }
}
