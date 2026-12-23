package com.snowikss.fadedworld.client.model;

/**
 * The small light: a living tongue of flame with a coal at its heart and two eyes. One smooth body whose tip lags behind
 * and curls, smaller tongues that lick around it, a soft edge of light. Growth is in the shape: a spark on a pebble becomes
 * a tall flame with a crown. What it has learned shows too: gold sparks (Sense), swept red horns (Fervor), a blue hem (Ward).
 */
public final class WispShape {
    private static final int RED = 0xC8330C, ORANGE = 0xF2741A, AMBER = 0xFFA834, YELLOW = 0xFFD564, WHITE = 0xFFF6CF;

    /** Skills opened on each path, 0..7 each, packed into one number. */
    public static int learned(int sense, int fervor, int ward) {
        return Math.min(7, sense) | Math.min(7, fervor) << 3 | Math.min(7, ward) << 6;
    }

    /** The middle of the flame at height q (0 the widest place, 1 the tip), for {@link WispWear}. */
    static float[] middle(float r, float high, float time, float[] sway, float q) {
        return spine(new float[3], r, high, sway, time, q);
    }

    /** Height of the flame above its widest place. */
    static float height(float level, float time) {
        return size(level) * (2.1F + 1.3F * Math.max(0, Math.min(1, (level - 1) / 5))) * (1 + 0.05F * (float) Math.sin(time * 0.11F));
    }

    /** Body radius in blocks. */
    public static float size(float level) {
        return 0.082F + 0.011F * level;
    }

    /**
     * @param level 1..6, a fraction while it grows
     * @param face  unit direction it looks at
     * @param sway  how far the tip lags behind the body, in blocks
     */
    public static void draw(CoreShape.Sink out, float level, int learned, boolean pale, float time, float[] face, float[] sway, float[] cam) {
        draw(out, level, learned, pale, WispWear.NONE, time, face, sway, cam);
    }

    /** The same, leaving room for a thing it wears, one of {@link WispWear}: that is drawn on its own, because it keeps its colours in any fire. */
    public static void draw(CoreShape.Sink out, float level, int learned, boolean pale, int wear, float time, float[] face, float[] sway, float[] cam) {
        boolean hat = wear == WispWear.SNUFFER;
        int sense = learned & 7, fervor = learned >> 3 & 7, ward = learned >> 6 & 7;
        float grown = Math.max(0, Math.min(1, (level - 1) / 5)), r = size(level);
        float breath = (float) Math.sin(time * 0.11F), high = r * (2.1F + 1.3F * grown) * (1 + 0.05F * breath);
        float[] view = unit(cam[0], cam[1], cam[2]);
        float blue = Math.min(1, ward / 4F);

        // smaller tongues, more of them with every step; they stand at its sides and back, never before the face
        int side = Math.round(2 + level * 1.2F);
        float front = (float) Math.atan2(face[2], face[0]);
        for (int i = 0; i < side; i++) {
            float a = front + (i % 2 == 0 ? 1 : -1) * (1.45F + 1.5F * (i / 2) / Math.max(1, (side - 1) / 2F)) + 0.10F * (float) Math.sin(time * 0.07F + i), k = 0.75F + 0.25F * (float) Math.sin(time * 0.16F + i * 1.9F);
            float cx = (float) Math.cos(a), cz = (float) Math.sin(a), far = r * (0.62F + 0.05F * (i % 3));
            flame(out, new float[]{cx * far, r * (-0.25F + 0.28F * (i % 3)), cz * far}, r * (0.40F + 0.05F * (i % 2)), r * (1.15F + 0.85F * grown) * k,
                    new float[]{cx * r * 0.42F + sway[0] * 0.7F, sway[1] * 0.4F, cz * r * 0.42F + sway[2] * 0.7F}, time + i * 17, 0.60F, blue * 0.6F, view, 10, 9, 1);
        }
        // horns of the Fervor, swept back from the face
        float[] s = unit(-face[2], 0, face[0]);
        if (fervor > 0) for (int e = -1; e <= 1; e += 2) {
            float f = r * (0.80F + 0.13F * fervor);
            flame(out, new float[]{s[0] * e * r * 0.55F, r * 0.52F, s[2] * e * r * 0.55F}, r * (0.36F + 0.02F * fervor), f * 1.35F,
                    new float[]{s[0] * e * f * 0.62F - face[0] * r * 0.4F + sway[0], sway[1] * 0.4F, s[2] * e * f * 0.62F - face[2] * r * 0.4F + sway[2]}, time + 40 * e, 0.42F, 0, view, 14, 12, 1);
        }
        coal(out, r, level, blue, time, view);
        flame(out, new float[3], r, high, sway, time, 0.88F + 0.12F * grown, blue, view, 28, 26, hat ? 0.62F : 1);
        eyes(out, r, high, time, face, sway);

        // a scrap of fire tears off the tip now and then and goes out
        float[] tip = spine(new float[3], r, high, sway, time, 0.93F);
        for (int i = 0; i < 2 && !hat; i++) {
            float life = (time * 0.024F + i * 0.5F) % 1, k = r * 0.20F * (0.7F + 0.3F * grown) * (float) Math.sin(Math.PI * Math.min(1, life * 1.15F + 0.02F));
            if (k > r * 0.03F) flame(out, new float[]{tip[0] + sway[0] * life + r * 0.25F * (float) Math.sin(time * 0.09F + i * 3) * life, tip[1] + r * (0.05F + 1.15F * life), tip[2] + sway[2] * life},
                    k, k * 2.4F, new float[3], time + i * 31, 0.62F - 0.25F * life, 0, view, 8, 8, 1);
        }

        // sparks of the Sense: they rise at its sides and behind it
        for (int i = 0; i < sense * 2; i++) {
            float life = (time * 0.011F + i / (sense * 2F)) % 1, a = front + 1.35F + (i * 2.4F + life * 4.5F) % 3.55F, d = r * (1.95F - 0.6F * life);
            glint(out, (float) Math.cos(a) * d + sway[0] * life, r * (-0.9F + 3.6F * life), (float) Math.sin(a) * d + sway[2] * life,
                    r * 0.15F * (float) Math.sin(life * Math.PI), 0xFFD070, 1, view);
        }
        CoreShape.halo(out, r * 1.15F, pale ? 0.5F : 0.22F + 0.05F * level, 0.6F, cam, time, 0);
    }

