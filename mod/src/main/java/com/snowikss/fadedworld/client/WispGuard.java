package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.client.model.WispHue;
import com.snowikss.fadedworld.game.WispTree;
import com.snowikss.fadedworld.network.WispGuardPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Shows on the player's own hearts that the small light covers them, and beside the hotbar how long its key skill still rests. */
public final class WispGuard {
    /** What the light does now, by the kinds of {@link WispGuardPacket}: ticks left and how long it was from the start. */
    private static final int[] left = new int[WispGuardPacket.REST + 1], whole = new int[WispGuardPacket.REST + 1];
    private static int hue, age;

    public static void show(int what, int kind, int ticks) {
        if (what < 0 || what >= left.length) return;
        left[what] = ticks;
        whole[what] = Math.max(1, ticks);
        hue = kind;
    }

    static void reset() {
        java.util.Arrays.fill(left, 0);
    }

    static void tick() {
        if (Minecraft.getInstance().isPaused()) return;
        age++;
        for (int i = 0; i < left.length; i++) if (left[i] > 0) left[i]--;
    }

    /** Tongues of flame along the rows of hearts, in the colour of the light. */
    static void hearts(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !gui.shouldDrawSurvivalElements() || Minecraft.getInstance().options.hideGui) return;
        int what = -1;
        for (int i = 0; i < WispGuardPacket.REST; i++) if (left[i] > 0 && (what < 0 || i > what)) what = i;
        if (what < 0) return;
        float fade = Math.min(1, left[what] / (float) Math.min(20, whole[what])), t = age + pt;
        int hearts = Mth.ceil((p.getMaxHealth() + p.getAbsorptionAmount()) / 2), rows = Math.max(1, Mth.ceil(hearts / 10F)), gap = Math.max(10 - (rows - 2), 3);
        // The hearts are drawn already and have moved the next row up by their own height.
        int x0 = w / 2 - 91, x1 = x0 + Math.min(10, hearts) * 8 + 1, y1 = h - 39 + 9, y0 = h - 39 - (rows - 1) * gap;
        int c = what == WispGuardPacket.DOME ? 0xFFE9A0 : WispHue.main(hue), hot = RaysScreen.blend(0xFF000000 | c, 0xFFFFFFFF, 0.55F);
        boolean strong = what >= WispGuardPacket.DOME;
        for (int i = 3; i >= 1; i--) {
            int a = RaysScreen.alpha(c, fade * (strong ? 0.34F : 0.22F) / i);
            g.fill(x0 - i, y0 - i, x1 + i, y0 - i + 1, a);
            g.fill(x0 - i, y1 + i - 1, x1 + i, y1 + i, a);
            g.fill(x0 - i, y0 - i + 1, x0 - i + 1, y1 + i - 1, a);
            g.fill(x1 + i - 1, y0 - i + 1, x1 + i, y1 + i - 1, a);
        }
        for (int x = x0; x < x1; x += 2) {
            float lick = 0.5F + 0.5F * Mth.sin(t * 0.45F + x * 0.9F) * Mth.sin(t * 0.21F + x * 0.37F);
            int tall = 1 + Math.round((strong ? 5 : 3) * lick);
            g.fill(x, y0 - 1 - tall, x + 2, y0 - 1, RaysScreen.alpha(c, fade * 0.6F));
            g.fill(x, y0 - 1 - tall / 2, x + 2, y0 - 1, RaysScreen.alpha(hot, fade * 0.8F));
        }
        // How long it still holds.
        if (what >= WispGuardPacket.DOME) {
            int len = Math.round((x1 - x0) * left[what] / (float) whole[what]);
            g.fill(x0, y1 + 1, x0 + len, y1 + 2, RaysScreen.alpha(hot, 0.9F));
        }
    }

    /** The picture of the key skill while it rests, to the left of the sign of the class. */
    static void rest(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        WispTree.Skill key = WispTree.tree(ClientState.wispKind).key();
        int ticks = left[WispGuardPacket.REST];
        if (ticks <= 0 || key == null || mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        int size = 18, x = w / 2 - 91 - 29 - 24 - 14, y = h - 11;
        WispArt.picture(g, key.id(), x, y, size, false);
        int up = Math.round(size * (1 - ticks / (float) whole[WispGuardPacket.REST]));
        g.enableScissor(x - size / 2, y + size / 2 - up, x + size / 2, y + size / 2);
        WispArt.picture(g, key.id(), x, y, size, true);
        g.disableScissor();
        String s = String.valueOf((ticks + 19) / 20);
        g.drawString(mc.font, s, x - mc.font.width(s) / 2, y - 3, 0xFFFFFFFF, true);
    }

    private WispGuard() {}
}
