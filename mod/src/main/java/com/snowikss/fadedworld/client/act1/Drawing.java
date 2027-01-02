package com.snowikss.fadedworld.client.act1;

/**
 * The strokes of act 1's interface: textures, soft lights, stone rings and plates, all given to a pen as quads. No classes of the game here, so that every
 * screen can be looked at without the game (tools/act1/circle). The measure: the window is always 619 high, x and y count from a point in the middle, 292 below the upper edge.
 */
public abstract class Drawing {
    public interface Pen {
        /** Four corners in turn, x y each, and the same four in the texture, 0..1. */
        void quad(int texture, float[] xy, float[] uv, int argb, boolean add);
    }

    public static final int TUNNEL = 0, PLATES = 1, THINGS = 2, RIM = 3, FLAG = 4, PLAQUE = 5, STONES = 6, GLOW = 7, DISC = 8, ICONS = 9;
    public static final String[] TEXTURES = {"tunnel", "plates", "things", "rim", "flag", "plaque", "stones", "glow", "disc", "icons"};
    protected static final int VIOLET = 0xA98AF0, LILAC = 0xD6C4FF, AMBER = 0xFFBE62, WHITE = 0xFFFFFF;
    /** x, y, width and height of each thing in the picture, and its size in the sheet. */
    protected static final float[][] THING = {{491.4F, 103.9F, 119.1F, 97.4F, 181, 148}, {640.8F, 179.6F, 90.1F, 97.4F, 137, 148}, {631.6F, 307.2F, 105.9F, 113.2F, 161, 172},
            {482.2F, 375.7F, 134.2F, 113.2F, 204, 172}, {365.8F, 307.2F, 98, 109.9F, 149, 167}, {358.6F, 179.6F, 103.3F, 100, 157, 152}};

    public static final int H = 619, CY = 292;

    protected final Pen pen;
    protected final float[] q = new float[8], w = new float[8];
    /** How much of everything is seen. */
    public float all = 1;

    protected Drawing(Pen pen) {
        this.pen = pen;
    }

    protected void ringOf(float x, float y, float r0, float r1, float an, int rgb, float k) {
        int n = 30;
        for (int i = 0; i < n; i++) {
            float a0 = an + i * 6.28319F / n, a1 = an + (i + 1) * 6.28319F / n, u0 = (i % 10) / 10F * 0.25F, u1 = (i % 10 + 1) / 10F * 0.25F;
            set(x + cos(a0) * r0, y + sin(a0) * r0, x + cos(a1) * r0, y + sin(a1) * r0, x + cos(a1) * r1, y + sin(a1) * r1, x + cos(a0) * r1, y + sin(a0) * r1, u0, 0.43F, u1, 0.43F, u1, 0.86F, u0, 0.86F);
            pen.quad(RIM, q, w, tone(rgb, k), false);
        }
    }

    // ------------------------------------------------------------------ strokes

    protected void set(float... n) {
        System.arraycopy(n, 0, q, 0, 8);
        System.arraycopy(n, 8, w, 0, 8);
    }

    protected void spot(float x, float y, float r, int rgb, float k) {
        if (k > 0.015F) turned(GLOW, x, y, r, r, 0, 0, 0, 1, 1, rgb, k, true);
    }

    /** Only the soft part of the glow, without its bright heart. */
    protected void glowAt(float x, float y, float r, int rgb, float k, boolean whole) {
        if (k <= 0.01F) return;
        for (int i = 0; i < 4; i++) {
            float sx = i == 0 || i == 3 ? -1 : 1, sy = i < 2 ? -1 : 1;
            set(x, y, x + sx * r, y, x + sx * r, y + sy * r, x, y + sy * r, 0.5F + 0.15F, 0.5F + 0.02F, 1, 0.5F, 1, 1, 0.5F, 1);
            w[0] = 0.5F + 0.14F;
            w[1] = 0.5F + 0.14F;
            w[2] = 1;
            w[3] = 0.5F + 0.14F;
            w[6] = 0.5F + 0.14F;
            w[7] = 1;
            pen.quad(GLOW, q, w, tone(rgb, k), true);
        }
    }

