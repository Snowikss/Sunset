package com.snowikss.fadedworld.client.act1;

/**
 * The living picture of the circle menu: only numbers and quads, no classes of the game, so that it can be looked at without the game
 * (tools/act1/circle). Its measure is a picture 1100 x 619 with the centre of the circle at 550, 292; x and y here count from that centre, z goes away from the eyes.
 * The clock `t` is the entrance: 0 = nothing, {@link #READY} = the hands may move, {@link #WHOLE} = all stands.
 */
public final class CirclePicture {
    public interface Pen {
        /** Four corners in turn, x y each, and the same four in the texture, 0..1. */
        void quad(int texture, float[] xy, float[] uv, int argb, boolean add);
    }

    public static final int TUNNEL = 0, PLATES = 1, THINGS = 2, RIM = 3, FLAG = 4, PLAQUE = 5, STONES = 6, GLOW = 7, DISC = 8;
    public static final String[] TEXTURES = {"tunnel", "plates", "things", "rim", "flag", "plaque", "stones", "glow", "disc"};
    public static final int H = 619, CY = 292;
    public static final float SHORT = 1.0F, READY = 2.15F, WHOLE = 2.7F, TOKEN = 47, ORBIT = 141;
    private static final int VIOLET = 0xA98AF0, LILAC = 0xD6C4FF, AMBER = 0xFFBE62, WHITE = 0xFFFFFF;
    /** x, y, width and height of each thing in the picture, and its size in the sheet. */
    private static final float[][] THING = {{491.4F, 103.9F, 119.1F, 97.4F, 181, 148}, {640.8F, 179.6F, 90.1F, 97.4F, 137, 148}, {631.6F, 307.2F, 105.9F, 113.2F, 161, 172},
            {482.2F, 375.7F, 134.2F, 113.2F, 204, 172}, {365.8F, 307.2F, 98, 109.9F, 149, 167}, {358.6F, 179.6F, 103.3F, 100, 157, 152}};
    private static final int[] TINT = {AMBER, LILAC, AMBER, VIOLET, AMBER, VIOLET};
    private static final String[] PALM = {".....#.....", "...#.#.#...", "...#.#.#...", "...#.#.#.#.", "...#.#.#.#.", "#..#.#.#.#.", "##.#######.", ".#########.", "..########.", "..#######..", "...#####..."};

    private final Pen pen;
    private final float[] q = new float[8], w = new float[8], a = new float[3], b = new float[3];
    /** What the screen tells: the half width of the window, where the mouse is, what lies under it, which sector is open, which are shut. */
    public float half = 550, mouseX, mouseY;
    public int over = -1, chosen = -1, shown = -1;
    public final boolean[] shut = new boolean[6];
    /** The tokens of the open sector: how many, how full the rim of each is (-1 = no measure), shut, can be pressed. */
    public int tokens;
    public final float[] part = new float[12];
    public final boolean[] barred = new boolean[12], press = new boolean[12];
    public float t, time, deep;
    /** How much of everything is seen; the hand already stands at its place; the half width the words below need, 0 = none. */
    public float all = 1;
    public boolean brief;
    public float words;
    private float plate;
    private float yaw, pitch, lookX, lookY, wave = 9, turn, spin;
    private final float[] glow = new float[6], lift = new float[12];
    private int waveX, waveY, waveTint;

    public CirclePicture(Pen pen) {
        this.pen = pen;
    }

    // ------------------------------------------------------------------ the clock

    public void step(float dt, float speed) {
        time += dt;
        t += dt * speed;
        float in = ramp(t, 0.5F, 2.4F), soft = Math.min(1, dt * 7);
        turn += dt * (0.035F + 2.6F * (1 - in) * ramp(t, 0.3F, 0.7F));
        spin += dt * (0.05F + 1.5F * (1 - in));
        lookX += (clamp(mouseX / 320, -1, 1) - lookX) * soft;
        lookY += (clamp(mouseY / 260, -1, 1) - lookY) * soft;
        yaw = (lookX * 0.16F + 0.02F * sin(time * 0.6F)) * in;
        pitch = (-lookY * 0.13F + 0.02F * sin(time * 0.47F + 1)) * in + (1 - ease(ramp(t, 0.8F, 2.2F))) * 0.75F;
        deep += ((chosen >= 0 ? 1 : 0) - deep) * Math.min(1, dt * 7);
        if (chosen < 0 && deep < 0.02F) {
            deep = 0;
            shown = -1;
        }
        wave += dt;
        plate += (words - plate) * Math.min(1, dt * 12);
        for (int i = 0; i < 6; i++) glow[i] += ((chosen < 0 && i == over ? 1 : 0) - glow[i]) * Math.min(1, dt * 9);
        for (int i = 0; i < lift.length; i++) lift[i] += ((chosen >= 0 && i == over ? 1 : 0) - lift[i]) * Math.min(1, dt * 11);
    }

    /** A ring of light runs from here. */
    public void beat(float x, float y, int rgb) {
        wave = 0;
        waveX = Math.round(x);
        waveY = Math.round(y);
        waveTint = rgb;
    }

    public void open(int sector) {
        chosen = sector;
        if (sector < 0) {
            beat(0, 0, VIOLET);
            return;
        }
        shown = sector;
        java.util.Arrays.fill(lift, 0);
        beat(cos(way(sector)) * 140, sin(way(sector)) * 140, TINT[sector]);
    }

    // ------------------------------------------------------------------ where things are

