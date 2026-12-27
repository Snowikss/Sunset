package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.entity.StoolEntity;
import com.snowikss.fadedworld.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The stool of the guests' furniture, carried or standing. */
public final class StoolRenderer extends EntityRenderer<StoolEntity> {
    public StoolRenderer(EntityRendererProvider.Context c) {
        super(c);
        shadowRadius = 0.25F;
    }

    @Override
    public ResourceLocation getTextureLocation(StoolEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(StoolEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        // held overhead it sways with the steps
        if (e.carried()) ps.mulPose(Axis.ZP.rotationDegrees(6 * Mth.sin((e.tickCount + pt) * 0.6F)));
        ps.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.GUEST.get("stool").get().defaultBlockState(), ps, buffers, light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
        super.render(e, yaw, pt, ps, buffers, light);
    }
}
