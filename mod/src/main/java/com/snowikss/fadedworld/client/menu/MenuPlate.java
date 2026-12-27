package com.snowikss.fadedworld.client.menu;

import java.util.Random;

/**
 * One stone plate of the main menu. A coal sleeps in its socket and wakes under the mouse; a press plays the plate's own
 * short story, then done() turns true and the menu opens what was asked for. Back in the menu, the story runs backwards.
 */
public final class MenuPlate {
    public static final float W = 160, H = 22;
    private static final float ROW = 0.25F;
    /** Seconds of a story and of the way back. */
    private static final float TELL = 0.52F, BACK = 0.45F;

    public enum Story { KINDLE, LINK, TURN, BREAK, SNUFF }

    public final Story story;
    private final int seed;
    private float hover, press, from, last = -1;
    private int state; // 0 rests, 1 tells, 2 is told, 3 goes back

    public MenuPlate(Story story, int seed) {
        this.story = story;
        this.seed = seed;
    }

    /** x of the press inside the plate, 0 to W; from the keyboard use the coal, 12. */
    public void press(float at) {
        if (state == 1) {
            press = 1;
            state = 2;
            return;
        }
        state = 1;
        press = 0;
        from = Math.max(4, Math.min(W - 4, at));
    }

    public boolean busy() {
        return state == 1;
    }

    public boolean done() {
        return state == 2;
    }

    public void back() {
        last = -1;
        if (state != 0) state = 3;
    }

    public float progress() {
        return press;
    }

    private float x, y, sx, sy;

    public void draw(MenuPainter p, float x, float y, float w, float h, String words, float wordsWidth, boolean lit, float time) {
        // a slow computer still gets to the end of the story
        float dt = last < 0 || time < last ? 0 : Math.min(0.3F, time - last);
        last = time;
        hover += ((lit && state != 2 ? 1 : 0) - hover) * (1 - (float) Math.exp(-dt * 11));
        if (state == 1 && (press += dt / TELL) >= 1) {
            press = 1;
            state = 2;
        }
        if (state == 3 && (press -= dt / BACK) <= 0) {
            press = 0;
            state = 0;
        }
        this.sx = w / W;
        this.sy = h / H;
        this.x = x + 3 * hover * sx;
        this.y = y;
        float t = press;
        p.quad("fx", this.x - 6, y - 2, this.x + w + 6, y + h + 7, 20 / 512F, 148 / 256F, 108 / 512F, 236 / 256F, 0x70000000, false);
        switch (story) {
            case KINDLE -> kindle(p, t, time);
            case LINK -> link(p, t, time);
            case TURN -> turn(p, t, time);
            case BREAK -> shatter(p, t, time);
            case SNUFF -> snuff(p, t, time);
        }
        float shown = switch (story) {
            case TURN -> 1 - t * 4;
            case BREAK -> t < 0.34F ? 1 : 1 - (t - 0.34F) * 9;
            case SNUFF -> 1 - t * 1.3F;
            default -> 1;
        };
        int colour = MenuScene.tint(MenuScene.tint(0xD8CDB8, 0xFFE2A8, hover), 0xFFF6DC, story == Story.KINDLE || story == Story.LINK ? t : 0);
        float room = (W - 34) * sx, tx = this.x + 25 * sx + Math.max(0, room - wordsWidth) / 2;
        if (shown > 0.05F) p.text(words, tx, y + (h - 8) / 2, MenuPainter.argb(shown, colour));
    }

    /** A straight part of one row of the picture: 0 stone, 1 cracks, 2 rim, 3 brass. */
    private void part(MenuPainter p, int row, float x0, float x1, int argb, boolean add) {
        x0 = Math.max(0, x0);
        x1 = Math.min(W, x1);
        if (x1 > x0) p.quad("plates", x + x0 * sx, y, x + x1 * sx, y + H * sy, x0 / W, row * ROW + 0.0008F, x1 / W, (row + 1) * ROW - 0.0008F, argb, add);
    }

    private void embers(MenuPainter p, float time, float much) {
        float beat = 0.82F + 0.18F * MenuScene.sin(time * 5 + seed);
        part(p, 1, 0, W, MenuPainter.argb(much * beat, 0xFFFFFF), true);
        p.glow(x + 12 * sx, y + 11 * sy, 15 * sy, 0xFF8A30, 0.55F * much * beat);
    }

