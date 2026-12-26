package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.GluttonMesh;
import com.snowikss.fadedworld.entity.GluttonEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A mountain of grey flesh that waddles on short legs. The belly is its real mouth; a swallowed lantern still burns inside. */
public class GluttonModel extends HierarchicalModel<GluttonEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("glutton"), "main");
    private final ModelPart root, body, belly, chest, head, jaw, lamp, flapR, flapL;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], leg = new ModelPart[2], fold = new ModelPart[2];
    private final Strips rags = new Strips();
    private float open, reach;

    public GluttonModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        this.body = root.getChild("body");
        this.belly = body.getChild("belly");
        this.chest = body.getChild("chest");
        this.head = chest.getChild("head");
        this.jaw = head.getChild("jaw");
        this.lamp = belly.getChild("lamp");
        this.flapR = belly.getChild("flap_r");
        this.flapL = belly.getChild("flap_l");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            leg[i] = root.getChild("leg_" + s);
            fold[i] = chest.getChild("fold_" + s);
            for (int j = 0; j < 2; j++) {
                ModelPart a = arm[i].getChild("rag_" + s + j).getChild("rag_" + s + j + "_a");
                rags.add(a, a.getChild("rag_" + s + j + "_tip"));
            }
        }
        for (int i = 0; i < 7; i++) {
            ModelPart a = body.getChild("apron" + i + "_a");
            rags.add(a, a.getChild("apron" + i + "_tip"));
        }
    }

    public static LayerDefinition createBodyLayer() {
        return GluttonMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(GluttonEntity e, float limbSwing, float limbAmount, float partial) {
        open = e.openAmount(partial);
        reach = e.reachAmount(partial);
    }

    @Override
    public void setupAnim(GluttonEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 31, walk = Math.min(1, limbAmount * 2.2F);
        // Heavy breath: the belly fills, the shoulders follow late.
        float breath = Mth.sin(t * 0.055F), late = Mth.sin(t * 0.055F - 0.9F);
        belly.xScale = 1 + 0.018F * breath + 0.05F * reach;
        belly.zScale = 1 + 0.03F * breath + 0.05F * reach;
        chest.xRot += late * 0.025F - reach * 0.34F + open * 0.08F;
        for (ModelPart f : fold) f.xRot += late * 0.05F;

        // A waddle: the whole weight goes over one leg, then over the other.
        float w = limbSwing * 0.62F, roll = Mth.cos(w) * walk;
        body.zRot += roll * 0.10F;
        body.yRot += Mth.sin(w) * walk * 0.09F;
        body.y -= Math.abs(Mth.sin(w)) * walk * 0.9F;
        chest.zRot -= roll * 0.06F;
        belly.zRot += Mth.cos(w - 0.7F) * walk * 0.05F;                 // it arrives a moment after the bones
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            leg[i].xRot += Mth.sin(w) * s * walk * 0.42F;
            leg[i].y -= Math.max(0, Mth.cos(w) * s) * walk * 1.3F;
            arm[i].xRot += Mth.sin(w) * -s * walk * 0.22F + late * 0.03F - reach * 1.05F + open * 0.12F;
            arm[i].zRot += s * (0.05F * breath + reach * 0.55F);
            fore[i].xRot -= reach * 0.35F;
            fore[i].zRot -= s * reach * 0.3F;
            hand[i].xRot += reach * 0.7F;
        }

        head.yRot += yaw * Mth.DEG_TO_RAD * 0.55F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F + reach * 0.35F;
        jaw.xRot += 0.05F + 0.04F * breath + open * 0.35F;

        // The two halves never quite meet: it chews.
        float chew = 0.07F + 0.05F * Math.max(0, Mth.sin(t * 0.11F));
        flapR.yRot += chew + open * 1.75F;
        flapL.yRot -= chew + open * 1.75F;
        lamp.zRot += Mth.sin(t * 0.07F) * 0.12F + roll * 0.25F;
        lamp.xRot += Mth.cos(t * 0.05F) * 0.08F;
        rags.sway(t, 0.05F + walk * 0.1F, 0.07F);
    }
}
