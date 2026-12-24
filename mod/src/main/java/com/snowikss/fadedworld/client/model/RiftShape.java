package com.snowikss.fadedworld.client.model;

/**
 * A tear in the air above broken ground. Its opening always turns to the eye, but what is behind it does not:
 * the depths slide past the edges when the player walks around, as if it were a window. No Minecraft classes here, so that previews can draw it.
 */
public final class RiftShape {
    /** One pixel of the opening, and how many of them it is high. */
    private static final float PX = 0.125F;
    private static final int ROWS = 30, HALF = 9;
    private static final int[] EARTH = {0x4A3A2C, 0x5E4A36, 0x3C3A44, 0x56525E, 0x4C6A34, 0x2C2834};

    private RiftShape() {}

    /**
     * @param open   0 = shut, 1 = wide open
     * @param sealed 0..1, how much of the work of closing it is done: it narrows and its edges turn from violet to gold
     * @param cam    the eye, counted from the middle of the ground under the tear
     * @param beam   height of the pillar of light in blocks
     */
    public static void draw(CoreShape.Sink out, float open, float sealed, float time, float[] cam, float beam) {
        if (open <= 0.01F) return;
        float flat = (float) Math.sqrt(cam[0] * cam[0] + cam[2] * cam[2]);
        float yaw = (float) Math.atan2(cam[0], cam[2]);
        float sx = (float) Math.cos(yaw), sz = (float) -Math.sin(yaw);     // to the right as the eye sees it
        ground(out, open, sealed, time);
        shards(out, open, sealed, time);
        opening(out, open, sealed, time, sx, sz, yaw, (float) Math.atan2(cam[1] - 2, Math.max(0.5F, flat)));
        halo(out, open, sealed, time, sx, sz);
        pillar(out, open, sealed, time, sx, sz, flat, beam);
    }

    // ------------------------------------------------------------------ the opening

    private static float half(int row, int side, float open, float sealed, float time) {
        float u = (row + 0.5F) / ROWS;
        float lens = (float) Math.pow(Math.sin(Math.PI * Math.pow(u, 0.85)), 0.8);
        float torn = 0.62F + 0.62F * h(row / 2, side, 3) + 0.16F * (float) Math.sin(time * 0.09F + row * 0.8F + side * 2);
        return HALF * 0.78F * lens * torn * open * (1 - 0.72F * sealed);
    }

    /** The tear is not straight: it goes up in jerks. */
    private static float bend(int row) {
        return (float) (Math.sin(row * 0.42F) * 1.6F + (h(row / 3, 7, 5) - 0.5F) * 3.2F);
    }

    private static void opening(CoreShape.Sink out, float open, float sealed, float time, float sx, float sz, float yaw, float up) {
        int rim = warm(0xC9A4FF, 0xFFE0A0, sealed), glow = warm(0x7A35D8, 0xD98A30, sealed);
        for (int r = 0; r < ROWS; r++) {
            int c = Math.round(bend(r)), l = c - Math.round(half(r, 0, open, sealed, time)), q = c + Math.round(half(r, 1, open, sealed, time));
            if (q <= l) continue;
            for (int x = l; x < q; x++) {
                int edge = Math.min(Math.min(x - l, q - 1 - x), Math.min(inside(x, r - 1, open, sealed, time), inside(x, r + 1, open, sealed, time)));
                int rgb;
                float light;
                if (edge <= 0) {
                    rgb = CoreShape.mix(rim, glow, 0.45F * h(x, r, (int) (time / 5)));
                    light = 1;
                } else {
                    rgb = depth(x, r, yaw, up, time, sealed);
                    if (edge == 1) rgb = CoreShape.mix(rgb, glow, 0.55F);
                    light = 1;
                }
                // The middle lies deeper than the rim.
                float back = -Math.min(edge, 4) * 0.05F, y = 0.22F + r * PX, a = x * PX, b = a + PX;
                float bx = sz * -back, bz = sx * back;
                out.solid(new float[]{a * sx + bx, y, a * sz + bz, b * sx + bx, y, b * sz + bz, b * sx + bx, y + PX, b * sz + bz, a * sx + bx, y + PX, a * sz + bz}, 0, 1, 0, rgb, light);
            }
        }
    }

    private static int inside(int x, int r, float open, float sealed, float time) {
        if (r < 0 || r >= ROWS) return 0;
        int c = Math.round(bend(r)), l = c - Math.round(half(r, 0, open, sealed, time)), q = c + Math.round(half(r, 1, open, sealed, time));
        return Math.max(0, Math.min(x - l + 1, q - x));
    }