    /** Fire runs from the finger to both ends. */
    private void kindle(MenuPainter p, float t, float time) {
        float front = ease(Math.min(1, t * 1.5F)) * W, a = from - front, b = from + front;
        // the flames stand behind the stone
        if (t > 0) for (int i = 0; i < 20; i++) {
            float at = 6 + i * 7.8F, late = front - Math.abs(at - from);
            if (late <= 0) continue;
            float grown = Math.min(1, late / 26), high = (11 + 9 * MenuScene.sin(i * 2.4F + seed)) * grown + 11;
            p.flame((int) (time * 17) + i * 3, x + at * sx, y + 7 * sy, 12 * sx, high * sy, 0.9F * grown);
        }
        part(p, 0, 0, W, 0xFFFFFFFF, false);
        embers(p, time, hover * (1 - t));
        if (t <= 0) return;
        part(p, 1, a, b, 0xFFFFFFFF, true);
        part(p, 2, a, b, MenuPainter.argb(t, 0xFFFFFF), true);
        p.glow(x + from * sx, y + 11 * sy, (18 + 60 * t) * sy, 0xFF9A40, 0.5F * (1 - t * 0.6F));
    }

    /** Two sparks run round the plate and meet. */
    private void link(MenuPainter p, float t, float time) {
        part(p, 0, 0, W, 0xFFFFFFFF, false);
        embers(p, time, hover * (1 - t * 0.5F));
        if (t <= 0) return;
        float run = ease(Math.min(1, t / 0.7F)), meet = Math.max(0, (t - 0.7F) / 0.3F);
        // the rim burns behind the sparks: the left end first, then the long sides
        part(p, 2, 0, run * W, 0xFFFFFFFF, true);
        for (int side = 0; side < 2; side++) for (int i = 0; i < 7; i++) {
            float at = Math.max(0, run - i * 0.022F);
            p.spark(x + at * W * sx, y + (side == 0 ? 0.8F : H - 0.8F) * sy, (13 - i * 1.5F) * sy, i == 0 ? 0xFFFFFF : 0xFFB050, (1 - i / 7F) * (1 - meet));
        }
        if (meet > 0) {
            p.spark(x + W * sx, y + 11 * sy, (20 + 44 * meet) * sy, 0xFFF0C8, 1 - meet * 0.6F);
            p.glow(x + W * sx, y + 11 * sy, 60 * sy, 0xFFA040, 0.8F * (1 - meet * 0.5F));
            part(p, 1, W - meet * W, W, MenuPainter.argb(0.8F, 0xFFFFFF), true);
        }
    }

    /** The plate is a shutter of tiles: they turn over one after another and show the cogs. */
    private void turn(MenuPainter p, float t, float time) {
        int n = 8;
        float one = W / n;
        for (int i = 0; i < n; i++) {
            float away = Math.abs((i + 0.5F) * one - from) / W, k = Math.max(0, Math.min(1, (t * 1.55F - away * 0.75F) / 0.55F));
            float c = (float) Math.cos(k * Math.PI), half = one / 2 * Math.max(0.03F, Math.abs(c)), mid = (i + 0.5F) * one, lift = MenuScene.sin(k * 3.1416F) * 1.6F;
            int row = c >= 0 ? 0 : 3, light = MenuScene.tint(0xFFFFFF, 0x60504A, 1 - Math.abs(c));
            float x0 = x + (mid - half) * sx, x1 = x + (mid + half) * sx;
            p.quad("plates", x0, y - lift * sy, x1, y + (H + lift) * sy, i / (float) n, row * ROW + 0.0008F, (i + 1) / (float) n, (row + 1) * ROW - 0.0008F, light, false);
            if (k > 0.35F && k < 0.65F) p.glow(x + mid * sx, y + 11 * sy, 16 * sy, 0xFFC070, 0.5F);
        }
        embers(p, time, hover * Math.max(0, 1 - t * 4));
    }

    private static final int NX = 13, NY = 4;

