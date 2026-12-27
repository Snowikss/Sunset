package com.snowikss.fadedworld.client.scheme;

/**
 * One moment of a scheme and the actors it is played with. The stage is 120 wide and 60 high, the ground lies at {@link #G}.
 * Everything is flat shapes with soft edges, made of triangles, so that it looks the same at any size of the interface.
 */
final class Stage {
    static final float W = 120, H = 60, G = 50;
    static final int PALE = 0xFFEFE6D2, SKIN = 0xFFD9C3A2, INK = 0xFF3A3448, DARK = 0xFF4A3A70, RIM = 0xFF9A7FD6, GOLD = 0xFFFFC55C, WARM = 0xFFFF9A3C, RED = 0xFFE8505A, GREEN = 0xFF7AD46A, COLD = 0xFF7FD8EA,
            STONE = 0xFF6E6878, WOOD = 0xFF8A6242;

    private final SchemePen pen;
    /** Time in ticks and the part of the loop that has passed, 0..1. */
    final float t, u;
    /** The colour of the class. */
    final int c;
    private float dx, dy, k = 1, see = 1;

    Stage(SchemePen pen, float t, float u, int c) {
        this.pen = pen;
        this.t = t;
        this.u = u;
        this.c = 0xFF000000 | c;
    }

    // ------------------------------------------------------------------ time

    /** Goes from 0 to 1 between two moments of the loop, softly. */
    float in(float from, float to) {
        float x = clamp((u - from) / (to - from));
        return x * x * (3 - 2 * x);
    }

    /** Rises in the first tenth and falls in the last one. */
    float during(float from, float to) {
        return Math.min(in(from, from + 0.05F), 1 - in(to - 0.05F, to));
    }

    boolean at(float from, float to) {
        return u >= from && u < to;
    }

    /** A strike: 0 before, jumps to 1 at the moment and fades. */
    float hit(float when, float fade) {
        return u < when ? 0 : clamp(1 - (u - when) / fade);
    }

    float wave(float speed, float shift) {
        return (float) Math.sin(t * speed + shift);
    }

    static float clamp(float x) {
        return Math.max(0, Math.min(1, x));
    }

    static float mix(float k, float a, float b) {
        return a + (b - a) * k;
    }

    static float rnd(int i) {
        float s = (float) Math.sin(i * 127.1F + 11.7F) * 43758.547F;
        return s - (float) Math.floor(s);
    }

    // ------------------------------------------------------------------ shapes

    static int fade(int c, float a) {
        return (int) ((c >>> 24) * clamp(a)) << 24 | c & 0xFFFFFF;
    }

    static int blend(int a, int b, float f) {
        f = clamp(f);
        int r = (int) mix(f, a >> 16 & 255, b >> 16 & 255), g = (int) mix(f, a >> 8 & 255, b >> 8 & 255), l = (int) mix(f, a & 255, b & 255);
        return 0xFF000000 | r << 16 | g << 8 | l;
    }

    /** Everything drawn by {@code what} is moved, resized around its own zero and made paler. */
    void put(float x, float y, float size, float alpha, Runnable what) {
        float ox = dx, oy = dy, ok = k, os = see;
        dx += x * k;
        dy += y * k;
        k *= size;
        see *= clamp(alpha);
        if (see > 0.01F) what.run();
        dx = ox;
        dy = oy;
        k = ok;
        see = os;
    }

    private void tri(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2) {
        pen.tri(dx + x0 * k, dy + y0 * k, fade(c0, see), dx + x1 * k, dy + y1 * k, fade(c1, see), dx + x2 * k, dy + y2 * k, fade(c2, see));
    }

