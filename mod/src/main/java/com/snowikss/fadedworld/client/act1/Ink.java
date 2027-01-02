package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * The letters of act 1: round and quiet (Nunito, SIL Open Font License, see assets/fadedworld/font). The game does not smooth letters when it makes
 * them smaller, so there is a font for every scale of the interface: one point of the letter is always one point of the window.
 */
@OnlyIn(Dist.CLIENT)
public final class Ink {
    private static final int SCALES = 6, LEAST = 10, MOST = 48;
    private static final Style[] TEXT = new Style[SCALES], BIG = new Style[SCALES], POINTS = new Style[(MOST - LEAST) / 2 + 1];

    static {
        for (int i = 0; i < SCALES; i++) {
            TEXT[i] = Style.EMPTY.withFont(FadedWorld.id("act1_" + (i + 1)));
            BIG[i] = Style.EMPTY.withFont(FadedWorld.id("act1_big_" + (i + 1)));
        }
        for (int i = 0; i < POINTS.length; i++) POINTS[i] = Style.EMPTY.withFont(FadedWorld.id("act1_px" + (LEAST + i * 2)));
    }

    private static int scale() {
        return Mth.clamp((int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()), 1, SCALES) - 1;
    }

    public static Component of(String s) {
        return Component.literal(s).withStyle(TEXT[scale()]);
    }

    public static Component of(Component c) {
        return c.copy().withStyle(TEXT[scale()]);
    }

    /** One and a half times as high: for names. */
    public static Component big(String s) {
        return Component.literal(s).withStyle(BIG[scale()]);
    }

    /** The nearest height that there is, in points of the window. */
    public static int points(float want) {
        return Mth.clamp(Math.round(want / 2) * 2, LEAST, MOST);
    }

    /** As high as this many points of the window; to be drawn where one unit is one point. */
    public static Component points(String s, int points) {
        return Component.literal(s).withStyle(POINTS[(points - LEAST) / 2]);
    }

    /** One unit of the pictures (the window is 619 high), in points of the window. */
    private static float unit() {
        return Minecraft.getInstance().getWindow().getHeight() / (float) Drawing.H;
    }

    /**
     * Letters `size` high in the measure of the pictures, yet drawn point for point. x, y = the page's own units; y = the middle of the letters,
     * x = their left end (side 0), middle (0.5) or right end (1).
     */
    public static void draw(GuiGraphics g, String s, float x, float y, float size, int argb, float seen, float side) {
        if (!s.isEmpty()) draw(g, points(s, points(size * unit())).getVisualOrderText(), points(size * unit()), x, y, argb, seen, side);
    }

    public static void draw(GuiGraphics g, FormattedCharSequence t, int points, float x, float y, int argb, float seen, float side) {
        int alpha = Math.round((argb >>> 24) * Mth.clamp(seen, 0, 1));
        if (alpha < 8) return;
        var font = Minecraft.getInstance().font;
        float one = (float) Minecraft.getInstance().getWindow().getGuiScale();
        int px = Math.round(x * one - font.width(t) * side), py = Math.round(y * one + 3 - 0.52F * points);
        g.pose().pushPose();
        g.pose().translate(0, 0, 310);
        g.pose().scale(1 / one, 1 / one, 1);
        // a dark breath around the letters, so that they are read over anything
        int dark = alpha * 3 / 5 << 24 | 0x08040F;
        for (int i = 0; i < 4; i++) g.drawString(font, t, px + (i == 0 ? -1 : i == 1 ? 1 : 0), py + (i == 2 ? -1 : i == 3 ? 2 : 0), dark, false);
        g.drawString(font, t, px, py, alpha << 24 | argb & 0xFFFFFF, false);
        g.pose().popPose();
    }

    /** How wide that is in the measure of the pictures. */
    public static float wide(String s, float size) {
        return Minecraft.getInstance().font.width(points(s, points(size * unit()))) / unit();
    }

    /** Broken into lines not wider than this, in the measure of the pictures. */
    public static List<FormattedCharSequence> split(String s, float size, float width) {
        return Minecraft.getInstance().font.split(points(s, points(size * unit())), Math.round(width * unit()));
    }

    public static int height(float size) {
        return points(size * unit());
    }

    private Ink() {}
}
