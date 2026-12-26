import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * Paints the background of the main menu: a small ray tracer over a valley of blocks, lit by the Core.
 * Every layer is its own picture, so that the menu can move them apart after the mouse; the Core itself, the clouds
 * in motion, the glints and the embers are drawn live by client/menu/MenuScene.
 * Usage: java tools/gui/MenuArt.java <output folder> [samples, 96] [width, 1408]
 * The camera and the places of the Core and of the lantern are repeated in MenuScene: it reads them from the printed lines.
 */
public class MenuArt {
    // ------------------------------------------------------------------ the world
    static final int X = 512, Y = 128, Z = 512, OX = 256;
    static final byte[] W = new byte[X * Y * Z];
    static final int AIR = 0, GRASS = 1, DIRT = 2, STONE = 3, LOG = 4, BRICK = 5, LAMP = 6, LEAF = 7, ASH = 8, FENCE = 9;
    static final double SEA = 20;
    static final double[] CORE = {21, 45, 100};
    static final double CORE_R = 9.5;
    static final double[] EYE = {0, 33.2, 0};
    static final double PITCH = Math.toRadians(-2.5), FOV = Math.toRadians(50);
    static final List<double[]> lamps = new ArrayList<>();

    static int get(int x, int y, int z) {
        x += OX;
        return x < 0 || x >= X || y < 0 || y >= Y || z < 0 || z >= Z ? AIR : W[(y * Z + z) * X + x];
    }

    static void set(int x, int y, int z, int b) {
        x += OX;
        if (x >= 0 && x < X && y >= 0 && y < Y && z >= 0 && z < Z) W[(y * Z + z) * X + x] = (byte) b;
    }

