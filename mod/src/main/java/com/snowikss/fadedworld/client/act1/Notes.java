package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.network.NotePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** What act 1 has to tell: a card slides in at the upper right, stays as long as it takes to read, and goes. */
@OnlyIn(Dist.CLIENT)
public final class Notes {
    private static final int IN = 420, OUT = 380;
    private static final Deque<NotePacket> queue = new ArrayDeque<>();
    private static NotePacket shown;
    private static long since;

    public static void onPacket(NotePacket p) {
        if (shown != null && shown.text().equals(p.text()) || queue.stream().anyMatch(q -> q.text().equals(p.text()))) return;
        queue.add(p);
        // nobody waits for old news
        while (queue.size() > 3) queue.poll();
    }

    static void clear() {
        queue.clear();
        shown = null;
    }

    static void render(GuiGraphics g, Minecraft mc, int w) {
        long now = System.currentTimeMillis();
        int stay = shown == null ? 0 : Math.max(2600, shown.text().length() * (queue.isEmpty() ? 65 : 40));
        if (shown != null && now - since > IN + stay + OUT) shown = null;
        if (shown == null) {
            if (queue.isEmpty()) return;
            shown = queue.poll();
            since = now;
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.snowikss.fadedworld.registry.ModSounds.act1("note"), 1, 0.7F));
            stay = Math.max(2600, shown.text().length() * 65);
        }
        long t = now - since;
        float in = Mth.clamp(t / (float) IN, 0, 1), out = Mth.clamp((t - IN - stay) / (float) OUT, 0, 1), b = in - 1;
        float k = (1 + 2.4F * b * b * b + 1.4F * b * b) * (1 - out * out);
        int cw = Math.min(190, w / 2 - 64);
        List<FormattedCharSequence> text = mc.font.split(Ink.of(shown.text()), cw - 36);
        int h = Math.max(26, text.size() * 10 + 10), x = Math.round(w - 6 - cw + (1 - k) * (cw + 12)), y = 6;
        UiTheme.shade(g, x, y, cw, h);
        float flash = 1 - (t - IN) / 900F;
        if (t > IN && flash > 0) g.fill(x + 1, y + 1, x + cw - 1, y + h - 1, (int) (60 * flash) << 24 | 0xB79AE8);
        UiTheme.crescent(g, x + 15, y + h / 2, 7, 0xFF000000 | shown.colour());
        for (int i = 0; i < text.size(); i++) g.drawString(mc.font, text.get(i), x + 29, y + (h - text.size() * 10) / 2 + 1 + i * 10, UiTheme.PALE, false);
    }

    private Notes() {}
}
