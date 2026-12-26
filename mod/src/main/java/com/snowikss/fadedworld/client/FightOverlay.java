package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.network.FightPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The fight panel: every shadow of the wave is a small knot of darkness in an ash frame. When one falls,
 * its knot bursts into ash and a spark flies up; the last few of a big wave burn with a gold rim;
 * when the wave is gone the knots turn into warm embers and the panel fades.
 */
@OnlyIn(Dist.CLIENT)
public class FightOverlay implements IGuiOverlay {
    private static final int SLOT = 15;
    private static final int MAX_ICONS = 15;

    private static final class View {
        FightPacket.Entry data;
        int shownLeft = -1;
        long clearedAt;
        long goneAt;
        final List<Puff> puffs = new ArrayList<>();
    }

    private record Puff(int slot, long born, long seed) {}

    private static final Map<String, View> VIEWS = new HashMap<>();
    private static int bossBottom, bossFrame, frame;
    /** Lower edge of the fight panels in the last frame, 0 = no fight. */
    public static int bottom;
    /** Lower edge of the bars of the game in the last frame, 0 = none. */
    static int bars;

    public static void onPacket(FightPacket p) {
        long now = System.currentTimeMillis();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (FightPacket.Entry e : p.fights()) {
            seen.add(e.key());
            View v = VIEWS.computeIfAbsent(e.key(), k -> new View());
            if (v.data != null && e.total() < v.data.total()) v.shownLeft = -1; // new wave
            if (v.shownLeft > e.left() && v.data != null) {
                for (int s = e.left(); s < v.shownLeft; s++) v.puffs.add(new Puff(s, now + (s - e.left()) * 90L, now ^ s * 31L));
            }
            if (e.left() == 0 && (v.data == null || v.data.left() > 0)) v.clearedAt = now;
            if (e.left() > 0) v.clearedAt = 0;
            v.data = e;
            v.shownLeft = e.left();
            v.goneAt = 0;
        }
        for (Map.Entry<String, View> en : VIEWS.entrySet()) {
            if (!seen.contains(en.getKey()) && en.getValue().goneAt == 0) en.getValue().goneAt = now;
        }
    }

