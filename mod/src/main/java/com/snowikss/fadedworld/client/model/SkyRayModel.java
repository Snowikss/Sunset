package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.SkyRayMesh;
import com.snowikss.fadedworld.entity.SkyRayEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A ray that swims through the night with the old stars on its back. The young one is the same, only small and hasty. */
public class SkyRayModel extends HierarchicalModel<SkyRayEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("sky_ray"), "main");
    private final ModelPart root, body, beacon;
    private final ModelPart[][] wing = new ModelPart[2][4], horn = new ModelPart[2][2];
    private final ModelPart[] tail = new ModelPart[6], fin = new ModelPart[2];
    private float bank, tired;

    public SkyRayModel(ModelPart root) {
        super(RenderType::entityCutout);
        this.root = root;
        body = root.getChild("body");
        for (int s = 0; s < 2; s++) {
            String n = s == 0 ? "r" : "l";
            for (int i = 0; i < 4; i++) wing[s][i] = (i == 0 ? body : wing[s][i - 1]).getChild("wing_" + n + (i + 1));
            horn[s][0] = body.getChild("horn_" + n);
            horn[s][1] = horn[s][0].getChild("horn_" + n + "b");
            fin[s] = body.getChild("fin_" + n);
        }
        for (int i = 0; i < 6; i++) tail[i] = (i == 0 ? body : tail[i - 1]).getChild("tail" + i);
        beacon = tail[5].getChild("beacon");
    }

    public static LayerDefinition createBodyLayer() {
        return SkyRayMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(SkyRayEntity e, float limbSwing, float limbAmount, float partial) {
        bank = e.bankAmount(partial);
        tired = e.tiredAmount(partial);
    }

    @Override
    public void setupAnim(SkyRayEntity e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean young = e.young();
        float t = (age + e.getId() * 31) * (young ? 0.17F : 0.06F), live = 1 - tired * 0.8F;
        body.y += (Mth.sin(t - 1.2F) * 1.6F) * live + tired * 9.5F;
        body.zRot += bank * live;
        body.xRot += (pitch * Mth.DEG_TO_RAD * 0.8F + Mth.sin(t - 0.6F) * 0.04F) * live;
        // One slow wave runs through each wing from the body to the tip.
        for (int s = 0; s < 2; s++) {
            float k = s == 0 ? 1 : -1;
            for (int i = 0; i < 4; i++) {
                float a = Mth.sin(t - i * 0.62F) * (0.17F + i * 0.05F) * live - 0.05F + tired * (i == 0 ? -0.06F : -0.10F);
                wing[s][i].zRot += k * a;
                wing[s][i].yRot += k * 0.05F * Mth.cos(t - i * 0.62F) * live;
            }
            horn[s][0].xRot += Mth.sin(t * 0.7F + s) * 0.08F;
            horn[s][1].xRot += Mth.sin(t * 0.7F + s - 0.8F) * 0.14F;
            fin[s].zRot += k * Mth.sin(t - 1.6F) * 0.2F * live;
        }
        for (int i = 0; i < 6; i++) {
            tail[i].xRot += Mth.sin(t * 0.8F - 1 - i * 0.55F) * 0.07F * live + 0.02F * live;
            tail[i].yRot += Mth.sin(t * 0.5F - i * 0.5F) * 0.08F + bank * 0.12F * live + tired * 0.12F;
        }
        float beat = 1 + 0.12F * Mth.sin(t * 1.7F);
        beacon.xScale = beacon.yScale = beacon.zScale = beat;
        beacon.zRot += t * 0.3F;
    }
}