    public static float way(int sector) {
        return (float) Math.toRadians(-90 + 60 * sector);
    }

    public static float tokenWay(int i, int n) {
        return (float) (n == 2 ? Math.PI * i + Math.PI : -Math.PI / 2 + i * Math.PI * 2 / n);
    }

    /** The middle of a token and its scale on the flat picture. */
    public float[] token(int i) {
        float k = ease(clamp(deep * 1.5F - i * 0.07F, 0, 1)), an = tokenWay(i, tokens) - (1 - k) * 1.3F;
        float[] p = new float[3];
        put(cos(an) * ORBIT * k, sin(an) * ORBIT * k + 2.5F * sin(time * 1.3F + i * 1.9F) * k, -26 - 20 * lift[i], p);
        p[2] *= (0.3F + 0.7F * k) * (1 + 0.07F * lift[i]);
        return p;
    }

    /** What is seen on the flat picture at x, y, z of the circle that leans after the mouse. */
    private void put(float x, float y, float z, float[] out) {
        float r2 = (x * x + y * y) / 52900;
        z += 16 * Math.min(2, r2) - 8; // the circle is a shallow dome, not a sheet
        float cy = cos(yaw), sy = sin(yaw), cp = cos(pitch), sp = sin(pitch);
        float x1 = x * cy + z * sy, z1 = z * cy - x * sy, y1 = y * cp - z1 * sp, z2 = z1 * cp + y * sp, k = 900 / Math.max(120, 900 + z2);
        out[0] = x1 * k;
        out[1] = y1 * k;
        out[2] = k;
    }

    // ------------------------------------------------------------------ the picture

    /** All that lies under the words and the tokens' signs. */
    public void draw() {
        float world = ease(ramp(t, 0.05F, 0.9F)), full = ramp(t, 0.35F, 1.3F), wide = Math.max(1, half / 560);
        flat(-half - 5, -CY - 5, half + 5, H - CY + 5, 0x07050D, 0.97F * world);
        tunnel(wide, full);
        flight(wide, full);
        glowAt(0, 0, 420, 0x5B3FA8, 0.34F * full * (0.85F + 0.15F * sin(time * 0.9F)), true);
        rim();
        plates();
        hub();
        for (int i = 0; i < 6; i++) thing(i);
        if (deep > 0.01F) discs();
        flags();
        wave();
        hand();
        plaque();
        stones(wide);
        near(wide, full);
    }

    /** What flies over everything. */
    public void over() {
        if (deep > 0.3F) for (int i = 0; i < tokens; i++) if (lift[i] > 0.03F) {
            float[] p = token(i);
            fountain(p[0], p[1], TOKEN * p[2], press[i] ? AMBER : LILAC, lift[i], 20, i);
        }
    }

    /** Two tunnels one in another come closer without an end; the one that has come too near melts. */
    private void tunnel(float wide, float k) {
        for (int i = 0; i < 2; i++) {
            float life = frac(turn * 0.42F + i * 0.5F), size = 640 * wide * (0.92F + 0.75F * life) * (1.5F - 0.5F * ease(k)), an = turn + i * 0.9F;
            float weight = 0.5F - 0.5F * cos(life * 6.2832F);
            sprite(TUNNEL, -lookX * 26, -lookY * 18, size, size, an, 0xBFB4D6, k * (i == 0 ? 1 : 1) * weight, false);
        }
    }

    /** Dust that flies out of the depth past the eyes, in short strokes. */
    private void flight(float wide, float k) {
        float rush = 1 + 7 * (1 - ramp(t, 0.9F, 2.3F));
        for (int i = 0; i < 150; i++) {
            float own = frac(i * 0.7548F), life = frac(turn * (0.9F + own) * 1.3F + i * 0.618F), z = 1 - life, an = i * 1.7321F + turn * 0.7F;
            float r0 = (60 + 90 * frac(i * 0.37F)) / (z + 0.12F), r1 = (60 + 90 * frac(i * 0.37F)) / (z + 0.12F + 0.022F * rush), fade = k * Math.min(1, life * 3) * Math.min(1, z * 6);
            float ox = -lookX * 26 * z, oy = -lookY * 18 * z;
            if (r0 > 760 * wide) continue;
            stroke(cos(an) * r1 + ox, sin(an) * r1 + oy, cos(an) * r0 + ox, sin(an) * r0 + oy, 1.6F + 3.4F * life, i % 4 == 0 ? AMBER : i % 3 == 0 ? WHITE : VIOLET, fade, 0.06F);
        }
    }

    /** The broken ring: two bands that go round against each other. */
    private void rim() {
        float k = ease(ramp(t, 1.1F, 2.1F)), back = 1 + 0.5F * (1 - k) + 0.10F * deep;
        if (k <= 0) return;
        band(240 * back, 275 * back, 18 + 50 * (1 - k), 0.43F, 0.86F, spin, k, 0xFFFFFF, false);
        band(226 * back, 240 * back, 10, 0.02F, 0.24F, -spin * 1.6F, k, 0xFFFFFF, false);
        for (int i = 0; i < 44; i++) {
            float own = frac(i * 0.4711F), dir = i % 2 == 0 ? 1 : -1, an = i * 2.39996F + time * dir * (0.10F + 0.16F * own), r = (232 + 40 * own + 5 * sin(time * 1.3F + i * 2)) * back, bright = k * (0.5F + 0.5F * sin(time * (1.2F + own) + i));
            put(cos(an) * r, sin(an) * r, -12 - 22 * own, a);
            put(cos(an - dir * 0.09F) * r, sin(an - dir * 0.09F) * r, -12 - 22 * own, b);
            stroke(b[0], b[1], a[0], a[1], 4, i % 3 == 0 ? AMBER : LILAC, bright, 0.06F);
            spot(a[0], a[1], 9, i % 3 == 0 ? AMBER : LILAC, bright);
        }
    }

