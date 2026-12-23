package com.snowikss.fadedworld.client.model;

/** Little things the small light can wear. Only looks. They sit on the living flame, so they sway and breathe with it. */
public final class WispWear {
    public static final int NONE = 0, SCARF = 1, CROWN = 2, GOGGLES = 3, SNUFFER = 4;
    private static final int BRASS = 0xB98238, BRASS_DARK = 0x6E4520, BRASS_LIGHT = 0xF0C878, IRON = 0x4C4654;
    private static final float TAU = 6.2831853F;

    public static void draw(CoreShape.Sink out, int kind, float level, float time, float[] face, float[] sway) {
        float r = WispShape.size(level), high = WispShape.height(level, time), front = (float) Math.atan2(face[2], face[0]);
        switch (kind) {
            case SCARF -> scarf(out, r, high, time, sway, front);
            case CROWN -> crown(out, r, high, time, sway, front);
            case GOGGLES -> goggles(out, r, high, time, sway, front, 0.10F + Math.max(-0.30F, Math.min(0.42F, face[1] * 0.45F)) * 0.32F);
            case SNUFFER -> snuffer(out, r, high, time, sway, front);
            default -> { }
        }
    }

    /** Knitted from ash thread, the ends still smoulder. */
    private static void scarf(CoreShape.Sink out, float r, float high, float time, float[] sway, float front) {
        int segs = 36, rows = 6;
        for (int i = 0; i < segs; i++) for (int j = 0; j < rows; j++) {
            float[][] p = new float[4][];
            for (int k = 0; k < 4; k++) {
                float a = (i + (k == 1 || k == 2 ? 1 : 0)) * TAU / segs, u = (j + (k > 1 ? 1 : 0)) / (float) rows;
                float wave = 0.10F * (float) Math.sin(a * 2 + 1) + 0.05F * (float) Math.sin(a * 5);
                p[k] = ring(r, a, r * (-0.72F + 0.50F * u + wave * 0.6F), 0.86F + 0.32F * (float) Math.sin(Math.PI * (0.12F + 0.76F * u)));
            }
            face(out, p, wool(i, j));
        }
        // the knot and two ends that trail behind like the flame does
        float a = front + 0.75F;
        for (int e = 0; e < 2; e++) {
            float b = a + (e == 0 ? 0.10F : -0.28F), len = r * (e == 0 ? 1.0F : 0.72F);
            float[] s = {-(float) Math.sin(b), 0, (float) Math.cos(b)}, o = {(float) Math.cos(b), 0, (float) Math.sin(b)};
            float[][] prev = null;
            int n = 9;
            for (int j = 0; j <= n; j++) {
                float u = j / (float) n, w = r * (0.17F + 0.05F * u), fl = (float) Math.sin(time * 0.16F - u * 4 + e * 2) * u * r * 0.13F;
                float[] c = new float[3];
                for (int x = 0; x < 3; x++) c[x] = o[x] * r * (1.12F + 0.10F * u) + sway[x] * u * 1.3F + s[x] * fl;
                c[1] = -r * 0.42F - len * u * (1 - 0.25F * Math.min(1, len(sway) * 3)) + sway[1] * u;
                float[][] now = {off(c, s, -w), off(c, s, w)};
                if (prev != null) {
                    int col = j >= n ? 0xFF9A3A : j == n - 1 ? 0xC8501C : wool(j * 2, 1 + j % 2);
                    slab(out, prev[0], prev[1], now[1], now[0], o, r * 0.05F, col, j >= n - 1);
                }
                prev = now;
            }
        }
        float[] k = {(float) Math.cos(a) * r * 1.13F, -r * 0.44F, (float) Math.sin(a) * r * 1.13F};
        ball(out, k, r * 0.23F, 0x9A4038);
    }

    private static int wool(int i, int j) {
        int c = i / 3 % 4 == 0 ? 0xD8B88A : i / 3 % 2 == 0 ? 0x7E2F2C : 0x9A4038;
        return CoreShape.mix(c, 0x2A1414, (i + j) % 2 == 0 ? 0.16F : 0);
    }