    protected void sprite(int tex, float x, float y, float hw, float hh, float an, int rgb, float k, boolean add) {
        turned(tex, x, y, hw, hh, an, 0, 0, 1, 1, rgb, k, add);
    }

    protected void turned(int tex, float x, float y, float hw, float hh, float an, float u0, float v0, float u1, float v1, int rgb, float k, boolean add) {
        if (k <= 0.004F) return;
        float c = an == 0 ? 1 : cos(an), s = an == 0 ? 0 : sin(an);
        set(x - hw * c + hh * s, y - hw * s - hh * c, x + hw * c + hh * s, y + hw * s - hh * c, x + hw * c - hh * s, y + hw * s + hh * c, x - hw * c - hh * s, y - hw * s + hh * c, u0, v0, u1, v0, u1, v1, u0, v1);
        pen.quad(tex, q, w, tone(rgb, k), add);
    }

    protected void flat(float x0, float y0, float x1, float y1, int rgb, float k) {
        if (k <= 0.004F) return;
        set(x0, y0, x1, y0, x1, y1, x0, y1, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F);
        pen.quad(DISC, q, w, tone(rgb, k), false);
    }

    /** A thin soft line of light. */
    protected void stroke(float x0, float y0, float x1, float y1, float r, int rgb, float k) {
        stroke(x0, y0, x1, y1, r, rgb, k, 0.5F);
    }

    /** With an end below 0.5 it grows thin towards both ends. */
    protected void stroke(float x0, float y0, float x1, float y1, float r, int rgb, float k, float end) {
        if (k <= 0.015F) return;
        float dx = x1 - x0, dy = y1 - y0, l = (float) Math.hypot(dx, dy);
        if (l < 0.01F) return;
        float nx = -dy / l * r, ny = dx / l * r;
        set(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, end, 0.22F, 1 - end, 0.22F, 1 - end, 0.78F, end, 0.78F);
        pen.quad(GLOW, q, w, tone(rgb, k), true);
    }

    // ------------------------------------------------------------------ numbers

    protected int tone(int rgb, float k) {
        return Math.round(clamp(k, 0, 1) * all * 255) << 24 | rgb & 0xFFFFFF;
    }

    protected static int mix(int a, int b, float k) {
        k = clamp(k, 0, 1);
        int r = Math.round(lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(lerp(k, a >> 8 & 255, b >> 8 & 255)), c = Math.round(lerp(k, a & 255, b & 255));
        return r << 16 | g << 8 | c;
    }

    protected static float sin(float a) {
        return (float) Math.sin(a);
    }

    protected static float cos(float a) {
        return (float) Math.cos(a);
    }

    protected static float clamp(float v, float a, float b) {
        return v < a ? a : Math.min(v, b);
    }

    protected static float lerp(float k, float a, float b) {
        return a + (b - a) * k;
    }

    protected static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    protected static float ramp(float v, float a, float b) {
        return clamp((v - a) / (b - a), 0, 1);
    }

    protected static float ease(float k) {
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    protected static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    /** Comes a little too far and returns. */
    protected static float bounce(float k) {
        float p = k - 1;
        return k <= 0 ? 0 : 1 + 2.4F * p * p * p + 1.4F * p * p;
    }

    /** A dark plate in the same stone frame as the one under the circle. */
    protected void panel(float x0, float y0, float x1, float y1, float k) {
        float c = 11;
        float[] x = {x0, x0 + c, x1 - c, x1}, y = {y0, y0 + c, y1 - c, y1}, u0 = {151, 185, 424}, u1 = {169, 265, 442}, v0 = {36, 56, 84}, v1 = {54, 82, 102};
        flat(x0 + 3, y0 + 3, x1 - 3, y1 - 3, 0x0D0918, 0.35F * k);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            set(x[i], y[j], x[i + 1], y[j], x[i + 1], y[j + 1], x[i], y[j + 1], u0[i] / 592, v0[j] / 129, u1[i] / 592, v0[j] / 129, u1[i] / 592, v1[j] / 129, u0[i] / 592, v1[j] / 129);
            pen.quad(PLAQUE, q, w, tone(WHITE, k * (i == 1 && j == 1 ? 0.72F : 1)), false);
        }
    }
}