    /** A thrown drop of its fire: the tip trails where {@code back} points. */
    public static void bolt(CoreShape.Sink out, float r, float time, float[] back, float[] cam) {
        flame(out, new float[3], r, r * 0.9F, back, time * 3, 1, 0, unit(cam[0], cam[1], cam[2]), 16, 14, 1);
        CoreShape.halo(out, r * 1.6F, 0.5F, 0.6F, cam, time, 0);
    }

    // ------------------------------------------------------------------ the flame

    /** Radius of a flame at height q = 0..1 above its widest place, as a part of the full radius: round, then drawn out to a tip. */
    private static float profile(float q) {
        return (float) Math.pow(1 - q, 1.2) * (1 + 1.05F * q);
    }

    /** Middle line of the flame at q: the higher, the more it lags, and a slow wave runs up it. */
    private static float[] spine(float[] at, float r, float high, float[] lean, float time, float q) {
        float w = q * q * r * (0.30F + 0.10F * high / r);
        return new float[]{at[0] + lean[0] * q * q + w * (float) Math.sin(time * 0.13F - q * 3.2F), at[1] + q * high + lean[1] * q * q,
                at[2] + lean[2] * q * q + w * (float) Math.cos(time * 0.10F - q * 2.7F)};
    }

    /** Flickering of the surface: folds that travel up, strongest near the tip. */
    private static float fold(float a, float q, float time) {
        return 1 + (0.03F + 0.27F * Math.max(0, q)) * ((float) Math.sin(3 * a + time * 0.09F - q * 5) * 0.6F + (float) Math.sin(2 * a - time * 0.13F + q * 7) * 0.4F);
    }

