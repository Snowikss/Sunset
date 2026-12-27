package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.mesh.ShadowEchoMesh;
import com.snowikss.fadedworld.entity.ShadowEcho;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A hooded figure that was left in the dark. Walks like its owner. */
public class EchoModel extends HumanoidModel<ShadowEcho> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("shadow_echo"), "main");
    private final ModelPart lamp;
    private final ModelPart[] shards = new ModelPart[5];
    /** 1 = as it is, 0 = not there: it thins out right before the eyes, see DarkMobRenderers.Echo. */
    public float fade = 1;
    private final Strips cloak = new Strips();

    public EchoModel(ModelPart root) {
        super(root, RenderType::entityTranslucent);
        lamp = body.getChild("lamp");
        for (int i = 0; i < shards.length; i++) shards[i] = body.getChild("shard" + i);
        for (int i = 0; i < 4; i++) cloak.add(body.getChild("cloak" + i), body.getChild("cloak" + i).getChild("cloak" + i + "_tip"));
    }

    public static LayerDefinition createBodyLayer() {
        return ShadowEchoMesh.create();
    }

    /** Colour sinks together with the alpha: the glowing eyes know no alpha. */
    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        super.renderToBuffer(ps, vc, light, overlay, r * fade, g * fade, b * fade, a * fade);
    }

    @Override
    public void setupAnim(ShadowEcho e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        body.getAllParts().forEach(ModelPart::resetPose);
        super.setupAnim(e, limbSwing, limbAmount, age, yaw, pitch);
        float t = age + e.getId() * 31;
        cloak.sway(t, 0.05F + limbAmount * 0.12F, 0.07F + limbAmount * 0.1F);
        cloak.lean(limbAmount * 0.45F);
        lamp.zRot += Mth.sin(limbSwing * 0.66F) * 0.25F * limbAmount;
        for (int i = 0; i < shards.length; i++) {
            shards[i].y += Mth.sin(t * 0.05F + i * 2) * 1.2F;
            shards[i].x += Mth.sin(t * 0.03F + i) * 0.6F;
            shards[i].yRot += t * 0.02F * (i % 2 == 0 ? 1 : -1);
            shards[i].zRot += t * 0.013F;
        }
    }
}
