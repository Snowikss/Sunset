package com.snowikss.fadedworld.client.model;

/**
 * The body of the small light, all of flame: a chest with a hot heart, two arms that end in burning palms and a tail
 * instead of legs. It hangs under the head, which is the old flame of {@link WispShape}. The arms go where the feeling of
 * {@link WispFace} puts them. Lengths are in parts of the head's radius.
 */
final class WispBody {
    private static final float TAU = 6.2831853F;
    /** The outline from the neck to the end of the tail. */
    private static final float[] WIDTH = {0.66F, 0.62F, 0.80F, 0.74F, 0.50F, 0.30F, 0.15F, 0.02F};

    /** Everything one frame of it needs. {@code f} is the way it faces, {@code s} points to its left hand. */
    private record Pen(CoreShape.Sink out, float r, float[] f, float[] s, float[] view, float time, float blue) {
        float[] at(float x, float y, float z) {
            return new float[]{(s[0] * x + f[0] * z) * r, y * r, (s[2] * x + f[2] * z) * r};
        }
    }

    /**
     * @param grown 0..1 of its growth: the body gets longer and the arms stronger
     * @param sway  how far the tip of the flame lags behind; the end of the tail does so too
     */
    static void draw(CoreShape.Sink out, float r, float grown, float blue, float time, float[] face, WispFace feels, float[] sway, float[] view) {
        float n = (float) Math.sqrt(face[0] * face[0] + face[2] * face[2]);
        float[] f = n < 1.0E-4F ? new float[]{0, 0, 1} : new float[]{face[0] / n, 0, face[2] / n};
        Pen p = new Pen(out, r, f, new float[]{f[2], 0, -f[0]}, view, time, blue);
        float size = 0.80F + 0.20F * grown;
        tail(p, size, sway);
        heart(p, size, sway);
        licks(p, size, grown, sway);
        for (int e = -1; e <= 1; e += 2) arm(p, e, size, feels);
    }

    // ------------------------------------------------------------------ the chest and the tail

    /** The middle of the body at u = 0 the neck .. 1 the end of the tail. */
    private static float[] spine(Pen p, float size, float[] sway, float u) {
        float t = p.time * 0.09F, w = u * u;
        float[] c = p.at(w * (0.16F + 0.34F * (float) Math.sin(t - u * 4.2F)), -0.42F - 3.15F * size * u, w * (-0.42F + 0.22F * (float) Math.cos(t * 0.8F - u * 3.5F)));
        c[0] += sway[0] * w * 0.9F;
        c[1] += Math.abs(sway[1]) * w * 0.3F;
        c[2] += sway[2] * w * 0.9F;
        return c;
    }

    private static float width(float u) {
        float x = u * (WIDTH.length - 1);
        int i = Math.min(WIDTH.length - 2, (int) x);
        float t = x - i;
        return WIDTH[i] + (WIDTH[i + 1] - WIDTH[i]) * t * t * (3 - 2 * t);
    }

    private static float[] skin(Pen p, float size, float[] sway, float u, float a) {
        float[] c = spine(p, size, sway, u);
        float d = width(u) * p.r * (1 + 0.05F * (float) Math.sin(a * 3 + u * 9 - p.time * 0.12F));
        return new float[]{c[0] + (float) Math.cos(a) * d, c[1], c[2] + (float) Math.sin(a) * d};
    }