    /** Three skies one behind another; the deeper one slides more when the eye moves. */
    private static int depth(int x, int r, float yaw, float up, float time, float sealed) {
        int rgb = 0x0B0616;
        for (int k = 0; k < 3; k++) {
            float far = 5 + k * 11, u = x + yaw * far, v = r - up * far - time * (0.035F - k * 0.009F);
            float n = noise(u * 0.17F, v * 0.13F, 11 + k) * 0.65F + noise(u * 0.42F, v * 0.36F, 17 + k) * 0.35F;
            float cloud = clamp((n - 0.50F - k * 0.03F) * 2.5F);
            rgb = CoreShape.mix(rgb, k == 0 ? 0x54209A : k == 1 ? 0x2A2C86 : 0x7A2468, cloud * (0.75F - k * 0.15F));
            int ix = (int) Math.floor(u), iy = (int) Math.floor(v);
            if (h(ix, iy, 31 + k) > 0.975F) rgb = CoreShape.mix(rgb, k == 2 ? 0xFFE8FF : 0xB9A0FF, 0.55F + 0.45F * (float) Math.sin(time * 0.1F + ix * 3 + iy));
        }
        return CoreShape.mix(rgb, 0xFFB050, sealed * 0.25F);
    }

    private static void halo(CoreShape.Sink out, float open, float sealed, float time, float sx, float sz) {
        int rgb = warm(0x6A28D8, 0xE09038, sealed);
        float beat = 0.85F + 0.15F * (float) Math.sin(time * 0.11F), w = (0.55F + 0.5F * open) * (1 - 0.3F * sealed), y = 0.22F + ROWS * PX / 2;
        int n = 28;
        float[] ring = {0, 1.0F, 1.7F, 2.7F}, a = {0.40F, 0.34F, 0.12F, 0};
        for (int i = 0; i < n; i++) {
            double p = i * Math.PI * 2 / n, q = (i + 1) * Math.PI * 2 / n;
            for (int k = 0; k < 3; k++) {
                float[] v = new float[12];
                put(v, 0, Math.cos(p) * ring[k] * w, y + Math.sin(p) * ring[k] * (1.25 + 0.65 / (0.35 + ring[k])), sx, sz);
                put(v, 3, Math.cos(q) * ring[k] * w, y + Math.sin(q) * ring[k] * (1.25 + 0.65 / (0.35 + ring[k])), sx, sz);
                put(v, 6, Math.cos(q) * ring[k + 1] * w, y + Math.sin(q) * ring[k + 1] * (1.25 + 0.65 / (0.35 + ring[k + 1])), sx, sz);
                put(v, 9, Math.cos(p) * ring[k + 1] * w, y + Math.sin(p) * ring[k + 1] * (1.25 + 0.65 / (0.35 + ring[k + 1])), sx, sz);
                // a little behind the opening, or it would wash out the depths
                for (int j = 0; j < 12; j += 3) {
                    v[j] += sz * 0.35F;
                    v[j + 2] -= sx * 0.35F;
                }
                float s = beat * open;
                out.light(v, rgb, a[k] * s, a[k] * s, a[k + 1] * s, a[k + 1] * s);
            }
        }
    }

    private static void put(float[] v, int i, double side, double y, float sx, float sz) {
        v[i] = (float) side * sx;
        v[i + 1] = (float) y;
        v[i + 2] = (float) side * sz;
    }

    // ------------------------------------------------------------------ the pillar that is seen from afar

    private static void pillar(CoreShape.Sink out, float open, float sealed, float time, float sx, float sz, float dist, float beam) {
        int rgb = warm(0x7030E0, 0xE09038, sealed), core = warm(0xD0B4FF, 0xFFE2B0, sealed);
        float wide = Math.max(1, dist / 26), k = open * (1 - 0.4F * sealed);
        int n = 22;
        float x0 = 0, y0 = 3.2F;
        for (int i = 1; i <= n; i++) {
            float u = i / (float) n, y = 3.2F + (beam - 3.2F) * u * u;
            float x = (float) Math.sin(time * 0.035F - y * 0.11F) * 0.28F * wide * Math.min(1, u * 4);
            float p = (i - 1) / (float) n;
            for (int q = 0; q < 2; q++) {
                float w0 = (q == 0 ? 0.95F : 0.16F) * wide * (1 + p * 0.8F), w1 = (q == 0 ? 0.95F : 0.16F) * wide * (1 + u * 0.8F);
                float throb = 0.8F + 0.2F * (float) Math.sin(time * 0.12F - y * 0.35F);
                float a0 = (q == 0 ? 0.42F : 0.75F) * k * (1 - p) * throb, a1 = (q == 0 ? 0.42F : 0.75F) * k * (1 - u) * throb;
                for (int s = -1; s <= 1; s += 2) {
                    float[] v = new float[12];
                    put(v, 0, x0, y0, sx, sz);
                    put(v, 3, x0 + w0 * s, y0, sx, sz);
                    put(v, 6, x + w1 * s, y, sx, sz);
                    put(v, 9, x, y, sx, sz);
                    out.light(v, q == 0 ? rgb : core, a0, 0, 0, a1);
                }
            }
            x0 = x;
            y0 = y;
        }
    }

    // ------------------------------------------------------------------ earth

