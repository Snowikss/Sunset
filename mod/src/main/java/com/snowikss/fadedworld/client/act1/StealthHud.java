package com.snowikss.fadedworld.client.act1;

import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.Act1;
import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.network.StealthPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/** The screen of act 1: an eye that opens as somebody notices, the time left in the light, the pockets. The panels of act 0 are put away. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class StealthHud implements IGuiOverlay {
    private static final int VIOLET = 0xFFB79AE8, AMBER = 0xFFF0C860, RED = 0xFFE8604A, PALE = 0xFFE9E2F6, GROOVE = 0xB0120C1C;
    private static final Set<String> PUT_AWAY = Set.of("minecraft:player_health", "minecraft:armor_level", "minecraft:food_level", "minecraft:experience_bar",
            "fadedworld:faded_hud", "fadedworld:faded_task", "fadedworld:faded_calling", "fadedworld:faded_quests", "fadedworld:faded_marks", "fadedworld:wisp_guard",
            "fadedworld:wisp_key", "fadedworld:ore_guide", "fadedworld:quiet_cards", "fadedworld:darkness_vignette");

    private static StealthPacket now;
    private static long at;
    private static float notice, budget = 1;

    public static void onPacket(StealthPacket p) {
        now = p;
        at = System.currentTimeMillis();
    }

    private static boolean here() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && Act1.isHere(mc.level);
    }

    @SubscribeEvent
    public static void putAway(RenderGuiOverlayEvent.Pre e) {
        if (here() && PUT_AWAY.contains(e.getOverlay().id().toString())) e.setCanceled(true);
    }

    /** The eyes of the shadow: the distance is violet, not black. */
    @SubscribeEvent
    public static void sky(ViewportEvent.ComputeFogColor e) {
        if (!here()) return;
        e.setRed(0.10F);
        e.setGreen(0.07F);
        e.setBlue(0.17F);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!here() || now == null || mc.player == null || mc.options.hideGui || System.currentTimeMillis() - at > 2000) return;
        StealthPacket p = now;
        Font font = mc.font;
        notice += (p.notice() - notice) * 0.15F;
        budget += (p.budget() - budget) * 0.15F;
        int mood = p.mood() == 2 ? RED : p.mood() == 1 ? AMBER : VIOLET;

        // the edges: gold when the light eats, red in an alarm
        if (p.inside() && p.light() >= 5) edges(g, w, h, 0xFFD890, 0.10F + 0.30F * (1 - budget));
        if (p.mood() == 2) edges(g, w, h, 0xC03020, 0.22F);

        int cx = w / 2, y = 20;
        eye(g, cx, y, notice, mood);
        String word = p.mood() == 2 ? "Ищут: " + p.seconds() + " с" : p.mood() == 1 ? "Кто-то присматривается" : p.mood() == 3 ? "Настороже: " + p.seconds() + " с" : !p.inside() ? "За барьером" : p.light() >= 5 ? "Ты на свету" : "Ты в тени";
        g.drawString(font, word, cx - font.width(word) / 2, y + 14, mood == VIOLET ? PALE : mood, true);
        if (notice > 0.04F && !Float.isNaN(p.toward())) pointer(g, cx, h / 2, p.toward() - mc.player.getViewYRot(pt), mood, Mth.clamp(notice * 1.6F, 0.25F, 1));

        // the time in the light, over the belt
        int bw = 120, bx = cx - bw / 2, by = h - 42;
        boolean eats = p.inside() && p.light() >= 5;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 5, GROOVE);
        g.fill(bx, by, bx + (int) (bw * Mth.clamp(budget, 0, 1)), by + 4, budget < 0.25F ? RED : eats ? AMBER : VIOLET);
        // the pockets, and what lies at the scrap
        int px = cx - p.most() * 5 + 1;
        for (int i = 0; i < p.most(); i++) {
            g.fill(px + i * 10, by - 12, px + i * 10 + 8, by - 4, GROOVE);
            if (i < p.carried()) g.fill(px + i * 10 + 1, by - 11, px + i * 10 + 7, by - 5, AMBER);
        }
        String stock = "У осколка: " + p.stock() + " / " + p.goal();
        g.drawString(font, stock, w - font.width(stock) - 8, 8, PALE, true);
        if (!p.hint().isEmpty()) g.drawString(font, p.hint(), cx - font.width(p.hint()) / 2, h / 2 + 14, PALE, true);
    }

    /** Shut while nobody looks, wide open at the alarm. */
    private static void eye(GuiGraphics g, int cx, int cy, float open, int colour) {
        int half = 16;
        float tall = 1 + 8 * Mth.clamp(open, 0, 1);
        for (int x = -half; x <= half; x++) {
            int e = Math.round(tall * (1 - x * x / (float) (half * half)));
            g.fill(cx + x, cy - e - 1, cx + x + 1, cy + e + 2, GROOVE);
            g.fill(cx + x, cy - e - 1, cx + x + 1, cy - e, colour);
            g.fill(cx + x, cy + e + 1, cx + x + 1, cy + e + 2, colour);
        }
        int r = Math.round(Math.min(tall - 1, 5));
        if (r > 0) UiTheme.disc(g, cx, cy, r, colour);
    }

    /** A short mark around the crosshair, on the side of the one who notices. */
    private static void pointer(GuiGraphics g, int cx, int cy, float turn, int colour, float k) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(turn));
        int c = (int) (k * 255) << 24 | colour & 0xFFFFFF;
        for (int i = 0; i < 6; i++) g.fill(-i - 1, -44 + i, i + 1, -43 + i, c);
        g.pose().popPose();
    }

    private static void edges(GuiGraphics g, int w, int h, int rgb, float k) {
        int c = (int) (Mth.clamp(k, 0, 1) * 255) << 24 | rgb, none = rgb, d = h / 5;
        g.fillGradient(0, 0, w, d, c, none);
        g.fillGradient(0, h - d, w, h, none, c);
    }
}