    private void band(float r0, float r1, float z, float v0, float v1, float an, float k, int rgb, boolean add) {
        int n = 72;
        for (int i = 0; i < n; i++) {
            float a0 = an + i * 6.28319F / n, a1 = an + (i + 1) * 6.28319F / n, u0 = (float) i / n, u1 = (float) (i + 1) / n;
            corner(0, cos(a0) * r0, sin(a0) * r0, z, u0, v0);
            corner(1, cos(a1) * r0, sin(a1) * r0, z, u1, v0);
            corner(2, cos(a1) * r1, sin(a1) * r1, z, u1, v1);
            corner(3, cos(a0) * r1, sin(a0) * r1, z, u0, v1);
            pen.quad(RIM, q, w, tone(rgb, k), add);
        }
    }

    /** When this plate flies to its place. */
    private float landed(int i) {
        return ramp(t, 1.0F + 0.11F * i, 1.55F + 0.11F * i);
    }

    private void plates() {
        if (deep > 0.01F) {
            put(0, 0, 30, a);
            sprite(DISC, a[0], a[1], 226, 226, 0, 0x0A0713, deep * 0.80F, false);
        }
        for (int i = 0; i < 6; i++) {
            float in = landed(i), k = bounce(in);
            if (in <= 0) continue;
            float fade = Math.min(1, in * 2.5F) * (1 - 0.72F * deep), out = 190 * (1 - k) + 5 * glow[i] + 26 * deep, z = -340 * (1 - k) - 16 * glow[i] + 70 * deep, twist = 0.55F * (1 - k);
            int light = mix(0xEAE4F8, 0xFFFFFF, glow[i]);
            sector(i, 57, 227, out, z, twist, light, fade, false);
            float flash = in < 1 ? 0 : Math.max(0, 1 - (t - 1.55F - 0.11F * i) * 2.2F), lit = glow[i] * (0.55F + 0.1F * sin(time * 3)) + flash * 0.9F;
            if (lit > 0.01F) sector(i, 57, 227, out, z, twist, mix(TINT[i], WHITE, 0.25F), lit * (1 - deep), true);
            float an = way(i);
            put(cos(an) * (142 + out), sin(an) * (142 + out), z, a);
            if (glow[i] > 0.01F) spot(a[0], a[1], 128, TINT[i], glow[i] * 0.42F * (1 - deep));
            // the lights where the plates meet
            float seam = an + 0.5236F, beat = 0.55F + 0.45F * sin(time * 1.7F - i * 1.05F);
            put(cos(seam) * 217, sin(seam) * 217, -6, a);
            spot(a[0], a[1], 15 + 6 * beat, AMBER, ramp(t, 1.9F, 2.4F) * beat * (1 - 0.6F * deep));
        }
        // light follows the mouse over the stone
        float r = (float) Math.hypot(mouseX, mouseY);
        if (r < 250) spot(mouseX, mouseY, 105, 0x9C7FE0, 0.28F * ramp(t, 1.9F, 2.5F) * clamp((250 - r) / 40, 0, 1));
        // a gleam goes round once all stand
        float gleam = ramp(t, 1.95F, 2.75F);
        if (gleam > 0 && gleam < 1) for (int i = 0; i < 26; i++) {
            float an = -1.5708F + gleam * 6.2832F - i * 0.03F, f = (1 - i / 26F) * sin(gleam * 3.1416F);
            put(cos(an) * 222, sin(an) * 222, -8, a);
            spot(a[0], a[1], 26 - i * 0.7F, i < 5 ? WHITE : LILAC, f * 0.7F);
        }
    }

    private void sector(int i, float r0, float r1, float out, float z, float twist, int rgb, float k, boolean add) {
        float mid = way(i), dx = cos(mid) * out, dy = sin(mid) * out;
        int n = 5, m = 4;
        for (int c = 0; c < n; c++) for (int d = 0; d < m; d++) {
            for (int e = 0; e < 4; e++) {
                float an = mid + (-30 + 60F * (c + (e == 1 || e == 2 ? 1 : 0)) / n) * 0.0174533F, r = r0 + (r1 - r0) * (d + (e >= 2 ? 1 : 0)) / m;
                if (e >= 2 && d == m - 1) r *= 1.0035F;
                corner(e, cos(an + twist) * r + dx, sin(an + twist) * r + dy, z, (cos(an) * r + 230.2F) / 460.5F, (sin(an) * r + 230) / 460F);
            }
            pen.quad(PLATES, q, w, tone(rgb, k), add);
        }
    }