    /** @param heat 0..1, how hot its middle is; @param blue how strongly the bottom burns blue; @param cut nothing is drawn above this height */
    private static void flame(CoreShape.Sink out, float[] at, float r, float high, float[] lean, float time, float heat, float blue, float[] view, int rings, int segs, float cut) {
        int low = rings / 4;
        float[][][] p = new float[rings + 1][segs][3];
        float[] qs = new float[rings + 1];
        for (int j = 0; j <= rings; j++) {
            // the first quarter is the round bottom, the rest is the rising part
            float q, k;
            if (j < low) {
                float b = (float) (Math.PI / 2 * (1 - j / (float) low));
                q = -(float) Math.sin(b);
                k = (float) Math.cos(b);
            } else {
                q = (j - low) / (float) (rings - low);
                k = profile(q);
            }
            qs[j] = q;
            float[] c = q < 0 ? new float[]{at[0], at[1] + q * r * 0.92F, at[2]} : spine(at, r, high, lean, time, q);
            for (int i = 0; i < segs; i++) {
                float a = i * 6.2831853F / segs, d = r * k * fold(a, q, time);
                p[j][i][0] = c[0] + (float) Math.cos(a) * d;
                p[j][i][1] = c[1];
                p[j][i][2] = c[2] + (float) Math.sin(a) * d;
            }
        }
        for (int j = 0; j < rings; j++) {
            float q = (qs[j] + qs[j + 1]) / 2;
            if (q > cut) break;
            for (int i = 0; i < segs; i++) {
                int n = (i + 1) % segs;
                float[] v = join(p[j][i], p[j][n], p[j + 1][n], p[j + 1][i]);
                float a = (i + 0.5F) * 6.2831853F / segs;
                // towards the eye it is thick and bright, at the edge thin and red
                float slope = q < 0 ? q : 0.35F, l = (float) Math.sqrt(1 + slope * slope);
                float front = Math.max(0, ((float) Math.cos(a) * view[0] + (float) Math.sin(a) * view[2] + slope * view[1]) / l);
                float k = heat * (0.42F + 0.62F * front * front) - 0.46F * Math.max(0, q) + 0.07F * (float) Math.sin(a * 2 + time * 0.12F - q * 8);
                int c = ramp(k);
                if (blue > 0) {
                    // blue heat at the coal: it creeps up in uneven licks and mostly along the edges, so it never makes a straight band
                    float lick = 0.16F * (float) Math.sin(a * 3 + time * 0.07F) + 0.11F * (float) Math.sin(a * 5 - time * 0.11F) + 0.06F * (float) Math.sin(a * 9 + time * 0.17F);
                    float h = Math.max(0, Math.min(1, (blue * 0.95F - 1.05F - q + lick) * 0.95F)) * (1 - 0.72F * front);
                    c = CoreShape.mix(c, CoreShape.mix(0x4F86E0, 0xBFE6FF, front), h * h * (3 - 2 * h));
                }
                out.solid(v, 0, 1, 0, c, 1);
            }
        }
        // the soft edge: a band of light to both sides of the silhouette
        float[] s = unit(-view[2], 0, view[0]);
        int rgb = CoreShape.mix(0xFF6A18, 0xFFB040, heat);
        for (int j = low / 2; j < rings && qs[j] < cut; j++) for (int e = -1; e <= 1; e += 2) {
            float[] v = new float[12];
            for (int k = 0; k < 2; k++) {
                float q = qs[j + k], w = r * (q < 0 ? (float) Math.sqrt(1 - q * q) : profile(q)), wide = r * 0.34F * (q < 0 ? 1 + q * 0.6F : (1 - q) * (1 + 0.6F * q));
                float[] c = q < 0 ? new float[]{at[0], at[1] + q * r * 0.92F, at[2]} : spine(at, r, high, lean, time, q);
                for (int x = 0; x < 3; x++) {
                    v[(k == 0 ? 0 : 9) + x] = c[x] + s[x] * e * w * 0.9F;
                    v[(k == 0 ? 3 : 6) + x] = c[x] + s[x] * e * (w + wide);
                }
            }
            float b0 = 0.36F * heat * Math.min(1, (j - low / 2) / (low * 0.6F)), b1 = 0.36F * heat * Math.min(1, (j + 1 - low / 2) / (low * 0.6F));
            out.light(v, rgb, b0, 0, 0, b1);
        }
    }

    private static int ramp(float k) {
        int[] c = {0x9A2408, RED, ORANGE, AMBER, YELLOW, WHITE};
        k = Math.max(0, Math.min(0.999F, k)) * (c.length - 1);
        return CoreShape.mix(c[(int) k], c[(int) k + 1], k - (int) k);
    }

    // ------------------------------------------------------------------ the coal

    /** The coal it was born from: dark crust, glowing cracks. The flame sits on it like on a wick. */
    private static void coal(CoreShape.Sink out, float r, float level, float blue, float time, float[] view) {
        int rings = 9, segs = 14;
        float d = r * 0.80F, y0 = -r * 0.72F, beat = 0.5F + 0.5F * (float) Math.sin(time * 0.09F);
        for (int j = 0; j < rings; j++) for (int i = 0; i < segs; i++) {
            float[][] q = new float[4][];
            for (int k = 0; k < 4; k++) {
                int jj = j + (k > 1 ? 1 : 0), ii = (i + (k == 1 || k == 2 ? 1 : 0)) % segs;
                float b = (float) (jj * Math.PI / rings), a = ii * 6.2831853F / segs;
                float lump = 0.92F + 0.10F * (float) Math.sin(ii * 2.1F + jj * 1.3F) + 0.06F * (float) Math.sin(ii * 4.7F - jj * 2.9F);
                if (jj == 0 || jj == rings) lump = 0.95F;
                q[k] = new float[]{(float) (Math.cos(a) * Math.sin(b)) * d * lump, y0 - (float) Math.cos(b) * d * 0.62F * lump, (float) (Math.sin(a) * Math.sin(b)) * d * lump};
            }
            int h = (i * 7 + j * 13 + i * j * 5) % 11;
            boolean crack = h < 3;
            int c = crack ? CoreShape.mix(0xE8601A, 0xFFC24E, beat * (h + 1) / 3F) : CoreShape.mix(0x2A1814, 0x5E3426, h / 11F);
            if (crack && h < 3 * blue) c = CoreShape.mix(c, 0x5CD0F8, 0.85F);
            out.solid(join(q[0], q[1], q[2], q[3]), 0, 1, 0, c, crack ? 1 : 0.75F);
        }
    }

