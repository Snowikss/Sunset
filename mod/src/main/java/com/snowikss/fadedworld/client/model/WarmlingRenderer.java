package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.AshBird;
import com.snowikss.fadedworld.entity.Warmling;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the creature and the thing it wishes for. Its words are drawn by client/Speech. */
public class WarmlingRenderer extends MobRenderer<Warmling, WarmlingModel> {
    private static final ResourceLocation TEX = FadedWorld.id("textures/entity/warmling.png");
    private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/warmling_eyes.png"));

    private final ItemRenderer items;

    public WarmlingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WarmlingModel(ctx.bakeLayer(WarmlingModel.LAYER)), 0.28F);
        items = ctx.getItemRenderer();
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(Warmling e) {
        return TEX;
    }

    /** While it speaks, the words take the place of the name. */
    @Override
    protected boolean shouldShowName(Warmling e) {
        return e.speech().isEmpty() && super.shouldShowName(e);
    }

    @Override
    public void render(Warmling e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(e, yaw, partial, pose, buffers, light);
        icon(e, partial, pose, buffers);
    }

    /** The thing it wishes for floats beside its candle and bobs, impatient. */
    private void icon(Warmling e, float partial, PoseStack pose, MultiBufferSource buffers) {
        ItemStack s = e.icon();
        if (s.isEmpty() || entityRenderDispatcher.distanceToSqr(e) > 40 * 40) return;
        float t = e.tickCount + partial, beat = 1 + 0.12F * (float) Math.max(0, Math.sin(t * 0.25));
        // From close by it would fill half the view.
        beat *= Math.min(1, 0.4F + 0.2F * (float) Math.sqrt(entityRenderDispatcher.distanceToSqr(e)));
        pose.pushPose();
        pose.translate(0, e.getBbHeight() + 0.6 + Math.sin(t * 0.12) * 0.05, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.55F * beat, 0.55F * beat, 0.55F * beat);
        items.renderStatic(s, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
        pose.popPose();
    }

    public static class Bird extends MobRenderer<AshBird, AshBirdModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/ash_bird.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/ash_bird_eyes.png"));

        public Bird(EntityRendererProvider.Context ctx) {
            super(ctx, new AshBirdModel(ctx.bakeLayer(AshBirdModel.LAYER)), 0.12F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(AshBird e) {
            return TEX;
        }
    }
}
