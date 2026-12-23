package com.snowikss.fadedworld.client;

import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.network.FallenPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A fallen Keeper lies on the ground for everyone to see; the fallen one sees the world tilted,
 * a dark edge and how long is left, and how far a partner has got with lifting them.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class FallenFx {
    private static final Map<UUID, FallenPacket.Entry> FALLEN = new HashMap<>();
    /** How far each body has sunk to the ground, 0..1, so falling and getting up are not instant. */
    private static final Map<UUID, Float> LIE = new HashMap<>();
    private static final Map<UUID, Boolean> PUSHED = new HashMap<>();

    public static void onPacket(FallenPacket p) {
        FALLEN.clear();
        for (FallenPacket.Entry e : p.fallen()) FALLEN.put(e.id(), e);
    }

    public static boolean isFallen(UUID id) {
        return FALLEN.containsKey(id);
    }

    private static float lie(UUID id, float pt) {
        float target = FALLEN.containsKey(id) ? 1 : 0;
        float v = LIE.getOrDefault(id, 0F);
        v += (target - v) * Math.min(1, 0.08F + pt * 0.02F);
        if (Math.abs(target - v) < 0.01F) v = target;
        if (v == 0) LIE.remove(id);
        else LIE.put(id, v);
        return v;
    }

    @SubscribeEvent
    public static void renderPre(RenderPlayerEvent.Pre e) {
        UUID id = e.getEntity().getUUID();
        if (!FALLEN.containsKey(id) && !LIE.containsKey(id)) return;
        float k = lie(id, e.getPartialTick());
        if (k <= 0) return;
        float body = Mth.rotLerp(e.getPartialTick(), e.getEntity().yBodyRotO, e.getEntity().yBodyRot);
        float a = 180F - body;
        var ps = e.getPoseStack();
        ps.pushPose();
        PUSHED.put(id, true);
        // Lay the body on its back along the way it faces: turn into the body's frame, tip over, turn back.
        ps.translate(0, 0.25F * k, 0);
        ps.mulPose(Axis.YP.rotationDegrees(a));
        ps.mulPose(Axis.XP.rotationDegrees(-88F * k));
        ps.mulPose(Axis.YP.rotationDegrees(-a));
    }

    @SubscribeEvent
    public static void renderPost(RenderPlayerEvent.Post e) {
        if (PUSHED.remove(e.getEntity().getUUID()) != null) e.getPoseStack().popPose();
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !FALLEN.containsKey(mc.player.getUUID()) || mc.options.getCameraType() != CameraType.FIRST_PERSON) return;
        float t = (mc.player.tickCount + (float) e.getPartialTick()) / 20F;
        e.setRoll(e.getRoll() + 24F + (float) Math.sin(t * 0.9) * 3F);
        e.setPitch(Math.min(90F, e.getPitch() + 12F));
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        FallenPacket.Entry me = FALLEN.get(mc.player.getUUID());
        if (me == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        // A dark edge closing in as time runs out.
        float left = me.ticksLeft() / 1200F;
        int band = (int) (Math.min(w, h) * (0.18F + 0.22F * (1 - left)));
        for (int i = 0; i < band; i += 2) {
            int a = (int) (170 * (1 - i / (float) band));
            int c = a << 24 | 0x0A0612;
            g.fill(0, i, w, i + 2, c);
            g.fill(0, h - i - 2, w, h - i, c);
            g.fill(i, 0, i + 2, h, c);
            g.fill(w - i - 2, 0, w - i, h, c);
        }
        Font font = mc.font;
        int cx = w / 2, y = h / 2 + 22;
        String title = "Ты пал";
        g.pose().pushPose();
        g.pose().translate(cx, h / 2F - 34, 0);
        g.pose().scale(2, 2, 1);
        g.drawCenteredString(font, title, 0, 0, 0xFFC090F0);
        g.pose().popPose();
        g.drawCenteredString(font, "Напарник может поднять тебя: пусть присядет рядом", cx, y, UiTheme.ASH);
        g.drawCenteredString(font, "Иначе очнёшься у Ядра через " + Math.max(0, me.ticksLeft() / 20) + " с", cx, y + 12, UiTheme.ASH_DIM);
        if (me.progress() > 0) {
            UiTheme.bar(g, cx - 60, y + 26, 120, 6, me.progress() / 100F, UiTheme.GOLD);
            g.drawCenteredString(font, "Тебя поднимают…", cx, y + 36, UiTheme.GOLD);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        FALLEN.clear();
        LIE.clear();
        PUSHED.clear();
    }

    private FallenFx() {}
}
