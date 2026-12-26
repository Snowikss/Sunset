package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.PlumbItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The plumb in a hand: the cord leans to where it pulls, seen from the one who holds it, and swings there softly. */
public final class PlumbRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FadedWorld.id("plumb"), "main");
    private static final ResourceLocation TEX = FadedWorld.id("textures/entity/plumb.png");
    private static final ResourceLocation EYES = FadedWorld.id("textures/entity/plumb_eyes.png");
    private static PlumbRenderer instance;
    private ModelPart root;
    private float x, z;
    private long last;

    private PlumbRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static PlumbRenderer get() {
        if (instance == null) instance = new PlumbRenderer();
        return instance;
    }

    /** x is to the right, z is ahead, each a part of the full lean. */
    private void lean(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        long now = net.minecraft.Util.getMillis();
        float dt = Math.min(0.1F, (now - last) / 1000F), t = now % 3_600_000L / 1000F;
        last = now;
        float tx = 0.03F * Mth.sin(t * 1.7F), tz = 0.03F * Mth.cos(t * 1.3F);
        Vec3 at = PlumbItem.target(stack);
        if (at != null && mc.player != null) {
            double d = PlumbItem.away(mc.player, at);
            if (d < PlumbItem.THERE) {
                float fast = mc.player.isUsingItem() ? 13 : 6;
                tx = 0.42F * Mth.sin(t * fast);
                tz = 0.42F * Mth.cos(t * fast);
            } else {
                double yaw = Math.toDegrees(Math.atan2(-(at.x - mc.player.getX()), at.z - mc.player.getZ()));
                float a = (float) Math.toRadians(Mth.wrapDegrees(yaw - mc.player.getYRot())), k = 0.75F + 0.35F * (float) Mth.clamp(1 - d / 24, 0, 1);
                // A little trembling, as if something pulled at the other end.
                k += 0.04F * Mth.sin(t * 19) * (d < 8 ? 1 : 0.3F);
                tx = Mth.sin(a) * k;
                tz = Mth.cos(a) * k;
            }
        }
        float s = 1 - (float) Math.exp(-dt * 7);
        x += (tx - x) * s;
        z += (tz - z) * s;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext where, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        if (root == null) root = Minecraft.getInstance().getEntityModels().bakeLayer(LAYER);
        lean(stack);
        ModelPart line = root.getChild("line");
        line.resetPose();
        line.xRot = -z;
        line.zRot = x;
        ps.pushPose();
        ps.translate(0.5F, 1.1F, 0.5F);
        ps.scale(-1, -1, 1);
        root.render(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay);
        root.render(ps, buffers.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
