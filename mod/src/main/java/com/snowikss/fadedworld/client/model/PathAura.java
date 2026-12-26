package com.snowikss.fadedworld.client.model;

/**
 * The quiet glow around a Keeper that comes with the clothes of the first path. Everything stays low or behind the back,
 * so that it is not in the way of the eyes. Blocks, the feet at 0, the face to -z, y up.
 */
public final class PathAura {
    private static final float TAU = 6.2831853F;

    /**
     * path: the order of Rays.Branch. right, up: where the camera has its right and its top, in the space of the body.
     * strength 0..1 fades everything.
     */
    public static void draw(CoreShape.Sink out, int path, float time, float[] right, float[] up, float strength) {
        if (strength <= 0.02F) return;
        switch (path) {
            case 0 -> light(out, time, right, up, strength);
            case 1 -> shadow(out, time, right, up, strength);
            case 2 -> keeper(out, time, right, up, strength);
            case 3 -> binder(out, time, right, up, strength);
            default -> { }
        }
    }

    /** Sparks climb out of a broken ring of light at the feet, like above coals. */
    private static void light(CoreShape.Sink out, float time, float[] right, float[] up, float s) {
        float turn = time * 0.006F;
        for (int i = 0; i < 40; i++) {
            if (i % 10 == 3 || i % 10 == 4 || i == 17) continue;     // the gaps in the ring
            float a = turn + i * TAU / 40, b = turn + (i + 1) * TAU / 40, k = s * (0.34F + 0.12F * sin(time * 0.05F + i));
            band(out, a, b, 0.50F, 0.56F, 0.68F, 0xFFA63C, k);
        }
        for (int i = 0; i < 11; i++) {
            float life = 70 + hash(i, 1) * 50, t = (time + hash(i, 2) * 200) / life, k = t - floor(t);
            int turnNo = (int) floor(t);
            float a = hash(i, turnNo + 3) * TAU + k * 1.3F, r = 0.56F - 0.12F * k + 0.05F * sin(k * 9 + i);
            float[] at = {cos(a) * r, 0.02F + k * (0.7F + 0.6F * hash(i, 5)), sin(a) * r};
            float size = 0.026F * (1 - k * 0.7F) * Math.min(1, k * 8) * s;
            int c = CoreShape.mix(0xFFE39A, 0xE8501A, k);
            cube(out, at, size, a, c, 1);
            halo(out, at, size * 4.5F, right, up, c, 0.42F * (1 - k) * s);
        }
    }

    /** Flakes of darkness come off the back and drift away; a low violet haze winds round the legs. */
    private static void shadow(CoreShape.Sink out, float time, float[] right, float[] up, float s) {
        for (int i = 0; i < 15; i++) {
            float life = 46 + hash(i, 1) * 36, t = (time + hash(i, 2) * 200) / life, k = t - floor(t);
            int n = (int) floor(t);
            float side = (hash(i, n + 3) - 0.5F) * 0.62F, y = 0.45F + hash(i, n + 7) * 0.85F;
            float[] at = {side * (1 + k * 0.7F) + 0.04F * sin(k * 7 + i), y + k * k * 0.42F, 0.24F + k * (0.34F + 0.25F * hash(i, 9))};
            float size = 0.050F * (1 - k) * Math.min(1, k * 6) * s;
            cube(out, at, size, i + k * 4, CoreShape.mix(0x140A20, 0x4A2478, k), 0.25F);
            halo(out, at, size * 3.4F, right, up, 0x8A3CE8, 0.38F * (1 - k) * s);
        }
        for (int j = 0; j < 3; j++) {
            float a0 = time * (0.016F + j * 0.004F) + j * TAU / 3;
            for (int i = 0; i < 14; i++) {
                float u = i / 14F, w = (i + 1) / 14F, k = s * 0.42F * sin(u * 3.14159F), l = s * 0.42F * sin(w * 3.14159F);
                float a = a0 + u * 2.1F, b = a0 + w * 2.1F, r = 0.40F + 0.05F * j;
                float y = 0.10F + j * 0.15F + 0.06F * sin(u * 5 + time * 0.05F + j), z = 0.10F + j * 0.15F + 0.06F * sin(w * 5 + time * 0.05F + j);
                float h = 0.05F;
                out.light(new float[]{cos(a) * r, y, sin(a) * r, cos(b) * r, z, sin(b) * r, cos(b) * r, z + h, sin(b) * r, cos(a) * r, y + h, sin(a) * r}, 0x7A34D8, k, l, 0, 0);
                out.light(new float[]{cos(a) * r, y, sin(a) * r, cos(b) * r, z, sin(b) * r, cos(b) * r, z - h, sin(b) * r, cos(a) * r, y - h, sin(a) * r}, 0x7A34D8, k, l, 0, 0);
            }
        }
    }

