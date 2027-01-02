package com.snowikss.fadedworld.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Shared look of the Faded World interface: ash, embers, a thin gold line. */
@OnlyIn(Dist.CLIENT)
public final class UiTheme {
    public static final int INK = 0xF00C0910;
    public static final int PANEL = 0xE0161219;
    public static final int GOLD = 0xFFD9A85B;
    public static final int GOLD_DIM = 0xFF7A5A30;
    public static final int ASH = 0xFFE8DFCC;
    public static final int ASH_DIM = 0xFF9A9080;
    public static final int VIOLET = 0xFF8E5BC8;

    /** A panel with a thin gold frame and small corner marks. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x, y, x + w, y + 1, GOLD_DIM);
        g.fill(x, y + h - 1, x + w, y + h, GOLD_DIM);
        g.fill(x, y, x + 1, y + h, GOLD_DIM);
        g.fill(x + w - 1, y, x + w, y + h, GOLD_DIM);
        for (int[] c : new int[][]{{x, y}, {x + w - 4, y}, {x, y + h - 4}, {x + w - 4, y + h - 4}}) {
            g.fill(c[0], c[1], c[0] + 4, c[1] + 4, GOLD);
        }
    }

    public static final int SILVER = 0xFFB6A8D0, SILVER_DIM = 0xFF5E4F7C, PALE = 0xFFD9D0E8;

    /** The same panel on the other side of the Wall, in act 1: violet dusk, silver corners. */
    public static void shade(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xE0140D20);
        g.fill(x, y, x + w, y + 1, SILVER_DIM);
        g.fill(x, y + h - 1, x + w, y + h, SILVER_DIM);
        g.fill(x, y, x + 1, y + h, SILVER_DIM);
        g.fill(x + w - 1, y, x + w, y + h, SILVER_DIM);
        for (int[] c : new int[][]{{x, y}, {x + w - 3, y}, {x, y + h - 3}, {x + w - 3, y + h - 3}}) g.fill(c[0], c[1], c[0] + 3, c[1] + 3, SILVER);
    }

    /** The sign of act 1: a moon that is nearly eaten. */
    public static void crescent(GuiGraphics g, int cx, int cy, int r, int argb) {
        double ox = r * 0.45, oy = -r * 0.3, or = r * 0.8;
        for (int dy = -r; dy <= r; dy++) for (int dx = -r; dx <= r; dx++) {
            if (dx * dx + dy * dy <= r * r + r * 0.4 && (dx - ox) * (dx - ox) + (dy - oy) * (dy - oy) > or * or) g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, argb);
        }
    }

    /** A horizontal bar with a dark groove and a lit fill. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float frac, int color) {
        g.fill(x, y, x + w, y + h, 0xFF0A080C);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF221C26);
        int fw = (int) ((w - 2) * Math.max(0, Math.min(1, frac)));
        if (fw > 0) {
            g.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, color);
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, 0x60FFFFFF);
        }
    }

    /** A soft round glow made of horizontal lines. */
    public static void glow(GuiGraphics g, int cx, int cy, int radius, int rgb, float strength) {
        for (int ring = radius; ring > 0; ring -= Math.max(1, radius / 14)) {
            float t = 1 - ring / (float) radius;
            int a = (int) (Math.min(1, strength) * 14 * t) + 1;
            int col = (Math.min(255, a) << 24) | (rgb & 0xFFFFFF);
            disc(g, cx, cy, ring, col);
        }
    }

    public static void disc(GuiGraphics g, int cx, int cy, int r, int argb) {
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, argb);
        }
    }

    /** Our button: dark glass, a gold line that grows under the hovered one. */
    public static class FadedButton extends Button {
        private float hover;

        public FadedButton(int x, int y, int w, int h, Component text, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            hover += ((isHoveredOrFocused() ? 1 : 0) - hover) * 0.25F;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            g.fill(x, y, x + w, y + h, active ? 0xA0100C14 : 0x60100C14);
            int a = (int) (40 + 120 * hover);
            g.fill(x, y, x + w, y + h, (a / 4 << 24) | 0x3A2410);
            int lw = (int) (w * (0.15F + 0.85F * hover));
            g.fill(x + (w - lw) / 2, y + h - 1, x + (w + lw) / 2, y + h, GOLD);
            Font font = net.minecraft.client.Minecraft.getInstance().font;
            int color = !active ? 0xFF6A6460 : hover > 0.5F ? 0xFFFFE2A8 : ASH;
            g.drawCenteredString(font, getMessage(), x + w / 2, y + (h - 8) / 2, color);
        }
    }

    private UiTheme() {}
}
