package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.DustlingMesh;
import com.snowikss.fadedworld.entity.DustlingEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A thin figure wrapped in its own wings. When it means it, the cloak opens and so does the face. */
public class DustlingModel extends HierarchicalModel<DustlingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("dustling"), "main");
    private final ModelPart root, body, head;
    private final ModelPart[] tail = new ModelPart[3], wing = new ModelPart[2], lead = new ModelPart[2], mask = new ModelPart[2], feeler = new ModelPart[2], feeler2 = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2];
    private final ModelPart[][] arm = new ModelPart[2][2], fore = new ModelPart[2][2];
    private final Strips fur;
    private float open, leap, down;

    public DustlingModel(ModelPart root) {
        super(RenderType::entityCutout);     // flat pieces show one side at a time, or both flicker through each other
        this.root = root;
        body = root.getChild("body");
        head = body.getChild("head");
        ModelPart q = body;
        for (int i = 0; i < 3; i++) tail[i] = q = q.getChild("tail" + i);
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? "r" : "l";
            wing[i] = body.getChild("wing_" + s);
            lead[i] = wing[i].getChild("lead_" + s);
            mask[i] = head.getChild("mask_" + s);
            feeler[i] = head.getChild("feeler_" + s);
            feeler2[i] = feeler[i].getChild("feeler_" + s + "2");
            leg[i] = root.getChild("leg_" + s);
            shin[i] = leg[i].getChild("shin_" + s);
            for (int j = 0; j < 2; j++) {
                arm[i][j] = body.getChild("arm_" + s + j);
                fore[i][j] = arm[i][j].getChild("fore_" + s + j);
            }
        }
        fur = Strips.hung(body, "ruff", 10);
    }

    public static LayerDefinition createBodyLayer() {
        return DustlingMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(DustlingEntity e, float limbSwing, float limbAmount, float partial) {
        open = e.openAmount(partial);
        leap = e.leapAmount(partial);
        down = e.downAmount(partial);
    }

    @Override
    public void setupAnim(DustlingEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float t = age + e.getId() * 17, walk = Math.min(1, limbAmount * 1.5F), shut = 1 - open;
        float beat = Mth.sin(t * (0.5F + 0.5F * leap));
        body.y += Mth.sin(t * 0.07F) * 0.5F + down * 5;
        body.xRot += 0.10F * walk + leap * 0.75F + down * 0.55F - (open - leap) * (1 - down) * 0.18F;
        body.zRot += Mth.sin(t * 0.045F) * 0.03F;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1;
            // Shut: the wing hangs from the shoulder, its front edge wrapped round the breast. Open: straight out to the side.
            wing[i].zRot += s * (shut * (1.42F + 0.03F * Mth.sin(t * 0.07F + i)) + open * (-0.28F + 0.10F * beat - leap * 0.12F + down * 0.75F));
            wing[i].yRot += s * open * (0.24F * beat - 0.12F - leap * 0.45F);
            wing[i].xRot += shut * walk * 0.10F;
            lead[i].xRot += shut * 1.45F - open * 0.10F;
            mask[i].yRot += s * -(open * 1.15F);
            mask[i].x += s * open * 0.4F;
            float twitch = Math.max(0, Mth.sin(t * 0.13F + i * 2.3F) - 0.9F) * 4;
            feeler[i].xRot += 0.10F * Mth.sin(t * 0.09F + i) + twitch * 0.3F - leap * 0.6F - open * 0.25F;
            feeler2[i].xRot += 0.14F * Mth.sin(t * 0.09F + i - 0.7F);
            float step = Mth.cos(limbSwing * 0.6F) * -s;
            leg[i].xRot += step * 0.6F * walk * (1 - leap) + leap * 0.9F + down * -0.5F;
            shin[i].xRot += Math.max(0, Mth.sin(limbSwing * 0.6F) * -s) * 0.7F * walk + leap * 0.3F + down * 0.7F;
            leg[i].y += down * 1.5F;
            for (int j = 0; j < 2; j++) {
                float k = Mth.sin(t * 0.11F + i * 1.7F + j * 2.1F);
                arm[i][j].xRot += k * 0.05F - open * 0.75F;
                arm[i][j].zRot += s * -open * 0.35F;
                fore[i][j].xRot += k * 0.08F + open * 0.95F;
            }
        }
        head.yRot += yaw * Mth.DEG_TO_RAD * 0.6F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F - leap * 0.6F - down * 0.3F;
        head.zRot += 0.14F * Mth.sin(t * 0.031F) + down * 0.2F * Mth.sin(t * 0.5F);
        for (int i = 0; i < 3; i++) tail[i].xRot += 0.05F * Mth.sin(t * 0.08F - i * 0.7F) + leap * 0.12F;
        fur.sway(t, 0.05F, 0.08F);
    }
}
