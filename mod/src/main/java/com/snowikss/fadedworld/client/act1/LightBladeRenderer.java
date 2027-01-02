package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.act1.LightBlade;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/** A blade of pure light, seven blocks long. */
@OnlyIn(Dist.CLIENT)
public final class LightBladeRenderer extends EntityRenderer<LightBlade> {
    public LightBladeRenderer(EntityRendererProvider.Context c) {
        super(c);
    }

    @Override
    public void render(LightBlade e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        float t = e.tickCount + pt, left = e.life() - t;
        VertexConsumer v = buffers.getBuffer(RenderType.lightning());
        ps.pushPose();
        Matrix4f m = ps.last().pose();
        if (t < LightBlade.LANDS) {
            // where it will strike: a ring that closes
            float k = Math.min(1, t / LightBlade.WARN), r = 2.6F - 1.5F * k;
            ring(v, m, r, r + 0.18F, 0.06F, 0.25F + 0.6F * k);
            ring(v, m, 0, 0.5F * k, 0.05F, 0.5F * k);
            shaft(v, m, 0.04F, 0, 26, 0.35F * k);
        }
        if (t > LightBlade.WARN) {
            float fall = Mth.clamp((t - LightBlade.WARN) / LightBlade.FALL, 0, 1), up = 26 * (1 - fall * fall), fade = Mth.clamp(left / LightBlade.FADE, 0, 1), since = Math.max(0, t - LightBlade.LANDS);
            float flash = (float) Math.exp(-since * 0.25F);
            ps.translate(0, up, 0);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(e.getId() * 47 % 360));
            ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(7));
            m = ps.last().pose();
            blade(v, m, 0.62F * (0.4F + 0.6F * fade), 7 * fade, 0.55F * fade);
            blade(v, m, 0.3F * fade, 6.6F * fade, 0.95F * fade);
            ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-7));
            m = ps.last().pose();
            if (since > 0 && flash > 0.03F) {
                ring(v, m, 5 * (1 - flash), 5 * (1 - flash) + 0.5F, 0.1F, flash);
                shaft(v, m, 1.1F * flash, 0, 22, 0.7F * flash);
            }
        }
        ps.popPose();
    }

    private static void at(VertexConsumer v, Matrix4f m, float x, float y, float z, float a) {
        v.vertex(m, x, y, z).color(1F, 0.86F, 0.5F, Mth.clamp(a, 0, 1)).endVertex();
    }

    /** Four faces, wide at a third of its height, a point at both ends. */
    private static void blade(VertexConsumer v, Matrix4f m, float w, float h, float a) {
        for (int i = 0; i < 4; i++) {
            float x = i == 0 ? w : i == 2 ? -w : 0, z = i == 1 ? w : i == 3 ? -w : 0, x1 = -z, z1 = x;
            at(v, m, x * 0.3F, -0.4F, z * 0.3F, a);
            at(v, m, x1 * 0.3F, -0.4F, z1 * 0.3F, a);
            at(v, m, x1, h * 0.62F, z1, a);
            at(v, m, x, h * 0.62F, z, a);
            at(v, m, x, h * 0.62F, z, a);
            at(v, m, x1, h * 0.62F, z1, a);
            at(v, m, 0, h, 0, a * 0.6F);
            at(v, m, 0, h, 0, a * 0.6F);
        }
    }

    static void shaft(VertexConsumer v, Matrix4f m, float w, float from, float to, float a) {
        for (int i = 0; i < 4; i++) {
            float x = i == 0 ? w : i == 2 ? -w : 0, z = i == 1 ? w : i == 3 ? -w : 0, x1 = -z, z1 = x;
            at(v, m, x, from, z, a);
            at(v, m, x1, from, z1, a);
            at(v, m, x1, to, z1, 0);
            at(v, m, x, to, z, 0);
        }
    }

    static void ring(VertexConsumer v, Matrix4f m, float in, float out, float y, float a) {
        for (int i = 0; i < 28; i++) {
            float a0 = i * Mth.TWO_PI / 28, a1 = (i + 1) * Mth.TWO_PI / 28;
            at(v, m, Mth.cos(a0) * in, y, Mth.sin(a0) * in, a);
            at(v, m, Mth.cos(a1) * in, y, Mth.sin(a1) * in, a);
            at(v, m, Mth.cos(a1) * out, y, Mth.sin(a1) * out, a);
            at(v, m, Mth.cos(a0) * out, y, Mth.sin(a0) * out, a);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(LightBlade e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
