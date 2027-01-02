package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.MothMesh;
import com.snowikss.fadedworld.entity.MothEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A pale moth, wider than a room, with a small calm mask for a face. In the air it hangs upright; burnt, it crawls under its own wings. */
public class MothModel extends HierarchicalModel<MothEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("mother_moth"), "main");
    private final ModelPart root, body, head, bundle;
    private final ModelPart[] tail = new ModelPart[5], wing = new ModelPart[2], outer = new ModelPart[2], hind = new ModelPart[2], arm = new ModelPart[2], fore = new ModelPart[2], feeler = new ModelPart[2], feeler2 = new ModelPart[2];
    private final ModelPart[][] leg = new ModelPart[2][2], shin = new ModelPart[2][2];
    private final Strips fur = new Strips();
    private float down, dive, gust;

    public MothModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("neck").getChild("head");
        bundle = body.getChild("bundle");
        ModelPart q = body;
        for (int i = 0; i < 5; i++) tail[i] = q = q.getChild("tail" + i);
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            wing[i] = body.getChild("wing_" + s);
            outer[i] = wing[i].getChild("outer_" + s);
            hind[i] = body.getChild("hind_" + s);
            arm[i] = body.getChild("arm_" + s);
            fore[i] = arm[i].getChild("fore_" + s);
            feeler[i] = head.getChild("feeler_" + s);
            feeler2[i] = feeler[i].getChild("feeler_" + s + "2");
            for (int j = 0; j < 2; j++) {
                leg[i][j] = body.getChild("leg_" + s + j);
                shin[i][j] = leg[i][j].getChild("shin_" + s + j);
            }
        }
        for (int i = 0; i < 12; i++) hang("ruff" + i);
        for (int i = 0; i < 8; i++) hang("coat" + i);
    }

    private void hang(String name) {
        ModelPart a = body.getChild(name).getChild(name + "_a");
        fur.add(a, a.getChild(name + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return MothMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(MothEntity e, float limbSwing, float limbAmount, float partial) {
        down = e.downAmount(partial);
        dive = e.diveAmount(partial);
        gust = e.gustAmount(partial);
    }

    @Override
    public void setupAnim(MothEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age, up = 1 - down;
        // Slow, wide strokes; quick shallow ones when it is about to raise a wind.
        float w = t * 0.30F, stroke = Mth.sin(w) * (1 - gust) + Mth.sin(t * 0.95F) * gust, late = Mth.sin(w - 0.8F) * (1 - gust) + Mth.sin(t * 0.95F - 0.8F) * gust;
        body.y += up * (-6 + Mth.sin(w + 1.9F) * 1.6F) + down * 13;
        body.xRot += up * (0.16F + dive * 1.0F - gust * 0.30F) + down * 1.32F;
        body.zRot += Mth.sin(t * 0.04F) * 0.05F * up;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            // The wings beat to the front; folded back in a dive, spread flat on the ground when it is down.
            wing[i].yRot += s * (up * (-0.30F + 0.62F * stroke - dive * 0.55F + gust * 0.25F) + down * (0.10F + 0.05F * Mth.sin(t * 0.5F + i)));
            wing[i].zRot += s * (up * (0.04F * stroke - dive * 0.55F) - down * 0.42F);
            outer[i].yRot += s * (up * (0.38F * late) + down * 0.12F);
            hind[i].yRot += s * (up * (-0.22F + 0.50F * late - dive * 0.45F) + down * 0.16F);
            hind[i].zRot += s * (up * (0.10F - dive * 0.35F) - down * 0.10F);
            float grope = Mth.sin(t * 0.22F + i * Mth.PI) * down;
            arm[i].xRot += Mth.sin(t * 0.05F + i) * 0.05F - down * 1.15F + grope * 0.35F - dive * 0.9F;
            fore[i].xRot += down * 1.0F + dive * 1.1F;
            fore[i].zRot += s * (dive + down) * 0.55F;
            float twitch = Math.max(0, Mth.sin(t * 0.13F + i * 2.3F) - 0.9F) * 4;
            feeler[i].xRot += 0.10F * Mth.sin(t * 0.09F + i) + twitch * 0.3F - dive * 0.7F;
            feeler2[i].xRot += 0.14F * Mth.sin(t * 0.09F + i - 0.7F);
            for (int j = 0; j < 2; j++) {
                float k = Mth.sin(t * (0.07F + 0.25F * down) + i * 1.7F + j * 2.1F);
                leg[i][j].xRot += k * (0.08F + 0.25F * down);
                shin[i][j].zRot += s * k * 0.10F;
            }
        }
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.35F * up - down * 1.0F - dive * 0.7F;
        head.yRot += Mth.clamp(Mth.wrapDegrees(yaw), -50, 50) * Mth.DEG_TO_RAD * 0.7F * up;
        head.zRot += 0.12F * Mth.sin(t * 0.031F) + down * 0.2F * Mth.sin(t * 0.4F);
        for (int i = 0; i < 5; i++) {
            tail[i].xRot += 0.05F * Mth.sin(t * 0.08F - i * 0.7F) - down * 0.08F + dive * 0.06F;
            tail[i].zRot += 0.03F * Mth.sin(t * 0.05F - i * 0.6F);
            float beat = 1 + 0.03F * Mth.sin(t * 0.12F - i * 0.8F);
            tail[i].xScale = tail[i].zScale = beat;
        }
        bundle.zRot += 0.10F * Mth.sin(t * 0.045F);
        fur.sway(t, 0.05F, 0.08F);
    }
}
