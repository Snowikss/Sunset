package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Pictures of the small light's skills and orders, made by tools/gui/wisp_icons.py. */
final class WispArt {
    private static final ResourceLocation ATLAS = new ResourceLocation(FadedWorld.MODID, "textures/gui/wisp_atlas.png");
    private static final ResourceLocation PANEL = new ResourceLocation(FadedWorld.MODID, "textures/gui/wisp_panel.png");
    /** The same order as in the script. */
    private static final List<String> ORDER = List.of("ore", "pull", "zeal", "vein", "fetch", "dash", "mark", "sheaf", "shield", "balls", "ward", "home", "wick", "warmth",
            "find", "wood", "mine", "crop", "follow", "tree",
            "ram", "heat", "burn", "finish", "mail", "saver", "dome", "glow", "stash", "aura", "bless", "grow", "rich", "trees", "feast", "thorn", "prick", "petal",
            "k_light", "k_shadow", "k_keeper", "k_binder");

    /** A framed picture around (x, y): bright in brass when it is awake, dull in iron when not. */
    static void picture(GuiGraphics g, String id, int x, int y, int size, boolean awake) {
        cell(g, ORDER.indexOf(id) + (awake ? 0 : ORDER.size()), x, y, size, 1);
    }

    /** A bright frame over a picture. */
    static void frame(GuiGraphics g, int x, int y, int size, float alpha) {
        cell(g, ORDER.size() * 2, x, y, size, alpha);
    }

    /** The frame of a picture painted in a colour, over the brass or the iron one. */
    static void paint(GuiGraphics g, int x, int y, int size, int rgb, float alpha) {
        cell(g, ORDER.size() * 2 + 1, x, y, size, rgb, alpha);
        cell(g, ORDER.size() * 2 + 2, x, y, size, alpha);
    }

    private static void cell(GuiGraphics g, int cell, int x, int y, int size, float alpha) {
        cell(g, cell, x, y, size, 0xFFFFFF, alpha);
    }

    private static void cell(GuiGraphics g, int cell, int x, int y, int size, int rgb, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, alpha);
        g.blit(ATLAS, x - size / 2, y - size / 2, size, size, cell % 8 * 128, cell / 8 * 128, 128, 128, 1024, 1408);
        g.setColor(1, 1, 1, 1);
    }

    /** A plate for text and pictures: its corners keep their size, the rest stretches. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        int c = 12, u = 32;
        int[] dx = {x, x + c, x + w - c}, dw = {c, w - 2 * c, c}, su = {0, u, 512 - u}, sw = {u, 512 - 2 * u, u};
        int[] dy = {y, y + c, y + h - c}, dh = {c, h - 2 * c, c}, sv = {0, u, 256 - u}, sh = {u, 256 - 2 * u, u};
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) g.blit(PANEL, dx[i], dy[j], dw[i], dh[j], su[i], sv[j], sw[i], sh[j], 512, 256);
    }

    private WispArt() {}
}
