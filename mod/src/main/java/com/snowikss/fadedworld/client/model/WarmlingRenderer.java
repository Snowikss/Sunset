package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.AshBird;
import com.snowikss.fadedworld.entity.Warmling;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Draws the creature and what it is saying: warm letters over its head, readable from close by. */
public class WarmlingRenderer extends MobRenderer<Warmling, WarmlingModel> {
    private static final ResourceLocation TEX = FadedWorld.id("textures/entity/warmling.png");
    private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/warmling_eyes.png"));

    public WarmlingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new WarmlingModel(ctx.bakeLayer(WarmlingModel.LAYER)), 0.28F);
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
        String text = e.speech();
        if (text.isEmpty() || entityRenderDispatcher.distanceToSqr(e) > 18 * 18) return;
        Font font = getFont();
        List<FormattedCharSequence> lines = font.split(Component.literal(text), 150);
        pose.pushPose();
        pose.translate(0, e.getBbHeight() + 0.55 + lines.size() * 0.22, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.022F, -0.022F, 0.022F);
        int y = 0;
        for (FormattedCharSequence l : lines) {
            font.drawInBatch(l, -font.width(l) / 2F, y, 0xFFFFE3B0, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0x70140C10, LightTexture.FULL_BRIGHT);
            y += 10;
        }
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