    static double hash(int x, int y, int s) {
        long h = x * 374761393L + y * 668265263L + s * 2147483647L * 31;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    static double noise(double x, double y, int s) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(ix, iy, s), b = hash(ix + 1, iy, s), c = hash(ix, iy + 1, s), d = hash(ix + 1, iy + 1, s);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    static double fbm(double x, double y, int oct, int s) {
        double v = 0, a = .5, n = 0;
        for (int i = 0; i < oct; i++, x *= 2.03, y *= 2.03, a *= .5) {
            v += a * noise(x, y, s + i);
            n += a;
        }
        return v / n;
    }

    static double smooth(double a, double b, double x) {
        x = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return x * x * (3 - 2 * x);
    }

    static double ground(int x, int z) {
        // a lake between two shores, hills behind it, mountains at the end of the world
        double mid = 6 + 14 * Math.sin(z / 46.0), half = 34 + 10 * Math.sin(z / 27.0 + 1) + 8 * fbm(x / 20.0, z / 20.0, 2, 90);
        double off = Math.abs(x - mid) - half;
        double shore = smooth(-14, 40, off);
        double h = SEA - 5 + shore * (9 + 26 * fbm(x / 48.0, z / 48.0, 4, 11)) * (x < 0 ? .85 : 1.05);
        double back = smooth(128, 190, z);
        h = h * (1 - back) + back * (SEA + 2 + 22 * fbm(x / 60.0, z / 60.0, 4, 21));
        double ridge = 1 - Math.abs(2 * fbm(x / 120.0 + 7, z / 150.0, 5, 31) - 1);
        h += smooth(190, 330, z) * Math.pow(ridge, 2.2) * 74 * (.55 + .45 * smooth(0, 130, Math.abs(x - 40)));
        return h;
    }

    static void build() {
        for (int z = 24; z < Z; z++) for (int x = -OX; x < OX; x++) {
            int h = (int) Math.min(Y - 1, ground(x, z));
            boolean rock = ground(x + 1, z) - h > 2.2 || ground(x - 1, z) - h > 2.2 || h > 62 + 10 * noise(x / 9.0, z / 9.0, 5);
            for (int y = Math.max(0, h - 16); y <= h; y++) set(x, y, z, y < h - 2 || rock ? STONE : y == h ? (h < SEA + 1 || noise(x / 7.0, z / 7.0, 8) > .62 ? ASH : GRASS) : DIRT);
        }
        // the island under the Core: a round floor of bricks with a broken ring of pillars
        int cx = (int) CORE[0], cz = (int) CORE[2], fl = (int) SEA + 2;
        for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) {
            double r = Math.hypot(x, z), rough = 19 + 3 * noise((x + 50) / 5.0, (z + 50) / 5.0, 3);
            if (r < rough) for (int y = fl - 9; y <= fl - (r > 16 ? 1 : 0); y++) set(cx + x, y, cz + z, r > 16 ? STONE : BRICK);
            for (int k = 0; k < 3; k++) if (r < 12 - k * 3) set(cx + x, fl + 1 + k, cz + z, BRICK);
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + .2;
            int px = cx + (int) Math.round(14.5 * Math.cos(a)), pz = cz + (int) Math.round(14.5 * Math.sin(a));
            int tall = 5 + (int) (13 * hash(i, 4, 77));
            for (int y = 1; y <= tall; y++) for (int k = 0; k < 4; k++) if (y < tall || hash(i, k, 5) > .5) set(px + k % 2, fl + y, pz + k / 2, BRICK);
            if (tall < 12) lamp(px, fl + tall + 1, pz - 1);
        }
        // a broken bridge from the near shore to the island
        for (int z = 40; z < cz - 14; z++) {
            int bx = bridge(z);
            boolean gap = z > 60 && z < 64;
            for (int x = -2; x <= 2; x++) if (!gap && !(Math.abs(x) == 2 && hash(x, z, 9) > .8)) set(bx + x, fl, z, BRICK);
            if (z % 9 == 0 && !gap) {
                for (int y = fl - 9; y < fl; y++) for (int x = -1; x <= 1; x++) set(bx + x, y, z, BRICK);
                for (int s = -2; s <= 2; s += 4) {
                    set(bx + s, fl + 1, z, BRICK);
                    set(bx + s, fl + 2, z, FENCE);
                    if (hash(s, z, 2) > .25) lamp(bx + s, fl + 3, z);
                }
            }
        }
        ruin(-41, 74, 9, 17);
        ruin(58, 128, 8, 22);
        ruin(-76, 128, 10, 20);
        SplittableRandom r = new SplittableRandom(5);
        for (int i = 0; i < 1500; i++) {
            int x = r.nextInt(400) - 200, z = 34 + r.nextInt(260), h = (int) ground(x, z);
            if (h > SEA + 1 && h < 60 && get(x, h, z) == GRASS && fbm(x / 30.0, z / 30.0, 2, 60) > .42) tree(x, h + 1, z, r, false);
        }
        // the cliff where the Keeper stands
        for (int x = -30; x < 40; x++) for (int z = 1; z < 24; z++) {
            double edge = 12.6 + 1.6 * noise(x / 3.0 + 40, 1, 71) - Math.max(0, 5 - x) * .55;
            double h = 30.3 - .62 * Math.max(0, 3 - x) + (x > 9 ? .5 * (x - 9) : 0) + .8 * noise(x / 4.0 + 9, z / 4.0, 72);
            if (z < edge) for (int y = 0; y <= (int) h; y++) set(x, y, z, y == (int) h ? (noise(x / 2.0, z / 2.0, 73) > .7 ? ASH : GRASS) : y > h - 3 ? DIRT : STONE);
        }
        SplittableRandom q = new SplittableRandom(12);
        tree(12, top(12, 11), 11, q, true);
    }

    static int bridge(int z) {
        return (int) Math.round(CORE[0] - 1 + 6 * Math.sin((z - 86) / 24.0));
    }

    static int top(int x, int z) {
        int y = Y - 1;
        while (y > 0 && get(x, y, z) == AIR) y--;
        return y + 1;
    }

    static void lamp(int x, int y, int z) {
        set(x, y, z, LAMP);
        lamps.add(new double[]{x + .5, y + .5, z + .5});
    }

    static void ruin(int x, int z, int s, int tall) {
        int h = 0;
        for (int i = 0; i < s; i++) h = Math.max(h, top(x + i, z));
        for (int i = 0; i < s; i++) for (int k = 0; k < s; k++) {
            if (i > 1 && i < s - 2 && k > 1 && k < s - 2) continue;
            double t = tall * (.45 + .75 * noise(i / 2.5 + x, k / 2.5 + z, 44));
            for (int y = h - 12; y < h + t; y++) {
                int up = y - h;
                boolean window = (i == s / 2 || k == s / 2) && up % 7 >= 3 && up % 7 <= 5;
                if (!window) set(x + i, y, z + k, BRICK);
            }
        }
        lamp(x + s / 2, h + 4, z + 2);
    }

