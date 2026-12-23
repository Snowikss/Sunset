package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.DarkLanternArts;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** What the holder of the Darkness lantern sees: the dark closing in while dissolved, and their own shade where the step back leads. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class DarkLanternView {
    private static float hide, hideOld, shade, shadeOld;
    @Nullable
    private static Vec3 at;
    private static float yaw;
    /** Test shots: a shade put here by hand, and the dark closed in. */
    @Nullable
    public static Vec3 shotShade;
    public static boolean shotHide;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        LocalPlayer p = Minecraft.getInstance().player;
        hideOld = hide;
        shadeOld = shade;
        boolean hiding = p != null && (shotHide || p.isUsingItem() && p.getUseItem().is(ModItems.DARK_LANTERN.get()));
        hide = Mth.clamp(hide + (hiding ? 0.1F : -0.14F), 0, 1);
        DarkLanternArts.Step to = p != null && p.isShiftKeyDown() && !p.isPassenger() ? DarkLanternArts.target(p) : null;
        if (to != null) {
            at = to.pos();
            yaw = to.yaw();
        } else if (shotShade != null) {
            at = shotShade;
        }
        shade = Mth.clamp(shade + (to != null || shotShade != null ? 0.2F : -0.25F), 0, 1);
        if (shade == 0) at = null;
    }

    /** 0..1: how far the holder has dissolved. */
    public static float depth(float partial) {
        float k = Mth.lerp(partial, hideOld, hide);
        return k * k * (3 - 2 * k);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || at == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r)) return;
        float k = Mth.lerp(e.getPartialTick(), shadeOld, shade);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PlayerModel<AbstractClientPlayer> m = r.getModel();
        m.setAllVisible(true);
        m.crouching = false;
        m.riding = false;
        m.young = false;
        m.attackTime = 0;
        m.leftArmPose = m.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        m.swimAmount = 0;
        m.setupAnim(p, 0, 0, p.tickCount + e.getPartialTick(), 0, 12);
        ps.pushPose();
        ps.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ps.scale(-0.9375F, -0.9375F, 0.9375F);
        ps.translate(0, -1.501F, 0);
        RenderType type = RenderType.entityTranslucent(p.getSkinTextureLocation());
        m.renderToBuffer(ps, buf.getBuffer(type), 0xF000F0, OverlayTexture.NO_OVERLAY, 0.05F, 0.02F, 0.1F, 0.72F * k);
        buf.endBatch(type);
        ps.popPose();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        hide = shade = 0;
        at = null;
        DarkLanternArts.clearClient();
    }

    private DarkLanternView() {}
}
