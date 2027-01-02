package com.snowikss.fadedworld.client.act1;

import com.snowikss.fadedworld.client.UiTheme;
import com.snowikss.fadedworld.network.NotePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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

    private static List<FormattedCharSequence> text = List.of();
    private static final float WIDE = 300, LETTERS = 16, LINE = 20;

    /** Where the card is now; false = there is none. */
    static boolean place(HudPicture pic, Minecraft mc) {
        long now = System.currentTimeMillis();
        pic.noteSeen = 0;
        int stay = shown == null ? 0 : stay();
        if (shown != null && now - since > IN + stay + OUT) shown = null;
        if (shown == null) {
            if (queue.isEmpty()) return false;
            shown = queue.poll();
            since = now;
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(com.snowikss.fadedworld.registry.ModSounds.act1("note"), 1, 0.7F));
            stay = stay();
        }
        long t = now - since;
        float in = Mth.clamp(t / (float) IN, 0, 1), out = Mth.clamp((t - IN - stay) / (float) OUT, 0, 1), b = in - 1, k = (1 + 2.4F * b * b * b + 1.4F * b * b) * (1 - out * out);
        text = Ink.split(shown.text(), LETTERS, WIDE - 76);
        pic.noteX = pic.half - 14 - WIDE + (1 - k) * 60;
        pic.noteY = HudPicture.TOP + 14;
        pic.noteBottom = pic.noteY + Math.max(46, text.size() * LINE + 22);
        pic.noteSeen = Math.min(in * 1.6F, 1 - out);
        pic.noteFlash = t < IN ? in : Math.max(0, 1 - (t - IN) / 900F);
        pic.noteTint = shown.colour() & 0xFFFFFF;
        return true;
    }

    private static int stay() {
        return Math.max(2600, shown.text().length() * (queue.isEmpty() ? 65 : 40));
    }

    static void words(GuiGraphics g, HudPicture pic, float s) {
        float y = (pic.noteY + pic.noteBottom) / 2 - (text.size() - 1) * LINE / 2;
        for (int i = 0; i < text.size(); i++)
            Ink.draw(g, text.get(i), Ink.height(LETTERS), g.guiWidth() / 2F + (pic.noteX + 58) * s, (y + i * LINE + Drawing.CY) * s, UiTheme.PALE, pic.noteSeen, 0);
    }

    private Notes() {}
}