    static void tree(int x, int y, int z, SplittableRandom r, boolean big) {
        int tall = big ? 10 : 4 + r.nextInt(6);
        for (int i = -1; i < tall; i++) set(x, y + i, z, LOG);
        int arms = big ? 9 : 3 + r.nextInt(4);
        for (int i = 0; i < arms; i++) {
            double a = r.nextDouble() * 6.283, up = .3 + r.nextDouble() * .7;
            double px = x, py = y + tall * (.45 + .55 * r.nextDouble()), pz = z;
            int len = big ? 4 + r.nextInt(5) : 2 + r.nextInt(3);
            for (int k = 0; k < len; k++) {
                px += Math.cos(a);
                pz += Math.sin(a) * (big ? .4 : 1);
                py += up;
                set((int) Math.round(px), (int) py, (int) Math.round(pz), LOG);
                if (!big && r.nextInt(3) == 0) set((int) Math.round(px), (int) py + 1, (int) Math.round(pz), LEAF);
            }
        }
    }

    // ------------------------------------------------------------------ the Keeper, made of boxes
    record Box(double[] c, double[] h, double[][] m, double[] col, double glow, int tex) {}

    static final List<Box> boxes = new ArrayList<>();
    static double[] KEEPER = {4.9, 0, 8.6}, FLAME = {0, 0, 0};

