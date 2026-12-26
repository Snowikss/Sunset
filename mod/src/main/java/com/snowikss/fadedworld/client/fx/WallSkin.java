package com.snowikss.fadedworld.client.fx;

/**
 * The surface of the Wall of Darkness seen from near: slow strands of smoke at three depths, dim veins under them, and rings that
 * run from the place where the player stands. Everything is plain colour on a fine net, because shader packs light and fog whatever
 * has a texture. No classes of the game here: the picture can be drawn without it.
 */
public final class WallSkin {
    public interface Sink {
        void vertex(double x, double y, double z, float r, float g, float b, float a);
    }

    /** How much the Wall bends inward at an angle, in blocks. */
    public interface Bend {
        double at(double angle);
    }

    /** How much of the surface is missing at an angle and a height, 0 to 1: torn places. */
    public interface Hole {
        double at(double angle, double y);
    }

    public static Hole hole = (angle, y) -> 0;

    /**
     * @param cx    middle of the light
     * @param x     the eyes
     * @param yaw   where the eyes look, as an angle around the vertical axis: atan2(z, x)
     * @param tone  multiplier of brightness
     */
    public record View(double cx, double cz, double radius, double x, double y, double z, double yaw, float time, float tone) {}

    /** Depth behind the edge of the light, size of a cell, half of the width, strength. The far one is drawn first. */
    private static final double[][] SHEETS = {{4.3, 0.8, 30, 0.8}, {2.1, 0.5, 19, 0.65}, {0.25, 0.34, 12, 0.5}};
    /** The same from the other side: there the Wall is a curtain of light in front of the solid one. */
    private static final double[] OUTER = {5.75, 6.5, 7.4};
    /** How far behind the edge of the light the solid curtain stands. */
    public static final double BACK = 5.6;
    private static final int LOW = 8;
    private static final double HIGH = 13;

    /** How strongly the near surface is seen from this distance to the edge. */
    public static float presence(double edge) {
        return (float) clamp((26 - Math.abs(edge)) / 12);
    }

    /** From how far the light is seen in the Darkness, and how strongly: a dim glow leads home. */
    public static float glow(double distance) {
        double k = clamp((66 - distance) / 54);
        return (float) (k * k);
    }

    /** The light melts away where the Wall turns its side to the eyes, so the round of it has no hard edge. */
    public static float facing(double cx, double cz, double x, double z, double eyeX, double eyeZ) {
        double nx = x - cx, nz = z - cz, dx = eyeX - x, dz = eyeZ - z;
        return (float) ease(clamp((nx * dx + nz * dz) / Math.max(0.01, Math.hypot(nx, nz) * Math.hypot(dx, dz)) * 1.15));
    }

    public static int sheets() {
        return SHEETS.length;
    }

    public static void sheet(Sink out, View v, Bend bend, int index) {
        double[] sheet = SHEETS[index];
        double dx = v.x - v.cx, dz = v.z - v.cz, from = Math.hypot(dx, dz);
        boolean light = from > v.radius + BACK;
        float seen = light ? glow(from - v.radius - BACK) : presence(v.radius - from);
        if (seen <= 0 || v.radius < 4) return;
        double r = v.radius + (light ? OUTER[index] : sheet[0]), here = Math.atan2(dz, dx), away = Math.abs(r - from);
        int around = Math.max(16, (int) Math.round(Math.PI * 2 * r / sheet[1]));
        double step = Math.PI * 2 / around;
        int middle = (int) Math.round(here / step), half = Math.min(around / 2, (int) Math.ceil(sheet[2] / sheet[1]));
        // Rows hold to the world, not to the eyes: otherwise the smoke would tremble when the player jumps.
        int bottom = (int) Math.floor((v.y - LOW) / sheet[1]), rows = (int) Math.ceil((LOW + HIGH) / sheet[1]);
        double touch = clamp((9 - away) / 8);
        Row last = null;
        for (int i = middle - half; i <= middle + half; i++) {
            double a = i * step, side = Math.IEEEremainder(a - here, Math.PI * 2) * r;
            double wx = v.cx + Math.cos(a) * r, wz = v.cz + Math.sin(a) * r;
            // Columns behind the back are not worth counting.
            double off = Math.abs(Math.IEEEremainder(Math.atan2(wz - v.z, wx - v.x) - v.yaw, Math.PI * 2));
            if (off > 1.25 && Math.hypot(wx - v.x, wz - v.z) > 3) {
                last = null;
                continue;
            }
            Row row = new Row(rows + 1);
            double sides = clamp((sheet[2] - Math.abs(side)) / (sheet[2] * 0.5)), bent = light ? 0 : bend.at(a);
            if (light) sides *= facing(v.cx, v.cz, wx, wz, v.x, v.z);
            for (int k = 0; k <= rows; k++) {
                double y = (bottom + k) * sheet[1], up = y - v.y;
                double far = Math.sqrt(side * side + up * up);
                double fade = sides * clamp((HIGH - up) / 7) * clamp((up + LOW) / 2);
                double ring = Math.sin(far * 1.7 - v.time * 0.16) * Math.exp(-far / 4.5) * touch;
                if (light) ring *= 0.4;
                double swell = 0.5 * (vary(wx * 0.22, y * 0.2 - v.time * 0.006, wz * 0.22 + index * 9) - 0.5) + ring * 0.22 + touch * 0.35 * Math.exp(-far * far / 9);
                double rr = light ? Math.max(r + swell, v.radius + BACK + 0.05) : r - bent - swell;
                row.x[k] = v.cx + Math.cos(a) * rr;
                row.y[k] = y;
                row.z[k] = v.cz + Math.sin(a) * rr;
                double close = clamp((Math.sqrt(sq(row.x[k] - v.x) + sq(up) + sq(row.z[k] - v.z)) - 0.5) / 1.6);
                close *= 1 - hole.at(a, y);
                if (fade * close <= 0.004) continue;
                if (light) shine(row, k, v, index, wx, y, wz, ring, fade * close * seen);
                else paint(row, k, v, index, wx, y, wz, ring, fade * close * seen * sheet[3]);
            }
            if (last != null) join(out, last, row, rows);
            last = row;
        }
    }

