package com.snowikss.fadedworld.client.model;

/** A small living ember: a boiling pixel ball with two eyes, a flame for hair and bits of crust circling around it. */
public final class WispShape {
    /** @param face unit direction the ember looks at; @param drift how it moves now, in blocks per tick */
    public static void draw(CoreShape.Sink out, int level, boolean pale, float time, float[] face, float[] drift, float[] cam) {
        float r = 0.075F + 0.012F * level;
        float hop = 1 + 0.04F * (float) Math.sin(time * 0.17F);
        CoreShape.surface(out, r * hop, 0.62F + 0.07F * level, time, true, cam);

        // eyes, with a blink now and then
        float h = Math.max(1.0E-3F, (float) Math.sqrt(face[0] * face[0] + face[2] * face[2]));
        float[] s = {-face[2] / h, 0, face[0] / h};
        float[] u = {s[1] * face[2] - s[2] * face[1], s[2] * face[0] - s[0] * face[2], s[0] * face[1] - s[1] * face[0]};
        if (u[1] < 0) for (int i = 0; i < 3; i++) u[i] = -u[i];
        float open = time % 97 < 4 || time % 97 > 88 && time % 97 < 91 ? 0.12F : 1;
        for (int e = -1; e <= 1; e += 2) {
            float[] v = new float[12];
            float w = r * 0.15F, t = r * 0.27F * open;
            for (int i = 0; i < 3; i++) {
                float c = face[i] * r * hop * 1.03F + s[i] * e * r * 0.40F + u[i] * r * 0.12F;
                v[i] = c - s[i] * w - u[i] * t;
                v[3 + i] = c + s[i] * w - u[i] * t;
                v[6 + i] = c + s[i] * w + u[i] * t;
                v[9 + i] = c - s[i] * w + u[i] * t;
            }
            out.solid(v, 0, 1, 0, 0x2A0E08, 1);
        }

        // flame on top, blown back by movement
        for (int i = 0; i < 7; i++) {
            float a = i * 0.9F, wob = (float) Math.sin(time * 0.31F + i * 2.1F), x = (float) Math.cos(a), z = (float) Math.sin(a);
            float len = r * (i == 0 ? 1.7F : 1.0F + 0.3F * wob) * (1 + 0.06F * level), w = r * 0.34F, off = i == 0 ? 0 : r * 0.42F;
            float[] v = {x * off - z * w, r * 0.72F, z * off + x * w, x * off + z * w, r * 0.72F, z * off - x * w, 0, 0, 0, 0, 0, 0};
            for (int k = 0; k < 2; k++) {
                float q = k == 0 ? 1 : -1;
                v[6 + k * 3] = x * off + q * z * w * 0.15F + wob * r * 0.15F - drift[0] * 2.2F;
                v[7 + k * 3] = r * 0.72F + len;
                v[8 + k * 3] = z * off - q * x * w * 0.15F + wob * r * 0.10F - drift[2] * 2.2F;
            }
            out.light(v, 0xFFA63C, 0.85F, 0.85F, 0.05F, 0.05F);
        }

        // it gathers crust as it grows
        for (int i = 0; i < level - 1; i++) {
            float a = time * 0.05F + i * 6.2831853F / (level - 1), d = r * 1.9F;
            cube(out, (float) Math.cos(a) * d, (float) Math.sin(a * 2 + i) * r * 0.45F, (float) Math.sin(a) * d, r * (0.17F + 0.05F * (i % 3)), a * 1.7F);
        }
        CoreShape.halo(out, r, 0.55F, pale ? 1 : 0.7F, cam, time, 0);
    }

    private static void cube(CoreShape.Sink out, float x, float y, float z, float s, float turn) {
        float c = (float) Math.cos(turn) * s, n = (float) Math.sin(turn) * s;
        float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) {
            float a = (i & 1) * 2 - 1, b = (i >> 1 & 1) * 2 - 1, q = (i >> 2) * 2 - 1;
            p[i] = new float[]{x + a * c - q * n, y + b * s, z + a * n + q * c};
        }
        int[][] f = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int i = 0; i < 6; i++) {
            float[] v = new float[12];
            for (int k = 0; k < 4; k++) System.arraycopy(p[f[i][k]], 0, v, k * 3, 3);
            out.solid(v, 0, 1, 0, i == 3 ? 0x6E4A3A : i % 2 == 0 ? 0x4A302A : 0xB8481C, 0.8F);
        }
    }

    private WispShape() {}
}