    static double[][] rot(double yaw, double pitch, double roll) {
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch), cr = Math.cos(roll), sr = Math.sin(roll);
        double[][] a = {{cy, 0, sy}, {0, 1, 0}, {-sy, 0, cy}}, b = {{1, 0, 0}, {0, cp, -sp}, {0, sp, cp}}, c = {{cr, -sr, 0}, {sr, cr, 0}, {0, 0, 1}};
        return mul(mul(a, b), c);
    }

    static double[][] mul(double[][] a, double[][] b) {
        double[][] o = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) o[i][j] += a[i][k] * b[k][j];
        return o;
    }

    /** x, y, z of the pivot and of the middle of the box from it, in pixels of a player's model (32 of them are 1.8 blocks). */
    static double[] part(double px, double py, double pz, double ox, double oy, double oz, double w, double h, double d, double pitch, double roll, double yaw, double[] col, double glow, int tex) {
        double s = 1.8 / 32;
        double[][] body = rot(.22, 0, 0), m = mul(body, rot(yaw, pitch, roll));
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) c[i] = KEEPER[i] + s * (body[i][0] * px + body[i][1] * py + body[i][2] * pz + m[i][0] * ox + m[i][1] * oy + m[i][2] * oz);
        boxes.add(new Box(c, new double[]{w * s / 2, h * s / 2, d * s / 2}, m, col, glow, tex));
        return c;
    }

    static void keeper() {
        KEEPER[1] = top((int) Math.floor(KEEPER[0]), (int) Math.floor(KEEPER[2]));
        double[] cloth = {.20, .13, .11}, dark = {.09, .075, .085}, trim = {.55, .36, .14}, leather = {.17, .10, .06}, brass = {.62, .40, .15};
        part(-2.1, 12, 0, 0, -6, 0, 4, 12, 4, .05, .03, 0, dark, 0, 1);
        part(2.1, 12, 0, 0, -6, 0, 4, 12, 4, -.12, -.03, 0, dark, 0, 1);
        part(-2.1, 12, 0, 0, -10, 0, 4.7, 4.6, 4.7, .05, .03, 0, leather, 0, 1);
        part(2.1, 12, 0, 0, -10, 0, 4.7, 4.6, 4.7, -.12, -.03, 0, leather, 0, 1);
        part(0, 18, 0, 0, 0, 0, 8, 12, 4, 0, 0, 0, dark, 0, 1);
        part(0, 24, 0, 0, 4, .4, 9, 8.6, 9, .06, 0, .1, cloth, 0, 1); // hood
        part(0, 24, 0, 0, 7.6, -1.8, 6.6, 2.4, 6, .22, 0, .1, cloth, 0, 1);
        part(0, 24, 0, 0, -.2, 0, 11.4, 2.4, 6.8, 0, 0, 0, cloth, 0, 1); // shoulders
        part(0, 24, 0, 0, -1.6, 0, 11.8, .7, 7.1, 0, 0, 0, trim, 0, 0);
        // the cloak: strips that the wind takes to the left, each a little further
        for (int i = 0; i < 7; i++) {
            double x = -4.6 + i * 1.53, wind = .20 + .05 * Math.sin(i * 1.7);
            double len = 18 + 1.6 * Math.sin(i * 2.4);
            part(x, 23.5, -2.6, 0, -5, 0, 1.62, 10, .9, wind * .7, -.05, 0, cloth, 0, 1);
            part(x - .4, 13.8, -3.9, 0, -(len - 10) / 2, 0, 1.75, len - 9, .9, wind * 1.7, -.17 - .02 * i, 0, cloth, 0, 1);
            part(x - .4, 13.8, -3.9, 0, -(len - 9), 0, 1.8, .8, 1, wind * 1.7, -.17 - .02 * i, 0, trim, 0, 0);
        }
        part(-5.7, 23, 0, 0, -5, 0, 3.6, 11, 4, .10, .10, 0, cloth, 0, 1); // left arm
        part(-5.7, 23, 0, 0, -11, 0, 3.2, 3, 3.4, .10, .10, 0, leather, 0, 1);
        // the right arm holds the lantern a little out
        part(5.9, 23, 0, 0, -4.5, 0, 3.7, 10, 4, -.75, .62, 0, cloth, 0, 1);
        double[] hand = part(5.9, 23, 0, 0, -10.8, 0, 3.2, 3.2, 3.4, -.75, .62, 0, leather, 0, 1);
        double s = 1.8 / 32, lx = hand[0], ly = hand[1] - 1.4 * s, lz = hand[2];
        double[] o = {lx, ly, lz};
        double[][] tilt = rot(.3, 0, .06);
        add(o, tilt, 0, -1.2, 0, .5, 2.4, .5, brass, 0);
        add(o, tilt, 0, -2.6, 0, 2.6, .9, 2.6, brass, 0);
        add(o, tilt, 0, -3.4, 0, 4.4, .9, 4.4, brass, 0);
        for (int i = 0; i < 4; i++) add(o, tilt, i % 2 * 3.4 - 1.7, -6.2, i / 2 * 3.4 - 1.7, .6, 5, .6, brass, 0);
        FLAME = add(o, tilt, 0, -6.4, 0, 2.3, 3.6, 2.3, new double[]{1, .62, .24}, 9);
        add(o, tilt, 0, -9, 0, 4.4, 1, 4.4, brass, 0);
    }

    static double[] add(double[] o, double[][] m, double x, double y, double z, double w, double h, double d, double[] col, double glow) {
        double s = 1.8 / 32;
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) c[i] = o[i] + s * (m[i][0] * x + m[i][1] * y + m[i][2] * z);
        boxes.add(new Box(c, new double[]{w * s / 2, h * s / 2, d * s / 2}, m, col, glow, 0));
        return c;
    }

    // ------------------------------------------------------------------ rays
    static final class Hit {
        double t, nx, ny, nz, r, g, b, glow;
        boolean water;
    }

    static final int NEAR = 1, MIDDLE = 2, FAR = 4, ALL = 7;
    static final double FAR_Z = 150, NEAR_Z = 24;

    static boolean trace(double ox, double oy, double oz, double dx, double dy, double dz, double max, int parts, boolean water, Hit h) {
        double best = max;
        boolean found = false;
        if (water && dy < 0 && oy > SEA) {
            double t = (SEA - .12 - oy) / dy, z = oz + dz * t;
            if (t > 0 && t < best && z > NEAR_Z - 16 && (parts & (z < FAR_Z ? MIDDLE : FAR)) != 0) {
                best = t;
                found = true;
                h.water = true;
                h.nx = h.nz = h.glow = 0;
                h.ny = 1;
            }
        }
        if ((parts & NEAR) != 0 && oz < 40 && Math.abs(ox - KEEPER[0]) < 60) for (Box b : boxes) {
            if (h == SHADE && b.glow > 0) continue;
            double px = ox - b.c[0], py = oy - b.c[1], pz = oz - b.c[2];
            double t0 = 1e-4, t1 = best;
            int axis = -1;
            double sign = 0;
            boolean miss = false;
            for (int i = 0; i < 3 && !miss; i++) {
                double p = px * b.m[0][i] + py * b.m[1][i] + pz * b.m[2][i], d = dx * b.m[0][i] + dy * b.m[1][i] + dz * b.m[2][i];
                if (Math.abs(d) < 1e-9) {
                    miss = Math.abs(p) > b.h[i];
                    continue;
                }
                double a = (-b.h[i] - p) / d, c = (b.h[i] - p) / d;
                double lo = Math.min(a, c);
                if (lo > t0) {
                    t0 = lo;
                    axis = i;
                    sign = d > 0 ? -1 : 1;
                }
                t1 = Math.min(t1, Math.max(a, c));
                miss = t0 > t1;
            }
            if (miss || axis < 0) continue;
            best = t0;
            found = true;
            h.water = false;
            h.nx = b.m[0][axis] * sign;
            h.ny = b.m[1][axis] * sign;
            h.nz = b.m[2][axis] * sign;
            double k = 1;
            if (b.tex == 1) {
                double lx = 0, ly = 0, lz = 0;
                double qx = px + dx * t0, qy = py + dy * t0, qz = pz + dz * t0;
                lx = qx * b.m[0][0] + qy * b.m[1][0] + qz * b.m[2][0];
                ly = qx * b.m[0][1] + qy * b.m[1][1] + qz * b.m[2][1];
                lz = qx * b.m[0][2] + qy * b.m[1][2] + qz * b.m[2][2];
                k = .72 + .56 * hash((int) Math.floor((lx + lz) * 17.8 + 90), (int) Math.floor(ly * 17.8 + 90), (int) (b.c[0] * 100));
            }
            h.r = b.col[0] * k;
            h.g = b.col[1] * k;
            h.b = b.col[2] * k;
            h.glow = b.glow;
        }
        // blocks
        int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double ix = 1 / Math.abs(dx), iy = 1 / Math.abs(dy), iz = 1 / Math.abs(dz);
        double tx = (dx > 0 ? x + 1 - ox : ox - x) * ix, ty = (dy > 0 ? y + 1 - oy : oy - y) * iy, tz = (dz > 0 ? z + 1 - oz : oz - z) * iz;
        double t = 0;
        while (true) {
            int axis;
            if (tx < ty && tx < tz) {
                t = tx;
                tx += ix;
                x += sx;
                axis = 0;
            } else if (ty < tz) {
                t = ty;
                ty += iy;
                y += sy;
                axis = 1;
            } else {
                t = tz;
                tz += iz;
                z += sz;
                axis = 2;
            }
            if (t >= best || y < 0 || y >= Y && sy > 0 || z >= Z && sz > 0 || z < 0 && sz < 0 || x >= OX && sx > 0 || x < -OX && sx < 0) return found;
            int b = get(x, y, z);
            if (b == AIR || (parts & (z < NEAR_Z ? NEAR : z < FAR_Z ? MIDDLE : FAR)) == 0) continue;
            double qx = ox + dx * t, qy = oy + dy * t, qz = oz + dz * t;
            double u = axis == 0 ? qz - z : qx - x, v = axis == 1 ? qz - z : qy - y;
            int pu = Math.max(0, Math.min(15, (int) (u * 16))), pv = Math.max(0, Math.min(15, (int) (v * 16)));
            if (b == FENCE && (pu < 5 || pu > 10)) continue;
            if (b == LAMP && (pu < 3 || pu > 12 || axis != 1 && pv > 11)) continue;
            if (b == LEAF && hash(pu / 2 + x * 9, pv / 2 + y * 9 + z * 31, 3) > .55) continue;
            if (h == SHADE) return b != LAMP;
            double n = hash(pu + x * 16, pv + (axis == 1 ? z : y) * 16, axis * 7 + (axis == 0 ? z : 1)), m = hash(x, y * 57 + z, 1);
            double k = (.78 + .44 * n) * (.86 + .28 * m);
            double[] c = {.12, .115, .12};
            h.glow = 0;
            switch (b) {
                case GRASS -> c = axis == 1 ? new double[]{.125, .145, .10} : pv > 11 + (int) (3 * hash(pu, x, z)) ? new double[]{.115, .135, .095} : new double[]{.12, .088, .07};
                case DIRT -> c = new double[]{.12, .088, .07};
                case STONE -> c = new double[]{.135, .13, .145};
                case ASH -> c = new double[]{.20, .185, .185};
                case LOG -> {
                    c = new double[]{.115, .09, .08};
                    if (pu % 4 == (int) (hash(x, z, y / 3) * 4)) k *= .55;
                }
                case BRICK -> {
                    c = new double[]{.19, .175, .175};
                    int row = pv / 8;
                    if (axis != 1 && (pv % 8 == 0 || (pu + row * 8) % 16 == 0) || axis == 1 && (pu == 0 || pv == 0)) k *= .45;
                    if (m > .82) k *= .75;
                }
                case FENCE -> c = new double[]{.12, .08, .05};
                case LEAF -> c = new double[]{.16, .085, .05};
                case LAMP -> {
                    boolean glass = axis != 1 && pv > 1 && pv < 10 && pu > 4 && pu < 11;
                    c = glass ? new double[]{1, .58, .2} : new double[]{.3, .2, .09};
                    h.glow = glass ? 7 : 0;
                    if (glass) k = 1;
                }
                default -> { }
            }
            h.r = c[0] * k;
            h.g = c[1] * k;
            h.b = c[2] * k;
            h.t = t;
            h.water = false;
            h.nx = axis == 0 ? -sx : 0;
            h.ny = axis == 1 ? -sy : 0;
            h.nz = axis == 2 ? -sz : 0;
            best = t;
            HIT.get()[0] = t;
            return true;
        }
    }

    static final Hit SHADE = new Hit();
    static final ThreadLocal<double[]> HIT = ThreadLocal.withInitial(() -> new double[1]);

    // ------------------------------------------------------------------ light
    static final double[] WARM = {1.0, .47, .15}, MOON = norm(-.75, .5, -.42);

    static double[] norm(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    /** The colour of the sky without clouds and stars: cold above, warm where the Core hangs. */
    static void sky(double dx, double dy, double dz, double[] o) {
        double up = Math.max(0, dy), e = Math.exp(-up * 3.4);
        o[0] = .010 + .048 * e;
        o[1] = .011 + .026 * e;
        o[2] = .030 + .070 * e;
        double cx = CORE[0] - EYE[0], cy = CORE[1] - EYE[1], cz = CORE[2] - EYE[2], l = Math.sqrt(cx * cx + cy * cy + cz * cz);
        double cos = (dx * cx + dy * cy + dz * cz) / l, ang = Math.acos(Math.max(-1, Math.min(1, cos)));
        double w = .60 * Math.exp(-ang * 7) + .11 * Math.exp(-ang * 2.6);
        o[0] += w * .92;
        o[1] += w * .34;
        o[2] += w * .17;
    }

    /** What the haze between the eye and the point adds: the light of the Core, scattered along the way. */
    static double glowOnTheWay(double ox, double oy, double oz, double dx, double dy, double dz, double t) {
        double lx = CORE[0] - ox, ly = CORE[1] - oy, lz = CORE[2] - oz;
        double b = lx * dx + ly * dy + lz * dz, d2 = lx * lx + ly * ly + lz * lz, h = Math.sqrt(Math.max(30, d2 - b * b));
        return (Math.atan((t - b) / h) - Math.atan(-b / h)) / h;
    }

    static void light(double px, double py, double pz, Hit h, SplittableRandom r, double[] o) {
        if (h.glow > 0) {
            o[0] = h.r * h.glow;
            o[1] = h.g * h.glow;
            o[2] = h.b * h.glow;
            return;
        }
        double nx = h.nx, ny = h.ny, nz = h.nz, ar = h.r, ag = h.g, ab = h.b;
        px += nx * 1e-3;
        py += ny * 1e-3;
        pz += nz * 1e-3;
        double er = 0, eg = 0, eb = 0;
        // the Core, a big soft lamp
        double a = r.nextDouble() * 6.2832, c = 2 * r.nextDouble() - 1, s = Math.sqrt(1 - c * c);
        double lx = CORE[0] + CORE_R * s * Math.cos(a) - px, ly = CORE[1] + CORE_R * c - py, lz = CORE[2] + CORE_R * s * Math.sin(a) - pz;
        double d = Math.sqrt(lx * lx + ly * ly + lz * lz);
        double cos = (lx * nx + ly * ny + lz * nz) / d;
        if (cos > 0 && !trace(px, py, pz, lx / d, ly / d, lz / d, d, ALL, false, SHADE)) {
            double e = 14 * cos / (1 + d * d / 620);
            er += e * WARM[0];
            eg += e * WARM[1];
            eb += e * WARM[2];
        }
        // a cold light from behind the left shoulder
        cos = MOON[0] * nx + MOON[1] * ny + MOON[2] * nz;
        if (cos > 0 && !trace(px, py, pz, MOON[0], MOON[1], MOON[2], 200, ALL, false, SHADE)) {
            er += .16 * cos;
            eg += .21 * cos;
            eb += .42 * cos;
        }
        // one of the small lamps, and the lantern
        if (!lamps.isEmpty()) {
            double[] p = lamps.get(r.nextInt(lamps.size()));
            double[] q = spark(px, py, pz, nx, ny, nz, p, 2.6 * lamps.size(), 14);
            er += q[0];
            eg += q[1];
            eb += q[2];
        }
        if (pz < 40) {
            double[] q = spark(px, py, pz, nx, ny, nz, new double[]{FLAME[0] + (r.nextDouble() - .5) * .12, FLAME[1] + (r.nextDouble() - .5) * .2, FLAME[2] + (r.nextDouble() - .5) * .12}, 1.5, 16);
            er += q[0];
            eg += q[1];
            eb += q[2];
        }
        // the open sky, darker in the corners
        a = r.nextDouble() * 6.2832;
        c = 2 * r.nextDouble() - 1;
        s = Math.sqrt(1 - c * c);
        double[] v = norm(nx + s * Math.cos(a) * .999, ny + c * .999, nz + s * Math.sin(a) * .999);
        if (!trace(px, py, pz, v[0], v[1], v[2], 14, ALL, false, SHADE)) {
            double k = .5 + .5 * Math.max(0, v[1]);
            er += .15 * k;
            eg += .15 * k;
            eb += .27 * k;
        }
        o[0] = ar * er;
        o[1] = ag * eg;
        o[2] = ab * eb;
    }

    static double[] spark(double px, double py, double pz, double nx, double ny, double nz, double[] p, double power, double reach) {
        double lx = p[0] - px, ly = p[1] - py, lz = p[2] - pz, d = Math.sqrt(lx * lx + ly * ly + lz * lz);
        double cos = (lx * nx + ly * ny + lz * nz) / d;
        if (d > reach || cos <= 0 || trace(px, py, pz, lx / d, ly / d, lz / d, d - .72, ALL, false, SHADE)) return new double[3];
        double e = power * cos / (.25 + d * d) * (1 - d / reach) * 4;
        return new double[]{e, e * .52, e * .18};
    }

    static double clouds(double dx, double dy) {
        return smooth(.46, .78, fbm(dx * 3.2 + 4, dy * 11 + 2, 6, 210));
    }

    /** The colour along a ray and how much of it is there (0 where the layer is empty). */
    static double ray(double ox, double oy, double oz, double dx, double dy, double dz, int parts, boolean open, SplittableRandom r, double[] o, int depth) {
        Hit h = new Hit();
        double t = 1e9;
        // the distance: trace() keeps the nearest in its own variables, so ask it again in halves only for boxes and water
        boolean hit = traceT(ox, oy, oz, dx, dy, dz, parts, h);
        double[] s = new double[3];
        sky(dx, dy, dz, s);
        if (!hit) {
            if (!open) return 0;
            if (depth > 0) { // a reflection sees the Core itself
                double lx = CORE[0] - ox, ly = CORE[1] - oy, lz = CORE[2] - oz, b = lx * dx + ly * dy + lz * dz;
                double m2 = lx * lx + ly * ly + lz * lz - b * b;
                if (b > 0 && m2 < CORE_R * CORE_R) {
                    o[0] = 5;
                    o[1] = 2.1;
                    o[2] = .6;
                    return 1;
                }
            }
            double c = clouds(dx / Math.max(.2, dz), dy / Math.max(.2, dz)) * smooth(.02, .16, dy);
            for (int i = 0; i < 3; i++) o[i] = s[i] * (1 + 1.1 * c);
            if (depth > 0) for (int i = 0; i < 3; i++) o[i] += s[i];
            return 1;
        }
        t = h.t;
        double px = ox + dx * t, py = oy + dy * t, pz = oz + dz * t;
        if (h.water) {
            double wx = px * .9, wz = pz * .33, big = .045 * Math.min(1, 30 / t) + .012;
            double nx = big * (noise(wx, wz, 300) + .5 * noise(wx * 2.7, wz * 2.7, 301) - .75), nz = big * 2.2 * (noise(wx + 31, wz, 302) + .5 * noise(wx * 2.7, wz * 2.7, 303) - .75);
            double[] n = norm(nx, 1, nz);
            double k = 2 * (dx * n[0] + dy * n[1] + dz * n[2]);
            double[] v = norm(dx - k * n[0], Math.abs(dy - k * n[1]), dz - k * n[2]);
            double fresnel = .12 + .88 * Math.pow(1 - Math.min(1, Math.abs(dy)), 4);
            double[] m = new double[3];
            ray(px, SEA + 1e-3, pz, v[0], v[1], v[2], ALL, true, r, m, depth + 1);
            o[0] = .004 + m[0] * fresnel * .8;
            o[1] = .006 + m[1] * fresnel * .8;
            o[2] = .013 + m[2] * fresnel * .85;
        } else light(px, py, pz, h, r, o);
        double fog = 1 - Math.exp(-Math.pow(t / 250, 1.5)), low = Math.exp(-Math.max(0, py - SEA) / 7) * (1 - Math.exp(-t / 75)) * .26;
        fog = 1 - (1 - fog) * (1 - low);
        double g = glowOnTheWay(ox, oy, oz, dx, dy, dz, t);
        double[] hz = new double[3];
        sky(dx, Math.max(dy, .015), dz, hz);
        for (int i = 0; i < 3; i++) o[i] = o[i] * (1 - fog) + hz[i] * fog * .85 + (depth == 0 ? 1.15 * g * WARM[i] : 0);
        return 1;
    }

    static boolean traceT(double ox, double oy, double oz, double dx, double dy, double dz, int parts, Hit h) {
        h.t = 0;
        if (!trace(ox, oy, oz, dx, dy, dz, 700, parts, true, h)) return false;
        if (h.t > 0) return true;
        if (h.water) {
            h.t = (SEA - .12 - oy) / dy;
            return true;
        }
        // a box: find its distance on its own plane by halving
        double lo = 0, hi = 700;
        Hit q = new Hit();
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            q.t = 0;
            if (trace(ox, oy, oz, dx, dy, dz, mid, NEAR, false, q)) hi = mid;
            else lo = mid;
        }
        h.t = lo;
        return true;
    }

    // ------------------------------------------------------------------ pictures
    static double tone(double x) {
        x *= .74;
        x = x * (2.51 * x + .03) / (x * (2.43 * x + .59) + .14);
        return Math.pow(Math.max(0, Math.min(1, x)), 1 / 2.2);
    }

    static double[] project(double[] p, int w, int h) {
        double x = p[0] - EYE[0], y = p[1] - EYE[1], z = p[2] - EYE[2], c = Math.cos(PITCH), s = Math.sin(PITCH);
        double up = y * c - z * s, on = y * s + z * c, f = h / 2.0 / Math.tan(FOV / 2);
        return new double[]{(w / 2.0 + x / on * f) / w, (h / 2.0 - up / on * f) / h, f / on / h};
    }

    static void layer(File out, int w, int h, int spp, int parts, boolean open) throws Exception {
        BufferedImage img = new BufferedImage(w, h, open ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        double f = h / 2.0 / Math.tan(FOV / 2), cp = Math.cos(PITCH), sp = Math.sin(PITCH);
        IntStream.range(0, h).parallel().forEach(y -> {
            SplittableRandom r = new SplittableRandom(y * 7919L + parts);
            double[] c = new double[3];
            int n = open ? 4 : spp;
            for (int x = 0; x < w; x++) {
                double sr = 0, sg = 0, sb = 0, sa = 0;
                for (int i = 0; i < n; i++) {
                    if (i == 8 && sa == 0) {
                        n = 8;
                        break;
                    }
                    double u = (x + r.nextDouble() - w / 2.0) / f, v = -(y + r.nextDouble() - h / 2.0) / f;
                    double[] d = norm(u, v * cp + sp, cp - v * sp);
                    double a = ray(EYE[0], EYE[1], EYE[2], d[0], d[1], d[2], parts, open, r, c, 0);
                    // a very bright grain is cut, or it stays as a white dot
                    sr += a * Math.min(6, c[0]);
                    sg += a * Math.min(6, c[1]);
                    sb += a * Math.min(6, c[2]);
                    sa += a;
                }
                int all = n;
                n = open ? 4 : spp;
                if (sa == 0) continue;
                double dit = (hash(x, y, 99) - .5) * (open ? 1.6 : .6);
                int R = clamp(tone(sr / sa) * 255 + dit), G = clamp(tone(sg / sa) * 255 + dit), B = clamp(tone(sb / sa) * 255 + dit);
                img.setRGB(x, y, clamp(255 * sa / all) << 24 | R << 16 | G << 8 | B);
            }
        });
        ImageIO.write(img, "png", out);
        System.out.println(out.getName() + " " + out.length() / 1024 + " KB");
    }

    static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        dir.mkdirs();
        int spp = a.length > 1 ? Integer.parseInt(a[1]) : 96, w = a.length > 2 ? Integer.parseInt(a[2]) : 1408, h = w * 9 / 16;
        build();
        keeper();
        double[] c = project(CORE, w, h), l = project(FLAME, w, h);
        System.out.printf(java.util.Locale.ROOT, "Core at %.4f %.4f, radius %.4f of the height%nLantern at %.4f %.4f%n", c[0], c[1], c[2] * CORE_R, l[0], l[1]);
        layer(new File(dir, "sky.png"), w, h, spp, 0, true);
        layer(new File(dir, "far.png"), w, h, spp, FAR, false);
        layer(new File(dir, "middle.png"), w, h, spp, MIDDLE, false);
        layer(new File(dir, "near.png"), w, h, spp, NEAR, false);
    }
}