    /** The middle: arcs that turn, a slow light; inside a sector its own thing hangs here. */
    private void hub() {
        float k = ramp(t, 0.8F, 1.3F);
        if (k <= 0) return;
        put(0, 0, 0, a);
        sprite(DISC, a[0], a[1], 58 * ease(k), 58 * ease(k), 0, 0x0B0714, k, false);
        spot(a[0], a[1], 92, VIOLET, k * (0.3F + 0.12F * sin(time * 1.4F)));
        for (int ring = 0; ring < 3; ring++) {
            float r = 52 - ring * 9, dir = ring % 2 == 0 ? 1 : -1, from = time * dir * (0.5F + 0.25F * ring) + ring * 2;
            int pieces = 3 - ring % 2;
            for (int p = 0; p < pieces; p++) for (int i = 0; i < 14; i++) {
                float a0 = from + p * 6.2832F / pieces + i * 0.095F, a1 = a0 + 0.085F, f = i / 13F;
                put(cos(a0) * r, sin(a0) * r, 6 + ring * 9, a);
                put(cos(a1) * r, sin(a1) * r, 6 + ring * 9, b);
                stroke(a[0], a[1], b[0], b[1], 2.1F, mix(VIOLET, LILAC, f), k * (dir > 0 ? f : 1 - f) * 0.85F);
            }
            put(cos(from + 1.3F) * r, sin(from + 1.3F) * r, 6 + ring * 9, a);
            spot(a[0], a[1], 10, WHITE, k * 0.8F);
        }
        float free = k * (1 - deep);
        for (int i = 0; i < 9; i++) { // sparks fall into the middle
            float life = frac(time * 0.35F + i * 0.618F), an = i * 2.4F + life * 3, r = 44 * (1 - life);
            spot(cos(an) * r, sin(an) * r, 6, i % 3 == 0 ? AMBER : LILAC, free * sin(life * 3.1416F));
        }
    }

    private void thing(int i) {
        float in = ramp(t, 1.55F + 0.09F * i, 2.05F + 0.09F * i), pop = bounce(in);
        if (in <= 0) return;
        boolean own = i == shown;
        if (!own && deep > 0.97F) return;
        float[] s = THING[i];
        float g = glow[i], x0 = s[0] + s[2] / 2 - 550, y0 = s[1] + s[3] / 2 - CY, fade = Math.min(1, in * 3) * (own ? 1 : 1 - deep), d = own ? deep : 0;
        float hop = i == 5 ? Math.abs(sin(time * 5)) * 7 * g : 0, x = x0 * (1 - d), y = (y0 + 2 * sin(time * 1.1F + i * 1.3F)) * (1 - d) - hop, z = (-24 - 34 * g - 80 * (1 - pop)) * (1 - d) - 20 * d;
        float size = (0.35F + 0.65F * pop) * (1 + 0.09F * g) * (1 - 0.3F * d), tilt = i == 1 ? 0.05F * sin(time * 1.2F) * (1 + g) : i == 5 ? 0.06F * sin(time * 5) * g : 0;
        float squash = i == 4 && blink() > 0 ? 1 - 0.55F * blink() : 1;
        boolean bar = shut[i];
        put(x, y, z, a);
        float cx = a[0], cy = a[1], k = a[2] * size;
        float u = i % 3 * 204 / 612F, v = i / 3 * 172 / 344F;
        if (!bar) spot(cx, cy, 74 * k, TINT[i], fade * (0.10F + 0.20F * g));
        turned(THINGS, cx, cy, s[2] / 2 * k, s[3] / 2 * k * squash, tilt, u, v, u + s[4] / 612, v + s[5] / 344, bar ? 0x4A4060 : 0xFFFFFF, fade, false);
        if (g > 0.02F && !bar) turned(THINGS, cx, cy, s[2] / 2 * k, s[3] / 2 * k * squash, tilt, u, v, u + s[4] / 612, v + s[5] / 344, TINT[i], fade * g * 0.30F, true);
        if (bar) {
            padlock(cx, cy, 1.15F * k, mix(0xA99BC4, AMBER, g), fade, g);
            return;
        }
        life(i, cx, cy, k, fade, g);
        if (g > 0.02F && d < 0.1F) fountain(cx, cy + 20 * k, 36, TINT[i], g, 16, i);
    }

    private float blink() {
        float p = frac(time / 4.3F) * 4.3F;
        return p < 0.24F ? sin(p / 0.24F * 3.1416F) : 0;
    }