    // ------------------------------------------------------------------ the face

    /** Tall soft eyes with a glint, drawn on the body itself. They blink, and narrow a little when it rushes. */
    private static void eyes(CoreShape.Sink out, float r, float high, float time, float[] face, float[] sway) {
        float beat = time % 113, open = beat < 5 ? Math.abs(beat - 2.5F) / 2.5F : beat > 101 && beat < 105 ? Math.abs(beat - 103) / 2 : 1;
        float rush = Math.min(0.35F, (Math.abs(sway[0]) + Math.abs(sway[2])) * 1.2F);
        open = Math.max(0.10F, open * (1 - rush));
        float flat = (float) Math.sqrt(face[0] * face[0] + face[2] * face[2]);
        float turn = (float) Math.atan2(face[2], face[0]), up = Math.max(-0.30F, Math.min(0.42F, face[1] * 0.45F));
        if (flat < 1.0E-3F) turn = (float) Math.PI / 2;
        float mid = 0.10F + up * 0.32F;                                  // height on the flame, in parts of it
        for (int e = -1; e <= 1; e += 2) {
            float a = turn + e * 0.40F;
            ellipse(out, r, high, time, sway, a, mid, 0.15F, 0.125F * open, 1.035F, 0x32110A);
            if (open > 0.5F) ellipse(out, r, high, time, sway, a + 0.055F, mid + 0.050F * open, 0.05F, 0.034F, 1.055F, 0xFFF3D0);
        }
    }

    /** A patch on the surface of the body: a, q its middle, da and dq its half sizes. */
    private static void ellipse(CoreShape.Sink out, float r, float high, float time, float[] sway, float a, float q, float da, float dq, float lift, int rgb) {
        int n = 10;
        float[] prevL = null, prevR = null;
        for (int j = 0; j <= n; j++) {
            float t = -1 + 2F * j / n, w = (float) Math.sqrt(Math.max(0, 1 - t * t)) * da;
            if (j == 0 || j == n) w = da * 0.35F;
            float[] left = onBody(r, high, time, sway, a - w, q + t * dq, lift), right = onBody(r, high, time, sway, a + w, q + t * dq, lift);
            if (prevL != null) {
                float[] m0 = onBody(r, high, time, sway, a, q + (t - 2F / n) * dq, lift + 0.01F), m1 = onBody(r, high, time, sway, a, q + t * dq, lift + 0.01F);
                out.solid(join(prevL, m0, m1, left), 0, 1, 0, rgb, 1);
                out.solid(join(m0, prevR, right, m1), 0, 1, 0, rgb, 1);
            }
            prevL = left;
            prevR = right;
        }
    }

    /** A point on the skin of the body: a the angle, q the height; lift 1 lies on it, more stands off. */
    static float[] onBody(float r, float high, float time, float[] sway, float a, float q, float lift) {
        float[] c = q < 0 ? new float[]{0, q * high, 0} : spine(new float[3], r, high, sway, time, q);
        float k = q < 0 ? (float) Math.sqrt(Math.max(0, 1 - Math.pow(q * high / (r * 0.92F), 2))) : profile(q);
        float d = r * k * fold(a, q < 0 ? q * high / (r * 0.92F) : q, time) * lift + r * 0.02F;
        return new float[]{c[0] + (float) Math.cos(a) * d, c[1], c[2] + (float) Math.sin(a) * d};
    }

    // ------------------------------------------------------------------ helpers

    /** A four-pointed spark that always faces the eye. */
    private static void glint(CoreShape.Sink out, float x, float y, float z, float s, int rgb, float b, float[] view) {
        float[] a = unit(-view[2], 0, view[0]);
        float[] u = {a[1] * view[2] - a[2] * view[1], a[2] * view[0] - a[0] * view[2], a[0] * view[1] - a[1] * view[0]};
        for (int k = 0; k < 2; k++) {
            float w = k == 0 ? s : s * 0.38F, h = k == 0 ? s * 0.38F : s;
            float[] v = {x - a[0] * w, y - a[1] * w, z - a[2] * w, x - u[0] * h, y - u[1] * h, z - u[2] * h,
                    x + a[0] * w, y + a[1] * w, z + a[2] * w, x + u[0] * h, y + u[1] * h, z + u[2] * h};
            out.light(v, rgb, b, b, b, b);
        }
    }

    private static float[] join(float[] a, float[] b, float[] c, float[] d) {
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }

    private static float[] unit(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1.0E-5F ? new float[]{1, 0, 0} : new float[]{x / l, y / l, z / l};
    }

    private WispShape() {}
}
