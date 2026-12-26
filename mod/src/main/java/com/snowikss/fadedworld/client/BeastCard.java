package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.entity.BeastEntity;
import com.snowikss.fadedworld.game.Beasts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** SPOILERS. Which rare beast the player is fighting, and its name across the screen when the fight begins and when it is over. */
public final class BeastCard {
    private static final int SHOWN = 96, LINE = 0xD9A85B, WORDS = 0xFFE2A8, SMALL = 0xB8AC98;

    private static BeastEntity foe;
    private static int told, age = SHOWN;
    private static String name = "", under = "";
    private static boolean over;

    /** The beast whose fight this player is in, or null. */
    public static BeastEntity foe() {
        return foe;
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            foe = null;
            told = 0;
            age = SHOWN;
            return;
        }
        if (mc.isPaused()) return;
        if (age < SHOWN) age++;
        if (foe != null) {
            if (foe.falls()) {
                show(foe, true);
                foe = null;
            } else if (foe.isRemoved() || !foe.fights() || foe.distanceTo(mc.player) > 38) foe = null;
            return;
        }
        if (mc.level.getGameTime() % 5 != 0) return;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof BeastEntity b) || !b.fights() || b.distanceTo(mc.player) > 26) continue;
            foe = b;
            if (told != b.getId()) show(b, false);
            told = b.getId();
            return;
        }
    }

    private static void show(BeastEntity b, boolean end) {
        boolean moth = b.kind() == Beasts.Kind.MOTH;
        name = b.getType().getDescription().getString();
        if (b.kind() == null) under = end ? "Оно отпустило" : "Оно ждало";
        else under = end ? moth ? "Свет больше не зовёт её" : "Наконец-то тихо" : moth ? "Она помнит каждый огонь" : "Он слышит только шаги";
        over = end;
        age = 0;
    }

    static void draw(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        if (age >= SHOWN || Minecraft.getInstance().options.hideGui) return;
        float t = age + partial, out = Mth.clamp((SHOWN - t) / 24F, 0, 1);
        Font font = Minecraft.getInstance().font;
        float scale = Math.min(over ? 2 : 2.6F, (w - 40F) / (font.width(name) + name.length() * 2));
        float wide = 0;
        for (int i = 0; i < name.length(); i++) wide += (font.width(name.substring(i, i + 1)) + 2) * scale;
        float y = h * 0.27F, x = (w - wide) / 2F;
        // a soft darkness behind the words
        int shade = (int) (0x90 * Math.min(1, t / 8F) * out);
        int top = (int) y - 16, middle = (int) (y + 9 * scale / 2), bottom = (int) (y + 9 * scale) + 26;
        g.fillGradient(0, top, w, middle, 0x000000, shade << 24);
        g.fillGradient(0, middle, w, bottom, shade << 24, 0x000000);
        // letter by letter out of the dark, each settles from above
        for (int i = 0; i < name.length(); i++) {
            String c = name.substring(i, i + 1);
            float in = Mth.clamp((t - 2 - i * 1.1F) / 9F, 0, 1);
            in = 1 - (1 - in) * (1 - in);
            int a = (int) (255 * in * out);
            if (a > 5) {
                g.pose().pushPose();
                g.pose().translate(x, y - (1 - in) * 7, 0);
                g.pose().scale(scale, scale, 1);
                g.drawString(font, c, 0, 0, a << 24 | WORDS, true);
                g.pose().popPose();
            }
            x += (font.width(c) + 2) * scale;
        }
        // the brass line runs out from the middle, the second line of words comes last
        float run = Mth.clamp((t - 14) / 16F, 0, 1);
        run = run * run * (3 - 2 * run);
        int half = (int) (run * Math.min(wide / 2, 130)), ly = (int) (y + 9 * scale) + 3, la = (int) (255 * out * run), c = w / 2;
        if (la > 5 && half > 0) {
            for (int i = 0; i < half; i += 2) {
                int a = (int) (la * (1 - (float) i / half));
                g.fill(c + i, ly, c + i + 2, ly + 1, a << 24 | LINE);
                g.fill(c - i - 2, ly, c - i, ly + 1, a << 24 | LINE);
            }
            for (int i = 0; i < 3; i++) g.fill(c - 2 + i, ly - i, c + 3 - i, ly + 1 + i, la << 24 | LINE);
        }
        int ua = (int) (255 * Mth.clamp((t - 26) / 14F, 0, 1) * out);
        if (ua > 5) g.drawString(font, under, c - font.width(under) / 2, ly + 8, ua << 24 | SMALL, true);
    }

    private BeastCard() {}
}