    private static void paint(Row row, int k, View v, int index, double x, double y, double z, double ring, double strength) {
        double t = v.time * 0.0045, shift = index * 31.7;
        // The smoke is drawn along itself: one slow noise pulls the other one out of shape.
        double wx = vary(x * 0.16 + shift, y * 0.13 - t * 1.6, z * 0.16) - 0.5, wy = vary(x * 0.19 - shift, y * 0.12 + t, z * 0.19 + 40) - 0.5;
        double px = x + wx * 7 + ring * 1.1, py = y + wy * 9 + ring * 0.8, pz = z - wx * 7 + ring * 1.1;
        double body = vary(px * 0.30 + shift, py * 0.12 - t * 3, pz * 0.30);
        double strand = 1 - Math.abs(vary(px * 0.72, py * 0.15 - t * 4 + shift, pz * 0.72) * 2 - 1);
        strand = strand * strand * strand;
        double smoke = clamp(body * 1.6 - 0.5) * 0.4 + strand * clamp(body * 2.2 - 0.55) * 0.95;
        double vein = 1 - Math.abs(vary(px * 0.27 + 70, py * 0.21 + t * 1.5, pz * 0.27 + shift) * 2 - 1);
        vein = Math.pow(vein, 26) * clamp(vary(x * 0.09, y * 0.09 + v.time * 0.012, z * 0.09 + 90) * 3 - 1.5);
        double crest = Math.max(0, ring) * 0.3, a = clamp(smoke + vein * 0.7 + crest);
        double hot = a <= 0 ? 0 : clamp(vein * 0.7 / a);
        row.a[k] = (float) (a * strength);
        row.r[k] = (float) (0.255 + hot * 0.21) * v.tone;
        row.g[k] = (float) (0.225 + hot * 0.04) * v.tone;
        row.b[k] = (float) (0.315 + hot * 0.27) * v.tone;
    }

    /** Folds of light that rise and sway. */
    private static void shine(Row row, int k, View v, int index, double x, double y, double z, double ring, double strength) {
        double t = v.time * 0.006, shift = index * 23.3;
        double wx = vary(x * 0.14 + shift, y * 0.08 - t, z * 0.14) - 0.5, wz = vary(x * 0.14 - shift, y * 0.08 - t * 0.7, z * 0.14 + 50) - 0.5;
        double px = x + wx * 6 + ring, pz = z + wz * 6 + ring;
        double fold = 1 - Math.abs(vary(px * 0.40 + shift, y * 0.05 - t * 1.4, pz * 0.40) * 2 - 1);
        double thread = 1 - Math.abs(vary(px * 1.0, y * 0.07 - t * 3, pz * 1.0 + shift) * 2 - 1);
        double veil = vary(x * 0.12, y * 0.10 - t * 2, z * 0.12 + shift);
        double low = clamp(1.05 - (y - v.y + 2) / 15);
        double a = clamp((fold * fold * fold * 0.5 + Math.pow(thread, 6) * 0.6 * veil + veil * 0.08 + Math.max(0, ring) * 0.12) * low), hot = clamp(fold * fold * thread * 1.3);
        row.a[k] = (float) (a * strength * 0.55);
        row.r[k] = 1.0F * v.tone;
        row.g[k] = (float) (0.74 + hot * 0.18) * v.tone;
        row.b[k] = (float) (0.38 + hot * 0.34) * v.tone;
    }

