package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.SurveyorMesh;
import com.snowikss.fadedworld.entity.SurveyorEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** Long legs, a coat of two halves and an instrument for a head. The rod is always in its hand, the book only when it writes. */
public class SurveyorModel extends HierarchicalModel<SurveyorEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("surveyor"), "main");
    private final ModelPart root, body, neck, neck2, head, scope, lid, small, rod, plumb, book, feather;
    private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], hand = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2], foot = new ModelPart[2];
    private final Strips tails, scarf;
    private final float[] act = new float[SurveyorEntity.ACTS];

    public SurveyorModel(ModelPart root) {
        super(RenderType::entityCutout);
        this.root = root;
        body = root.getChild("body");
        neck = body.getChild("neck");
        neck2 = neck.getChild("neck2");
        head = neck2.getChild("head");
        scope = head.getChild("scope");
        lid = scope.getChild("lid");
        small = scope.getChild("small");
        feather = head.getChild("hat").getChild("feather");
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            arm[i] = body.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            hand[i] = fore[i].getChild("hand_" + s);
            leg[i] = root.getChild("leg_" + s);
            shin[i] = leg[i].getChild("shin_" + s);
            foot[i] = shin[i].getChild("foot_" + s);
        }
        rod = hand[0].getChild("rod");
        plumb = rod.getChild("plumb");
        book = hand[1].getChild("book");
        tails = Strips.hung(body, "tail", 12);
        scarf = Strips.hung(neck, "scarf", 2);
    }

    public static LayerDefinition createBodyLayer() {
        return SurveyorMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(SurveyorEntity e, float limbSwing, float limbAmount, float partial) {
        for (int i = 0; i < act.length; i++) act[i] = e.amount(i, partial);
    }

    @Override
    public void setupAnim(SurveyorEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 31, walk = Math.min(1, limbAmount * 2.4F), breath = Mth.sin(t * 0.05F);
        float measure = act[SurveyorEntity.MEASURE], listen = act[SurveyorEntity.LISTEN], write = act[SurveyorEntity.WRITE], talk = act[SurveyorEntity.TALK];

        // The step of a wading bird: a leg is lifted high and put down with care.
        for (int i = 0; i < 2; i++) {
            float w = limbSwing * 0.55F + i * Mth.PI, lift = Math.max(0, Mth.sin(w)) * walk;
            leg[i].xRot += Mth.cos(w) * 0.45F * walk - lift * 0.55F;
            shin[i].xRot += lift * 0.95F;
            foot[i].xRot += lift * 0.35F - Mth.cos(w) * 0.2F * walk;
        }
        float bob = Mth.sin(limbSwing * 1.1F) * walk;
        body.y += bob * 0.5F + breath * 0.12F + listen * 1.2F;
        body.xRot += 0.10F * walk + 0.16F * measure + 0.34F * listen + 0.06F * write;
        body.zRot += Mth.cos(limbSwing * 0.55F) * 0.04F * walk;
        // The hips stay over the feet while the back bends.
        body.z += 0.8F * measure + 1.6F * listen;

        // A bird keeps its head still while the body goes on.
        neck.xRot += bob * 0.08F - 0.10F * measure + 0.22F * listen + 0.10F * write;
        neck2.xRot -= bob * 0.08F + 0.30F * listen;
        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -80, 80) * Mth.DEG_TO_RAD * (1 - listen) + 1.25F * listen;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F * (1 - write) + 0.35F * write - 0.10F * measure;
        head.zRot += Mth.sin(t * 0.021F) * 0.05F + talk * Mth.sin(t * 0.09F) * 0.10F + 0.25F * listen;
        scope.xRot += Mth.sin(t * 0.033F) * 0.05F + 0.10F * measure;
        // It focuses: the tube goes a little forward and back.
        scope.z += Mth.sin(t * 0.11F) * 0.5F * measure;
        small.zRot += (measure + 0.4F * talk) * Mth.sin(t * 0.16F) * 0.9F;
        feather.xRot += breath * 0.08F + bob * 0.12F;

        // The lid falls before the glass for a blink, and half way while it listens.
        float blink = t % 97 < 6 ? Mth.sin((t % 97) / 6 * Mth.PI) : 0;
        lid.xRot = -2.2F * (1 - Math.max(blink, listen * 0.8F));

        // The right arm: walking it uses the rod as a stick, measuring it puts the rod to the Wall.
        float tap = measure * Math.max(0, Mth.sin(t * 0.12F));
        arm[0].xRot += -0.75F * measure + 0.25F * listen + Mth.cos(limbSwing * 0.55F) * 0.22F * walk - tap * 0.10F;
        fore[0].xRot += 0.45F * measure;
        hand[0].xRot += 0.15F * measure;
        rod.xRot += 0.35F * listen + 0.12F * measure;
        // The left one: at rest the book is shut away, writing it is held before the glass, listening the palm lies on the Wall.
        arm[1].xRot += 0.35F - 0.45F * write - 1.75F * listen - 0.35F * measure - talk * (0.25F + 0.12F * Mth.sin(t * 0.13F)) - Mth.cos(limbSwing * 0.55F) * 0.22F * walk;
        arm[1].yRot += 0.25F * write;
        fore[1].xRot += 0.45F - 0.65F * write + 0.15F * listen - talk * 0.45F;
        hand[1].xRot += -0.8F * listen;
        book.visible = write > 0.25F;
        if (write > 0.25F) hand[1].zRot += Mth.sin(t * 0.5F) * 0.03F;

        // The cord hangs straight down whatever the rod does, apart from a slow swing.
        float over = body.xRot + arm[0].xRot + fore[0].xRot + hand[0].xRot + rod.xRot;
        plumb.xRot = -over + Mth.sin(t * 0.08F) * (0.05F + 0.15F * walk + 0.10F * measure);
        plumb.zRot = -(arm[0].zRot + fore[0].zRot) + Mth.cos(t * 0.06F) * 0.05F;
        tails.sway(t, 0.03F + walk * 0.07F, 0.07F);
        scarf.sway(t, 0.06F + walk * 0.08F, 0.06F);
    }
}