    private static void ground(CoreShape.Sink out, float open, float sealed, float time) {
        int glow = warm(0xA868FF, 0xFFC878, sealed);
        // slabs of the ground pushed up around the wound
        for (int i = 0; i < 11; i++) {
            double a = i * Math.PI * 2 / 11 + h(i, 1, 41) * 0.4;
            float d = 0.55F + 0.45F * h(i, 2, 41), s = 0.16F + 0.15F * h(i, 3, 41);
            box(out, (float) Math.cos(a) * d, 0.02F + 0.12F * h(i, 4, 41) * open, (float) Math.sin(a) * d, s, 0.13F + 0.2F * h(i, 5, 41), s * 0.75F,
                    (float) -a, 0.45F + 0.5F * h(i, 6, 41) * open, EARTH[i % EARTH.length]);
        }
        // cracks that run away from it, lit from below
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7 + h(i, 1, 51) * 0.6;
            float x = 0, z = 0, w = 0.13F;
            for (int j = 0; j < 4; j++) {
                float len = (0.35F + 0.3F * h(i, j, 52)) * open;
                a += (h(i, j, 53) - 0.5) * 1.3;
                float x1 = x + (float) Math.cos(a) * len, z1 = z + (float) Math.sin(a) * len, w1 = w * 0.68F;
                float px = (float) -Math.sin(a), pz = (float) Math.cos(a), y = 0.025F + i * 0.001F;
                float beat = 0.6F + 0.4F * (float) Math.sin(time * 0.12F - j * 0.9F + i);
                out.solid(new float[]{x + px * w, y, z + pz * w, x1 + px * w1, y, z1 + pz * w1, x1 - px * w1, y, z1 - pz * w1, x - px * w, y, z - pz * w}, 0, 1, 0, 0x120A1C, 0);
                float v = w * 0.4F, v1 = w1 * 0.4F;
                out.solid(new float[]{x + px * v, y + 0.006F, z + pz * v, x1 + px * v1, y + 0.006F, z1 + pz * v1, x1 - px * v1, y + 0.006F, z1 - pz * v1, x - px * v, y + 0.006F, z - pz * v}, 0, 1, 0,
                        CoreShape.mix(0x3A1470, glow, beat), 1);
                x = x1;
                z = z1;
                w = w1;
            }
        }
    }

    /** Clods that have come loose and circle the tear; the nearer they are, the faster. */
    private static void shards(CoreShape.Sink out, float open, float sealed, float time) {
        for (int i = 0; i < 17; i++) {
            float d = (0.95F + 1.1F * h(i, 1, 61)) * (1 - 0.35F * sealed), y = 0.5F + 3.4F * h(i, 2, 61) + 0.12F * (float) Math.sin(time * 0.05F + i * 1.9F);
            float a = i * 2.39996F + time * 0.022F / d, s = (0.05F + 0.13F * h(i, 3, 61) * h(i, 4, 61) + 0.03F) * open;
            box(out, (float) Math.cos(a) * d, y * (0.3F + 0.7F * open) * (1 - 0.35F * sealed), (float) Math.sin(a) * d, s, s * (0.6F + 0.5F * h(i, 5, 61)), s * 0.9F,
                    time * 0.03F * (i % 2 == 0 ? 1 : -1) + i, time * 0.021F + i * 2, EARTH[(i * 5 + 1) % EARTH.length]);
        }
    }

    private static final int[][] SIDES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
    private static final float[][] NORMALS = {{0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}};

    /** Turned by pitch about its x axis, then by yaw about the vertical. */
    private static void box(CoreShape.Sink out, float x, float y, float z, float hx, float hy, float hz, float yaw, float pitch, int rgb) {
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float[][] c = new float[8][];
        for (int i = 0; i < 8; i++) {
            c[i] = turn((i & 1) == 0 ? -hx : hx, (i & 2) == 0 ? -hy : hy, (i & 4) == 0 ? -hz : hz, cy, sy, cp, sp);
            c[i][0] += x;
            c[i][1] += y;
            c[i][2] += z;
        }
        for (int f = 0; f < 6; f++) {
            float[] v = new float[12], n = turn(NORMALS[f][0], NORMALS[f][1], NORMALS[f][2], cy, sy, cp, sp);
            for (int i = 0; i < 4; i++) System.arraycopy(c[SIDES[f][i]], 0, v, i * 3, 3);
            out.solid(v, n[0], n[1], n[2], CoreShape.mix(rgb, f % 2 == 0 ? 0x000000 : 0xFFFFFF, 0.05F), 0);
        }
    }

    private static float[] turn(float x, float y, float z, float cy, float sy, float cp, float sp) {
        float b = y * cp - z * sp, c = y * sp + z * cp;
        return new float[]{x * cy + c * sy, b, -x * sy + c * cy};
    }

    // ------------------------------------------------------------------ helpers

    /** From violet to gold by way of white: straight across it would be pink. */
    private static int warm(int violet, int gold, float k) {
        return k < 0.5F ? CoreShape.mix(violet, 0xFFF0DC, k * 2) : CoreShape.mix(0xFFF0DC, gold, k * 2 - 1);
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    private static float h(int a, int b, int c) {
        int n = a * 374761393 + b * 668265263 + c * 1274126177;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535F;
    }

    private static float noise(float x, float y, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = h(ix, iy, seed) * (1 - fx) + h(ix + 1, iy, seed) * fx, b = h(ix, iy + 1, seed) * (1 - fx) + h(ix + 1, iy + 1, seed) * fx;
        return a * (1 - fy) + b * fy;
    }
}