    private static void join(Sink out, Row p, Row q, int rows) {
        for (int k = 0; k < rows; k++) {
            if (p.a[k] + p.a[k + 1] + q.a[k] + q.a[k + 1] < 0.012F) continue;
            // The seam between the two triangles goes along the smoke, not across it.
            if (Math.abs(p.a[k] - q.a[k + 1]) < Math.abs(q.a[k] - p.a[k + 1])) {
                p.put(out, k);
                q.put(out, k);
                q.put(out, k + 1);
                p.put(out, k + 1);
            } else {
                q.put(out, k);
                q.put(out, k + 1);
                p.put(out, k + 1);
                p.put(out, k);
            }
        }
    }

    /** Half of the width of the one who stands inside the Wall, from the feet to the top of the head. */
    private static final double[] SHAPE = {0.05, 0.08, 0.10, 0.12, 0.13, 0.15, 0.18, 0.21, 0.24, 0.26, 0.27, 0.28, 0.29, 0.30, 0.31, 0.27, 0.09, 0.06, 0.07, 0.12, 0.14, 0.13, 0.08, 0.01};

    /** A dark outline between the sheets: the smoke is lighter than it is. Drawn before the nearest sheet. */
    public static void figure(Sink out, View v, double angle, double feet, float strength) {
        double r = v.radius + 1.3, tall = 3.4;
        double sx = -Math.sin(angle), sz = Math.cos(angle);
        double[] at = new double[2], was = new double[2];
        for (int k = 0; k < SHAPE.length; k++) {
            double h = (double) k / (SHAPE.length - 1), lean = Math.sin(v.time * 0.035 + h * 1.4) * 0.10 * h + Math.sin(v.time * 0.21 + h * 17) * 0.012;
            at[0] = feet + h * tall;
            at[1] = lean;
            if (k > 0) {
                float a0 = strength * (float) clamp((k - 1) / 5.0), a1 = strength * (float) clamp(k / 5.0);
                double w0 = SHAPE[k - 1] * 1.15, w1 = SHAPE[k] * 1.15, soft = 0.13;
                double bx = v.cx + Math.cos(angle) * r, bz = v.cz + Math.sin(angle) * r;
                double[][] cols = {{-w0 - soft, -w1 - soft, 0}, {-w0, -w1, 1}, {w0, w1, 1}, {w0 + soft, w1 + soft, 0}};
                for (int c = 0; c < 3; c++) {
                    double[] p = cols[c], q = cols[c + 1];
                    dark(out, bx, bz, sx, sz, p[0] + was[1], was[0], a0 * (float) p[2]);
                    dark(out, bx, bz, sx, sz, q[0] + was[1], was[0], a0 * (float) q[2]);
                    dark(out, bx, bz, sx, sz, q[1] + at[1], at[0], a1 * (float) q[2]);
                    dark(out, bx, bz, sx, sz, p[1] + at[1], at[0], a1 * (float) p[2]);
                }
            }
            was[0] = at[0];
            was[1] = at[1];
        }
    }

    private static void dark(Sink out, double x, double z, double sx, double sz, double side, double y, float a) {
        out.vertex(x + sx * side, y, z + sz * side, 0.004F, 0.002F, 0.008F, a);
    }

    private static final class Row {
        final double[] x, y, z;
        final float[] r, g, b, a;

        Row(int n) {
            x = new double[n];
            y = new double[n];
            z = new double[n];
            r = new float[n];
            g = new float[n];
            b = new float[n];
            a = new float[n];
        }

        void put(Sink out, int k) {
            out.vertex(x[k], y[k], z[k], r[k], g[k], b[k], a[k]);
        }
    }

    private static final float[] GRAIN = new float[4096];

    static {
        java.util.Random random = new java.util.Random(77);
        for (int i = 0; i < GRAIN.length; i++) GRAIN[i] = random.nextFloat();
    }

    private static double grain(int x, int y, int z) {
        int h = x * 0x1F1F1F1F ^ y * 0x5F356495 ^ z * 0x2C1B3C6D;
        h = (h ^ h >>> 15) * 0x297A2D39;
        return GRAIN[(h ^ h >>> 13) & 4095];
    }

    /** Smooth noise between 0 and 1. */
    private static double vary(double x, double y, double z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = ease(x - ix), fy = ease(y - iy), fz = ease(z - iz);
        double a = mix(fx, grain(ix, iy, iz), grain(ix + 1, iy, iz)), b = mix(fx, grain(ix, iy + 1, iz), grain(ix + 1, iy + 1, iz));
        double c = mix(fx, grain(ix, iy, iz + 1), grain(ix + 1, iy, iz + 1)), d = mix(fx, grain(ix, iy + 1, iz + 1), grain(ix + 1, iy + 1, iz + 1));
        return mix(fz, mix(fy, a, b), mix(fy, c, d));
    }

    private static double ease(double k) {
        return k * k * (3 - 2 * k);
    }

    private static double mix(double k, double a, double b) {
        return a + (b - a) * k;
    }

    private static double sq(double k) {
        return k * k;
    }

    private static double clamp(double k) {
        return k < 0 ? 0 : k > 1 ? 1 : k;
    }

    private WallSkin() {}
}