    /** What each thing does by itself. */
    private void life(int i, float x, float y, float k, float f, float g) {
        float flick = 0.75F + 0.15F * sin(time * 7.3F) * sin(time * 3.1F) + 0.1F * sin(time * 1.7F);
        switch (i) {
            case 0 -> { // the window burns, the chimney smokes
                spot(x - 7 * k, y + 15 * k, 26 * k, AMBER, f * flick * (0.65F + 0.35F * g));
                for (int n = 0; n < 8; n++) {
                    float life = frac(time * 0.22F + n / 8F);
                    sprite(GLOW, x + (25 + 9 * sin(life * 4 + n)) * k, y + (-46 - 44 * life) * k, (5 + 13 * life) * k, (5 + 13 * life) * k, 0, 0xB9A9DC, f * 0.34F * sin(life * 3.1416F), false);
                }
            }
            case 1 -> { // somebody looks out of the mask
                float look = 0.35F + 0.65F * g, sx = lookX * 2.2F, sy = lookY * 1.4F;
                for (int e = -1; e <= 1; e += 2) spot(x + (1 + e * 11 + sx) * k, y + (-18 + sy) * k, 9 * k, LILAC, f * look * (blink() > 0.3F ? 0.1F : 1));
            }
            case 2 -> { // light lies out of the open door
                spot(x + 7 * k, y + 22 * k, 34 * k, AMBER, f * flick * (0.5F + 0.4F * g));
                for (int n = 0; n < 7; n++) {
                    float life = frac(time * 0.3F + n * 0.618F);
                    spot(x + (6 - 44 * life + 6 * sin(time + n)) * k, y + (18 + 16 * life - 22 * life * frac(n * 0.37F)) * k, 5 * k, AMBER, f * sin(life * 3.1416F) * (0.5F + 0.5F * g));
                }
            }
            case 3 -> { // the lights on the branches, the leaves that fall
                float[][] lamp = {{-46, 23}, {-22, 18}, {33, 9}, {47, 21}};
                for (int n = 0; n < 4; n++) spot(x + lamp[n][0] * k, y + lamp[n][1] * k, (15 + 3 * sin(time * 2 + n * 2)) * k, AMBER, f * (0.55F + 0.35F * sin(time * 2.1F + n * 1.7F) + 0.2F * g));
                for (int n = 0; n < 10; n++) {
                    float life = frac(time * 0.16F + n * 0.618F), px = (-55 + 110 * frac(n * 0.37F) + 12 * sin(life * 6 + n)) * k, size = 1.7F * k;
                    turned(DISC, x + px, y + (-22 + 76 * life) * k, size, size, time * 2 + n, 0.4F, 0.4F, 0.6F, 0.6F, n % 3 == 0 ? 0xD9A4F0 : 0x9A6FD6, f * Math.min(1, 4 * sin(life * 3.1416F)), false);
                }
            }
            case 4 -> { // the eye follows the hand, its rays go round one after another
                float dx = clamp(mouseX - x, -60, 60) / 60 * 5, dy = clamp(mouseY - y, -60, 60) / 60 * 2;
                spot(x + (2 + dx) * k, y + (-1 + dy) * k, (22 + 5 * g) * k, AMBER, f * flick * (1 - blink()));
                for (int n = 0; n < 10; n++) {
                    float an = n * 0.62832F - 1.5708F, lit = Math.max(0, sin(time * 2.4F - n * 0.62832F));
                    spot(x + cos(an) * 42 * k, y + sin(an) * 42 * k, 11 * k, AMBER, f * lit * (0.35F + 0.65F * g));
                }
            }
            default -> { // something shines in the bag
                spot(x + 8 * k, y - 38 * k, 22 * k, VIOLET, f * (0.3F + 0.15F * sin(time * 1.9F) + 0.5F * g));
                for (int n = 0; n < 7; n++) {
                    float life = frac(time * 0.28F + n * 0.618F);
                    spot(x + (8 + 16 * sin(n * 2.4F) * life) * k, y + (-38 - 30 * life) * k, 5 * k, n % 2 == 0 ? AMBER : LILAC, f * (1 - life) * (0.35F + 0.65F * g));
                }
            }
        }
    }

    private void padlock(float x, float y, float k, int rgb, float f, float g) {
        float shake = g * 1.6F * sin(time * 22) * Math.max(0, sin(time * 2.6F));
        x += shake * k;
        spot(x, y, 34 * k, VIOLET, f * 0.25F);
        int dark = mix(0, rgb, 0.45F);
        flat(x - 9 * k, y - 19 * k, x + 9 * k, y - 15 * k, rgb, f);
        flat(x - 12 * k, y - 16 * k, x - 8 * k, y - 2 * k, rgb, f);
        flat(x + 8 * k, y - 16 * k, x + 12 * k, y - 2 * k, dark, f);
        flat(x - 16 * k, y - 3 * k, x + 16 * k, y + 18 * k, dark, f);
        flat(x - 16 * k, y - 3 * k, x + 13 * k, y + 15 * k, rgb, f);
        flat(x - 3 * k, y + 2 * k, x + 3 * k, y + 7 * k, 0x140D22, f);
        flat(x - 1.2F * k, y + 6 * k, x + 1.2F * k, y + 12 * k, 0x140D22, f);
    }

    /** The tokens of an open sector: stones with a turning rim of their own. */
    private void discs() {
        for (int i = 0; i < tokens; i++) {
            float[] p = token(i);
            float k = p[2], x = p[0], y = p[1], f = clamp(deep * 1.6F - i * 0.07F, 0, 1), g = lift[i];
            put(0, 0, 0, a);
            for (int n = 0; n < 12; n++) { // a thread of light ties it to the middle
                float l = (n + frac(time * 0.5F)) / 12;
                spot(a[0] + (x - a[0]) * l, a[1] + (y - a[1]) * l, 5, press[i] ? AMBER : VIOLET, f * (0.25F + 0.5F * g) * sin(l * 3.1416F));
            }
            int tint = barred[i] ? 0x5A4C78 : press[i] ? AMBER : VIOLET;
            spot(x, y, (TOKEN + 34) * k, tint, f * (0.22F + 0.35F * g));
            sprite(DISC, x + 3 * k, y + 5 * k, (TOKEN + 3) * k, (TOKEN + 3) * k, 0, 0x04020A, f * 0.6F, false);
            sprite(DISC, x, y, TOKEN * k, TOKEN * k, 0, 0x100A1C, f, false);
            sprite(DISC, x, y, (TOKEN - 9) * k, (TOKEN - 9) * k, 0, mix(0x1A1228, 0x33244F, g), f, false);
            spot(x, y - 6 * k, (TOKEN - 6) * k, tint, f * (0.18F + 0.25F * g));
            ringOf(x, y, (TOKEN - 11) * k, (TOKEN + 2) * k, time * (i % 2 == 0 ? 0.12F : -0.12F) * (1 + 3 * g), barred[i] ? 0x6E6484 : mix(0xCFC4E4, WHITE, g), f);
            if (part[i] >= 0) for (int n = 0; n < 60; n++) {
                boolean on = n < part[i] * 60;
                float a0 = -1.5708F + n * 0.10472F, r = (TOKEN - 13) * k;
                stroke(x + cos(a0) * r, y + sin(a0) * r, x + cos(a0 + 0.11F) * r, y + sin(a0 + 0.11F) * r, (on ? 2.6F : 1.3F) * k, on ? AMBER : 0x5A4C78, f * (on ? 1 : 0.5F));
            }
        }
    }

