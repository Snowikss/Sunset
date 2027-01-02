package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.LightGiantEntity;
import com.snowikss.fadedworld.client.model.LightGiant;
import com.snowikss.fadedworld.client.model.LightGiantModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/** The giant, and the ray out of its heart. */
@OnlyIn(Dist.CLIENT)
public final class LightGiantRenderer extends MobRenderer<LightGiantEntity, LightGiantModel<LightGiantEntity>> {
    private static final ResourceLocation SKIN = FadedWorld.id("textures/entity/light_giant.png");
    private static final RenderType GLOW = RenderType.eyes(FadedWorld.id("textures/entity/light_giant_eyes.png"));

    public LightGiantRenderer(EntityRendererProvider.Context c) {
        super(c, new LightGiantModel<>(c.bakeLayer(LightGiantModel.LAYER)), 2.4F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    private static float sky(LightGiantEntity e, float pt) {
        float k = Mth.clamp(e.phaseAmount(pt) - 1, 0, 1);
        return k * k * (3 - 2 * k);
    }

    @Override
    protected void scale(LightGiantEntity e, PoseStack ps, float pt) {
        float s = Mth.lerp(sky(e, pt), LightGiantModel.SCALE, LightGiantModel.SKY_SCALE);
        ps.scale(s, s, s);
    }

    /** It is light itself: never darker than this. */
    @Override
    protected int getBlockLightLevel(LightGiantEntity e, BlockPos p) {
        return Math.max(11, super.getBlockLightLevel(e, p));
    }

    @Override
    public void render(LightGiantEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        super.render(e, yaw, pt, ps, buffers, light);
        float k = e.strikeAmount(pt);
        if (e.move() != LightGiant.RAY || k < 0.34F || k > 0.9F) return;
        float on = Mth.clamp((k - 0.42F) / 0.05F, 0, 1) * Mth.clamp((0.88F - k) / 0.06F, 0, 1), thin = k < 0.42F ? 0.05F : 0;
        Vec3 me = e.getPosition(pt), from = new Vec3(0, 9.2, 0).add(Vec3.directionFromRotation(0, e.getViewYRot(pt)).scale(1.6)), to = e.ray().subtract(me), way = to.subtract(from);
        ps.pushPose();
        ps.translate(from.x, from.y, from.z);
        ps.mulPose(com.mojang.math.Axis.YP.rotation((float) Math.atan2(way.x, way.z)));
        ps.mulPose(com.mojang.math.Axis.XP.rotation((float) Math.acos(Mth.clamp(way.y / way.length(), -1, 1))));
        Matrix4f m = ps.last().pose();
        VertexConsumer v = buffers.getBuffer(RenderType.lightning());
        float shake = 1 + 0.12F * Mth.sin((e.tickCount + pt) * 1.9F), far = (float) way.length();
        for (float w : new float[]{1.15F, 0.7F, 0.34F}) tube(v, m, Math.max(thin, w * on * shake), far, w > 1 ? 0.28F : w > 0.5F ? 0.5F : 0.95F);
        ps.popPose();
        ps.pushPose();
        ps.translate(to.x, to.y + 0.08, to.z);
        float burst = (e.tickCount + pt) * 0.35F % 1;
        LightBladeRenderer.ring(v, ps.last().pose(), 0.4F + 2.6F * burst, 0.9F + 2.8F * burst, 0, on * (1 - burst));
        LightBladeRenderer.ring(v, ps.last().pose(), 0, 1.7F, 0.02F, 0.8F * Math.max(on, thin * 6));
        ps.popPose();
    }

    private static void tube(VertexConsumer v, Matrix4f m, float w, float far, float a) {
        for (int i = 0; i < 8; i++) {
            float a0 = i * Mth.TWO_PI / 8, a1 = (i + 1) * Mth.TWO_PI / 8;
            v.vertex(m, Mth.cos(a0) * w * 0.6F, 0, Mth.sin(a0) * w * 0.6F).color(1F, 0.88F, 0.55F, a).endVertex();
            v.vertex(m, Mth.cos(a1) * w * 0.6F, 0, Mth.sin(a1) * w * 0.6F).color(1F, 0.88F, 0.55F, a).endVertex();
            v.vertex(m, Mth.cos(a1) * w, far, Mth.sin(a1) * w).color(1F, 0.8F, 0.42F, a).endVertex();
            v.vertex(m, Mth.cos(a0) * w, far, Mth.sin(a0) * w).color(1F, 0.8F, 0.42F, a).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(LightGiantEntity e) {
        return SKIN;
    }
}