    /** A small crown of brass thorns with a drop of amber on its brow, worn a little askew. */
    private static void crown(CoreShape.Sink out, float r, float high, float time, float[] sway, float front) {
        int segs = 40;
        for (int i = 0; i < segs; i++) {
            float[] a = {i * TAU / segs, (i + 1) * TAU / segs};
            float[][] lo = new float[2][], hi = new float[2][], li = new float[2][], ti = new float[2][];
            for (int k = 0; k < 2; k++) {
                float q = 0.42F + 0.035F * (float) Math.cos(a[k] - front - 2.2F), t = Math.abs(((a[k] - front) / TAU * 8 % 1 + 1) % 1 * 2 - 1);       // teeth, one of them on the brow
                float tooth = 0.045F + 0.115F * (float) Math.pow(t, 1.6);
                lo[k] = WispShape.onBody(r, high, time, sway, a[k], q, 1.10F);
                float[] far = {(float) Math.cos(a[k]), 0, (float) Math.sin(a[k])};
                hi[k] = off(lo[k], far, r * 0.07F);
                hi[k][1] += tooth * high;
                li[k] = off(lo[k], far, -r * 0.07F);
                ti[k] = off(hi[k], far, -r * 0.06F);
            }
            face(out, new float[][]{lo[0], lo[1], hi[1], hi[0]}, i % 5 == 0 ? BRASS_LIGHT : BRASS);
            face(out, new float[][]{ti[0], ti[1], li[1], li[0]}, BRASS_DARK);
            face(out, new float[][]{hi[0], hi[1], ti[1], ti[0]}, BRASS_LIGHT);
            face(out, new float[][]{li[0], li[1], lo[1], lo[0]}, BRASS_DARK);
        }
        float[] gem = WispShape.onBody(r, high, time, sway, front, 0.42F + 0.035F * (float) Math.cos(-2.2F), 1.10F);
        gem[0] += Math.cos(front) * r * 0.07F;
        gem[1] += high * 0.045F;
        gem[2] += Math.sin(front) * r * 0.07F;
        ball(out, gem, r * 0.105F, 0xFF6A2A);
    }

    /** Driver's goggles: brass rims, glass of a fallen star, a strap round the back. */
    private static void goggles(CoreShape.Sink out, float r, float high, float time, float[] sway, float front, float mid) {
        int n = 20;
        float da = 0.285F, dq = da * r / high * 1.06F;
        for (int e = -1; e <= 1; e += 2) {
            float a = front + e * 0.40F;
            for (int i = 0; i < n; i++) {
                float[][] p = new float[8][];
                for (int k = 0; k < 2; k++) {
                    float t = (i + k) * TAU / n, c = (float) Math.cos(t), s = (float) Math.sin(t);
                    p[k] = WispShape.onBody(r, high, time, sway, a + c * da, mid + s * dq, 1.16F);
                    p[2 + k] = WispShape.onBody(r, high, time, sway, a + c * da * 0.74F, mid + s * dq * 0.74F, 1.19F);
                    p[4 + k] = WispShape.onBody(r, high, time, sway, a + c * da * 1.05F, mid + s * dq * 1.05F, 0.99F);
                    p[6 + k] = WispShape.onBody(r, high, time, sway, a + c * da * 0.74F, mid + s * dq * 0.74F, 1.02F);
                }
                face(out, new float[][]{p[0], p[1], p[3], p[2]}, i % 5 == 1 ? BRASS_LIGHT : BRASS);
                face(out, new float[][]{p[4], p[5], p[1], p[0]}, BRASS_DARK);
                face(out, new float[][]{p[2], p[3], p[7], p[6]}, BRASS_DARK);
                // the glass: a pale sheen that is stronger at the top
                float[] m = WispShape.onBody(r, high, time, sway, a, mid, 1.12F);
                float b = 0.10F + 0.16F * Math.max(0, (float) Math.sin((i + 0.5F) * TAU / n));
                out.light(join(p[6], p[7], m, m), 0x8FD8FF, b, b, 0.05F, 0.05F);
            }
        }
        strip(out, r, high, time, sway, front - 0.13F, front + 0.13F, mid, 0.032F, 1.13F, 3, BRASS);
        strip(out, r, high, time, sway, front + 0.66F, front + TAU - 0.66F, mid, 0.036F, 1.07F, 26, 0x4A2E22);
    }

    private static void strip(CoreShape.Sink out, float r, float high, float time, float[] sway, float a0, float a1, float q, float half, float lift, int n, int rgb) {
        for (int i = 0; i < n; i++) {
            float x = a0 + (a1 - a0) * i / n, y = a0 + (a1 - a0) * (i + 1) / n;
            face(out, new float[][]{WispShape.onBody(r, high, time, sway, x, q - half, lift), WispShape.onBody(r, high, time, sway, y, q - half, lift),
                    WispShape.onBody(r, high, time, sway, y, q + half, lift), WispShape.onBody(r, high, time, sway, x, q + half, lift)}, i % 4 == 0 ? CoreShape.mix(rgb, 0, 0.2F) : rgb);
        }
    }