    private void ringOf(float x, float y, float r0, float r1, float an, int rgb, float k) {
        int n = 30;
        for (int i = 0; i < n; i++) {
            float a0 = an + i * 6.28319F / n, a1 = an + (i + 1) * 6.28319F / n, u0 = (i % 10) / 10F * 0.25F, u1 = (i % 10 + 1) / 10F * 0.25F;
            set(x + cos(a0) * r0, y + sin(a0) * r0, x + cos(a1) * r0, y + sin(a1) * r0, x + cos(a1) * r1, y + sin(a1) * r1, x + cos(a0) * r1, y + sin(a0) * r1, u0, 0.43F, u1, 0.43F, u1, 0.86F, u0, 0.86F);
            pen.quad(RIM, q, w, tone(rgb, k), false);
        }
    }

    /** Two banners; the wind goes down along them. */
    private void flags() {
        for (int side = -1; side <= 1; side += 2) {
            float k = ease(ramp(t, 1.9F, 2.5F));
            if (k <= 0) return;
            int n = 14;
            float x0 = side * 306, y0 = -122, hw = 27.5F, h = 124 * k;
            for (int i = 0; i < n; i++) {
                for (int e = 0; e < 4; e++) {
                    float v = (i + (e >= 2 ? 1 : 0)) / (float) n, u = e == 1 || e == 2 ? 1 : 0, loose = Math.max(0, v - 0.12F);
                    float wind = sin(time * 1.9F - v * 5 + side) * 9 * loose + sin(time * 0.7F) * 4 * loose;
                    corner(e, x0 + (u * 2 - 1) * hw * (1 - 0.06F * sin(time * 1.9F - v * 5) * loose) + wind, y0 + h * v, -30 + wind, side < 0 ? u : 1 - u, v);
                }
                float shade = 0.86F + 0.14F * sin(time * 1.9F - i * 5F / n + side + 1);
                pen.quad(FLAG, q, w, tone(mix(0, 0xFFFFFF, shade), k), false);
                pen.quad(FLAG, q, w, tone(0xB08CFF, k * (0.30F + 0.25F * (shade - 0.72F) / 0.28F)), true);
            }
            put(x0 + sin(time * 1.9F - 5 + side) * 8, y0 + h * 0.98F, -36, a);
            spot(a[0], a[1], 16, AMBER, k * (0.5F + 0.2F * sin(time * 2.2F + side)));
        }
    }

    private void wave() {
        float[][] w3 = {{brief ? 1 : (t - 0.62F) / 0.9F, 0, 0}, {wave / 0.55F, waveX, waveY}};
        for (int n = 0; n < 2; n++) {
            float p = w3[n][0];
            if (p <= 0 || p >= 1) continue;
            float r = (n == 0 ? 680 : 250) * ease(p), f = (1 - p) * (1 - p) * (n == 0 ? 0.9F : 0.6F), thick = (n == 0 ? 46 : 20) * (1 - p) + 5;
            int rgb = n == 0 ? LILAC : waveTint, parts = 64;
            for (int i = 0; i < parts; i++) {
                float a0 = i * 6.28319F / parts, a1 = (i + 1) * 6.28319F / parts;
                for (int half = 0; half < 2; half++) {
                    float r1 = r + (half == 0 ? -thick : thick), ox = w3[n][1], oy = w3[n][2];
                    set(ox + cos(a0) * r, oy + sin(a0) * r, ox + cos(a1) * r, oy + sin(a1) * r, ox + cos(a1) * r1, oy + sin(a1) * r1, ox + cos(a0) * r1, oy + sin(a0) * r1, 0.62F, 0.5F, 0.62F, 0.5F, 1, 0.5F, 1, 0.5F);
                    pen.quad(GLOW, q, this.w, tone(rgb, f), true);
                }
            }
        }
        float flash = ramp(t, 0.55F, 0.66F) * (1 - ramp(t, 0.66F, 1.1F));
        if (flash > 0 && !brief) glowAt(0, 0, 560, LILAC, flash * 0.9F, true);
    }

