package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.act1.LightVillager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** PLACEHOLDER: the game's own villager with a mark over the head when it has noticed something. */
@OnlyIn(Dist.CLIENT)
public final class LightVillagerRenderer extends MobRenderer<LightVillager, VillagerModel<LightVillager>> {
    private static final ResourceLocation SKIN = new ResourceLocation("textures/entity/villager/villager.png");
    private static final ResourceLocation[] CLOTHES = {clothes("plains"), clothes("savanna"), clothes("snow"), clothes("taiga")};

    private static ResourceLocation clothes(String name) {
        return new ResourceLocation("textures/entity/villager/type/" + name + ".png");
    }

    public LightVillagerRenderer(EntityRendererProvider.Context c) {
        super(c, new VillagerModel<>(c.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource buffers, int light, LightVillager v, float swing, float amount, float pt, float age, float yaw, float pitch) {
                renderColoredCutoutModel(getParentModel(), CLOTHES[Math.floorMod(v.kind(), CLOTHES.length)], ps, buffers, light, v, 1, 1, 1);
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(LightVillager v) {
        return SKIN;
    }

    @Override
    protected void scale(LightVillager v, PoseStack ps, float pt) {
        ps.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public void render(LightVillager v, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        super.render(v, yaw, pt, ps, buffers, light);
        if (v.state() == 0) return;
        String mark = v.state() == 1 ? "?" : "!";
        int colour = v.state() == 1 ? 0xFFF0C860 : 0xFFE8604A;
        Font font = getFont();
        ps.pushPose();
        ps.translate(0, v.getBbHeight() + 0.75, 0);
        ps.mulPose(entityRenderDispatcher.cameraOrientation());
        ps.scale(-0.07F, -0.07F, 0.07F);
        font.drawInBatch(mark, -font.width(mark) / 2F, -4, colour, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }
}