    /** A candle snuffer worn as a hat. It has never managed to put anyone out. */
    private static void snuffer(CoreShape.Sink out, float r, float high, float time, float[] sway, float front) {
        float[] at = WispShape.middle(r, high, time, sway, 0.50F), up = WispShape.middle(r, high, time, sway, 0.86F);
        float[] s = {-(float) Math.sin(front), 0, (float) Math.cos(front)};
        float[] y = unit(up[0] - at[0] + s[0] * r * 0.30F, up[1] - at[1], up[2] - at[2] + s[2] * r * 0.30F);
        float[] x = unit(y[1], -y[0], 0), z = {x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]};
        float tall = high * 0.50F + r * 0.35F;
        // outline from the brim to the knob: height, radius, colour
        float[][] line = {{-0.02F, 0.93F}, {0.06F, 0.96F}, {0.10F, 0.80F}, {0.20F, 0.78F}, {0.23F, 0.72F}, {0.42F, 0.60F}, {0.62F, 0.42F}, {0.80F, 0.23F}, {0.90F, 0.12F}, {0.94F, 0.17F}, {1.00F, 0.17F}, {1.05F, 0.02F}};
        int[] c = {BRASS_LIGHT, BRASS_DARK, 0x7E2F2C, BRASS_LIGHT, BRASS, BRASS, BRASS, BRASS, BRASS_DARK, BRASS_LIGHT, BRASS};
        int segs = 24;
        for (int j = 0; j < line.length - 1; j++) for (int i = 0; i < segs; i++) {
            float[][] p = new float[4][];
            for (int k = 0; k < 4; k++) {
                float a = (i + (k == 1 || k == 2 ? 1 : 0)) * TAU / segs, h = line[j + (k > 1 ? 1 : 0)][0] * tall, d = line[j + (k > 1 ? 1 : 0)][1] * r;
                p[k] = new float[3];
                for (int q = 0; q < 3; q++) p[k][q] = at[q] + y[q] * h + (x[q] * (float) Math.cos(a) + z[q] * (float) Math.sin(a)) * d;
            }
            face(out, p, j > 3 && j < 8 && (i * 5 + j * 3) % 13 == 0 ? BRASS_DARK : c[j]);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** A point on the round lower part of the body, given by its height in blocks. */
    private static float[] ring(float r, float a, float y, float lift) {
        float d = (float) Math.sqrt(Math.max(0.05F, 1 - y * y / (r * r * 0.85F))) * 0.45F + 0.55F;
        return new float[]{(float) Math.cos(a) * r * d * lift, y, (float) Math.sin(a) * r * d * lift};
    }

    private static void ball(CoreShape.Sink out, float[] at, float r, int rgb) {
        int n = 7, m = 10;
        for (int j = 0; j < n; j++) for (int i = 0; i < m; i++) {
            float[][] p = new float[4][];
            for (int k = 0; k < 4; k++) {
                double b = (j + (k > 1 ? 1 : 0)) * Math.PI / n, a = (i + (k == 1 || k == 2 ? 1 : 0)) * TAU / m;
                p[k] = new float[]{at[0] + r * (float) (Math.cos(a) * Math.sin(b)), at[1] - r * (float) Math.cos(b), at[2] + r * (float) (Math.sin(a) * Math.sin(b))};
            }
            face(out, p, rgb);
        }
    }

    /** A strip of cloth with some thickness. */
    private static void slab(CoreShape.Sink out, float[] a, float[] b, float[] c, float[] d, float[] n, float thick, int rgb, boolean hot) {
        float[] a1 = off(a, n, thick), b1 = off(b, n, thick), c1 = off(c, n, thick), d1 = off(d, n, thick);
        if (hot) out.solid(join(a1, b1, c1, d1), 0, 1, 0, rgb, 1);
        else face(out, new float[][]{a1, b1, c1, d1}, rgb);
        face(out, new float[][]{a, b, c, d}, CoreShape.mix(rgb, 0, 0.35F));
        face(out, new float[][]{a, a1, d1, d}, CoreShape.mix(rgb, 0, 0.25F));
        face(out, new float[][]{b, b1, c1, c}, CoreShape.mix(rgb, 0, 0.25F));
    }

    /** Lit by the flame it sits on, so it is shaded here: bright from above, warm from below, darker where it turns away. */
    private static void face(CoreShape.Sink out, float[][] p, int rgb) {
        float ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2], bx = p[3][0] - p[0][0], by = p[3][1] - p[0][1], bz = p[3][2] - p[0][2];
        float[] n = unit(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx);
        // outward is away from the middle of the light
        float mx = p[0][0] + p[2][0], mz = p[0][2] + p[2][2];
        if (n[0] * mx + n[2] * mz < 0) n = new float[]{-n[0], -n[1], -n[2]};
        float k = 0.66F + 0.24F * n[1] + 0.20F * Math.abs(n[2]) + 0.06F * n[0];
        int c = k < 1 ? CoreShape.mix(0x140A0A, rgb, Math.max(0.3F, k)) : rgb;
        out.solid(join(p[0], p[1], p[2], p[3]), 0, 1, 0, CoreShape.mix(c, 0xFF8A30, 0.08F + 0.12F * Math.max(0, -n[1])), 1);
    }

    private static float len(float[] v) {
        return (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
    }

    private static float[] off(float[] a, float[] d, float k) {
        return new float[]{a[0] + d[0] * k, a[1] + d[1] * k, a[2] + d[2] * k};
    }

    private static float[] join(float[] a, float[] b, float[] c, float[] d) {
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }

    private static float[] unit(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1.0E-7F ? new float[]{0, 1, 0} : new float[]{x / l, y / l, z / l};
    }

    private WispWear() {}
}
