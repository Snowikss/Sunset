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
            String text = s.text.substring(0, shown);
            switch (s.voice) {
                case "core" -> drawCore(g, font, text, w, h, alpha, time);
                case "mind" -> drawMind(g, font, text, w, h, alpha, age);
                case "darkness" -> drawDarkness(g, font, text, w, h, alpha, s);
                case "umbra" -> drawUmbra(g, font, text, w, h, alpha);
                case "wisp" -> {
                    if (!WorldRenderer.captionShown) drawWisp(g, font, text, w, h, alpha, time);
                }
                default -> drawNarrator(g, font, text, w, h, alpha);
            }
        }
    }

    /** A small warm voice: short lines that flicker a little, close to the centre. */
    private void drawWisp(GuiGraphics g, Font font, String text, int w, int h, float alpha, long time) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), Math.min(220, w - 60));
        int y = (int) (h * 0.42F);
        for (FormattedCharSequence l : lines) {
            float flick = 0.8F + 0.2F * (float) Math.sin(time * 0.02 + y);
            int a = Math.max(5, (int) (alpha * flick * 255));
            g.drawString(font, l, w / 2 - font.width(l) / 2, y, (a << 24) | 0xFFC878, false);
            y += 11;
        }
    }

    /** The same voice with a face: it stands still and is easy to read, pale on dark, near the bottom. */
    private void drawUmbra(GuiGraphics g, Font font, String text, int w, int h, float alpha) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), Math.min(300, w - 40));
        int y = h - 70 - lines.size() * 11, a = Math.max(5, (int) (alpha * 255)), box = 0;
        for (FormattedCharSequence l : lines) box = Math.max(box, font.width(l));
        takeRoom(y - 5, w / 2 + box / 2 + 7);
        g.fill(w / 2 - box / 2 - 7, y - 5, w / 2 + box / 2 + 7, y + lines.size() * 11 + 3, (int) (alpha * 150) << 24 | 0x080A18);
        g.fill(w / 2 - box / 2 - 7, y - 5, w / 2 - box / 2 - 6, y + lines.size() * 11 + 3, a << 24 | 0x7F92D8);
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, w / 2 - font.width(l) / 2, y, a << 24 | 0xC4D0F6, false);
            y += 11;
        }
    }

    private static void takeRoom(int y, int x) {
        top = top == 0 ? y : Math.min(top, y);
        right = Math.max(right, x);
    }

    private void drawNarrator(GuiGraphics g, Font font, String text, int w, int h, float alpha) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), Math.min(320, w - 40));
        int y = h - 64 - lines.size() * 11;
        int a = (int) (alpha * 255);
        int boxW = 0;
        for (FormattedCharSequence l : lines) boxW = Math.max(boxW, font.width(l));
        takeRoom(y - 4, w / 2 + boxW / 2 + 6);
        g.fill(w / 2 - boxW / 2 - 6, y - 4, w / 2 + boxW / 2 + 6, y + lines.size() * 11 + 2, ((int) (alpha * 110)) << 24);
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, w / 2 - font.width(l) / 2, y, (Math.max(a, 5) << 24) | 0xEDEDED, false);
            y += 11;
        }
    }

    private void drawCore(GuiGraphics g, Font font, String text, int w, int h, float alpha, long time) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), Math.min(280, w - 60));
        int y = (int) (h * 0.62F);
        for (FormattedCharSequence l : lines) takeRoom(y - 4, w / 2 + font.width(l) / 2 + 6);
        for (FormattedCharSequence l : lines) {
            int x = w / 2 - font.width(l) / 2;
            StringBuilder sb = new StringBuilder();
            l.accept((idx, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            String str = sb.toString();
            int cx = x;
            for (int i = 0; i < str.length(); i++) {
                String ch = String.valueOf(str.charAt(i));
                float flick = 0.7F + 0.3F * Mth.sin((time + i * 3) * 0.35F + random.nextFloat() * 0.6F);
                int a = Math.max(5, (int) (alpha * flick * 255));
                int col = (a << 24) | lerpColor(0xFFB347, 0xFFE7A8, flick);
                g.drawString(font, ch, cx, y, col, true);
                cx += font.width(ch);
            }
            y += 11;
        }
    }

    /** The Core heard inside the head: the words swim and are seen double, with no light of their own. */
    private void drawMind(GuiGraphics g, Font font, String text, int w, int h, float alpha, float age) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), Math.min(260, w - 60));
        int y = (int) (h * 0.62F);
        for (FormattedCharSequence l : lines) takeRoom(y - 4, w / 2 + font.width(l) / 2 + 6);
        float swim = 1.5F + 1.2F * Mth.sin(age * 0.09F);
        int ghost = Math.max(5, (int) (alpha * 60)), a = Math.max(5, (int) (alpha * (0.72F + 0.12F * Mth.sin(age * 0.17F)) * 255));
        for (FormattedCharSequence l : lines) {
            float x = w / 2F - font.width(l) / 2F;
            for (int side = -1; side <= 1; side += 2) {
                g.pose().pushPose();
                g.pose().translate(x + side * swim, y + side * 0.5F, 0);
                g.drawString(font, l, 0, 0, (ghost << 24) | 0xC98A4B, false);
                g.pose().popPose();
            }
            g.drawString(font, l, (int) x, y, (a << 24) | 0xE2C49A, false);
            y += 12;
        }
    }

    private void drawDarkness(GuiGraphics g, Font font, String text, int w, int h, float alpha, ClientState.Sub s) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), Math.min(220, w / 2));
        int x0 = (int) (s.rx * w);
        int y = (int) (s.ry * h);
        for (FormattedCharSequence l : lines) {
            StringBuilder sb = new StringBuilder();
            l.accept((idx, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            int cx = x0;
            for (int i = 0; i < sb.length(); i++) {
                char c = sb.charAt(i);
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
