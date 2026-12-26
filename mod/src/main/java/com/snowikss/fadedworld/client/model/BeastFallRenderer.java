package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.entity.BeastEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;

/** The end of a rare beast: rays break out of the body and burn it away from within. */
final class BeastFallRenderer<T extends BeastEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    BeastFallRenderer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T e, float limbSwing, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (!e.falls()) return;
        float k = e.fallen(partial), gone = Math.max(0.002F, (k - 0.18F) / 0.82F);
        getParentModel().renderToBuffer(ps, buffers.getBuffer(GlowTypes.HOLES), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, gone);
        getParentModel().renderToBuffer(ps, buffers.getBuffer(GlowTypes.skin(getTextureLocation(e))), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        if (k < 0.12F) return;
        float grown = (k - 0.12F) / 0.88F, out = k > 0.94F ? (1 - k) / 0.06F : 1;
        ps.pushPose();
        ps.translate(0, 1.5 - e.heart() / e.drawn(), 0);      // the space of a model hangs upside down
        VertexConsumer vc = buffers.getBuffer(GlowTypes.GLOW);
        RandomSource r = RandomSource.create(911);
        int n = 5 + (int) (grown * 26);
        for (int i = 0; i < n; i++) {
            ps.pushPose();
            ps.mulPose(Axis.XP.rotationDegrees(r.nextFloat() * 360));
            ps.mulPose(Axis.YP.rotationDegrees(r.nextFloat() * 360 + age * (r.nextFloat() - 0.5F) * 1.6F));
            ps.mulPose(Axis.ZP.rotationDegrees(r.nextFloat() * 360 + grown * 70));
            float born = Math.min(1, (grown * 26 + 5 - i) / 3F);
            float length = (1.6F + r.nextFloat() * 3.4F) * (0.35F + grown) * born, width = (0.10F + r.nextFloat() * 0.22F) * (0.5F + grown);
            ray(vc, ps.last().pose(), length, width, (int) (150 * out * born));
            ps.popPose();
        }
        ps.popPose();
    }

    /** Two thin blades of light crosswise: white at the heart, gold and nothing at the end. */
    private static void ray(VertexConsumer vc, Matrix4f m, float length, float width, int a) {
        for (int k = 0; k < 2; k++) {
            float x = k == 0 ? width : 0, z = k == 0 ? 0 : width;
            vc.vertex(m, 0, 0, 0).color(255, 244, 214, a).endVertex();
            vc.vertex(m, x, length, z).color(255, 176, 74, 0).endVertex();
            vc.vertex(m, 0, length * 1.06F, 0).color(255, 176, 74, 0).endVertex();
            vc.vertex(m, -x, length, -z).color(255, 176, 74, 0).endVertex();
        }
    }
}