    /** The seal of the Core at the feet; three splinters of it go round the belt, each with a fading trail. */
    private static void keeper(CoreShape.Sink out, float time, float[] right, float[] up, float s) {
        for (int i = 0; i < 48; i++) {
            float a = i * TAU / 48, b = (i + 1) * TAU / 48, k = s * (0.26F + 0.10F * sin(time * 0.06F + a * 3));
            band(out, a, b, 0.80F, 0.84F, 0.90F, 0x3CB8D8, k);
            if (i % 6 < 4) band(out, a - time * 0.010F, b - time * 0.010F, 0.55F, 0.59F, 0.63F, 0x3CB8D8, k);
        }
        for (int i = 0; i < 8; i++) {
            float a = time * 0.006F + i * TAU / 8, w = i % 2 == 0 ? 0.035F : 0.02F, r0 = 0.64F, r1 = i % 2 == 0 ? 1.02F : 0.78F, y = 0.03F;
            float px = -sin(a) * w, pz = cos(a) * w;
            out.light(new float[]{cos(a) * r0 - px, y, sin(a) * r0 - pz, cos(a) * r1, y, sin(a) * r1, cos(a) * r1, y, sin(a) * r1, cos(a) * r0 + px, y, sin(a) * r0 + pz}, 0x7CE4F8, 0.45F * s, 0, 0, 0.45F * s);
        }
        for (int j = 0; j < 3; j++) {
            float a = -time * 0.022F + j * TAU / 3, r = 0.70F;
            float[] at = orbit(a, r, time, j);
            float l = 0.105F * s, w = 0.036F * s, spin = time * 0.03F + j;
            for (int i = 0; i < 4; i++) {
                float p = spin + i * TAU / 4, q = spin + (i + 1) * TAU / 4;
                float[] x = {at[0] + cos(p) * w, at[1] + 0.02F, at[2] + sin(p) * w}, y = {at[0] + cos(q) * w, at[1] + 0.02F, at[2] + sin(q) * w};
                int c = CoreShape.mix(0x2C93A8, 0xD8FCFF, i % 2 == 0 ? 0.75F : 0.25F);
                float[] top = {at[0], at[1] + l * 0.7F, at[2]}, low = {at[0], at[1] - l, at[2]};
                out.solid(join(x, y, top, top), 0, 1, 0, c, 1);
                out.solid(join(x, y, low, low), 0, 1, 0, CoreShape.mix(c, 0x0C3A48, 0.35F), 1);
            }
            halo(out, at, 0.17F, right, up, 0x4AD8F0, 0.40F * s);
            float[] was = at;
            for (int i = 1; i <= 16; i++) {
                float[] now = orbit(a + i * 0.075F, r, time, j);
                float k = 0.45F * s * (1 - (i - 1) / 16F), m = 0.45F * s * (1 - i / 16F), h = 0.018F * (1 - i / 20F);
                out.light(new float[]{was[0], was[1] - h, was[2], now[0], now[1] - h, now[2], now[0], now[1] + h, now[2], was[0], was[1] + h, was[2]}, 0x3CB8D8, k, m, m, k);
                was = now;
            }
        }
    }

    private static float[] orbit(float a, float r, float time, int j) {
        return new float[]{cos(a) * r, 0.86F + 0.10F * sin(a + 0.6F) + 0.02F * sin(time * 0.07F + j * 2), sin(a) * r};
    }

