package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShawledMesh;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The Darkness at home, in her shawl. She stands with folded hands; "work" is a hand that opens as she speaks, "load" the head bent to listen. */
public class ShawledModel<T extends Entity & ShadeWorker> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shawled"), "main");
    private final ModelPart root, chest, neck, head, face, halo;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], tail = new ModelPart[2];
    private final Strips skirt = new Strips(), hair = new Strips();
    private float talk, listen;

    public ShawledModel(ModelPart root) {
        this.root = root;
        ModelPart body = root.getChild("body");
        chest = body.getChild("chest");
        neck = chest.getChild("neck");
        head = neck.getChild("head");
        face = head.getChild("face");
        halo = neck.getChild("halo");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = chest.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            tail[i] = chest.getChild("tail_" + s);
            hair.add(head.getChild("lock_" + s), head.getChild("lock_" + s).getChild("lock_" + s + "_tip"));
        }
        for (int i = 0; i < 20; i++) {
            ModelPart u = body.getChild("skirt" + i).getChild("hem_u" + i);
            skirt.add(u, u.getChild("hem_f" + i));
        }
        for (int i = 0; i < 9; i++) hair.add(head.getChild("hair" + i), head.getChild("hair" + i).getChild("hair" + i + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return ShawledMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(T e, float limbSwing, float limbAmount, float partial) {
        talk = e.workAmount(partial);
        listen = e.loadAmount(partial);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        face.xScale = face.yScale = face.zScale = 0.5F;             // painted twice as fine as the rest of her
        float t = age + e.getId() * 31, breath = Mth.sin(t * 0.04F), walk = Math.min(1, limbAmount * 2), word = Mth.sin(t * 0.13F) * talk;
        float turn = Mth.clamp(Mth.wrapDegrees(yaw), -70, 70) * Mth.DEG_TO_RAD;
        chest.xRot += breath * 0.008F + walk * 0.04F;
        neck.yRot += turn * 0.3F;
        head.yRot += turn * 0.6F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.6F + word * 0.03F;
        head.zRot += listen * 0.12F + Mth.sin(t * 0.021F) * 0.02F;
        halo.zRot += t * 0.0016F;
        halo.y += breath * 0.2F;
        for (int i = 0; i < 2; i++) {
            arm[i].xRot += breath * 0.012F;
            tail[i].xRot += Mth.sin(t * 0.03F + i) * 0.02F - walk * 0.06F;
        }
        // the right hand leaves the left and opens while she speaks
        arm[0].xRot -= talk * (0.30F + word * 0.06F);
        arm[0].zRot += talk * 0.22F;
        fore[0].xRot -= talk * (0.10F + word * 0.05F);
        hand[0].yRot -= talk * 0.9F;
        skirt.sway(t, 0.022F + walk * 0.06F, 0.04F);
        hair.sway(t, 0.018F + walk * 0.05F, 0.035F);
    }
}
