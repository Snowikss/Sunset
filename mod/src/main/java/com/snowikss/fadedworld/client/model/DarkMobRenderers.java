package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.entity.WhispererEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public final class DarkMobRenderers {

    public static final class Whisperer extends MobRenderer<WhispererEntity, WhispererModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/whisperer.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/whisperer_eyes.png"));

        public Whisperer(EntityRendererProvider.Context ctx) {
            super(ctx, new WhispererModel(ctx.bakeLayer(WhispererModel.LAYER)), 0.0F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(WhispererEntity e) {
            return TEX;
        }
    }

    public static final class Weeper extends MobRenderer<WeeperEntity, WeeperModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/weeper.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/weeper_eyes.png"));

        public Weeper(EntityRendererProvider.Context ctx) {
            super(ctx, new WeeperModel(ctx.bakeLayer(WeeperModel.LAYER)), 0.5F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(WeeperEntity e) {
            return TEX;
        }
    }

    /** The small light is drawn only by its particles. */
    public static final class Wisp extends net.minecraft.client.renderer.entity.EntityRenderer<com.snowikss.fadedworld.entity.EmberWisp> {
        public Wisp(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.EmberWisp e) {
            return FadedWorld.id("textures/entity/shadow_echo.png");
        }
    }

    /** A see-through dark figure with faint eyes. */
    public static final class Echo extends net.minecraft.client.renderer.entity.HumanoidMobRenderer<com.snowikss.fadedworld.entity.ShadowEcho,
            net.minecraft.client.model.HumanoidModel<com.snowikss.fadedworld.entity.ShadowEcho>> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/shadow_echo.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/shadow_echo_eyes.png"));

        public Echo(EntityRendererProvider.Context ctx) {
            super(ctx, new net.minecraft.client.model.HumanoidModel<>(ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER)), 0.0F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.ShadowEcho e) {
            return TEX;
        }

        @Override
        protected RenderType getRenderType(com.snowikss.fadedworld.entity.ShadowEcho e, boolean visible, boolean translucent, boolean glowing) {
            return RenderType.entityTranslucent(TEX);
        }
    }

    private DarkMobRenderers() {}
}
