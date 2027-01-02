package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.ShadeHelper;
import com.snowikss.fadedworld.client.model.ShadeGardenerModel;
import com.snowikss.fadedworld.client.model.ShadePorterModel;
import com.snowikss.fadedworld.client.model.ShadeScoutModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The three shadows of act 1: one class, three models. */
@OnlyIn(Dist.CLIENT)
public final class ShadeHelperRenderer extends MobRenderer<ShadeHelper, EntityModel<ShadeHelper>> {
    private final ResourceLocation skin;
    private ResourceLocation[] skins;

    private ShadeHelperRenderer(EntityRendererProvider.Context c, EntityModel<ShadeHelper> model, String name, float shadow) {
        super(c, model, shadow);
        skin = FadedWorld.id("textures/entity/" + name + ".png");
        RenderType eyes = RenderType.eyes(FadedWorld.id("textures/entity/" + name + "_eyes.png"));
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return eyes;
            }
        });
    }

    public static ShadeHelperRenderer gardener(EntityRendererProvider.Context c) {
        return new ShadeHelperRenderer(c, new ShadeGardenerModel<>(c.bakeLayer(ShadeGardenerModel.LAYER)), "shade_gardener", 0.4F);
    }

    public static ShadeHelperRenderer scout(EntityRendererProvider.Context c) {
        return new ShadeHelperRenderer(c, new ShadeScoutModel<>(c.bakeLayer(ShadeScoutModel.LAYER)), "shade_scout", 0.4F);
    }

    public static ShadeHelperRenderer porter(EntityRendererProvider.Context c) {
        return new ShadeHelperRenderer(c, new ShadePorterModel<>(c.bakeLayer(ShadePorterModel.LAYER)), "shade_porter", 0.9F);
    }

    public static ShadeHelperRenderer nameless(EntityRendererProvider.Context c) {
        ShadeHelperRenderer r = new ShadeHelperRenderer(c, new com.snowikss.fadedworld.client.model.ShadeNamelessModel<>(c.bakeLayer(com.snowikss.fadedworld.client.model.ShadeNamelessModel.LAYER)), "shade_nameless", 0.3F);
        r.skins = new ResourceLocation[]{r.skin, FadedWorld.id("textures/entity/shade_nameless_1.png"), FadedWorld.id("textures/entity/shade_nameless_2.png")};
        return r;
    }

    public static ShadeHelperRenderer lady(EntityRendererProvider.Context c) {
        return new ShadeHelperRenderer(c, new com.snowikss.fadedworld.client.model.ShawledModel<>(c.bakeLayer(com.snowikss.fadedworld.client.model.ShawledModel.LAYER)), "shawled", 0.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(ShadeHelper e) {
        return skins == null ? skin : skins[Math.floorMod(e.look(), skins.length)];
    }
}
