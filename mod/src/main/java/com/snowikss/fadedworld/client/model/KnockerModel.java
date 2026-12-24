package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.KnockerMesh;
import com.snowikss.fadedworld.entity.KnockerEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** A stooped miner whose lamp still burns. Leans in close when it comes to it. */
public class KnockerModel extends HierarchicalModel<KnockerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("knocker"), "main");
    private final ModelPart root, body, chest, neck, head, lampOn, lampOff;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2];
    private final Strips skirt;
    private float lean, knock;

    public KnockerModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        lampOn = head.getChild("lamp_on");
        lampOff = head.getChild("lamp_off");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            leg[i] = root.getChild("leg_" + s);
            shin[i] = leg[i].getChild("shin_" + s);
        }
        skirt = Strips.hung(body, "skirt", 7);
    }

    public static LayerDefinition createBodyLayer() {
        return KnockerMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(KnockerEntity e, float limbSwing, float limbAmount, float partial) {
        lean = e.leanAmount(partial);
        knock = e.knockAmount(partial);
    }

    @Override
    public void setupAnim(KnockerEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        lampOn.visible = e.lampLit();
        lampOff.visible = !e.lampLit();
        float t = age + e.getId() * 11, walk = Math.min(1, limbAmount * 1.6F);
        body.xRot += 0.02F * Mth.sin(t * 0.07F) - lean * 0.10F;
        chest.xRot += 0.03F * Mth.sin(t * 0.07F - 0.6F) - lean * 0.05F;
        neck.xRot += lean * 0.75F;
        neck.zRot += lean * 0.35F * Mth.sin(t * 0.12F);
        head.xRot += -lean * 0.65F + pitch * Mth.DEG_TO_RAD * 0.5F;
        head.yRot += yaw * Mth.DEG_TO_RAD * 0.7F;
        head.zRot += 0.10F * Mth.sin(t * 0.05F) + lean * (0.25F + 0.05F * Mth.sin(t * 2.4F));
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1, step = Mth.cos(limbSwing * 0.6F) * s;
            leg[i].xRot += step * 0.6F * walk;
            shin[i].xRot += Math.max(0, Mth.sin(limbSwing * 0.6F) * s) * 0.6F * walk;
            arm[i].xRot += -step * 0.25F * walk + 0.03F * Mth.sin(t * 0.06F + i * 2) - (i == 0 ? knock * 1.3F : 0) + (i == 1 ? -lean * 0.9F : lean * 0.3F);
            fore[i].xRot += -(i == 0 ? knock * 0.5F : 0) - (i == 1 ? lean * 0.35F : 0);
            hand[i].xRot += i == 0 ? knock * 0.5F : -lean * 0.6F;
        }
        skirt.sway(t, 0.04F + walk * 0.10F, 0.08F);
    }
}
