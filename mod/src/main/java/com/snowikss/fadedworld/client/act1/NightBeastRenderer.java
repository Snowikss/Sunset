package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.NightBeastEntity;
import com.snowikss.fadedworld.client.model.NightBeastModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The animals of the night: one class, five models, and each with a burnt look. */
@OnlyIn(Dist.CLIENT)
public final class NightBeastRenderer extends MobRenderer<NightBeastEntity, NightBeastModel<NightBeastEntity>> {
    private static final float[] SHADOW = {0.8F, 0.35F, 0.45F, 0.4F, 0.25F};
    private final ResourceLocation well, burnt;

    public NightBeastRenderer(EntityRendererProvider.Context c, NightBeastModel.Kind kind) {
        super(c, new NightBeastModel<>(c.bakeLayer(layer(kind)), kind), SHADOW[kind.ordinal()]);
        String name = "textures/entity/" + kind.texture;
        well = FadedWorld.id(name + ".png");
        burnt = FadedWorld.id(name + "_burnt.png");
        RenderType glow = RenderType.eyes(FadedWorld.id(name + "_eyes.png")), embers = RenderType.eyes(FadedWorld.id(name + "_burnt_eyes.png"));
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource to, int light, NightBeastEntity e, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!e.isInvisible()) getParentModel().renderToBuffer(pose, to.getBuffer(e.burnt() ? embers : glow), 15728640, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        });
    }

    public static ModelLayerLocation layer(NightBeastModel.Kind kind) {
        return new ModelLayerLocation(FadedWorld.id(kind.texture), "main");
    }

    @Override
    public ResourceLocation getTextureLocation(NightBeastEntity e) {
        return e.burnt() ? burnt : well;
    }
}