    /** Boss bars above us push the panel down. */
    public static void noteBossBar(int bottom) {
        bossBottom = Math.max(bossFrame == frame ? bossBottom : 0, bottom);
        bossFrame = frame;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        int top = (bossFrame == frame ? bossBottom + 4 : 4);
        frame++;
        bars = top > 4 ? top : 0;
        bottom = 0;
        EventBars.draw(g, mc.font, w);
        if (VIEWS.isEmpty() || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        int y = top;
        for (Iterator<View> it = VIEWS.values().iterator(); it.hasNext(); ) {
            View v = it.next();
            float alpha = 1;
            if (v.goneAt > 0) alpha = 1 - (now - v.goneAt) / 900F;
            if (v.data == null || alpha <= 0) {
                it.remove();
                continue;
            }
            y += draw(g, mc.font, v, w, y, now, alpha) + 3;
            bottom = y;
        }
    }

    private static int a(float alpha, int argb) {
        int a = (int) (((argb >>> 24) & 0xFF) * Mth.clamp(alpha, 0, 1));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private static int draw(GuiGraphics g, Font font, View v, int sw, int y, long now, float alpha) {
        FightPacket.Entry d = v.data;
        boolean icons = d.total() <= MAX_ICONS;
        int inner = icons ? d.total() * SLOT : 180;
        int pw = Math.max(160, Math.max(inner + 24, font.width(d.title()) + 2 * font.width("00/00") + 44));
        int ph = 36;
        int x = sw / 2 - pw / 2;
        float t = now / 1000F;
        boolean cleared = d.left() == 0;
        float warm = cleared ? Mth.clamp((now - v.clearedAt) / 700F, 0, 1) : 0;
        // Frame: ash panel, gold corners; a faint violet breath behind while the fight is on.
        if (!cleared) g.fillGradient(x - 6, y - 2, x + pw + 6, y + ph + 6, a(alpha, 0x30502870), 0x00000000);
        g.fill(x, y, x + pw, y + ph, a(alpha, 0xE0161219));
        int edge = d.glow() ? 0xFFD9A85B : 0xFF7A5A30;
        g.fill(x, y, x + pw, y + 1, a(alpha, edge));
        g.fill(x, y + ph - 1, x + pw, y + ph, a(alpha, edge));
        g.fill(x, y, x + 1, y + ph, a(alpha, edge));
        g.fill(x + pw - 1, y, x + pw, y + ph, a(alpha, edge));
        for (int[] c : new int[][]{{x, y}, {x + pw - 3, y}, {x, y + ph - 3}, {x + pw - 3, y + ph - 3}}) {
            g.fill(c[0], c[1], c[0] + 3, c[1] + 3, a(alpha, 0xFFD9A85B));
        }
        // Title with small diamonds; when the wave is gone, the Darkness retreats.
        String title = cleared ? "Тьма отступила" : d.title();
        int titleColor = cleared ? 0xFFFFD890 : d.glow() ? 0xFFFFE2A8 : 0xFFE8DFCC;
        int tw = font.width(title);
        g.drawString(font, title, sw / 2 - tw / 2, y + 5, a(alpha, titleColor), false);
        diamond(g, sw / 2 - tw / 2 - 8, y + 8, a(alpha, 0xFFD9A85B));
        diamond(g, sw / 2 + tw / 2 + 6, y + 8, a(alpha, 0xFFD9A85B));
        String count = cleared ? "" : d.left() + "/" + d.total();
        g.drawString(font, count, x + pw - font.width(count) - 5, y + 5, a(alpha, 0xFF9A9080), false);
        int rowY = y + 24;
        if (icons) {
            int x0 = sw / 2 - inner / 2 + SLOT / 2;
            for (int i = 0; i < d.total(); i++) {
                int cx = x0 + i * SLOT;
                boolean alive = i < d.left();
                if (cleared) ember(g, cx, rowY, t, i, alpha, warm);
                else if (alive) knot(g, cx, rowY, t, i, alpha, d.glow());
                else ash(g, cx, rowY, alpha);
            }
            for (Iterator<Puff> it = v.puffs.iterator(); it.hasNext(); ) {
                Puff p = it.next();
                float age = (now - p.born()) / 1000F;
                if (age > 1.3F) {
                    it.remove();
                    continue;
                }
                if (age >= 0) puff(g, x0 + p.slot() * SLOT, rowY, age, p.seed(), alpha);
            }
        } else {
            // Big waves: a groove of darkness that burns away from the right.
            int bx = sw / 2 - inner / 2, bw = inner;
            g.fill(bx, rowY - 3, bx + bw, rowY + 4, a(alpha, 0xFF0A080C));
            float frac = d.left() / (float) Math.max(1, d.total());
            int fw = (int) (bw * frac);
            for (int i = 0; i < fw; i++) {
                float n = Mth.sin(t * 3 + i * 0.7F) * 0.5F + 0.5F;
                int col = cleared ? 0xFFE0A040 : (int) (0x30 + 0x30 * n) << 16 | 0x18 << 8 | (int) (0x50 + 0x40 * n) | 0xFF000000;
                g.fill(bx + i, rowY - 2, bx + i + 1, rowY + 3, a(alpha, col));
            }
            if (fw < bw && fw > 0 && !cleared) g.fill(bx + fw, rowY - 3, bx + fw + 1, rowY + 4, a(alpha, 0xFFFF9040));
        }
        return ph;
    }

    private static void diamond(GuiGraphics g, int cx, int cy, int col) {
        g.fill(cx - 1, cy - 2, cx + 1, cy + 2, col);
        g.fill(cx - 2, cy - 1, cx + 2, cy + 1, col);
    }

    /** A living shadow: a knot of darkness with a violet heart that flickers; gold rim if it glows. */
    private static void knot(GuiGraphics g, int cx, int cy, float t, int i, float alpha, boolean glow) {
        float f = 0.5F + 0.5F * Mth.sin(t * 4.3F + i * 1.7F);
        int wob = Math.round(Mth.sin(t * 2.1F + i) * 0.6F);
        if (glow) {
            float p = 0.5F + 0.5F * Mth.sin(t * 6F + i);
            UiTheme.disc(g, cx, cy + wob, 7, a(alpha, ((int) (0x60 + 0x9F * p) << 24) | 0xD9A85B));
        }
        UiTheme.disc(g, cx, cy + wob, 6, a(alpha, 0xFF1A0E24));
        UiTheme.disc(g, cx, cy + wob, 4, a(alpha, 0xFF2E1A3E));
        UiTheme.disc(g, cx, cy + wob, 2, a(alpha, ((int) (0x80 + 0x7F * f) << 24) | 0xA070E0));
        g.fill(cx - 1, cy + wob - 2, cx, cy + wob - 1, a(alpha, 0xC0E0C8FF));
        int sy = cy + wob - 8 - (int) (f * 3);
        g.fill(cx + (i % 2 == 0 ? 1 : -1), sy, cx + (i % 2 == 0 ? 2 : 0), sy + 2, a(alpha, 0x90502870));
    }

    /** A fallen shadow: a small grey heap of ash. */
    private static void ash(GuiGraphics g, int cx, int cy, float alpha) {
        g.fill(cx - 4, cy + 3, cx + 5, cy + 5, a(alpha, 0xFF3A3432));
        g.fill(cx - 3, cy + 1, cx + 4, cy + 3, a(alpha, 0xFF4A423E));
        g.fill(cx - 1, cy, cx + 2, cy + 1, a(alpha, 0xFF6A605A));
        g.fill(cx + 1, cy + 2, cx + 2, cy + 3, a(alpha, 0xFF7A3A20));
    }

    /** After the wave: every place turns into a warm ember. */
    private static void ember(GuiGraphics g, int cx, int cy, float t, int i, float alpha, float warm) {
        float f = 0.6F + 0.4F * Mth.sin(t * 5 + i * 2.3F);
        UiTheme.disc(g, cx, cy, 6, a(alpha * warm, ((int) (0x50 * f) << 24) | 0xFF9040));
        UiTheme.disc(g, cx, cy, 3, a(alpha, 0xFF000000 | (warm > 0.5F ? 0xFFB050 : 0x6A605A)));
        UiTheme.disc(g, cx, cy, 1, a(alpha * warm, 0xFFFFF0C8));
    }

    /** The moment a shadow falls: its knot bursts into ash, one spark flies up. */
    private static void puff(GuiGraphics g, int cx, int cy, float age, long seed, float alpha) {
        Random r = new Random(seed);
        float k = age / 1.3F;
        for (int j = 0; j < 12; j++) {
            double ang = r.nextDouble() * Math.PI * 2;
            float dist = 3 + age * (8 + r.nextFloat() * 6);
            int px = cx + (int) (Math.cos(ang) * dist), py = cy + (int) (Math.sin(ang) * dist * 0.6F) - (int) (age * 4);
            int col = j % 3 == 0 ? 0x8E5BC8 : 0x7A7068;
            g.fill(px, py, px + (j % 4 == 0 ? 2 : 1), py + (j % 4 == 0 ? 2 : 1), a(alpha * (1 - k), 0xFF000000 | col));
        }
        int sy = cy - (int) (age * 16);
        g.fill(cx, sy, cx + 2, sy + 2, a(alpha * (1 - k), 0xFFFFB050));
        if (age < 0.3F) UiTheme.disc(g, cx, cy, 7 - (int) (age * 18), a(alpha * (1 - age * 3.3F), 0xFF2A1638));
    }

    /** For the in-game screenshot only. */
    public static void reset() {
        VIEWS.clear();
    }

    public static void demo(String title, int left, int total, boolean glow, int justFell) {
        VIEWS.clear();
        onPacket(new FightPacket(List.of(new FightPacket.Entry("demo", title, left + justFell, total, false))));
        onPacket(new FightPacket(List.of(new FightPacket.Entry("demo", title, left, total, glow))));
    }
}
