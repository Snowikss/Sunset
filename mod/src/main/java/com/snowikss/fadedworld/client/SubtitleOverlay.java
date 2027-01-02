package com.snowikss.fadedworld.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Subtitles typed out in the pace of speech, one style per voice:
 * Narrator at the bottom in calm white, the Core in the middle in warm flickering letters,
 * Darkness somewhere random on the screen, shaking and distorted. Also draws the black fade.
 */
@OnlyIn(Dist.CLIENT)
public final class SubtitleOverlay implements IGuiOverlay {
    private static final String GLITCH = "ѫѧѬѭЖЩЮЯҖҗӜ#%&";
    private final Random random = new Random();
    /** The words in the lower half of the screen in this frame, 0 = silent: what stands in the lower right corner makes room for them. */
    static int top, right;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        top = right = 0;
        if (ClientState.fade > 0.001F) {
            int a = (int) (Mth.clamp(ClientState.fade, 0, 1) * 255);
            g.fill(0, 0, w, h, a << 24);
        }
        Font font = Minecraft.getInstance().font;
        long time = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
        for (ClientState.Sub s : ClientState.SUBS) {
            float age = s.age + partial;
            float typeTime = Math.max(10, s.ticks * 0.6F);
            int shown = Math.min(s.text.length(), (int) (s.text.length() * age / typeTime) + 1);
            float alpha = s.age > s.ticks ? Math.max(0, 1 - (age - s.ticks) / 20F) : Math.min(1, age / 6F);
            if (alpha <= 0.02F) continue;
            switch (s.voice) {
                case "core" -> drawCore(g, font, s.text, shown, w, h, alpha, time);
                case "mind" -> drawMind(g, font, s.text, shown, w, h, alpha, age);
                case "darkness" -> drawDarkness(g, font, s.text, shown, w, h, alpha, s);
                case "self" -> drawSelf(g, font, s.text, w, h, alpha);
                case "umbra" -> drawUmbra(g, font, s.text, shown, w, h, alpha);
                case "wisp" -> {
                    if (!WorldRenderer.captionShown) drawWisp(g, font, s.text, shown, w, h, alpha, time);
                }
                default -> drawNarrator(g, font, s.text, shown, w, h, alpha);
            }
        }
    }

    /** One line of a subtitle: the part already spoken and the width of the whole line. */
    record Line(String spoken, int width) {}

    /** Places the whole text at once and opens it letter by letter: a line must never move while it is being read. */
    static List<Line> lay(Font font, String text, int shown, int width) {
        List<Line> out = new ArrayList<>();
        int from = 0;
        for (FormattedCharSequence l : font.split(Component.literal(text), width)) {
            StringBuilder sb = new StringBuilder();
            l.accept((idx, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            String line = sb.toString();
            // The space or the line break between two lines is swallowed by the split.
            int at = Math.max(from, text.indexOf(line, from));
            from = at + line.length();
            out.add(new Line(line.substring(0, Mth.clamp(shown - at, 0, line.length())), font.width(l)));
        }
        return out;
    }

    /** A dark plate as wide as the longest line, so the letters are readable on grass and snow. */
    private static void plate(GuiGraphics g, List<Line> lines, int w, int y, int step, float alpha) {
        int box = 0;
        for (Line l : lines) box = Math.max(box, l.width);
        takeRoom(y - 4, w / 2 + box / 2 + 6);
        g.fill(w / 2 - box / 2 - 6, y - 4, w / 2 + box / 2 + 6, y + lines.size() * step + 2, (int) (alpha * 120) << 24);
    }

    /** A small warm voice: short lines that flicker a little, close to the centre. */
    private void drawWisp(GuiGraphics g, Font font, String text, int shown, int w, int h, float alpha, long time) {
        List<Line> lines = lay(font, text, shown, Math.min(220, w - 60));
        int y = (int) (h * 0.42F);
        for (Line l : lines) {
            float flick = 0.8F + 0.2F * (float) Math.sin(time * 0.02 + y);
            int a = Math.max(5, (int) (alpha * flick * 255));
            g.drawString(font, l.spoken, w / 2 - l.width / 2, y, (a << 24) | 0xFFC878, false);
            y += 11;
        }
    }

    /** The same voice with a face: it stands still and is easy to read, pale on dark, near the bottom. */
    private void drawUmbra(GuiGraphics g, Font font, String text, int shown, int w, int h, float alpha) {
        List<Line> lines = lay(font, text, shown, Math.min(300, w - 40));
        int y = h - 70 - lines.size() * 11, a = Math.max(5, (int) (alpha * 255)), box = 0;
        for (Line l : lines) box = Math.max(box, l.width);
        takeRoom(y - 5, w / 2 + box / 2 + 7);
        g.fill(w / 2 - box / 2 - 7, y - 5, w / 2 + box / 2 + 7, y + lines.size() * 11 + 3, (int) (alpha * 150) << 24 | 0x080A18);
        g.fill(w / 2 - box / 2 - 7, y - 5, w / 2 - box / 2 - 6, y + lines.size() * 11 + 3, a << 24 | 0x7F92D8);
        for (Line l : lines) {
            g.drawString(font, l.spoken, w / 2 - l.width / 2, y, a << 24 | 0xC4D0F6, false);
            y += 11;
        }
    }

    /** What the player thinks: no plate and no typing, it is there at once and melts away. */
    private void drawSelf(GuiGraphics g, Font font, String text, int w, int h, float alpha) {
        var lines = font.split(com.snowikss.fadedworld.client.act1.Ink.big(text), Math.min(330, w - 60));
        int y = (int) (h * 0.66F) - lines.size() * 7, a = Math.max(5, (int) (alpha * 235));
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, w / 2 - font.width(l) / 2, y, a << 24 | 0xF2ECFF, true);
            y += 14;
        }
    }

    private static void takeRoom(int y, int x) {
        top = top == 0 ? y : Math.min(top, y);
        right = Math.max(right, x);
    }

    private void drawNarrator(GuiGraphics g, Font font, String text, int shown, int w, int h, float alpha) {
        List<Line> lines = lay(font, text, shown, Math.min(320, w - 40));
        int y = h - 64 - lines.size() * 11;
        int a = (int) (alpha * 255);
        plate(g, lines, w, y, 11, alpha);
        for (Line l : lines) {
            g.drawString(font, l.spoken, w / 2 - l.width / 2, y, (Math.max(a, 5) << 24) | 0xEDEDED, false);
            y += 11;
        }
    }

    private void drawCore(GuiGraphics g, Font font, String text, int shown, int w, int h, float alpha, long time) {
        List<Line> lines = lay(font, text, shown, Math.min(280, w - 60));
        int y = (int) (h * 0.62F);
        plate(g, lines, w, y, 11, alpha);
        for (Line l : lines) {
            int x = w / 2 - l.width / 2;
            String str = l.spoken;
            int cx = x;
            for (int i = 0; i < str.length(); i++) {
                String ch = String.valueOf(str.charAt(i));
                float flick = 0.88F + 0.12F * Mth.sin((time + i * 3) * 0.12F);
                int a = Math.max(5, (int) (alpha * flick * 255));
                int col = (a << 24) | lerpColor(0xFFB347, 0xFFE7A8, flick);
                g.drawString(font, ch, cx, y, col, true);
                cx += font.width(ch);
            }
            y += 11;
        }
    }

    /** The Core heard inside the head: pale words that only breathe a little, with no light of their own. */
    private void drawMind(GuiGraphics g, Font font, String text, int shown, int w, int h, float alpha, float age) {
        List<Line> lines = lay(font, text, shown, Math.min(260, w - 60));
        int y = (int) (h * 0.62F), a = Math.max(5, (int) (alpha * (0.9F + 0.1F * Mth.sin(age * 0.12F)) * 255));
        plate(g, lines, w, y, 12, alpha);
        for (Line l : lines) {
            g.drawString(font, l.spoken, w / 2 - l.width / 2, y, (a << 24) | 0xF0D6AE, false);
            y += 12;
        }
    }

    private void drawDarkness(GuiGraphics g, Font font, String text, int shown, int w, int h, float alpha, ClientState.Sub s) {
        List<Line> lines = lay(font, text, shown, Math.min(220, w / 2));
        int x0 = (int) (s.rx * w);
        int y = (int) (s.ry * h);
        var level = Minecraft.getInstance().level;
        if (level != null && com.snowikss.fadedworld.act1.Act1.isHere(level)) { // beside the panel of act 1 and above its pockets, never over them
            int widest = 0;
            for (Line l : lines) widest = Math.max(widest, l.width);
            x0 = Mth.clamp(x0, (int) (w * 0.38F), Math.max((int) (w * 0.38F), w - widest - 10));
            y = Mth.clamp(y, (int) (h * 0.2F), (int) (h * 0.55F));
        }
        for (Line l : lines) {
            int cx = x0;
            for (int i = 0; i < l.spoken.length(); i++) {
                char c = l.spoken.charAt(i);
                if (c != ' ' && random.nextFloat() < 0.04F) c = GLITCH.charAt(random.nextInt(GLITCH.length()));
                String ch = String.valueOf(c);
                int a = Math.max(5, (int) (alpha * (0.55F + random.nextFloat() * 0.45F) * 255));
                g.drawString(font, ch, cx + random.nextInt(3) - 1, y + random.nextInt(3) - 1, (a << 24) | 0x9A8CB8, false);
                cx += font.width(ch);
            }
            y += 11;
        }
    }

    private static int lerpColor(int a, int b, float t) {
        t = Mth.clamp(t, 0, 1);
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int gg = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bb = (int) Mth.lerp(t, a & 255, b & 255);
        return (r << 16) | (gg << 8) | bb;
    }
}