    /**
     * Petals sail down from the branches. Two fireflies never part: a thread of light holds them together, whichever way
     * they fly.
     */
    private static void binder(CoreShape.Sink out, float time, float[] right, float[] up, float s) {
        for (int i = 0; i < 10; i++) {
            float life = 110 + hash(i, 1) * 70, t = (time + hash(i, 2) * 300) / life, k = t - floor(t);
            int n = (int) floor(t);
            float a = hash(i, n + 3) * TAU + k * 2.2F, r = 0.42F + 0.30F * k + 0.06F * sin(k * 14 + i), size = 0.045F * Math.min(1, Math.min(k * 9, (1 - k) * 7)) * s;
            if (size < 0.004F) continue;
            float[] at = {cos(a) * r, 2.15F - k * 2.1F, sin(a) * r};
            float tilt = time * 0.09F + i * 2, c = cos(tilt) * size, d = sin(tilt) * size, turn = a + i;
            float x = cos(turn), z = sin(turn);
            out.solid(new float[]{at[0] - x * size, at[1] - d, at[2] - z * size, at[0] + z * c, at[1] - d * 0.3F, at[2] - x * c, at[0] + x * size, at[1] + d, at[2] + z * size, at[0] - z * c, at[1] + d * 0.3F, at[2] + x * c},
                    0, 1, 0, i % 3 == 0 ? 0xA6D86A : i % 3 == 1 ? 0xFFC4D2 : 0xF59AB4, 0.45F);
        }
        float[][] fly = new float[2][];
        float base = time * 0.02F;
        for (int j = 0; j < 2; j++) {
            float a = base + j * 2.3F + 0.35F * sin(time * 0.031F + j * 2), r = 0.62F + 0.07F * sin(time * 0.043F + j);
            fly[j] = new float[]{cos(a) * r, 0.80F + 0.24F * sin(time * 0.037F + j * 2.4F), sin(a) * r};
        }
        for (int j = 0; j < 2; j++) {
            float beat = 0.75F + 0.25F * sin(time * 0.16F + j * 3);
            int c = j == 0 ? 0xB8F06A : 0xFFD873;
            cube(out, fly[j], 0.026F * s, time * 0.05F, CoreShape.mix(c, 0xFFFFFF, 0.55F), 1);
            halo(out, fly[j], 0.16F, right, up, c, 0.55F * beat * s);
        }
        // the thread goes round the body, not through it
        float a = (float) Math.atan2(fly[0][2], fly[0][0]), b = (float) Math.atan2(fly[1][2], fly[1][0]), d = b - a;
        while (d < 0) d += TAU;
        if (d > TAU / 2) d -= TAU;
        float[] was = null;
        float kw = 0;
        int n = 22;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, g = a + d * u, sag = sin(u * 3.14159F);
            float r = 0.62F + 0.04F * sag, y = fly[0][1] + (fly[1][1] - fly[0][1]) * u - 0.13F * sag + 0.02F * sin(u * 12 + time * 0.12F) * sag;
            float[] now = {cos(g) * r, y, sin(g) * r};
            float pulse = (u - time * 0.012F) % 1;
            if (pulse < 0) pulse += 1;
            float k = s * (0.36F + 0.5F * Math.max(0, 1 - Math.abs(pulse - 0.5F) * 9)), h = 0.012F;
            if (was != null) {
                int c = CoreShape.mix(0xB8F06A, 0xFFD873, u);
                out.light(new float[]{was[0], was[1] - h, was[2], now[0], now[1] - h, now[2], now[0], now[1] + h, now[2], was[0], was[1] + h, was[2]}, c, kw, k, k, kw);
            }
            was = now;
            kw = k;
        }
    }

    // ------------------------------------------------------------------ helpers

    /** A flat piece of a ring on the ground, bright in the middle of its width. */
    private static void band(CoreShape.Sink out, float a, float b, float r0, float r1, float r2, int rgb, float k) {
        float y = 0.03F;
        out.light(new float[]{cos(a) * r0, y, sin(a) * r0, cos(b) * r0, y, sin(b) * r0, cos(b) * r1, y, sin(b) * r1, cos(a) * r1, y, sin(a) * r1}, rgb, 0, 0, k, k);
        out.light(new float[]{cos(a) * r1, y, sin(a) * r1, cos(b) * r1, y, sin(b) * r1, cos(b) * r2, y, sin(b) * r2, cos(a) * r2, y, sin(a) * r2}, rgb, k, k, 0, 0);
    }

    /** A soft round glow that always faces the camera. */
    private static void halo(CoreShape.Sink out, float[] at, float r, float[] right, float[] up, int rgb, float k) {
        if (k < 0.01F || r < 0.002F) return;
        for (int i = 0; i < 8; i += 2) {
            float[][] p = new float[3][];
            for (int j = 0; j < 3; j++) {
                float a = (i + j) * TAU / 8, x = cos(a) * r, y = sin(a) * r;
                p[j] = new float[]{at[0] + right[0] * x + up[0] * y, at[1] + right[1] * x + up[1] * y, at[2] + right[2] * x + up[2] * y};
            }
            out.light(join(at, p[0], p[1], p[2]), rgb, k, 0, 0, 0);
        }
    }

    private static void cube(CoreShape.Sink out, float[] at, float r, float turn, int rgb, float glow) {
        if (r < 0.003F) return;
        float c = cos(turn) * r, s = sin(turn) * r;
        float[][] q = {{c - s, s + c}, {-s - c, c - s}, {s - c, -c - s}, {c + s, s - c}};
        for (int i = 0; i < 4; i++) {
            float[] a = q[i], b = q[(i + 1) % 4];
            float nx = (a[0] + b[0]) / 2 / r, nz = (a[1] + b[1]) / 2 / r;
            out.solid(new float[]{at[0] + a[0], at[1] - r, at[2] + a[1], at[0] + b[0], at[1] - r, at[2] + b[1], at[0] + b[0], at[1] + r, at[2] + b[1], at[0] + a[0], at[1] + r, at[2] + a[1]}, nx, 0, nz,
                    i % 2 == 0 ? rgb : CoreShape.mix(rgb, 0, 0.12F), glow);
        }
        for (int e = -1; e <= 1; e += 2) {
            float[] v = new float[12];
            for (int i = 0; i < 4; i++) {
                v[i * 3] = at[0] + q[i][0];
                v[i * 3 + 1] = at[1] + e * r;
                v[i * 3 + 2] = at[2] + q[i][1];
            }
            out.solid(v, 0, e, 0, rgb, glow);
        }
    }

    private static float[] join(float[] a, float[] b, float[] c, float[] d) {
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }

    private static float hash(int i, int n) {
        int h = i * 374761393 + n * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535F;
    }

    private static float floor(float v) {
        return (float) Math.floor(v);
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private PathAura() {}
}
