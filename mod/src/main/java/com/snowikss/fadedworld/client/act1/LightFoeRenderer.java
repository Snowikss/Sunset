package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.LightFoe;
import com.snowikss.fadedworld.client.model.LightBellringerModel;
import com.snowikss.fadedworld.client.model.LightHoundModel;
import com.snowikss.fadedworld.client.model.LightKnightModel;
import com.snowikss.fadedworld.client.model.LightLamplighterModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The guards of the beacons: one class, four models. */
@OnlyIn(Dist.CLIENT)
public final class LightFoeRenderer extends MobRenderer<LightFoe, EntityModel<LightFoe>> {
    private final ResourceLocation skin;

    private LightFoeRenderer(EntityRendererProvider.Context c, EntityModel<LightFoe> model, String name, float shadow) {
        super(c, model, shadow);
        skin = FadedWorld.id("textures/entity/light_" + name + ".png");
        RenderType eyes = RenderType.eyes(FadedWorld.id("textures/entity/light_" + name + "_eyes.png"));
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return eyes;
            }
        });
    }

    public static LightFoeRenderer of(EntityRendererProvider.Context c, int kind) {
        return switch (kind) {
            case 0 -> new LightFoeRenderer(c, new LightHoundModel<>(c.bakeLayer(LightHoundModel.LAYER)), "hound", 0.6F);
            case 1 -> new LightFoeRenderer(c, new LightLamplighterModel<>(c.bakeLayer(LightLamplighterModel.LAYER)), "lamplighter", 0.5F);
            case 2 -> new LightFoeRenderer(c, new LightBellringerModel<>(c.bakeLayer(LightBellringerModel.LAYER)), "bellringer", 0.9F);
            case 4 -> new LightFoeRenderer(c, new com.snowikss.fadedworld.client.model.LightLampCatModel<>(c.bakeLayer(com.snowikss.fadedworld.client.model.LightLampCatModel.LAYER)), "lamp_cat", 0.5F);
            case 5 -> new LightFoeRenderer(c, new com.snowikss.fadedworld.client.model.LightMothDeerModel<>(c.bakeLayer(com.snowikss.fadedworld.client.model.LightMothDeerModel.LAYER)), "moth_deer", 0.5F);
            default -> new LightFoeRenderer(c, new LightKnightModel<>(c.bakeLayer(LightKnightModel.LAYER)), "knight", 0.8F);
        };
    }

    @Override
    public ResourceLocation getTextureLocation(LightFoe e) {
        return skin;
    }
}