    /** A convex outline, x and y in turn, with a soft edge. */
    void poly(int color, float... p) {
        int n = p.length / 2;
        for (int i = 1; i + 1 < n; i++) tri(p[0], p[1], color, p[i * 2], p[i * 2 + 1], color, p[i * 2 + 2], p[i * 2 + 3], color);
        float cx = 0, cy = 0;
        for (int i = 0; i < n; i++) {
            cx += p[i * 2] / n;
            cy += p[i * 2 + 1] / n;
        }
        float soft = 0.28F / k;
        int none = color & 0xFFFFFF;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ax = p[i * 2], ay = p[i * 2 + 1], bx = p[j * 2], by = p[j * 2 + 1], nx = by - ay, ny = ax - bx, l = (float) Math.hypot(nx, ny);
            if (l < 1e-4F) continue;
            if (nx * ((ax + bx) / 2 - cx) + ny * ((ay + by) / 2 - cy) < 0) l = -l;
            nx *= soft / l;
            ny *= soft / l;
            tri(ax, ay, color, bx, by, color, bx + nx, by + ny, none);
            tri(ax, ay, color, bx + nx, by + ny, none, ax + nx, ay + ny, none);
        }
    }

    void box(float x, float y, float w, float h, int color) {
        poly(color, x, y, x + w, y, x + w, y + h, x, y + h);
    }

    /** From one colour above to another below. */
    void slope(float x, float y, float w, float h, int top, int low) {
        tri(x, y, top, x + w, y, top, x + w, y + h, low);
        tri(x, y, top, x + w, y + h, low, x, y + h, low);
    }

    void across(float x, float y, float w, float h, int left, int right) {
        tri(x, y, left, x + w, y, right, x + w, y + h, right);
        tri(x, y, left, x + w, y + h, right, x, y + h, left);
    }

    void line(float x0, float y0, float x1, float y1, float thick, int color) {
        float nx = y1 - y0, ny = x0 - x1, l = (float) Math.hypot(nx, ny);
        if (l < 1e-3F) return;
        nx *= thick / 2 / l;
        ny *= thick / 2 / l;
        poly(color, x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny);
    }

    void disc(float x, float y, float r, int color) {
        if (r <= 0) return;
        int n = Math.max(8, Math.min(28, (int) (r * 3 + 6)));
        float[] p = new float[n * 2];
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            p[i * 2] = x + (float) Math.cos(a) * r;
            p[i * 2 + 1] = y + (float) Math.sin(a) * r;
        }
        poly(color, p);
    }

    /** Light: strong in the middle, nothing at the edge. */
    void glow(float x, float y, float r, int color) {
        int n = 24, none = color & 0xFFFFFF, half = fade(color, 0.38F);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
            float ax = (float) Math.cos(a) * r, ay = (float) Math.sin(a) * r, bx = (float) Math.cos(b) * r, by = (float) Math.sin(b) * r;
            tri(x, y, color, x + ax * 0.45F, y + ay * 0.45F, half, x + bx * 0.45F, y + by * 0.45F, half);
            tri(x + ax * 0.45F, y + ay * 0.45F, half, x + ax, y + ay, none, x + bx, y + by, none);
            tri(x + ax * 0.45F, y + ay * 0.45F, half, x + bx, y + by, none, x + bx * 0.45F, y + by * 0.45F, half);
        }
    }

    /** A part of a ring, angles in turns from the top, clockwise. */
    void arc(float x, float y, float rx, float ry, float from, float to, float thick, int color) {
        int n = Math.max(2, (int) (40 * Math.abs(to - from)));
        for (int i = 0; i < n; i++) {
            double a = (mix((float) i / n, from, to) - 0.25) * Math.PI * 2, b = (mix((i + 1F) / n, from, to) - 0.25) * Math.PI * 2;
            line(x + (float) Math.cos(a) * rx, y + (float) Math.sin(a) * ry, x + (float) Math.cos(b) * rx, y + (float) Math.sin(b) * ry, thick, color);
        }
    }

    /** How far something reaches: a dashed circle on the ground. */
    void reach(float x, float r, int color) {
        for (int i = 0; i < 24; i += 2) arc(x, G, r, r * 0.16F, (i + t * 0.05F) / 24F, (i + 1 + t * 0.05F) / 24F, 0.7F, color);
    }

    // ------------------------------------------------------------------ the place

    void backdrop() {
        slope(0, 0, W, H, 0xFF0B0912, 0xFF17111F);
        for (int x = 6; x < W; x += 9) for (int y = 5; y < G; y += 9) box(x - 0.2F, y - 0.2F, 0.4F, 0.4F, fade(c, 0.20F));
        slope(0, G, W, H - G, blend(0xFF17111F, c, 0.20F), 0xFF0D0A13);
        box(0, G, W, 0.5F, fade(c, 0.75F));
    }

    /** The Wall of Darkness and what lies beyond it, to the right of x. */
    void wall(float x) {
        across(x, 0, W - x, H, 0xE0140C22, 0xF0060409);
        for (int l = 0; l < 3; l++) for (int i = 0; i < 12; i++) {
            float y0 = i * 5, y1 = y0 + 5, a = x + l * 1.6F + wave(0.12F, i * 0.9F + l * 2) * 1.2F, b = x + l * 1.6F + wave(0.12F, (i + 1) * 0.9F + l * 2) * 1.2F;
            line(a, y0, b, y1, 1.3F, fade(l == 0 ? RIM : DARK, 0.75F - l * 0.18F));
        }
    }

    /** All of it lies in the dark. */
    void night() {
        slope(0, 0, W, H, 0xB0040308, 0x80080510);
    }

    void core(float x, float r) {
        glow(x, G - 4 - r, r * 3.4F, fade(GOLD, 0.55F + 0.08F * wave(0.1F, 0)));
        poly(STONE, x - 6, G, x - 4.4F, G - 3.4F, x + 4.4F, G - 3.4F, x + 6, G);
        disc(x, G - 4.4F - r, r, WARM);
        disc(x - r * 0.12F, G - 4.4F - r * 1.1F, r * 0.74F, GOLD);
        disc(x - r * 0.22F, G - 4.4F - r * 1.2F, r * 0.40F, 0xFFFFF0C8);
        for (int i = 0; i < 5; i++) {
            float a = t * 0.05F + i * 1.2566F, y = G - 4.4F - r;
            box(x + (float) Math.cos(a) * r * 1.5F - 0.4F, y + (float) Math.sin(a) * r * 0.5F - 0.4F, 0.8F, 0.8F, GOLD);
        }
    }

    // ------------------------------------------------------------------ actors

    /** Somebody with a head, arms and legs. Feet stand at (0, 0) of the place where it is put. */
    final class Hero {
        float x, y = G, dir = 1, step = Float.NaN, arm = 12, back = -8, bend, alpha = 1, lie;
        int coat = c;
        Runnable hand;

        Hero(float x) {
            this.x = x;
        }

        Hero face(float dir) { this.dir = dir; return this; }
        Hero walk(float speed) { step = t * speed; return this; }
        Hero arm(float front, float back) { arm = front; this.back = back; return this; }
        Hero up(float y) { this.y = G - y; return this; }
        Hero bend(float b) { bend = b; return this; }
        Hero coat(int c) { coat = c; return this; }
        Hero see(float a) { alpha = a; return this; }
        Hero lie(float l) { lie = l; return this; }
        /** Something in the front hand, drawn around the palm; it looks to +x. */
        Hero hold(Runnable r) { hand = r; return this; }

        float handX() { return x + dir * (float) Math.sin(Math.toRadians(arm)) * 6.4F; }
        float handY() { return y - 12.2F + bend * 3 + (float) Math.cos(Math.toRadians(arm)) * 6.4F; }

        void draw() {
            put(x, y, 1, alpha, () -> {
                if (lie > 0.5F) {
                    line(-9, -1.6F, -4, -1.8F, 2, INK);
                    line(-4, -2, 3, -2.2F, 3.6F, coat);
                    head(6.4F, -2.6F);
                    return;
                }
                float s = Float.isNaN(step) ? 0.12F : (float) Math.sin(step) * 0.62F, hip = -6.6F + bend * 1.6F, neck = -13.4F + bend * 3.4F, lean = bend * 2.2F * dir;
                limb(0, hip, -s * 0.9F, 6.6F - bend * 1.6F, 2, blend(INK, 0xFF000000, 0.25F));
                limb(0, hip, s, 6.6F - bend * 1.6F, 2, INK);
                limb(lean, neck + 1.3F, (float) Math.toRadians(back + s * 26), 6.2F, 1.6F, blend(coat, 0xFF000000, 0.45F));
                poly(coat, lean - 2.5F, neck, lean + 2.5F, neck, 2, hip + 0.6F, -2, hip + 0.6F);
                poly(blend(coat, 0xFFFFFFFF, 0.35F), lean - 2.5F, neck, lean + 2.5F, neck, lean + 2.2F, neck + 1.4F, lean - 2.2F, neck + 1.4F);
                head(lean + 0.3F * dir, neck - 2.8F);
                float a = (float) Math.toRadians(arm);
                limb(lean, neck + 1.3F, a, 6.4F, 1.8F, blend(coat, 0xFFFFFFFF, 0.18F));
                float hx = lean + dir * (float) Math.sin(a) * 6.4F, hy = neck + 1.3F + (float) Math.cos(a) * 6.4F;
                disc(hx, hy, 1, SKIN);
                if (hand != null) put(hx, hy, 1, 1, hand);
            });
        }

        private void limb(float x0, float y0, float a, float len, float thick, int color) {
            line(x0, y0, x0 + dir * (float) Math.sin(a) * len, y0 + (float) Math.cos(a) * len, thick, color);
        }

        private void head(float hx, float hy) {
            box(hx - 2.5F, hy - 2.6F, 5, 5.2F, SKIN);
            box(hx - 2.7F, hy - 3, 5.4F, 1.9F, blend(coat, 0xFF000000, 0.35F));
            box(hx + (dir > 0 ? 1 : -1.7F), hy - 0.3F, 0.7F, 1.1F, INK);
        }
    }

    Hero hero(float x) {
        return new Hero(x);
    }

    /** A shadow: bent, long arms, white eyes. {@code hurt} makes it flash, {@code gone} lets it fall apart. */
    void foe(float x, float y, float dir, float step, float reach, float hurt, float gone) {
        foe(x, y, dir, step, reach, hurt, gone, 1);
    }

    void foe(float x, float y, float dir, float step, float reach, float hurt, float gone, float eyes) {
        int body = blend(DARK, 0xFFFFFFFF, hurt * 0.8F), rim = blend(RIM, 0xFFFFFFFF, hurt);
        put(x, y, 1, 1 - gone, () -> {
            float s = (float) Math.sin(step) * 2.2F;
            line(-1, -7, -2.4F + s, 0, 1.8F, body);
            line(1, -7, 2 - s, 0, 1.8F, body);
            poly(rim, -3.6F, -14.6F, 1.8F * dir, -17.4F, 3.7F, -13.4F, 2.6F, -5.4F, -2.6F, -5.4F);
            poly(body, -3, -14.2F, 1.6F * dir, -16.6F, 3.1F, -13.2F, 2.1F, -6, -2.1F, -6);
            float a = 0.35F + reach * 1.25F;
            float ex = dir * (2.4F + (float) Math.sin(a) * 5), ey = -13 + (float) Math.cos(a) * 5;
            line(dir * 2, -13, ex, ey, 1.5F, rim);
            line(ex, ey, ex + dir * (1.4F + reach * 3.4F), ey + 4 - reach * 3.6F, 1.2F, rim);
            poly(rim, dir * 1.2F - 3, -21.6F, dir * 1.2F + 3, -21.6F, dir * 1.2F + 2.4F, -15.8F, dir * 1.2F - 2.4F, -15.8F);
            poly(body, dir * 1.2F - 2.4F, -21, dir * 1.2F + 2.4F, -21, dir * 1.2F + 1.9F, -16.4F, dir * 1.2F - 1.9F, -16.4F);
            if (eyes > 0) for (int i = 0; i < 2; i++) box(dir * (1.1F + i * 1.7F) - 0.45F, -19.4F, 0.9F, 1.3F * eyes, 0xFFF4F4FF);
        });
        if (gone > 0 && gone < 1) for (int i = 0; i < 14; i++) {
            float d = gone * (4 + 10 * rnd(i + 40));
            double a = rnd(i) * Math.PI * 2;
            put(x + (float) Math.cos(a) * d, y - 11 + (float) Math.sin(a) * d - gone * 5, 1, 1 - gone, () -> box(-0.7F, -0.7F, 1.4F, 1.4F, RIM));
        }
    }

    /** The small light: a flame with a face. */
    void wisp(float x, float y, float size, float dir, boolean grey) {
        int out = grey ? 0xFF77747C : blend(c, 0xFFFF8A30, 0.25F), mid = grey ? 0xFFA3A0A8 : blend(c, 0xFFFFFFFF, 0.45F), heart = grey ? 0xFFC4C2C8 : 0xFFFFF6DC;
        if (!grey) glow(x, y, 9 * size, fade(c, 0.45F));
        put(x, y, size, 1, () -> {
            float s = wave(0.35F, x * 0.1F) * 0.7F;
            flame(3.2F, 7.4F, s, out);
            flame(2.4F, 5, s * 0.6F, mid);
            flame(1.6F, 2.6F, 0, heart);
            for (int i = -1; i < 2; i += 2) box(i * 1.05F + dir * 0.4F - 0.35F, -0.6F, 0.7F, 1.2F, 0xFF3A2414);
        });
    }

    private void flame(float r, float tall, float lean, int color) {
        poly(color, -r, 0, -r * 0.62F + lean * 0.4F, -tall * 0.5F, lean, -tall, r * 0.62F + lean * 0.4F, -tall * 0.5F, r, 0, r * 0.72F, r * 0.72F, 0, r, -r * 0.72F, r * 0.72F);
    }

    void fire(float x, float y, float size) {
        glow(x, y - 2 * size, 8 * size, fade(WARM, 0.5F));
        put(x, y, size, 1, () -> {
            flame(2.2F, 6 + wave(0.6F, x), wave(0.45F, x), WARM);
            flame(1.3F, 3.4F, wave(0.45F, x) * 0.5F, 0xFFFFE08A);
        });
    }

    // ------------------------------------------------------------------ things

    void heart(float x, float y, float s, int color) {
        put(x, y, s, 1, () -> {
            disc(-1, -0.5F, 1.15F, color);
            disc(1, -0.5F, 1.15F, color);
            poly(color, -2.05F, 0, 2.05F, 0, 0, 2.4F);
        });
    }

    /** Hearts over somebody: {@code full} of {@code of}, golden ones after them. */
    void hearts(float x, float y, int of, float full, int gold) {
        for (int i = 0; i < of + gold; i++) {
            float hx = x + (i - (of + gold - 1) / 2F) * 5;
            heart(hx, y, 0.95F, i >= of ? GOLD : INK);
            if (i < of && full > i) heart(hx, y, 0.95F * clamp(full - i), RED);
        }
    }

    void spark(float x, float y, float s, int color) {
        poly(color, x - s, y, x, y - s * 0.28F, x + s, y, x, y + s * 0.28F);
        poly(color, x, y - s, x + s * 0.28F, y, x, y + s, x - s * 0.28F, y);
    }

    /** Things fly apart, {@code k} from 0 to 1. */
    void burst(float x, float y, float far, int n, float k, int color) {
        if (k <= 0 || k >= 1) return;
        float o = 1 - (1 - k) * (1 - k);
        for (int i = 0; i < n; i++) {
            double a = (i + rnd(i) * 0.6) * Math.PI * 2 / n;
            float d = far * o * (0.6F + 0.4F * rnd(i + 9));
            spark(x + (float) Math.cos(a) * d, y + (float) Math.sin(a) * d, 1.7F * (1 - k), color);
        }
    }

    void lantern(float x, float y, float lit, int light) {
        if (lit > 0) glow(x, y, 13 * lit, fade(light, 0.6F));
        poly(0xFFB08A4A, x - 2, y - 3, x + 2, y - 3, x + 2.6F, y + 3, x - 2.6F, y + 3);
        box(x - 1.5F, y - 2, 3, 4, lit > 0.02F ? blend(INK, blend(light, 0xFFFFFFFF, 0.5F), 0.4F + lit * 0.6F) : INK);
        arc(x, y - 3.4F, 1.5F, 1.8F, -0.25F, 0.25F, 0.6F, 0xFFB08A4A);
        box(x - 2.8F, y + 2.6F, 5.6F, 0.9F, 0xFF7E6236);
    }

    /** From the palm forward. */
    void sword(float dir, float angle, int blade) {
        float a = (float) Math.toRadians(angle), cx = dir * (float) Math.cos(a), cy = -(float) Math.sin(a);
        line(0, 0, cx * 9, cy * 9, 1.4F, blade);
        line(cx * 1.6F - cy * 1.8F, cy * 1.6F + cx * 1.8F, cx * 1.6F + cy * 1.8F, cy * 1.6F - cx * 1.8F, 0.9F, 0xFFB08A4A);
    }

    /** The trace of a swing. */
    void slash(float x, float y, float dir, float k, int color) {
        if (k <= 0) return;
        for (int i = 0; i < 9; i++) {
            float f = i / 9F;
            double a = Math.toRadians(mix(f, 75, -35)), b = Math.toRadians(mix(f + 0.115F, 75, -35));
            line(x + dir * (float) Math.cos(a) * 11, y - (float) Math.sin(a) * 11, x + dir * (float) Math.cos(b) * 11, y - (float) Math.sin(b) * 11, 0.6F + 2.4F * (float) Math.sin(f * Math.PI), fade(color, k * (0.3F + 0.7F * f)));
        }
    }

    void shield(float x, float y, float s, float k, int color) {
        put(x, y, s, k, () -> {
            poly(color, -4, -4.6F, 4, -4.6F, 4, 0.6F, 0, 5, -4, 0.6F);
            poly(blend(color, 0xFF000000, 0.45F), -3, -3.6F, 3, -3.6F, 3, 0.2F, 0, 3.6F, -3, 0.2F);
            poly(color, -0.6F, -3.6F, 0.6F, -3.6F, 0.6F, 3, -0.6F, 3);
        });
    }

    /** A bar with what fills it. */
    void bar(float x, float y, float w, float k, int color) {
        box(x - 0.7F, y - 0.7F, w + 1.4F, 3.4F, 0xFF4A4250);
        box(x, y, w, 2, 0xFF120E18);
        if (k > 0) box(x, y, w * clamp(k), 2, color);
    }

    /** How long is left or done, as a dial. */
    void dial(float x, float y, float r, float k, int color) {
        disc(x, y, r + 0.8F, 0xFF120E18);
        arc(x, y, r, r, 0, 1, 0.8F, 0xFF4A4250);
        if (k > 0.01F) arc(x, y, r, r, 0, clamp(k), 1.6F, color);
    }

    void clock(float x, float y, float r, float turns) {
        disc(x, y, r + 0.7F, 0xFF8A7446);
        disc(x, y, r, 0xFF1A1620);
        double a = turns * Math.PI * 2;
        line(x, y, x + (float) Math.sin(a) * r * 0.8F, y - (float) Math.cos(a) * r * 0.8F, 0.8F, GOLD);
        line(x, y, x + (float) Math.sin(a / 12) * r * 0.5F, y - (float) Math.cos(a / 12) * r * 0.5F, 0.9F, PALE);
    }

    void plus(float x, float y, float s, int color) {
        box(x - s, y - s * 0.3F, s * 2, s * 0.6F, color);
        box(x - s * 0.3F, y - s, s * 0.6F, s * 2, color);
    }

    void arrowUp(float x, float y, float s, int color) {
        poly(color, x, y - s, x + s * 0.9F, y + s * 0.1F, x - s * 0.9F, y + s * 0.1F);
        box(x - s * 0.35F, y, s * 0.7F, s, color);
    }

    /** Wheat or any other plant, from a sprout to ripe. */
    void plant(float x, float k) {
        if (k <= 0) return;
        float h = 2 + 9 * k, s = wave(0.07F, x) * 0.6F * k;
        line(x, G, x + s, G - h, 0.8F, GREEN);
        line(x, G - h * 0.3F, x - 2.2F * k, G - h * 0.62F, 0.7F, GREEN);
        line(x, G - h * 0.42F, x + 2.2F * k, G - h * 0.74F, 0.7F, GREEN);
        if (k > 0.7F) {
            float r = (k - 0.7F) / 0.3F;
            poly(GOLD, x + s, G - h - 3.4F * r, x + s + 1.3F * r, G - h - 0.6F, x + s, G - h + 1.6F, x + s - 1.3F * r, G - h - 0.6F);
        }
    }

    void sheaf(float x, float y, float s) {
        put(x, y, s, 1, () -> {
            for (int i = -2; i < 3; i++) line(i * 0.5F, 2.6F, i * 1.2F, -2.6F, 0.8F, i % 2 == 0 ? GOLD : 0xFFD79A3C);
            box(-1.6F, 0, 3.2F, 1, WOOD);
        });
    }

    void tree(float x, float fall) {
        float a = fall * 1.45F, tx = (float) Math.sin(a), ty = -(float) Math.cos(a);
        line(x, G, x + tx * 15, G + ty * 15, 3, WOOD);
        for (int i = 0; i < 3; i++) disc(x + tx * (15 + i * 3) + (i - 1) * 3.4F * ty, G + ty * (15 + i * 3) + (i - 1) * 3.4F * tx, 5.4F - i * 0.7F, blend(0xFF3E7A40, 0xFF7AD46A, i * 0.3F));
    }

    void log(float x, float y) {
        box(x - 2.6F, y - 1.4F, 5.2F, 2.8F, WOOD);
        disc(x + 2.6F, y, 1.4F, 0xFFC79A66);
    }

    void ore(float x, float y, float s, int gem, float shine) {
        if (shine > 0) glow(x, y, 9 * s * shine, fade(gem, 0.7F));
        box(x - 4 * s, y - 4 * s, 8 * s, 8 * s, STONE);
        box(x - 4 * s, y - 4 * s, 8 * s, 0.9F, 0xFF8E889A);
        for (int i = 0; i < 4; i++) put(x + (i % 2 * 3.6F - 1.8F) * s, y + (i / 2 * 3.2F - 1.4F + i % 2 * 0.7F) * s, s, 1, () -> poly(gem, 0, -1.2F, 1.2F, 0, 0, 1.2F, -1.2F, 0));
    }

    void gem(float x, float y, float s, int color) {
        poly(color, x, y - 1.7F * s, x + 1.2F * s, y, x, y + 1.7F * s, x - 1.2F * s, y);
        poly(blend(color, 0xFFFFFFFF, 0.5F), x, y - 1.7F * s, x + 0.2F * s, y, x - 1.2F * s, y);
    }

    void chest(float x, float open, float shine) {
        if (shine > 0) glow(x, G - 4, 13 * shine, fade(GOLD, 0.7F));
        box(x - 5, G - 5, 10, 5, WOOD);
        box(x - 5, G - 5 - open * 2.4F, 10, 3, 0xFFA87A50);
        box(x - 1, G - 4.6F - open * 1.2F, 2, 2.2F, GOLD);
    }

    void house(float x) {
        box(x - 7, G - 9, 14, 9, 0xFF5A4636);
        poly(0xFF8A5A40, x - 9, G - 9, x, G - 17, x + 9, G - 9);
        box(x - 1.8F, G - 6, 3.6F, 6, 0xFF2A1E18);
        box(x + 3, G - 7, 2.6F, 2.6F, GOLD);
        box(x - 5.6F, G - 7, 2.6F, 2.6F, GOLD);
    }

    /** One of the small neighbours. */
    void folk(float x, float hop) {
        glow(x, G - 5 - hop, 6, fade(GOLD, 0.25F));
        box(x - 2.4F, G - 5 - hop, 4.8F, 4, 0xFFA8968A);
        box(x - 3, G - 10 - hop, 6, 5.4F, 0xFFC4B4A4);
        for (int i = -1; i < 2; i += 2) box(x + i * 1.4F - 0.5F, G - 8 - hop, 1, 1.5F, GOLD);
        box(x - 2, G - 1.2F - hop, 1.4F, 1.2F, 0xFF8A7A70);
        box(x + 0.6F, G - 1.2F - hop, 1.4F, 1.2F, 0xFF8A7A70);
    }

    /** Sick ground: violet growths. */
    void mud(float x, float w, float k) {
        if (k <= 0) return;
        int n = Math.max(2, Math.round(w / 3));
        put(0, 0, 1, k, () -> {
            box(x, G - 0.6F, w, 1.8F, 0xFF6A3FA8);
            for (int i = 0; i < n; i++) disc(x + (i + 0.5F) * w / n, G - 0.3F, 1 + rnd(i + (int) x) * 1.2F, 0xFF57348C);
        });
    }

    /** What a shadow sees. */
    void sight(float x, float dir, float far, int color) {
        int none = color & 0xFFFFFF;
        tri(x, G - 18, color, x + dir * far, G - 22, none, x + dir * far, G - 2, none);
    }

    void beam(float x, float w, float k, int color) {
        across(x - w, 0, w, G, color & 0xFFFFFF, fade(color, k));
        across(x, 0, w, G, fade(color, k), color & 0xFFFFFF);
        across(x - w * 0.3F, 0, w * 0.3F, G, 0xFFFFFF, fade(0xFFFFFFFF, k * 0.7F));
        across(x, 0, w * 0.3F, G, fade(0xFFFFFFFF, k * 0.7F), 0xFFFFFF);
    }

    void mark(float x, float y, String what, int color) {
        if (what.equals("!")) {
            poly(color, x - 0.9F, y - 3, x + 0.9F, y - 3, x + 0.5F, y + 1, x - 0.5F, y + 1);
            box(x - 0.6F, y + 1.8F, 1.2F, 1.2F, color);
        } else {
            arc(x, y - 1.4F, 1.6F, 1.6F, -0.25F, 0.45F, 0.9F, color);
            box(x - 0.45F, y + 0.2F, 0.9F, 1, color);
            box(x - 0.55F, y + 2, 1.1F, 1.1F, color);
        }
    }

    /** The loop begins and ends in the dark, so that the jump back is not seen. */
    void curtain() {
        float k = 1 - Math.min(clamp(u / 0.05F), clamp((1 - u) / 0.05F));
        if (k > 0) box(0, 0, W, H, fade(0xFF0D0A14, k));
    }
}
