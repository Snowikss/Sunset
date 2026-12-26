package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.SlumbererMesh;
import com.snowikss.fadedworld.entity.SlumbererEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A hill of fur and moss with its chin on its paws. The mesh is the sleeping pose; waking lifts the head out of it. */
public class SlumbererModel extends HierarchicalModel<SlumbererEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("slumberer"), "main");
    private final ModelPart root, body, tree, crown, neck, head, jaw, bell, clapper;
    private final ModelPart[] pupil = new ModelPart[2], lid = new ModelPart[2], brow = new ModelPart[2], ear = new ModelPart[2], tip = new ModelPart[2], paw = new ModelPart[2], tail = new ModelPart[4];
    private final Strips beard;
    private float stir, watch;

    public SlumbererModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        body = root.getChild("body");
        tree = body.getChild("tree");
        crown = tree.getChild("crown");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        bell = head.getChild("bell");
        clapper = bell.getChild("clapper");
        beard = Strips.hung(jaw, "beard", 5);
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            pupil[i] = head.getChild("eye_" + s).getChild("pupil_" + s);
            lid[i] = head.getChild("lid_" + s);
            brow[i] = head.getChild("brow_" + s);
            ear[i] = head.getChild("ear_" + s);
            tip[i] = ear[i].getChild("eartip_" + s);
            paw[i] = body.getChild("fore_" + s).getChild("paw_" + s);
        }
        ModelPart t = body;
        for (int i = 0; i < 4; i++) tail[i] = t = t.getChild("tail" + i);
    }

    public static LayerDefinition createBodyLayer() {
        return SlumbererMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(SlumbererEntity e, float limbSwing, float limbAmount, float partial) {
        stir = e.stirAmount(partial);
        watch = e.watchAmount(partial);
    }

    @Override
    public void setupAnim(SlumbererEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float up = Math.max(stir * 0.3F, watch), asleep = 1 - Math.max(stir, watch);

        // Asleep it breathes slowly and deep; when it listens it nearly holds its breath.
        float breath = Mth.sin(age * 0.045F) * (0.35F + 0.65F * asleep);
        body.yScale = 1 + 0.022F * breath;
        body.xScale = 1 + 0.012F * breath;
        tree.zRot += 0.03F * Mth.sin(age * 0.045F - 0.8F);
        crown.zRot += 0.035F * Mth.sin(age * 0.045F - 1.4F);
        crown.xRot += 0.02F * Mth.sin(age * 0.031F);

        // The neck pulls the head up and back, the head stays level and turns slowly over the field.
        float sweep = Mth.sin(age * 0.07F) * watch;
        neck.xRot -= up * 0.72F;
        neck.y -= up * 5.5F;
        neck.z -= up * 2.5F;
        neck.yRot += sweep * 0.12F;
        head.xRot += up * 0.80F + breath * 0.012F;
        head.yRot += sweep * 0.30F;
        head.zRot += stir * (1 - watch) * 0.10F + sweep * 0.05F;
        jaw.xRot += 0.03F + 0.03F * breath * asleep;

        // A crack of one eye first, then both wide open.
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1;
            float open = Mth.clamp(Math.max(watch, stir * (i == 1 ? 0.55F : 0.18F)), 0, 1);
            float blink = watch > 0.95F && (age + 20) % 47 < 3 ? 0.6F : 0;
            lid[i].yScale = 1 - 0.86F * open * (1 - blink);
            brow[i].y -= open * 0.7F;
            brow[i].zRot -= s * open * 0.16F;
            pupil[i].x += Mth.sin(age * 0.07F + 0.5F) * 0.8F * watch;
            pupil[i].y += 0.2F * watch;
            // The ears hang in sleep, one twitches at a sound, both stand up to listen.
            float twitch = asleep * Math.max(0, Mth.sin(age * 0.021F + i * 2.6F) - 0.965F) * 28 * Mth.sin(age * 1.3F);
            float perk = Math.max(watch, stir * 0.75F);
            ear[i].zRot -= s * (perk * 1.0F + twitch * 0.2F);
            ear[i].yRot += s * perk * 0.28F + s * sweep * 0.15F;
            tip[i].zRot -= s * perk * 0.35F;
            paw[i].xRot -= stir * (1 - watch) * (i == 0 ? 0.05F : 0.16F);
        }
        float ring = stir * (1 - watch * 0.8F);
        bell.zRot += Mth.sin(age * 0.55F) * 0.38F * ring + Mth.sin(age * 0.05F) * 0.03F;
        bell.xRot -= up * 0.08F;
        clapper.zRot -= Mth.sin(age * 0.55F - 0.7F) * 0.6F * ring;
        for (int i = 0; i < 4; i++) tail[i].yRot += Mth.sin(age * 0.06F - i * 0.7F) * (0.015F + 0.05F * stir) * (i + 1);
        beard.sway(age, 0.05F, 0.05F);
    }
}
