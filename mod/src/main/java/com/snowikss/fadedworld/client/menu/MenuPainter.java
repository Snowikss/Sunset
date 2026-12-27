package com.snowikss.fadedworld.client.menu;

/**
 * The few things the main menu needs to draw itself. The game has its own (GamePainter), the preview without the game
 * another (tools/preview/menu), so MenuScene and MenuPlate know nothing about Minecraft.
 */
public interface MenuPainter {
    /** Triangles of one picture (textures/gui/menu): x, y, u, v for each corner, the first n numbers of the array. */
    void triangles(String picture, float[] v, int n, int argb, boolean add);

    void text(String s, float x, float y, int argb);

    /** A picture or its part in a straight frame. */
    default void quad(String picture, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb, boolean add) {
        if ((argb >>> 24) == 0) return;
        triangles(picture, new float[]{x0, y0, u0, v0, x0, y1, u0, v1, x1, y1, u1, v1, x0, y0, u0, v0, x1, y1, u1, v1, x1, y0, u1, v0}, 24, argb, add);
    }

    /** A square part of fx.png (512x256) around a point. */
    default void spot(int px, int py, int size, float x, float y, float rx, float ry, int argb, boolean add) {
        quad("fx", x - rx, y - ry, x + rx, y + ry, px / 512F, py / 256F, (px + size) / 512F, (py + size) / 256F, argb, add);
    }

    default void glow(float x, float y, float r, int rgb, float a) {
        spot(0, 128, 128, x, y, r, r, argb(a, rgb), true);
    }

    default void spark(float x, float y, float r, int rgb, float a) {
        spot(128, 128, 128, x, y, r, r, argb(a, rgb), true);
    }

    default void smoke(float x, float y, float r, int rgb, float a) {
        spot(256, 128, 128, x, y, r, r, argb(a, rgb), false);
    }

    /** One of 8 pictures of a flame, standing on y. */
    default void flame(int frame, float x, float y, float w, float h, float a) {
        float u = (frame & 7) / 8F;
        quad("fx", x - w / 2, y - h, x + w / 2, y, u, 0, u + 1 / 8F, 95 / 256F, argb(a, 0xFFFFFF), true);
    }

    default void fill(float x0, float y0, float x1, float y1, int argb) {
        quad("fx", x0, y0, x1, y1, 400 / 512F, 150 / 256F, 410 / 512F, 160 / 256F, argb, false);
    }

    /** Full on the left, nothing on the right. */
    default void shade(float x0, float y0, float x1, float y1, int argb) {
        quad("fx", x0, y0, x1, y1, 449 / 512F, 140 / 256F, 511 / 512F, 180 / 256F, argb, false);
    }

    static int argb(float a, int rgb) {
        return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb & 0xFFFFFF;
    }
}
