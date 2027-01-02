package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.act1.CandleHouseBlock;
import com.snowikss.fadedworld.act1.HaulChest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The chest in the arms of whoever carries it: before the eyes of the thief, before the chest of the other. */
@OnlyIn(Dist.CLIENT)
public final class HaulChestRenderer extends EntityRenderer<HaulChest> {
    public HaulChestRenderer(EntityRendererProvider.Context c) {
        super(c);
    }

    @Override
    public boolean shouldRender(HaulChest e, Frustum f, double x, double y, double z) {
        return e.distanceToSqr(x, y, z) < 64 * 64;
    }

    @Override
    public void render(HaulChest e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        Entity who = e.who();
        ps.pushPose();
        if (who != null) {
            // it is drawn where its bearer is now, not where it was told to be a moment ago
            ps.translate(Mth.lerp(pt, who.xo, who.getX()) - Mth.lerp(pt, e.xOld, e.getX()), Mth.lerp(pt, who.yo, who.getY()) - Mth.lerp(pt, e.yOld, e.getY()), Mth.lerp(pt, who.zo, who.getZ()) - Mth.lerp(pt, e.zOld, e.getZ()));
            boolean own = who == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            yaw = own ? who.getViewYRot(pt) : who instanceof net.minecraft.world.entity.LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : who.getYRot();
            float step = Mth.sin((who.tickCount + pt) * 0.5F) * 0.03F * (who.getDeltaMovement().horizontalDistanceSqr() > 1e-4 ? 1 : 0);
            ps.mulPose(Axis.YP.rotationDegrees(-yaw));
            ps.translate(0, (own ? 0.35 : 0.75) + step, own ? 1.15 : 0.7);
            ps.scale(0.8F, 0.8F, 0.8F);
            ps.mulPose(Axis.YP.rotationDegrees(180));
        } else ps.mulPose(Axis.YP.rotationDegrees(180 - e.getYRot()));
        CandleHouseRenderer.card(CandleHouseBlock.CHEST, ps, Math.max(1, Math.min(3, net.minecraft.client.renderer.LightTexture.block(light) / 4)));
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(HaulChest e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