    private static void tail(Pen p, float size, float[] sway) {
        int rings = 24, segs = 20;
        float[][] last = null;
        for (int j = 0; j <= rings; j++) {
            float u = j / (float) rings;
            float[][] now = new float[segs][];
            for (int i = 0; i < segs; i++) now[i] = skin(p, size, sway, u, i * TAU / segs);
            for (int i = 0; last != null && i < segs; i++) {
                float a = (i + 0.5F) * TAU / segs, m = u - 0.5F / rings, front = Math.max(0, (float) Math.cos(a) * p.view[0] + (float) Math.sin(a) * p.view[2] - 0.12F * p.view[1]);
                float k = 0.22F + 0.52F * front * front - 0.26F * m + 0.05F * (float) Math.sin(a * 3 + m * 13 - p.time * 0.12F);
                int c = WispShape.ramp(k);
                if (p.blue > 0) {
                    // the blue of the Ward sits in the end of the tail, in uneven licks
                    float h = Math.max(0, Math.min(1, (m - 1.02F + 0.52F * p.blue + 0.07F * (float) Math.sin(a * 3 + p.time * 0.07F)) * 3));
                    c = CoreShape.mix(c, CoreShape.mix(0x4F86E0, 0xBFE6FF, front), h * h * (3 - 2 * h));
                }
                int q = (i + 1) % segs;
                quad(p.out, last[i], last[q], now[q], now[i], c);
            }
            last = now;
        }
        edge(p, size, sway);
    }

    /** A soft band of light along both sides, as the head has. */
    private static void edge(Pen p, float size, float[] sway) {
        float l = (float) Math.sqrt(p.view[0] * p.view[0] + p.view[2] * p.view[2]);
        if (l < 0.05F) return;
        float sx = -p.view[2] / l, sz = p.view[0] / l;
        int n = 14;
        for (int e = -1; e <= 1; e += 2) for (int j = 1; j < n; j++) {
            float[] v = new float[12];
            for (int k = 0; k < 2; k++) {
                float u = (j + k) / (float) n, w = width(u) * p.r * 0.92F * e, wide = w + p.r * 0.30F * (1 - 0.6F * u) * e;
                float[] c = spine(p, size, sway, u);
                int in = k == 0 ? 0 : 9, far = k == 0 ? 3 : 6;
                v[in] = c[0] + sx * w; v[in + 1] = c[1]; v[in + 2] = c[2] + sz * w;
                v[far] = c[0] + sx * wide; v[far + 1] = c[1]; v[far + 2] = c[2] + sz * wide;
            }
            float b0 = j == 1 ? 0 : 0.28F, b1 = j == n - 1 ? 0 : 0.28F;
            p.out.light(v, 0xFF8A28, b0, 0, 0, b1);
        }
    }

    /** The hottest place, it beats. */
    private static void heart(Pen p, float size, float[] sway) {
        float u = 0.27F, beat = (float) Math.sin(p.time * 0.12F), k = 1 + 0.10F * beat * beat * beat, front = (float) Math.atan2(p.f[2], p.f[0]);
        int n = 14;
        for (int ring = 0; ring < 2; ring++) for (int i = 0; i < n; i++) {
            float[][] q = new float[4][];
            for (int c = 0; c < 4; c++) {
                float a = (i + (c == 1 || c == 2 ? 1 : 0)) * TAU / n, d = (ring + (c > 1 ? 1 : 0)) * 0.5F * k;
                // a drop with its tip up
                float x = (float) Math.cos(a) * d * 0.24F, y = (float) Math.sin(a) * d, up = y > 0 ? 0.115F * y * (1 + 0.35F * y) : 0.085F * y;
                float[] v = skin(p, size, sway, u - up / size, front + x * (y > 0 ? 1 - 0.55F * y : 1));
                q[c] = new float[]{v[0] + p.f[0] * p.r * 0.05F, v[1], v[2] + p.f[2] * p.r * 0.05F};
            }
            quad(p.out, q[0], q[1], q[2], q[3], ring == 0 ? 0xFFFBE8 : 0xFFEDB0);
        }
    }