    /** Cracks run from the finger, then the plate falls apart. On the way back the pieces find their places. */
    private void shatter(MenuPainter p, float t, float time) {
        if (t <= 0) {
            part(p, 0, 0, W, 0xFFFFFFFF, false);
            embers(p, time, hover);
            return;
        }
        float cracked = Math.min(1, t / 0.34F), fall = Math.max(0, (t - 0.30F) / 0.70F);
        float[][] px = new float[NX + 1][NY + 1], py = new float[NX + 1][NY + 1];
        Random r = new Random(seed * 31L + 7);
        for (int i = 0; i <= NX; i++) for (int j = 0; j <= NY; j++) {
            px[i][j] = W * (i + (i == 0 || i == NX ? 0 : (r.nextFloat() - 0.5F) * 0.75F)) / NX;
            py[i][j] = H * (j + (j == 0 || j == NY ? 0 : (r.nextFloat() - 0.5F) * 0.75F)) / NY;
        }
        float[] stone = new float[NX * NY * 24], hot = new float[NX * NY * 24];
        int n = 0;
        for (int i = 0; i < NX; i++) for (int j = 0; j < NY; j++) for (int half = 0; half < 2; half++) {
            float[] ax = half == 0 ? new float[]{px[i][j], px[i][j + 1], px[i + 1][j + 1]} : new float[]{px[i][j], px[i + 1][j + 1], px[i + 1][j]};
            float[] ay = half == 0 ? new float[]{py[i][j], py[i][j + 1], py[i + 1][j + 1]} : new float[]{py[i][j], py[i + 1][j + 1], py[i + 1][j]};
            float mx = (ax[0] + ax[1] + ax[2]) / 3, my = (ay[0] + ay[1] + ay[2]) / 3;
            float dist = Math.abs(mx - from) / W, open = Math.max(0, Math.min(1, (cracked - dist * 0.8F) * 4));
            float wild = r.nextFloat(), spin = (r.nextFloat() - 0.5F) * 7, side = r.nextFloat() - 0.5F;
            float f = Math.max(0, fall - dist * 0.25F);
            float dx = (Math.signum(mx - from) * (10 + 26 * wild) + side * 22) * f, dy = (-26 - 30 * wild) * f + 165 * f * f;
            float c = (float) Math.cos(spin * f), s = MenuScene.sin(spin * f), small = 1 - 0.045F * open * (1 - Math.min(1, f * 5)) - 0.55F * f;
            for (int k = 0; k < 3; k++) {
                float qx = (ax[k] - mx) * small, qy = (ay[k] - my) * small;
                float fx = x + (mx + dx) * sx + (qx * c - qy * s) * sx, fy = y + (my + dy) * sy + (qx * s + qy * c) * sy, u = ax[k] / W, v = ay[k] / H * ROW;
                stone[n] = hot[n] = fx;
                stone[n + 1] = hot[n + 1] = fy;
                stone[n + 2] = hot[n + 2] = u;
                stone[n + 3] = Math.max(0.0008F, Math.min(ROW - 0.0008F, v));
                hot[n + 3] = stone[n + 3] + ROW;
                n += 4;
            }
        }
        float gone = Math.max(0, 1 - Math.max(0, fall - 0.45F) / 0.55F);
        // the light under the stone is seen through the cracks
        if (fall < 0.22F) {
            float a = cracked * (1 - fall / 0.22F);
            p.fill(x + 1.5F * sx, y + 1.5F * sy, x + (W - 1.5F) * sx, y + (H - 1.5F) * sy, MenuPainter.argb(a, 0xFF9A3C));
            p.glow(x + from * sx, y + 11 * sy, 60 * sy, 0xFF7A28, 0.6F * a);
        }
        p.triangles("plates", stone, n, MenuPainter.argb(gone, 0xFFFFFF), false);
        p.triangles("plates", hot, n, MenuPainter.argb(gone * Math.max(hover, cracked), 0xFFFFFF), true);
        if (fall > 0) for (int i = 0; i < 7; i++) {
            float at = (i + 0.5F) / 7 * W;
            p.smoke(x + at * sx, y + (13 + 16 * fall) * sy, (9 + 17 * fall + i % 3 * 3) * sy, 0x8A7A78, 0.34F * (1 - fall) * Math.min(1, fall * 6));
        }
    }

    /** The coal goes out, and the light of the menu with it. */
    private void snuff(MenuPainter p, float t, float time) {
        part(p, 0, 0, W, MenuScene.tint(0xFFFFFF, 0x5A5260, t), false);
        float flash = t > 0 && t < 0.25F ? 1 - t * 4 : 0, keep = W * (1 - ease(Math.min(1, t * 1.3F)));
        part(p, 1, 0, Math.max(19, keep), MenuPainter.argb((t > 0 ? 1 : hover) * (1 - t) * (0.85F + 0.15F * MenuScene.sin(time * 5)), 0xFFFFFF), true);
        p.glow(x + 12 * sx, y + 11 * sy, 15 * sy, 0xFF8A30, 0.55F * Math.max(hover * (1 - t), flash));
        if (t > 0) for (int i = 0; i < 6; i++) {
            float up = t * 1.25F - i * 0.13F;
            if (up <= 0) continue;
            p.smoke(x + (12 + MenuScene.sin(up * 7 + i) * 4) * sx, y + (6 - up * 42) * sy, (4 + 11 * up) * sy, 0xA89CA8, 0.5F * Math.max(0, 1 - up * 0.8F));
        }
    }

    private static float ease(float t) {
        return 1 - (1 - t) * (1 - t);
    }
}
