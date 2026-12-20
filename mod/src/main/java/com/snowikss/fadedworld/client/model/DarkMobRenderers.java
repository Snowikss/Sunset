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

    private DarkMobRenderers() {}
}
