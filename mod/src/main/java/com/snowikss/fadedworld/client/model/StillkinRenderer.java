package com.snowikss.fadedworld.client.model;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.Stillkin;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class StillkinRenderer extends MobRenderer<Stillkin, StillkinModel> {
    private static final ResourceLocation TEX = FadedWorld.id("textures/entity/stillkin.png");
    private static final RenderType GLOW = RenderType.eyes(FadedWorld.id("textures/entity/stillkin_eyes.png"));

    public StillkinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new StillkinModel(ctx.bakeLayer(StillkinModel.LAYER)), 0.35F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(Stillkin e) {
        return TEX;
    }
}