    /** The palm is laid of stones; the sign in it wakes, strikes, and the hand goes up to its place above the circle. */
    private void hand() {
        float come = ramp(t, 0.02F, 0.42F), up = brief ? 1 : smooth(ramp(t, 0.85F, 1.6F)), cell = lerp(up, 27, 4), x0 = lerp(up, 0, 0), y0 = lerp(up, 12, -254), push = sin(ramp(t, 0.5F, 0.8F) * 3.1416F);
        if (come <= 0) return;
        cell *= 1 + 0.16F * push;
        put(x0, y0, -30 * up, a);
        float ox = a[0], oy = a[1];
        cell *= a[2];
        spot(ox, oy, cell * 11, VIOLET, 0.5F * come * (0.8F + 0.2F * sin(time * 2)));
        float deepX = (-0.16F - 0.10F * lookX) * cell, deepY = (0.24F - 0.08F * lookY) * cell;
        for (int pass = 0; pass < 2; pass++) for (int r = 0; r < PALM.length; r++) for (int c = 0; c < 11; c++) {
            if (PALM[r].charAt(c) != '#') continue;
            float own = frac((r * 11 + c) * 0.618F), k = ease(clamp(come * 1.7F - own * 0.7F, 0, 1));
            if (k <= 0) continue;
            float far = (1 - k) * 14, an = own * 6.28F + (1 - k) * 2, bend = r < 6 ? sin(time * 1.5F + c * 0.8F) * 0.10F * (6 - r) / 6 : 0;
            float x = ox + (c - 5 + bend) * cell + cos(an) * far * cell, y = oy + (r - 6) * cell + sin(an) * far * cell, hs = cell * 0.5F;
            int base = mix(0x7A5FB4, 0xB49CE6, 0.25F + 0.5F * own + 0.25F * (1 - r / 11F));
            if (pass == 0) flat(x - hs + deepX, y - hs + deepY, x + hs + deepX, y + hs + deepY, mix(0, base, 0.33F), k);
            else {
                flat(x - hs, y - hs, x + hs, y + hs, mix(0, base, 0.82F), k);
                flat(x - hs, y - hs, x + hs * 0.86F, y + hs * 0.80F, base, k);
                flat(x - hs, y - hs, x + hs * 0.86F, y - hs * 0.78F, mix(base, WHITE, 0.30F), k);
            }
        }
        // the sign
        float lit = ramp(t, 0.30F, 0.60F) * (0.8F + 0.2F * sin(time * 2.4F)), sx = ox + 0.3F * cell, sy = oy + 1.7F * cell, c = cell * 0.36F;
        int[][] sign = {{0, -2}, {0, -1}, {0, 0}, {0, 1}, {0, 2}, {-2, 0}, {-1, 0}, {1, 0}, {2, 0}};
        for (int[] s : sign) flat(sx + (s[0] - 0.5F) * c, sy + (s[1] - 0.5F) * c, sx + (s[0] + 0.5F) * c, sy + (s[1] + 0.5F) * c, mix(0x3A2A5E, 0xFFE3A8, lit), come * clamp(t * 4 - 1, 0, 1));
        spot(sx, sy, cell * (2.6F + 4 * push), 0xFFA840, lit * (0.55F + 0.45F * push));
        // light is drawn into the sign before it strikes
        float draw = ramp(t, 0.12F, 0.3F) * (1 - ramp(t, 0.55F, 0.65F));
        if (draw > 0) for (int i = 0; i < 70; i++) {
            float life = frac(t * 1.9F + i * 0.618F), r = (1 - life) * (1 - life) * (260 + 160 * frac(i * 0.37F)), an = i * 1.7321F + life * 2.4F;
            stroke(sx + cos(an) * (r + 34), sy + sin(an) * (r + 34), sx + cos(an) * r, sy + sin(an) * r, 2.6F, i % 3 == 0 ? LILAC : AMBER, draw * life * 1.4F, 0.06F);
        }
    }

    private void plaque() {
        float k = ease(ramp(t, 1.8F, 2.4F));
        if (k <= 0) return;
        float x = -lookX * 4, y = plaqueY() + 60 * (1 - k), h = 53, e = 92, in = Math.max(4, plate - 4), c = 11;
        float[][] piece = {{-in - e, -in, 0, 140}, {-in, -c, 140, 280}, {-c, c, 280, 313}, {c, in, 313, 452}, {in, in + e, 452, 592}};
        for (float[] n : piece) {
            set(x + n[0], y - h, x + n[1], y - h, x + n[1], y + h, x + n[0], y + h, n[2] / 592, 0, n[3] / 592, 0, n[3] / 592, 1, n[2] / 592, 1);
            pen.quad(PLAQUE, q, w, tone(WHITE, k), false);
        }
        for (int s = -1; s <= 1; s += 2) spot(x + s * (in + 8), y + 2, 13, LILAC, k * (0.45F + 0.3F * sin(time * 1.8F + s)));
    }

    /** The middle of the plate with the words. */
    public float plaqueY() {
        return 264 - lookY * 3;
    }

    public float plaqueX() {
        return -lookX * 4;
    }

    /** From 0 to 1 as the plate has grown to the width of its words. */
    public float wordsSeen() {
        return words < 1 ? 0 : clamp(1 - Math.abs(words - plate) / 40, 0, 1);
    }

    /** The stones at the lower corners stand nearer to the eyes than the circle. */
    private void stones(float wide) {
        float k = ease(ramp(t, 1.5F, 2.3F));
        if (k <= 0) return;
        float h = 234.2F, y0 = H - CY - h + 8 + 90 * (1 - k) - lookY * 12;
        for (int side = -1; side <= 1; side += 2) {
            float out = side * (half + 6) - lookX * 20, in = out - side * 290, u0 = side < 0 ? 0 : 1, u1 = side < 0 ? 290 / 1100F : 1 - 290 / 1100F;
            set(out, y0, in, y0, in, y0 + h, out, y0 + h, u0, 0, u1, 0, u1, 1, u0, 1);
            pen.quad(STONES, q, w, tone(0xE6DEF4, k), false);
            float cx = out - side * 62, cy = y0 + 60;
            spot(cx, cy, 80, 0xC06CF0, k * (0.20F + 0.07F * sin(time * 1.2F + side)));
            for (int i = 0; i < 12; i++) { // the flowers give their light away
                float life = frac(time * 0.11F + i * 0.618F);
                spot(out - side * (20 + 130 * frac(i * 0.37F) + 20 * sin(life * 5 + i)), y0 + 110 - 190 * life, 7, i % 3 == 0 ? 0xFFB3F0 : 0xC98CFF, k * sin(life * 3.1416F) * 0.9F);
            }
        }
    }

