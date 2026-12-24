package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.QuietCards;
import com.snowikss.fadedworld.network.QuietHudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.List;

/** SPOILERS. Cards of the quiet place: what is offered, what was paid, how loud it is. Night blue instead of the Core's gold. */
@OnlyIn(Dist.CLIENT)
public final class QuietHud implements IGuiOverlay {
    private static final ResourceLocation ICONS = FadedWorld.id("textures/gui/quiet_icons.png");
    private static final int BACK = 0xE60B0F1A, LINE = 0xFF3E5388, MARK = 0xFF9FB8EA, PALE = 0xFFE3ECFF, GIFT = 0xFF9CC4FF, PRICE = 0xFFE79AC6, DIM = 0xFF8792AE;

    private static QuietHudPacket look, news, enter, state;
    private static long lookAt, newsAt, enterAt, stateAt;
    private static float shownBar, shownNoise;

    public static void onPacket(QuietHudPacket p) {
        long now = System.currentTimeMillis();
        switch (p.kind()) {
            case QuietHudPacket.LOOK -> {
                if (look == null || !look.title().equals(p.title()) || now - lookAt > 600) shownBar = Math.max(0, p.bar());
                look = p;
                lookAt = now + p.time() * 50L;
            }
            case QuietHudPacket.NEWS -> {
                news = p;
                newsAt = now;
                look = null;
            }
            case QuietHudPacket.ENTER -> {
                enter = p;
                enterAt = now;
            }
            default -> {
                state = p;
                stateAt = now;
            }
        }
    }

    public static void reset() {
        look = news = enter = state = null;
        shownNoise = 0;
    }

    public static boolean crowded(int w) {
        return w < 600 && (enter != null || news != null || look != null);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        Font font = mc.font;
        // on a small screen the corner gives way to what is in the middle
        boolean crowded = crowded(w);
        if (state != null && now - stateAt < 3000 && !HudOverlay.hidden && !crowded) state(g, font, now);
        if (enter != null) {
            float t = (now - enterAt) / 1000F, all = enter.time() / 20F;
            if (t > all) enter = null;
            else title(g, font, w, h, t, Mth.clamp(Math.min(t / 0.8F, (all - t) / 1.2F), 0, 1));
        }
        if (news != null) {
            float t = (now - newsAt) / 1000F, all = news.time() / 20F;
            if (t > all) news = null;
            else {
                card(g, font, news, w, h, Mth.clamp(Math.min(t / 0.25F, (all - t) / 0.8F), 0, 1), -1);
                return;
            }
        }
        if (look != null) {
            float gone = (now - lookAt - 450) / 200F;
            if (gone > 1) look = null;
            else {
                shownBar += (Math.max(0, look.bar()) - shownBar) * 0.2F;
                card(g, font, look, w, h, 1 - Math.max(0, gone), look.bar() < 0 ? -1 : shownBar);
            }
        }
    }

    private static int a(float alpha, int argb) {
        return Math.max(5, (int) ((argb >>> 24) * alpha)) << 24 | argb & 0xFFFFFF;
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h, float k) {
        g.fill(x, y, x + w, y + h, a(k, BACK));
        g.fill(x, y, x + w, y + 1, a(k, LINE));
        g.fill(x, y + h - 1, x + w, y + h, a(k, LINE));
        g.fill(x, y, x + 1, y + h, a(k, LINE));
        g.fill(x + w - 1, y, x + w, y + h, a(k, LINE));
        for (int[] c : new int[][]{{x, y}, {x + w - 3, y}, {x, y + h - 3}, {x + w - 3, y + h - 3}}) g.fill(c[0], c[1], c[0] + 3, c[1] + 3, a(k, MARK));
    }

