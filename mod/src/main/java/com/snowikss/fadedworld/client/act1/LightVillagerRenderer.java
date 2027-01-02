package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.LightVillager;
import com.snowikss.fadedworld.client.model.CandleFolkModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The people of the Light's village: three looks, the flame on the crown says what they have noticed. */
@OnlyIn(Dist.CLIENT)
public final class LightVillagerRenderer extends MobRenderer<LightVillager, CandleFolkModel<LightVillager>> {
    private static final String[] NAMES = {"candle_lady", "candle_elder", "candle_boy"};
    private static final ResourceLocation[] SKINS = new ResourceLocation[NAMES.length];
    private static final RenderType[] EYES = new RenderType[NAMES.length];
    private final CandleFolkModel<LightVillager>[] models;

    @SuppressWarnings("unchecked")
    public LightVillagerRenderer(EntityRendererProvider.Context c) {
        super(c, new CandleFolkModel<>(c.bakeLayer(CandleFolkModel.LAYERS[0]), 0), 0.4F);
        models = new CandleFolkModel[]{model, new CandleFolkModel<>(c.bakeLayer(CandleFolkModel.LAYERS[1]), 1), new CandleFolkModel<>(c.bakeLayer(CandleFolkModel.LAYERS[2]), 2)};
        for (int i = 0; i < NAMES.length; i++) {
            SKINS[i] = FadedWorld.id("textures/entity/" + NAMES[i] + ".png");
            EYES[i] = RenderType.eyes(FadedWorld.id("textures/entity/" + NAMES[i] + "_eyes.png"));
        }
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                for (int i = 0; i < models.length; i++) if (models[i] == model) return EYES[i];
                return EYES[0];
            }
        });
    }

    private static int look(LightVillager v) {
        return Math.floorMod(v.kind(), NAMES.length);
    }

    @Override
    public ResourceLocation getTextureLocation(LightVillager v) {
        return SKINS[look(v)];
    }

    @Override
    public void render(LightVillager v, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        model = models[look(v)];
        super.render(v, yaw, pt, ps, buffers, light);
    }
}