    /** Small tongues that lick up from the hips; more of them as it grows. */
    private static void licks(Pen p, float size, float grown, float[] sway) {
        int n = 3 + Math.round(3 * grown);
        float front = (float) Math.atan2(p.f[2], p.f[0]);
        for (int i = 0; i < n; i++) {
            float a = front + (i % 2 == 0 ? 1 : -1) * (1.15F + 0.62F * (i / 2)), u = 0.52F + 0.11F * (i % 3), k = 0.8F + 0.2F * (float) Math.sin(p.time * 0.15F + i * 2.3F);
            float[] c = skin(p, size, sway, u, a);
            float x = (float) Math.cos(a), z = (float) Math.sin(a);
            c[0] -= x * p.r * 0.10F;
            c[2] -= z * p.r * 0.10F;
            WispShape.flame(p.out, c, p.r * 0.21F, p.r * 0.78F * k, new float[]{x * p.r * 0.34F, 0, z * p.r * 0.34F}, p.time + i * 19, 0.55F, 0, p.view, 8, 7, 1);
        }
    }

    // ------------------------------------------------------------------ the arms

    private static void arm(Pen p, int e, float size, WispFace feels) {
        float up = feels.hand(e, p.time), fore = feels.fore(), wave = 0.05F * (float) Math.sin(p.time * 0.11F + e * 1.3F);
        // the palm: low at the hip, high over the shoulder, or together before the chest
        float x = e * (1.64F - 1.05F * fore - 0.12F * Math.abs(up)) * size, y = -1.28F + (0.98F * up + wave) * size, z = 0.34F + 0.80F * fore;
        float[] a = p.at(e * 0.60F, -0.98F, 0.02F), c = p.at(x, y, z), b = p.at(e * (1.28F - 0.10F * fore) * size, -1.52F + 0.34F * up, 0.10F + 0.35F * fore);
        int n = 11, segs = 10;
        float[][] last = null;
        for (int j = 0; j <= n; j++) {
            float t = j / (float) n, s = 1 - t;
            float[] m = new float[3], d = new float[3];
            for (int i = 0; i < 3; i++) {
                m[i] = s * s * a[i] + 2 * s * t * b[i] + t * t * c[i];
                d[i] = s * (b[i] - a[i]) + t * (c[i] - b[i]);
            }
            d = unit(d);
            float[] u = unit(cross(d, Math.abs(d[1]) > 0.9F ? p.f : new float[]{0, 1, 0})), w = cross(u, d);
            float thick = p.r * size * (0.13F + 0.13F * s * s + 0.05F * t * t);
            float[][] now = new float[segs][];
            for (int i = 0; i < segs; i++) {
                float g = i * TAU / segs, q = (float) Math.cos(g) * thick, o = (float) Math.sin(g) * thick;
                now[i] = new float[]{m[0] + u[0] * q + w[0] * o, m[1] + u[1] * q + w[1] * o, m[2] + u[2] * q + w[2] * o};
            }
            for (int i = 0; last != null && i < segs; i++) {
                float g = (i + 0.5F) * TAU / segs, q = (float) Math.cos(g), o = (float) Math.sin(g);
                float front = Math.max(0, (u[0] * q + w[0] * o) * p.view[0] + (u[1] * q + w[1] * o) * p.view[1] + (u[2] * q + w[2] * o) * p.view[2]);
                int k = (i + 1) % segs;
                quad(p.out, last[i], last[k], now[k], now[i], WispShape.ramp(0.20F + 0.42F * front * front + 0.16F * t));
            }
            last = now;
        }
        float flat = 1 - 0.45F * fore;
        WispShape.flame(p.out, new float[]{c[0], c[1] + p.r * 0.06F, c[2]}, p.r * 0.27F * size, p.r * (0.66F + 0.14F * up) * size * flat,
                new float[]{p.s[0] * e * p.r * 0.14F, 0, p.s[2] * e * p.r * 0.14F}, p.time + e * 20, 0.92F, p.blue * 0.5F, p.view, 12, 10, 1);
    }

    // ------------------------------------------------------------------ helpers

    private static void quad(CoreShape.Sink out, float[] a, float[] b, float[] c, float[] d, int rgb) {
        out.solid(new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]}, 0, 1, 0, rgb, 1);
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] unit(float[] a) {
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return l < 1.0E-6F ? new float[]{0, 1, 0} : new float[]{a[0] / l, a[1] / l, a[2] / l};
    }

    private WispBody() {}
}