    private static void icon(GuiGraphics g, int i, int x, int y, int size, float k) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(1, 1, 1, k);
        g.blit(ICONS, x, y, size, size, i % 8 * 32, i / 8 * 32, 32, 32, 256, 96);
        g.setColor(1, 1, 1, 1);
    }

    /** Below the crosshair, so that the thing itself stays in sight. */
    private static void card(GuiGraphics g, Font font, QuietHudPacket p, int sw, int sh, float k, float bar) {
        if (k <= 0.02F) return;
        int max = Math.min(214, sw - 60), inner = Math.max(font.width(p.title()), 120), height = 8 + (p.title().isEmpty() ? 0 : 12);
        List<List<FormattedCharSequence>> texts = new ArrayList<>();
        for (QuietHudPacket.Row r : p.rows()) {
            List<FormattedCharSequence> l = font.split(Component.literal(r.text()), max - 24);
            texts.add(l);
            for (FormattedCharSequence s : l) inner = Math.max(inner, font.width(s) + 24);
            height += Math.max(20, (r.label().isEmpty() ? 0 : 10) + l.size() * 10) + 4;
        }
        List<FormattedCharSequence> hint = p.hint().isEmpty() ? List.of() : font.split(Component.literal(p.hint()), max);
        for (FormattedCharSequence s : hint) inner = Math.max(inner, font.width(s));
        height += hint.size() * 10 + (hint.isEmpty() ? 0 : 2) + (bar >= 0 ? 8 : 0);
        int w = inner + 16, x = sw / 2 - w / 2, y = sh / 2 + 16;
        if (y + height > sh - 54) {      // no room below: above, beside the panel of the Core
            y = Math.max(4, sh / 2 - 12 - height);
            if (y < 60) x = Math.max(x, Math.min(180, sw - w - 4));
        }
        int mid = x + w / 2;
        frame(g, x, y, w, height, k);
        y += 6;
        if (!p.title().isEmpty()) {
            g.drawString(font, p.title(), mid - font.width(p.title()) / 2, y, a(k, PALE), false);
            y += 12;
        }
        for (int i = 0; i < p.rows().size(); i++) {
            QuietHudPacket.Row r = p.rows().get(i);
            boolean price = r.icon() >= QuietCards.FEAR && r.icon() <= QuietCards.DEEP;
            int tall = (r.label().isEmpty() ? 0 : 10) + texts.get(i).size() * 10, row = Math.max(20, tall), ty = y + (row - tall) / 2;
            icon(g, r.icon(), x + 8, y + row / 2 - 10, 20, k);
            if (!r.label().isEmpty()) {
                g.drawString(font, r.label(), x + 32, ty, a(k, price ? PRICE : GIFT), false);
                ty += 10;
            }
            for (FormattedCharSequence s : texts.get(i)) {
                g.drawString(font, s, x + 32, ty, a(k, PALE), false);
                ty += 10;
            }
            y += row + 4;
        }
        if (bar >= 0) {
            g.fill(x + 8, y, x + w - 8, y + 4, a(k, 0xFF1A2136));
            g.fill(x + 8, y, x + 8 + (int) ((w - 16) * Mth.clamp(bar, 0, 1)), y + 4, a(k, MARK));
            y += 8;
        }
        for (FormattedCharSequence s : hint) {
            g.drawString(font, s, mid - font.width(s) / 2, y, a(k, DIM), false);
            y += 10;
        }
    }

    private static void title(GuiGraphics g, Font font, int w, int h, float t, float k) {
        if (k <= 0.02F) return;
        int y = Math.max(h / 5, 62), half = (int) (70 * Mth.clamp(t / 1.2F, 0, 1));
        g.fillGradient(0, y - 14, w, y + 14, 0, a(k, 0x78060914));
        g.fillGradient(0, y + 14, w, y + 44, a(k, 0x78060914), 0);
        g.pose().pushPose();
        g.pose().translate(w / 2F, y, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, enter.title(), -font.width(enter.title()) / 2, -5, a(k, PALE), false);
        g.pose().popPose();
        g.fill(w / 2 - half, y + 12, w / 2 + half, y + 13, a(k, MARK));
        float later = Mth.clamp((t - 0.7F) / 0.6F, 0, 1) * k;
        if (later > 0.02F) g.drawString(font, enter.hint(), w / 2 - font.width(enter.hint()) / 2, y + 18, a(later, GIFT), false);
    }

    /** Under the concern panel: an eye that opens, and what woke it. */
    private static void state(GuiGraphics g, Font font, long now) {
        int x = 6, y = Math.max(72, Math.max(TaskHud.bottom, QuestHud.bottom) + 4);
        if (state.bar() >= 0) {
            shownNoise += (state.bar() - shownNoise) * 0.08F;
            float n = Mth.clamp(shownNoise, 0, 1);
            frame(g, x, y, 130, 24, 1);
            icon(g, n < 0.2F ? QuietCards.EYE : n < 0.6F ? QuietCards.EYE + 1 : QuietCards.EYE + 2, x + 4, y + 2, 20, 1);
            g.drawString(font, state.hint(), x + 28, y + 4, n > 0.6F ? PRICE : PALE, false);
            g.fill(x + 28, y + 15, x + 124, y + 19, 0xFF1A2136);
            g.fill(x + 28, y + 15, x + 28 + (int) (96 * n), y + 19, n > 0.6F ? 0xFFD0609C : MARK);
            y += 27;
        } else shownNoise = 0;
        if (state.time() > 0) {
            int left = Math.max(0, state.time() - (int) ((now - stateAt) / 1000));
            frame(g, x, y, 158, 20, 1);
            icon(g, QuietCards.MASK, x + 5, y + 2, 16, 1);
            g.drawString(font, "Тени не замечают " + left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60, x + 26, y + 6, GIFT, false);
        }
    }
}