    /** Large soft dust right before the eyes, and the dark at the edges. */
    private void near(float wide, float k) {
        for (int i = 0; i < 16; i++) {
            float own = frac(i * 0.618F), life = frac(time * 0.035F * (0.6F + own) + own), x = (frac(i * 0.7548F + life * 0.15F) * 2 - 1) * half * 1.1F - lookX * (30 + 40 * own), y = H - CY + 40 - life * (H + 80) - lookY * 30 * own;
            glowAt(x, y, 14 + 26 * own, i % 3 == 0 ? AMBER : VIOLET, k * 0.20F * sin(life * 3.1416F), false);
        }
    }

    private void fountain(float x, float y, float from, int rgb, float k, int n, int seed) {
        for (int i = 0; i < n; i++) {
            float life = frac(time * (0.5F + 0.4F * frac(i * 0.37F)) + i * 0.618F), an = i * 1.7321F + seed, r = from + 34 * life;
            spot(x + cos(an) * r, y + sin(an) * r - 16 * life, 3 + 5 * (1 - life), i % 3 == 0 ? 0xFFF0D0 : rgb, k * sin(life * 3.1416F));
        }
    }

    // ------------------------------------------------------------------ strokes

    private void corner(int n, float x, float y, float z, float u, float v) {
        put(x, y, z, a);
        q[n * 2] = a[0];
        q[n * 2 + 1] = a[1];
        w[n * 2] = u;
        w[n * 2 + 1] = v;
    }

    private void set(float... n) {
        System.arraycopy(n, 0, q, 0, 8);
        System.arraycopy(n, 8, w, 0, 8);
    }

    private void spot(float x, float y, float r, int rgb, float k) {
        if (k > 0.015F) turned(GLOW, x, y, r, r, 0, 0, 0, 1, 1, rgb, k, true);
    }

    /** Only the soft part of the glow, without its bright heart. */
    private void glowAt(float x, float y, float r, int rgb, float k, boolean whole) {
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

    private void sprite(int tex, float x, float y, float hw, float hh, float an, int rgb, float k, boolean add) {
        turned(tex, x, y, hw, hh, an, 0, 0, 1, 1, rgb, k, add);
    }

    private void turned(int tex, float x, float y, float hw, float hh, float an, float u0, float v0, float u1, float v1, int rgb, float k, boolean add) {
        if (k <= 0.004F) return;
        float c = an == 0 ? 1 : cos(an), s = an == 0 ? 0 : sin(an);
        set(x - hw * c + hh * s, y - hw * s - hh * c, x + hw * c + hh * s, y + hw * s - hh * c, x + hw * c - hh * s, y + hw * s + hh * c, x - hw * c - hh * s, y - hw * s + hh * c, u0, v0, u1, v0, u1, v1, u0, v1);
        pen.quad(tex, q, w, tone(rgb, k), add);
    }

    private void flat(float x0, float y0, float x1, float y1, int rgb, float k) {
        if (k <= 0.004F) return;
        set(x0, y0, x1, y0, x1, y1, x0, y1, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F);
        pen.quad(DISC, q, w, tone(rgb, k), false);
    }

    /** A thin soft line of light. */
    private void stroke(float x0, float y0, float x1, float y1, float r, int rgb, float k) {
        stroke(x0, y0, x1, y1, r, rgb, k, 0.5F);
    }

    /** With an end below 0.5 it grows thin towards both ends. */
    private void stroke(float x0, float y0, float x1, float y1, float r, int rgb, float k, float end) {
        if (k <= 0.015F) return;
        float dx = x1 - x0, dy = y1 - y0, l = (float) Math.hypot(dx, dy);
        if (l < 0.01F) return;
        float nx = -dy / l * r, ny = dx / l * r;
        set(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, end, 0.22F, 1 - end, 0.22F, 1 - end, 0.78F, end, 0.78F);
        pen.quad(GLOW, q, w, tone(rgb, k), true);
    }

    // ------------------------------------------------------------------ numbers

    private int tone(int rgb, float k) {
        return Math.round(clamp(k, 0, 1) * all * 255) << 24 | rgb & 0xFFFFFF;
    }

    private static int mix(int a, int b, float k) {
        k = clamp(k, 0, 1);
        int r = Math.round(lerp(k, a >> 16 & 255, b >> 16 & 255)), g = Math.round(lerp(k, a >> 8 & 255, b >> 8 & 255)), c = Math.round(lerp(k, a & 255, b & 255));
        return r << 16 | g << 8 | c;
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private static float clamp(float v, float a, float b) {
        return v < a ? a : Math.min(v, b);
    }

    private static float lerp(float k, float a, float b) {
        return a + (b - a) * k;
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    private static float ramp(float v, float a, float b) {
        return clamp((v - a) / (b - a), 0, 1);
    }

    private static float ease(float k) {
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    private static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    /** Comes a little too far and returns. */
    private static float bounce(float k) {
        float p = k - 1;
        return k <= 0 ? 0 : 1 + 2.4F * p * p * p + 1.4F * p * p;
    }
}
