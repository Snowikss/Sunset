import com.snowikss.fadedworld.client.model.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Pictures for the screens of the small light, drawn from small models in the look of the mod: ash stone, dark brass,
 * iron and a living fire. tools/gui/wisp_icons.py runs it and puts the pictures into wisp_atlas.png.
 */
public class Icons {
    static final int BRASS = 0xC08A3E, BRASS_D = 0x7A5526, IRON = 0x8A8F9C, IRON_D = 0x4A4E5A, ASH = 0x6A6472, ASH_D = 0x453F4E, WOOD = 0x8A5A34, WOOD_D = 0x5A3820;
    static final int GOLD = 0xFFC24A, FIRE = 0xFF7A2A, RED = 0xD8402E, TEAL = 0x4FD0DC, CREAM = 0xFFE9BE;
    static int rim = 0xFFB060;                     // the light from behind takes the colour of the path
    static double[] camera = {0, .35, 6};
    static double[][] at = id();

    static double[][] id() { return new double[][]{{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 1, 0}}; }
    static double[][] move(double x, double y, double z) { return new double[][]{{1, 0, 0, x}, {0, 1, 0, y}, {0, 0, 1, z}}; }
    static double[][] size(double k) { return new double[][]{{k, 0, 0, 0}, {0, k, 0, 0}, {0, 0, k, 0}}; }
    static double[][] turn(int axis, double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return axis == 0 ? new double[][]{{1, 0, 0, 0}, {0, c, -s, 0}, {0, s, c, 0}} : axis == 1 ? new double[][]{{c, 0, s, 0}, {0, 1, 0, 0}, {-s, 0, c, 0}} : new double[][]{{c, -s, 0, 0}, {s, c, 0, 0}, {0, 0, 1, 0}};
    }
    static void place(double[][]... m) { at = id(); for (double[][] k : m) at = Preview.mul(at, k); }

    static int mix(int a, int b, double k) { return CoreShape.mix(a, b, (float) Math.max(0, Math.min(1, k))); }

    /** One facet: a key light from the upper left, a coloured one from behind, a glint where it mirrors the key. */
    static void facet(double[] a, double[] b, double[] c, double[] d, int rgb, double glow, double shine) {
        double[][] p = {Preview.apply(at, a[0], a[1], a[2]), Preview.apply(at, b[0], b[1], b[2]), Preview.apply(at, c[0], c[1], c[2]), Preview.apply(at, d[0], d[1], d[2])};
        double[] n = Preview.norm(Preview.cross(Preview.sub(p[2], p[0]), Preview.sub(p[3], p[1]))), view = Preview.norm(Preview.sub(camera, p[0]));
        if (Preview.dot(n, view) < 0) n = new double[]{-n[0], -n[1], -n[2]};
        double[] key = Preview.norm(new double[]{-.55, .8, .65}), back = Preview.norm(new double[]{.8, .15, -.25}), half = Preview.norm(new double[]{key[0] + view[0], key[1] + view[1], key[2] + view[2]});
        double k = .30 + .85 * Math.max(0, Preview.dot(n, key)), r = 1.1 * Math.max(0, Preview.dot(n, back)), s = shine * Math.pow(Math.max(0, Preview.dot(n, half)), 24);
        double[] l = new double[3];
        for (int i = 0; i < 3; i++) {
            double own = (rgb >> (16 - 8 * i) & 255) / 255.0, from = (rim >> (16 - 8 * i) & 255) / 255.0;
            l[i] = Math.min(1, (own * k + from * r * (.25 + .75 * own) + s) * (1 - glow) + own * glow);
        }
        Preview.quad(p, new double[4][2], (u, v) -> 0xFFFFFFFF, l, 0);
    }

    static double[] v(double x, double y, double z) { return new double[]{x, y, z}; }

    static void box(double x0, double y0, double z0, double x1, double y1, double z1, int rgb) {
        double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) c[i] = v((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] q : f) facet(c[q[0]], c[q[1]], c[q[2]], c[q[3]], rgb, 0, .25);
    }

    /** Turned round the y axis: pairs of radius and height. Every other facet a shade darker, for the cut look. */
    static void lathe(double[][] line, int n, int rgb, double glow, double shine) {
        for (int j = 0; j + 1 < line.length; j++) for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
            double[] p = line[j], q = line[j + 1];
            facet(v(Math.cos(a) * p[0], p[1], Math.sin(a) * p[0]), v(Math.cos(b) * p[0], p[1], Math.sin(b) * p[0]), v(Math.cos(b) * q[0], q[1], Math.sin(b) * q[0]), v(Math.cos(a) * q[0], q[1], Math.sin(a) * q[0]),
                    (i + j) % 2 == 0 ? rgb : mix(rgb, 0, .10), glow, shine);
        }
    }

    static void crystal(double x, double y, double z, double r, double h, double lean, double toward, int rgb, double glow) {
        double[][] was = at;
        at = Preview.mul(at, Preview.mul(move(x, y, z), Preview.mul(turn(1, toward), turn(2, lean))));
        lathe(new double[][]{{r * .7, 0}, {r, h * .3}, {r * .9, h * .72}, {0, h}}, 6, rgb, glow, .9);
        at = was;
    }

    static void ball(double x, double y, double z, double r, int n, int rgb, double glow, double shine) {
        double[][] was = at, line = new double[n / 2 + 1][];
        for (int j = 0; j < line.length; j++) { double a = Math.PI * j / (line.length - 1); line[j] = new double[]{r * Math.sin(a), -r * Math.cos(a)}; }
        at = Preview.mul(at, move(x, y, z));
        lathe(line, n, rgb, glow, shine);
        at = was;
    }

    /** A bent rod: the points it goes through, its radius along the way. */
    static void rod(double[][] line, double r0, double r1, int n, int rgb, double shine) {
        double[][][] ring = new double[line.length][n][];
        for (int i = 0; i < line.length; i++) {
            double[] d = Preview.norm(Preview.sub(line[Math.min(line.length - 1, i + 1)], line[Math.max(0, i - 1)]));
            double[] s = Preview.norm(Preview.cross(d, Math.abs(d[2]) < .9 ? v(0, 0, 1) : v(0, 1, 0))), t = Preview.cross(d, s);
            double r = r0 + (r1 - r0) * i / (line.length - 1);
            for (int k = 0; k < n; k++) { double a = k * Math.PI * 2 / n, c = Math.cos(a) * r, e = Math.sin(a) * r; ring[i][k] = v(line[i][0] + s[0] * c + t[0] * e, line[i][1] + s[1] * c + t[1] * e, line[i][2] + s[2] * c + t[2] * e); }
        }
        for (int i = 0; i + 1 < line.length; i++) for (int k = 0; k < n; k++) facet(ring[i][k], ring[i][(k + 1) % n], ring[i + 1][(k + 1) % n], ring[i + 1][k], rgb, 0, shine);
        for (int e = 0; e < line.length; e += line.length - 1) for (int k = 0; k < n; k++) facet(line[e], line[e], ring[e][k], ring[e][(k + 1) % n], mix(rgb, 0xFFFFFF, .12), 0, shine);
    }

    /** A flat shape with a domed front: the outline shrinks towards the viewer. */
    static void plate(double[][] outline, double z, double thick, double dome, double inset, int edge, int rgb, double glow, double shine) {
        int n = outline.length;
        double[][] back = new double[n][], front = new double[n][], in = new double[n][];
        for (int i = 0; i < n; i++) {
            back[i] = v(outline[i][0], outline[i][1], z);
            front[i] = v(outline[i][0], outline[i][1], z + thick);
            in[i] = v(outline[i][0] * inset, outline[i][1] * inset, z + thick + dome);
        }
        double[] mid = v(0, 0, z + thick + dome * 1.5);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            facet(back[i], back[j], front[j], front[i], edge, glow, shine);
            facet(front[i], front[j], in[j], in[i], edge, glow, shine);
            facet(in[i], in[j], mid, mid, i % 2 == 0 ? rgb : mix(rgb, 0, .07), glow, shine);
        }
    }

    static void glow(double x, double y, double z, double r, int rgb, double power) {
        double[] c = Preview.apply(at, x, y, z);
        int n = 48;
        double[] cuts = {0, .25, .5, .75, 1};
        for (int q = 0; q < 4; q++) for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n, r0 = r * cuts[q], r1 = r * cuts[q + 1], p0 = power * Math.pow(1 - cuts[q], 2), p1 = power * Math.pow(1 - cuts[q + 1], 2);
            Preview.quad(new double[][]{v(c[0] + Math.cos(a) * r0, c[1] + Math.sin(a) * r0, c[2]), v(c[0] + Math.cos(b) * r0, c[1] + Math.sin(b) * r0, c[2]), v(c[0] + Math.cos(b) * r1, c[1] + Math.sin(b) * r1, c[2]), v(c[0] + Math.cos(a) * r1, c[1] + Math.sin(a) * r1, c[2])},
                    new double[][]{{p0, 0}, {p0, 0}, {p1, 0}, {p1, 0}}, (u, w) -> (int) (Math.min(1, Math.max(0, u)) * 255) << 24 | rgb, new double[]{1, 1, 1}, 2);
        }
    }

    /** A four-pointed spark. */
    static void spark(double x, double y, double z, double r, int rgb) {
        double[] c = Preview.apply(at, x, y, z);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2, k = r * .16;
            double[] tip = v(c[0] + Math.cos(a) * r, c[1] + Math.sin(a) * r, c[2]), l = v(c[0] + Math.cos(a + .785) * k, c[1] + Math.sin(a + .785) * k, c[2]), m = v(c[0] + Math.cos(a - .785) * k, c[1] + Math.sin(a - .785) * k, c[2]);
            Preview.quad(new double[][]{c, l, tip, m}, new double[4][2], (u, w) -> 0xFF000000 | rgb, new double[]{1, 1, 1}, 0);
        }
        glow(x, y, z, r * 1.3, rgb, .5);
    }

    /** The small light itself; k = 1 makes its body about a third of the picture wide. */
    static void wisp(double x, double y, double z, double k, int feel, double yaw, double look, double down, double[] lag, double time) {
        double a = Math.toRadians(yaw), b = Math.toRadians(look);
        float[] f = {(float) Math.sin(a), .06F, (float) Math.cos(a)}, eyes = {(float) Math.sin(b), (float) down, (float) Math.cos(b)}, sway = {(float) lag[0], (float) lag[1], (float) lag[2]};
        double[] c = v(x, y, z), cam = Preview.sub(camera, c);
        WispFace face = WispFace.of(feel);
        glow(x, y + .1, z - .4, k * 1.0, hue == 0 ? FIRE : WispHue.main(hue), .5);
        CoreShape.Sink to = tinted(Preview.sink(c, k * 3.4));
        CoreShape.Sink red = feel != WispFace.ANGER ? to : new CoreShape.Sink() {
            int hot(int q) { return mix(q, (q >> 16 & 255) << 16 | (q >> 8 & 255) * 2 / 5 << 8 | (q & 255) / 3, .5); }
            public void solid(float[] p, float nx, float ny, float nz, int rgb, float g) { to.solid(p, nx, ny, nz, hot(rgb), g); }
            public void light(float[] p, int rgb, float a0, float a1, float a2, float a3) { to.light(p, hot(rgb), a0, a1, a2, a3); }
        };
        WispShape.draw(red, 3, 0, false, 0, (float) time, f, eyes, face, sway, new float[]{(float) cam[0], (float) cam[1], (float) cam[2]});
    }

    static void fire(double x, double y, double z, double r, double[] back, double time) {
        glow(x, y, z - .2, r * 4, hue == 0 ? FIRE : WispHue.main(hue), .55);
        double[] cam = Preview.sub(camera, v(x, y, z));
        WispShape.bolt(tinted(Preview.sink(v(x, y, z), 1)), (float) r, (float) time, new float[]{(float) back[0], (float) back[1], (float) back[2]}, new float[]{(float) cam[0], (float) cam[1], (float) cam[2]});
    }

    /** A boulder: a lump of flat facets. */
    static void rock(double x, double y, double z, double r, int rgb, long seed) {
        Random o = new Random(seed);
        int n = 9, m = 6;
        double[][][] p = new double[m + 1][n][];
        for (int j = 0; j <= m; j++) for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + (j % 2) * .3, b = Math.PI * j / m, k = r * (.86 + o.nextDouble() * .28) * (j == 0 || j == m ? .9 : 1);
            p[j][i] = v(x + k * 1.15 * Math.sin(b) * Math.cos(a), y - k * .82 * Math.cos(b), z + k * Math.sin(b) * Math.sin(a));
        }
        for (int j = 0; j < m; j++) for (int i = 0; i < n; i++) facet(p[j][i], p[j][(i + 1) % n], p[j + 1][(i + 1) % n], p[j + 1][i], mix(rgb, 0, o.nextDouble() * .22), 0, .1);
    }

    static void pickaxe(int head) { pickaxe(head, 1); }

    static void pickaxe(int head, double k) {
        rod(new double[][]{v(0, -1.0, 0), v(0, .62, 0)}, .085 * k, .075 * k, 8, WOOD, .15);
        box(-.13 * k, .44, -.13 * k, .13 * k, .74, .13 * k, BRASS_D);
        double[][] arc = new double[11][];
        for (int i = 0; i < 11; i++) { double u = -1 + i / 5.0; arc[i] = v(u * .86, .66 - .34 * u * u, 0); }
        rod(Arrays.copyOfRange(arc, 5, 11), .13 * k, .02 * k, 6, head, .9);
        double[][] l = new double[6][];
        for (int i = 0; i < 6; i++) l[i] = arc[5 - i];
        rod(l, .13 * k, .02 * k, 6, head, .9);
    }

    private static double[][] was2;

    /** Colour of the fire in the picture, a kind of WispHue. */
    static int hue;

    static CoreShape.Sink tinted(CoreShape.Sink to) {
        int kind = hue;
        return kind == 0 ? to : new CoreShape.Sink() {
            public void solid(float[] p, float nx, float ny, float nz, int rgb, float g) { to.solid(p, nx, ny, nz, WispHue.at(kind, rgb), g); }
            public void light(float[] p, int rgb, float a0, float a1, float a2, float a3) { to.light(p, WispHue.at(kind, rgb), a0, a1, a2, a3); }
        };
    }

    /** The same leaf at a place of its own. */
    static void leaf(double x, double y, double z, double lean, double k) {
        double[][] was = at;
        at = Preview.mul(at, Preview.mul(move(x, y, z), Preview.mul(turn(2, lean), size(k))));
        leaf();
        at = was;
    }

    /** A spray of thorns out of one point: directions in degrees. */
    static void thorn(double x, double y, double deg, double len, int rgb) {
        double a = Math.toRadians(deg);
        rod(new double[][]{v(x, y, .1), v(x + Math.cos(a) * len, y + Math.sin(a) * len, .22)}, len * .20, .004, 6, rgb, .7);
    }

    /** A bramble shoot along a line, with thorns to both sides. */
    static void bramble(double[][] line, double r) {
        rod(line, r, r * .8, 7, 0x4F7A34, .25);
        for (int i = 1; i + 1 < line.length; i++) {
            double[] d = Preview.norm(Preview.sub(line[i + 1], line[i - 1]));
            double deg = Math.toDegrees(Math.atan2(d[1], d[0]));
            thorn(line[i][0], line[i][1], deg + (i % 2 == 0 ? 78 : -78), r * 3.6, 0xE4D9B0);
        }
    }

    static void chest(double lid, int wood) {
        box(-.62, -.44, -.42, .62, .12, .42, wood);
        for (int e = -1; e <= 1; e += 2) box(e * .54 - .09, -.46, -.45, e * .54 + .09, .13, .45, BRASS);
        box(-.64, .04, -.44, .64, .14, .44, BRASS_D);
        double[][] was = at;
        at = Preview.mul(at, Preview.mul(move(0, .14, -.42), Preview.mul(turn(0, -lid), move(0, 0, .42))));
        for (int i = 0; i < 7; i++) { double a = Math.PI * i / 7, b = Math.PI * (i + 1) / 7;
            facet(v(-.62, Math.sin(a) * .34, Math.cos(a) * .42), v(.62, Math.sin(a) * .34, Math.cos(a) * .42), v(.62, Math.sin(b) * .34, Math.cos(b) * .42), v(-.62, Math.sin(b) * .34, Math.cos(b) * .42), i % 2 == 0 ? wood : mix(wood, 0, .12), 0, .3);
            for (int e = -1; e <= 1; e += 2) facet(v(e * .54 - .09, Math.sin(a) * .37, Math.cos(a) * .45), v(e * .54 + .09, Math.sin(a) * .37, Math.cos(a) * .45), v(e * .54 + .09, Math.sin(b) * .37, Math.cos(b) * .45), v(e * .54 - .09, Math.sin(b) * .37, Math.cos(b) * .45), BRASS, 0, .8); }
        at = was;
    }

    static void ear(double x, double y, double z, double lean, double k) {
        double[][] was = at;
        at = Preview.mul(at, Preview.mul(move(x, y, z), Preview.mul(turn(2, lean), size(k))));
        rod(new double[][]{v(0, -1.0, 0), v(0, .2, 0)}, .05, .04, 6, 0xB8A040, .2);
        for (int i = 0; i < 6; i++) for (int e = -1; e <= 1; e += 2) crystal(e * .07, .05 + i * .14, .02, .10, .30, -e * 24, 0, i % 2 == 0 ? 0xF7CC5A : 0xE0A436, .12);
        crystal(0, .88, .02, .10, .32, 0, 0, 0xF7CC5A, .12);
        at = was;
    }

    /** The leaf of the «Лучи» screen, wherever `at` stands. */
    static void leaf() {
        double[][] o = new double[20][];
        for (int i = 0; i < 20; i++) { double a = i * Math.PI / 10, y = Math.cos(a), w = .56 * Math.pow(Math.abs(Math.sin(a)), 1.25) * (1 - .22 * y); o[i] = new double[]{Math.signum(Math.sin(a)) * w, y * 1.02}; }
        for (int i = 0; i < 10; i++) { double[] a = o[i], b = o[i + 1]; for (int s = -1; s <= 1; s += 2) facet(v(s * a[0], a[1], -.1), v(s * b[0], b[1], -.1), v(0, b[1] - .12, .10), v(0, a[1] - .12, .10), i % 2 == 0 ? 0x5FB85A : 0x4DA04C, .06, .4); }
        rod(new double[][]{v(0, .84, .12), v(0, 0, .15), v(0, -.98, .10)}, .02, .055, 6, 0xC8E8A0, .4);
    }

    static void ore(double x, double y, double r, int gem) {
        rock(x, y, 0, r, ASH, 5);
        double[][] spots = {{-.45, .30, .62}, {.12, .02, .95}, {.55, .38, .5}, {-.18, .62, .45}, {.60, -.25, .62}, {-.62, -.18, .6}};
        for (double[] s : spots) {
            double q = r * .24;
            glow(x + s[0] * r, y + s[1] * r, s[2] * r + .25, q * 2.6, gem, .4);
            ball(x + s[0] * r, y + s[1] * r, s[2] * r, q, 6, gem, .45, 1);
        }
    }

    static void log(double x, double y, double z, double r, double len, double yaw) {
        double[][] was = at;
        at = Preview.mul(at, Preview.mul(move(x, y, z), Preview.mul(turn(1, yaw), turn(0, 90))));
        lathe(new double[][]{{r, -len}, {r * 1.03, 0}, {r, len}}, 11, WOOD_D, 0, .05);
        double[] rings = {1, .86, .82, .56, .52, .24, .2, 0};
        for (int i = 0; i + 1 < rings.length; i++) lathe(new double[][]{{r * rings[i], len + .002}, {r * rings[i + 1], len + .002}}, 11, i == 0 ? WOOD : i % 2 == 0 ? 0xA8743E : 0xD8A866, .1, 0);
        at = was;
    }

    /** A thin flat blade. */
    static void plate2(double[][] o, double z, double thick, int rgb) {
        double[] mid = v(0, 0, 0);
        for (double[] q : o) { mid[0] += q[0] / o.length; mid[1] += q[1] / o.length; }
        for (int i = 0; i < o.length; i++) { double[] a = o[i], b = o[(i + 1) % o.length]; for (int e = 0; e < 2; e++) { double[] m = v(mid[0], mid[1], e == 0 ? z : z + thick); facet(v(a[0], a[1], z + thick / 2), v(b[0], b[1], z + thick / 2), m, m, i % 2 == 0 ? rgb : mix(rgb, 0, .1), .03, .9); } }
    }

    static double[][] heart(double k) {
        double[][] o = new double[26][];
        for (int i = 0; i < 26; i++) { double a = i * Math.PI * 2 / 26; o[i] = new double[]{k * 16 * Math.pow(Math.sin(a), 3) / 16, k * (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a) + 2) / 16}; }
        return o;
    }

    /** Crystals of the Darkness growing out of a thing: where (x, y) and how far each leans. */
    static void blight(double[][] spots) {
        for (int i = 0; i < spots.length; i++) {
            double[] s = spots[i];
            double k = i % 2 == 0 ? 1 : .78;
            glow(s[0], s[1] + .12, .75, .42 * k, 0xA050FF, .55);
            crystal(s[0], s[1] - .08, .42, .10 * k, .46 * k, s[2], 0, 0xB26CFF, .4);
            crystal(s[0] + .10 * k, s[1] - .08, .46, .07 * k, .28 * k, s[2] - 34, 0, 0x7A40D8, .35);
            crystal(s[0] - .09 * k, s[1] - .08, .46, .06 * k, .24 * k, s[2] + 34, 0, 0xD8A8FF, .4);
        }
    }

    static final double[] STILL = {0, 0, 0};

    static void draw(String name) throws Exception {
        switch (name) {
            case "ore" -> { ore(0, -.1, .92, GOLD); spark(-.62, .78, 1.2, .2, 0xFFF3C8); spark(.8, .55, 1.2, .14, 0xFFF3C8); }
            case "pull" -> {
                place(move(.02, .28, 0), turn(2, 28), turn(1, -22));
                double[][] u = new double[17][];
                for (int i = 0; i < 17; i++) { double a = Math.PI * i / 16; u[i] = v(Math.cos(a) * .5, Math.sin(a) * .5, 0); }
                rod(u, .2, .2, 8, RED, .7);
                for (int e = -1; e <= 1; e += 2) { rod(new double[][]{v(e * .5, 0, 0), v(e * .5, -.32, 0)}, .2, .2, 8, RED, .7); rod(new double[][]{v(e * .5, -.32, 0), v(e * .5, -.6, 0)}, .21, .21, 8, 0xD8DCE6, 1); }
                place(move(.36, -.78, .3), turn(2, 24), turn(1, 30)); box(-.24, -.09, -.13, .24, .09, .13, GOLD);
                place(move(-.35, -.93, .1)); ball(0, 0, 0, .14, 6, TEAL, .3, 1);
                place(); spark(.02, -.5, .9, .16, 0xFFF3C8); spark(.72, -.42, .9, .12, 0xFFF3C8);
            }
            case "zeal" -> {
                for (int i = 0; i < 3; i++) fire(-.62 + i * .34, .30 + i * .24, -.5, .17 - i * .015, v(-.75, -.35, 0), 20 + i * 9);
                place(turn(2, -38), turn(1, 18), size(1.0)); pickaxe(0xFFB45A); place();
                spark(.86, .5, 1, .2, 0xFFF3C8);
            }
            case "vein" -> {
                rock(0, -.86, -.1, .62, ASH_D, 9);
                glow(0, 0, -.6, 1.3, GOLD, .45);
                crystal(0, -.65, 0, .30, 1.62, 3, 0, GOLD, .22); crystal(-.36, -.62, .1, .21, 1.05, 24, 0, 0xFFA23A, .2); crystal(.38, -.62, .1, .22, 1.15, -24, 0, 0xFFD87A, .2);
                crystal(-.62, -.62, .2, .14, .62, 44, 0, GOLD, .2); crystal(.66, -.66, .2, .14, .6, -46, 0, 0xFFA23A, .2);
                spark(-.1, .82, 1, .2, 0xFFFFFF); spark(.62, .4, 1, .13, 0xFFF3C8);
            }
            case "fetch" -> {
                wisp(0, .34, -.1, .92, WispFace.PROUD, 0, 0, .05, STILL, 40);
                place(move(0, -.62, .5), turn(0, 14), turn(1, 28)); box(-.42, -.32, -.42, .42, .22, .42, 0x8C3A2E); box(-.47, .16, -.47, .47, .34, .47, 0xA84A36);
                box(-.09, -.33, -.48, .09, .36, .48, GOLD); box(-.48, -.33, -.09, .48, .36, .09, GOLD);
                rod(new double[][]{v(0, .36, 0), v(-.22, .56, 0), v(-.32, .42, 0), v(0, .36, 0)}, .055, .055, 6, GOLD, .6); rod(new double[][]{v(0, .36, 0), v(.22, .56, 0), v(.32, .42, 0), v(0, .36, 0)}, .055, .055, 6, GOLD, .6); place();
            }
            case "dash" -> {
                for (int i = 0; i < 4; i++) fire(.95 - i * .16, .92 - i * .12 + (i % 2) * .22, -.6 - i * .1, .10 + i * .015, v(.45, .35, 0), 15 + i * 13);
                wisp(-.12, -.42, .2, 1.32, WispFace.ANGER, -24, -40, -.1, v(.26, .02, 0), 60);
            }
            case "mark" -> {
                double[][] lid = new double[24][];
                for (int i = 0; i < 24; i++) { double a = i * Math.PI * 2 / 24; lid[i] = new double[]{Math.cos(a) * 1.02, Math.sin(a) * .60 * (1 - .32 * Math.pow(Math.abs(Math.cos(a)), 3))}; }
                plate(lid, -.35, .22, .10, .86, BRASS, 0x2A1A1C, 0, .9);
                glow(0, 0, .3, .95, FIRE, .35);
                ball(0, 0, -.02, .47, 18, 0xFFF0D2, .25, .5); place(move(0, 0, .36), turn(0, 90));
                lathe(new double[][]{{.31, 0}, {.29, .10}, {.16, .15}}, 14, FIRE, .45, .8); lathe(new double[][]{{.165, .152}, {.0, .17}}, 14, 0x1C0A08, .3, 0); place();
                spark(-.13, .16, 1.0, .12, 0xFFFFFF);
                for (int i = 0; i < 5; i++) { double a = Math.toRadians(90 + (i - 2) * 27); rod(new double[][]{v(Math.cos(a) * .98, Math.sin(a) * .72, -.2), v(Math.cos(a) * 1.18, Math.sin(a) * .98, -.2)}, .06, .015, 6, BRASS, .8); }
            }
            case "sheaf" -> {
                glow(0, 0, -.3, 1.3, FIRE, .6);
                for (int i = 0; i < 9; i++) { double a = i * Math.PI * 2 / 9 + .2, far = i % 2 == 0 ? .78 : .60; fire(Math.cos(a) * far, Math.sin(a) * far, (i % 3) * .1, i % 2 == 0 ? .13 : .10, v(-Math.cos(a) * .55, -Math.sin(a) * .55, 0), 10 + i * 7); }
                ball(0, 0, .25, .27, 10, 0xFFE28A, .8, 1); spark(0, 0, .8, .42, 0xFFFBE8);
            }
            case "shield" -> {
                double[][] s = new double[22][];
                for (int i = 0; i <= 10; i++) { double u = i / 10.0, x = u < .45 ? .80 : .80 * Math.pow(Math.cos((u - .45) / .55 * Math.PI / 2), .75), y = .82 - u * 1.80; s[i] = new double[]{x, y}; s[21 - i] = new double[]{-x, y}; }
                place(turn(1, -20), move(0, .06, 0)); plate(s, -.2, .16, .10, .84, BRASS, 0x6E3A34, 0, .7);
                for (double[] b : new double[][]{{-.68, .70}, {.68, .70}, {-.68, .1}, {.68, .1}, {0, -.86}}) ball(b[0], b[1], .02, .075, 8, GOLD, 0, 1);
                place(); fire(.04, -.10, .42, .29, v(0, .62, 0), 33);
            }
            case "balls" -> {
                fire(.42, .52, -.3, .17, v(-.6, .32, 0), 12); fire(-.42, .22, 0, .22, v(-.62, .34, 0), 31); fire(.34, -.36, .5, .33, v(-.95, .52, 0), 54);
                spark(.86, .12, 1, .13, 0xFFF3C8); spark(-.1, -.86, 1, .12, 0xFFF3C8);
            }
            case "ward" -> {
                for (int e = -1; e <= 1; e += 2) for (int i = 0; i < 6; i++) ball(e * (.16 + i * .115), .42 + i * .13, -.05, .072, 6, i % 2 == 0 ? BRASS : BRASS_D, 0, .8);
                double[][] c = new double[16][]; for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; c[i] = new double[]{Math.cos(a) * .72, Math.sin(a) * .72}; }
                place(move(0, -.26, 0), turn(1, -14)); plate(c, -.15, .16, .10, .80, BRASS, IRON_D, 0, .9);
                for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4 + .39; ball(Math.cos(a) * .64, Math.sin(a) * .64, .08, .06, 6, GOLD, 0, 1); }
                glow(0, 0, .3, .8, TEAL, .5); double[][] g = new double[8][]; for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; g[i] = new double[]{Math.cos(a) * .38, Math.sin(a) * .46}; } plate(g, .1, .06, .16, .5, 0x2FA8BC, TEAL, .3, 1);
                place(); spark(-.14, -.08, 1, .15, 0xFFFFFF);
            }
            case "home" -> {
                glow(0, -.2, -.8, 1.2, TEAL, .25);
                place(move(0, -.36, 0), turn(0, 12), turn(1, 32));
                box(-.52, -.42, -.45, .52, .28, .45, 0x9A8E90); box(-.58, -.50, -.51, .58, -.36, .51, ASH_D);
                facet(v(-.52, .28, .451), v(.52, .28, .451), v(0, .84, .451), v(0, .84, .451), 0x9A8E90, 0, 0);
                for (int e = -1; e <= 1; e += 2) { facet(v(e * .68, .12, -.60), v(e * .68, .12, .60), v(0, .92, .60), v(0, .92, -.60), 0x35707E, 0, .4); facet(v(e * .68, .12, .60), v(e * .68, .02, .60), v(0, .82, .60), v(0, .92, .60), WOOD, 0, 0); }
                box(.18, .52, -.25, .38, 1.02, -.05, ASH);
                box(-.15, -.42, .45, .15, .10, .48, WOOD_D); facet(v(-.10, .30, .47), v(.10, .30, .47), v(.10, .50, .47), v(-.10, .50, .47), GOLD, 1, 0); facet(v(.521, -.12, -.16), v(.521, -.12, .16), v(.521, .14, .16), v(.521, .14, -.16), GOLD, 1, 0);
                glow(0, .4, .6, .5, GOLD, .6); glow(.6, 0, .1, .6, GOLD, .6); place();
                for (int i = 0; i < 4; i++) { ball(-.18 - i * .16, -.86 - (i % 2) * .05 + i * .015, .9 + i * .1, .05, 6, 0xBFF6FF, .9, 1); glow(-.18 - i * .16, -.86, 1 + i * .1, .2, TEAL, .5); }
            }
            case "wick" -> {
                glow(0, -.1, -1, 1.3, GOLD, .4);
                Preview.ambient = 1.05F; Preview.lamp = new double[]{-1.5, 1.5, 3, .4};
                Preview.block("light_lantern_full", Preview.mul(move(0, -1.08, 0), Preview.mul(turn(0, 10), Preview.mul(turn(1, 28), size(2.15)))));
                glow(0, -.2, 1.2, .8, GOLD, .28);
            }
            case "warmth" -> {
                glow(0, 0, -.6, 1.35, 0xFF5A4A, .5);
                place(move(0, .02, 0), turn(1, -16)); plate(heart(.92), -.28, .16, .22, .68, 0xA82A30, 0xF05048, .12, 1);
                place(); fire(0, -.24, .62, .24, v(0, .48, 0), 47); spark(-.46, .46, 1, .17, 0xFFFFFF);
            }
            // ---- skills of the small light that came with the classes
            case "ram" -> {
                for (int i = 0; i < 9; i++) { double a = i * Math.PI * 2 / 9; rod(new double[][]{v(-.62 + Math.cos(a) * .16, -.40 + Math.sin(a) * .16, -.1), v(-.62 + Math.cos(a) * (.50 + i % 2 * .16), -.40 + Math.sin(a) * (.50 + i % 2 * .16), -.1)}, .10, .005, 5, i % 2 == 0 ? 0xFFE08A : 0xFF9A3A, .5); }
                glow(-.62, -.40, .1, .8, GOLD, .9);
                for (int i = 0; i < 3; i++) rod(new double[][]{v(1.16 - i * .16, .52 + i * .30, -.5), v(.50 - i * .16, .14 + i * .30, -.4)}, .004, .05, 5, 0xFFC070, .6);
                wisp(.10, .20, .2, 1.28, WispFace.ANGER, -40, -60, -.25, v(.34, .20, 0), 60);
            }
            case "heat" -> {
                glow(0, -.1, -.6, 1.4, 0xFFF0C0, .8);
                fire(-.46, -.46, -.1, .26, v(-.05, .72, 0), 12); fire(.46, -.46, -.1, .26, v(.05, .72, 0), 32);
                fire(0, -.40, .2, .50, v(0, 1.35, 0), 51);
                ball(0, -.40, .62, .24, 12, 0xFFFFF2, 1, 1); glow(0, -.40, .95, .62, 0xFFFFFF, .85);
                spark(-.70, .52, 1, .17, 0xFFFFFF); spark(.68, .66, 1, .14, 0xFFFFFF);
            }
            case "burn" -> {
                rock(0, -.44, -.1, .72, 0x3C3038, 12);
                double[][][] cracks = {{v(-.60, -.36, .50), v(-.26, -.18, .66), v(-.10, -.46, .70), v(.24, -.34, .68), v(.58, -.52, .48)}, {v(-.10, -.46, .70), v(-.20, -.82, .56)}, {v(.24, -.34, .68), v(.36, .02, .48)}};
                for (double[][] c : cracks) { rod(c, .045, .03, 5, 0xFFB040, 1); for (double[] q : c) glow(q[0], q[1], q[2] + .1, .30, FIRE, .7); }
                fire(-.40, .24, .1, .17, v(0, .55, 0), 9); fire(.10, .34, .1, .24, v(0, .75, 0), 44); fire(.50, .14, .1, .14, v(0, .45, 0), 27);
            }
            case "finish" -> {
                double[][] h = heart(.88), zig = {{.08, -.44}, {-.10, -.16}, {.10, .14}};
                for (int e = -1; e <= 1; e += 2) {
                    double[][] o = new double[17][];
                    for (int i = 0; i <= 13; i++) o[i] = h[e > 0 ? i : (26 - i) % 26];
                    System.arraycopy(zig, 0, o, 14, 3);
                    for (int i = 0; i < 17; i++) o[i] = new double[]{o[i][0] - e * .40, o[i][1]};
                    place(move(e * .52, .04, 0), turn(2, -e * 10), turn(1, -e * 12)); plate(o, -.18, .14, .14, .74, 0x7A2030, 0xD0404C, .12, .9);
                }
                place(); glow(0, 0, -.3, 1.0, FIRE, .7);
                fire(0, -.58, .5, .20, v(0, 1.0, 0), 20); spark(0, .56, 1, .26, 0xFFF3C8);
            }
            case "mail" -> {
                place(move(0, -.04, 0), turn(1, -18), turn(0, 6));
                double[][] half = {{.24, .74}, {.56, .80}, {.60, .34}, {.50, .02}, {.54, -.62}, {.26, -.80}};
                double[][] o = new double[12][]; for (int i = 0; i < 6; i++) { o[i] = half[i]; o[11 - i] = new double[]{-half[i][0], half[i][1]}; }
                plate(o, -.22, .26, .20, .74, BRASS_D, 0xD08A44, .05, .9);
                for (int e = -1; e <= 1; e += 2) { double[][] was = at; at = Preview.mul(at, Preview.mul(move(e * .64, .52, .02), new double[][]{{.40, 0, 0, 0}, {0, .30, 0, 0}, {0, 0, .38, 0}})); ball(0, 0, 0, 1, 12, 0xD08A44, .05, .9); at = was; }
                rod(new double[][]{v(-.54, -.44, .04), v(0, -.50, .26), v(.54, -.44, .04)}, .07, .07, 7, GOLD, .9);
                place(); glow(0, .06, .5, .8, 0xFF6A4A, .55);
                place(move(-.04, .10, .34), turn(1, -18)); plate(heart(.34), 0, .08, .10, .66, 0xC03A2A, 0xFF7A4A, .35, 1);
                place(); fire(-.62, .66, -.45, .22, v(-.05, .62, 0), 7); fire(.66, .66, -.45, .22, v(.05, .62, 0), 31); fire(0, .70, -.5, .26, v(0, .74, 0), 19);
            }
            case "saver" -> {
                glow(0, .1, -.7, 1.3, GOLD, .7);
                place(move(0, -.42, .1), turn(0, 24));
                double[][] was = at; at = Preview.mul(at, new double[][]{{.64, 0, 0, 0}, {0, .22, 0, 0}, {0, 0, .40, 0}}); ball(0, 0, 0, 1, 14, 0xD8A888, .02, .3); at = was;
                for (int i = 0; i < 4; i++) { double x = .52 + i * .02, z = .30 - i * .19; rod(new double[][]{v(x - .16, -.02, z), v(x + .10, .10, z), v(x + .20, .34, z)}, .11, .085, 7, 0xD8A888, .3); }
                rod(new double[][]{v(-.40, .02, .26), v(-.50, .22, .20), v(-.36, .42, .14)}, .12, .09, 7, 0xD8A888, .3);
                rod(new double[][]{v(-.52, -.06, 0), v(-1.0, -.24, 0)}, .24, .26, 9, 0xA84A36, .3); place();
                fire(.02, .14, .5, .27, v(0, .80, 0), 33); spark(-.62, .72, 1, .16, 0xFFF3C8); spark(.72, .74, 1, .20, 0xFFF3C8);
            }
            case "dome" -> {
                glow(0, -.2, -.8, 1.4, GOLD, .6);
                double[][] arch = new double[25][], base = new double[33][];
                for (int i = 0; i < 25; i++) { double a = Math.PI * i / 24; arch[i] = v(Math.cos(a) * 1.06, -.66 + Math.sin(a) * 1.50, -.2); }
                for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; base[i] = v(Math.cos(a) * 1.06, -.66 + Math.sin(a) * .26, Math.sin(a) * .5 - .2); }
                rod(arch, .06, .06, 7, 0xFFE9A8, 1); rod(base, .055, .055, 7, GOLD, 1);
                for (int k = 1; k < 5; k++) for (int i = 0; i < 24; i++) { double a = Math.PI * i / 24, b = Math.PI * (i + 1) / 24, r0 = 1.03 - k * .05, r1 = r0 - .05; int c = k;
                    Preview.quad(new double[][]{v(Math.cos(a) * r0, -.66 + Math.sin(a) * r0 * 1.42, .9), v(Math.cos(b) * r0, -.66 + Math.sin(b) * r0 * 1.42, .9), v(Math.cos(b) * r1, -.66 + Math.sin(b) * r1 * 1.42, .9), v(Math.cos(a) * r1, -.66 + Math.sin(a) * r1 * 1.42, .9)},
                            new double[4][2], (u, w) -> (120 - c * 24) << 24 | 0xFFE08A, new double[]{1, 1, 1}, 2); }
                for (int i = 0; i < 3; i++) rod(new double[][]{v(-.80 + i * .10, -.10 + i * .30, .9), v(-.72 + i * .15, .10 + i * .28, .9)}, .035, .02, 5, 0xFFFFFF, 1);
                wisp(0, .06, 0, .84, WispFace.PROUD, 0, 0, .05, STILL, 40);
                spark(.62, .56, 1.1, .26, 0xFFFFFF);
            }
            case "glow" -> {
                for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6 + .12, far = i % 2 == 0 ? 1.30 : 1.0; rod(new double[][]{v(Math.cos(a) * .46, Math.sin(a) * .46, -.5), v(Math.cos(a) * far, Math.sin(a) * far, -.5)}, .11, .006, 5, i % 2 == 0 ? 0xC890FF : 0x8A4CE0, .5); }
                glow(0, 0, -.4, 1.4, 0xA868FF, .9); hue = 2; wisp(0, .26, .3, 1.15, WispFace.JOY, 0, 0, .05, STILL, 20); hue = 0;
                spark(-.86, .56, 1, .16, 0xF0E4FF); spark(.88, .40, 1, .20, 0xF0E4FF);
            }
            case "stash" -> {
                glow(0, .2, -.8, 1.3, 0x9A6BD8, .6);
                place(move(0, -.40, 0), turn(0, 16), turn(1, -28), size(1.12)); chest(58, 0x5A3C66); place();
                glow(0, .02, .3, .7, GOLD, .9); ball(-.18, -.10, .10, .13, 6, GOLD, .5, 1); ball(.14, -.06, .12, .12, 6, TEAL, .5, 1); ball(-.01, .02, .0, .13, 6, 0xFFE08A, .6, 1);
                spark(-.48, .74, 1, .15, 0xF0E4FF); spark(.10, .84, 1, .22, 0xFFF3C8); spark(.66, .62, 1, .13, 0xF0E4FF);
            }
            case "aura" -> {
                for (int k = 0; k < 3; k++) { double r = .56 + k * .30; double[][] o = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; o[i] = v(Math.cos(a) * r, -.64 + Math.sin(a) * r * .30, Math.sin(a) * r * .6); } rod(o, .05 - k * .008, .05 - k * .008, 6, k == 0 ? 0xD8F6FF : 0x5FC8F0, 1); }
                glow(0, -.3, -.6, 1.4, 0x4FC8FF, .7);
                hue = 3; fire(0, -.40, .2, .36, v(0, 1.05, 0), 51); hue = 0;
                for (int e = -1; e <= 1; e += 2) { place(move(e * .74, -.30, .35), size(.8)); ball(0, .30, 0, .16, 9, 0xD0A488, .05, .3); lathe(new double[][]{{.24, -.34}, {.20, -.05}, {.10, .14}}, 9, e < 0 ? 0xA84A36 : 0x5FB85A, .03, .3); }
                place(); spark(-.40, .82, 1, .14, 0xE8FCFF); spark(.50, .66, 1, .17, 0xE8FCFF);
            }
            case "bless" -> {
                glow(0, .1, -.7, 1.4, 0x6FD8FF, .8);
                place(turn(2, -32), turn(1, 20));
                double[][] e = {{-.17, -.38}, {-.15, .82}, {0, 1.14}, {.15, .82}, {.17, -.38}};
                for (int z = -1; z <= 1; z += 2) for (int i = 0; i < 4; i++) { double[] a = e[i], b = e[i + 1]; facet(v(a[0], a[1], 0), v(b[0], b[1], 0), v(0, i == 1 || i == 2 ? .86 : b[1], z * .08), v(0, i == 1 || i == 2 ? .86 : a[1], z * .08), i < 2 ? 0xA8ECFF : 0xF4FEFF, .55, 1); }
                rod(new double[][]{v(-.42, -.36, 0), v(0, -.42, 0), v(.42, -.36, 0)}, .08, .08, 7, BRASS, .9); rod(new double[][]{v(0, -.44, 0), v(0, -.88, 0)}, .08, .075, 7, 0x3A5068, .3); ball(0, -.96, 0, .13, 8, TEAL, .3, 1);
                place(); hue = 3; fire(-.34, .10, .5, .16, v(.10, .55, 0), 11); fire(.40, .02, .4, .13, v(-.05, .45, 0), 40); fire(.24, .62, .5, .15, v(.10, .50, 0), 27); hue = 0;
                spark(.62, .92, 1, .24, 0xFFFFFF);
            }
            case "grow" -> {
                glow(0, .3, -.8, 1.3, 0x72D46A, .5);
                box(-1.0, -1.10, -.5, 1.0, -.66, .5, 0x5A4030); for (int i = 0; i < 4; i++) box(-.86 + i * .50, -.68, -.5, -.64 + i * .50, -.60, .5, 0x6E503C);
                double[] tall = {.34, .70, 1.10};
                for (int i = 0; i < 3; i++) { double x = -.62 + i * .60, h = tall[i]; rod(new double[][]{v(x, -.64, .1), v(x + .03, -.64 + h * .5, .1), v(x, -.64 + h, .1)}, .05, .03, 6, 0x6FA848, .3); leaf(x - .13, -.64 + h * .55, .15, 52, .17 + i * .05); leaf(x + .14, -.64 + h * .75, .15, -46, .18 + i * .06); leaf(x, -.64 + h + .12, .15, 6, .18 + i * .06); }
                hue = 4; fire(-.50, .58, .4, .18, v(-.15, .50, 0), 14); hue = 0; spark(.04, .60, 1, .15, 0xEFFFD8); spark(-.92, .20, 1, .12, 0xEFFFD8);
            }
            case "rich" -> {
                glow(0, .1, -.8, 1.3, GOLD, .5);
                ear(-.36, -.06, 0, 20, .98); ear(.36, -.06, 0, -20, .98); ear(0, -.02, .25, 0, 1.08);
                for (int k = 0; k < 3; k++) rod(new double[][]{v(-.24, -.62 + k * .07, .30), v(0, -.64 + k * .07, .40), v(.24, -.62 + k * .07, .30)}, .05, .05, 6, 0x5FB85A, .4);
                spark(-.84, .50, 1, .18, 0xFFF3C8); spark(.84, .56, 1, .15, 0xFFF3C8);
            }
            case "trees" -> {
                log(-.44, -.72, 0, .27, .55, -24); log(.24, -.74, 0, .27, .55, -24); log(-.10, -.32, 0, .27, .55, -24);
                place(move(.26, .40, .35), turn(2, 38), turn(1, 14), size(.86));
                rod(new double[][]{v(0, -.98, 0), v(.03, 0, 0), v(0, .72, 0)}, .08, .07, 8, WOOD, .15); box(-.13, .36, -.12, .13, .74, .12, BRASS_D);
                double[][] ax = {{-.12, .72}, {-.62, .92}, {-.72, .55}, {-.62, .18}, {-.12, .38}}; plate2(ax, -.05, .10, 0xB8C0CC); place();
                leaf(-.70, .52, .3, 34, .26); leaf(-.46, .70, .2, -10, .20); spark(.92, -.10, 1, .15, 0xEFFFD8);
            }
            case "feast" -> {
                glow(0, .2, -.8, 1.3, GOLD, .4);
                place(move(0, -.46, 0), turn(0, 20)); lathe(new double[][]{{.22, -.46}, {.34, -.40}, {.66, -.14}, {.80, .22}, {.74, .24}, {.60, -.02}}, 16, 0x8A5A34, 0, .3); lathe(new double[][]{{.73, .14}, {0, .16}}, 16, 0xD8903A, .25, .2);
                ball(-.24, .20, .20, .17, 8, 0xF07A3A, .1, .3); ball(.22, .19, .24, .15, 8, 0xF2D08A, .1, .3); ball(.06, .20, -.20, .17, 8, 0xD8503A, .1, .3); place(); leaf(.02, -.18, .62, 70, .13);
                for (int i = 0; i < 3; i++) for (int k = 0; k < 8; k++) glow(-.36 + i * .36 + Math.sin(k * .8 + i * 1.7) * .09, .06 + k * .11, .1, .13 + k * .006, 0xFFEED0, .36);
                spark(.80, .60, 1, .15, 0xFFF3C8);
            }
            case "thorn" -> {
                glow(0, 0, -.7, 1.3, 0x8ACF5A, .5);
                double[][] s = new double[22][]; for (int i = 0; i <= 10; i++) { double u = i / 10.0, x = u < .45 ? .58 : .58 * Math.pow(Math.cos((u - .45) / .55 * Math.PI / 2), .75), y = .62 - u * 1.36; s[i] = new double[]{x, y}; s[21 - i] = new double[]{-x, y}; }
                place(turn(1, -14)); plate(s, -.2, .16, .12, .80, WOOD_D, 0x7A6038, 0, .3); place();
                double[][] a = new double[9][], b = new double[9][]; for (int i = 0; i < 9; i++) { double u = i / 8.0; a[i] = v(-.86 + u * 1.7, .74 - u * 1.2 + Math.sin(u * 7) * .12, .30); b[i] = v(.84 - u * 1.7, .60 - u * 1.3 + Math.cos(u * 6) * .12, .22); }
                bramble(b, .075); bramble(a, .085); leaf(-.62, .30, .45, 60, .20); leaf(.60, .10, .45, -70, .20);
            }
            case "prick" -> {
                glow(0, 0, -.6, 1.3, 0xA6D85A, .55);
                for (int i = 0; i < 12; i++) thorn(0, 0, i * 30 + 15, i % 2 == 0 ? 1.12 : .82, i % 2 == 0 ? 0xF0E6C0 : 0xC8B880);
                ball(0, 0, .12, .40, 10, 0x5A8A3A, .08, .5); for (int i = 0; i < 5; i++) { double a = i * 1.257 + .3; thorn(Math.cos(a) * .10, Math.sin(a) * .10, i * 72 + 17, .42, 0xFFF6D8); }
                spark(1.0, .30, 1, .16, 0xFFFFFF); spark(-.52, .94, 1, .20, 0xFFFFFF);
            }
            case "petal" -> {
                glow(0, .1, -.7, 1.4, 0xF07AA0, .45);
                rod(new double[][]{v(.10, -1.16, 0), v(.02, -.60, 0), v(0, .06, 0)}, .06, .05, 7, 0x5FA048, .3); leaf(-.28, -.74, .1, 58, .30); leaf(.32, -.58, .1, -58, .28);
                for (int i = 0; i < 6; i++) { double a = i * Math.PI / 3 + .2; double[][] was = at; at = Preview.mul(move(Math.cos(a) * .42, .20 + Math.sin(a) * .42, .10), Preview.mul(turn(2, Math.toDegrees(a)), new double[][]{{.36, 0, 0, 0}, {0, .24, 0, 0}, {0, 0, .10, 0}})); ball(0, 0, 0, 1, 12, i % 2 == 0 ? 0xF58AAC : 0xFFB0C8, .15, .5); at = was; }
                ball(0, .20, .22, .20, 10, GOLD, .5, 1); glow(0, .20, .6, .5, GOLD, .5);
                place(move(.74, .78, .3), turn(1, -14)); plate(heart(.24), 0, .06, .08, .68, 0xC03A4A, 0xFF7A8A, .3, 1); place(); spark(-.80, .72, 1, .15, 0xFFFFFF);
            }
            // ---- what each class's light is born with
            case "k_light" -> { for (int i = 0; i < 14; i++) { double a = i * Math.PI / 7, far = i % 2 == 0 ? 1.34 : 1.06; rod(new double[][]{v(Math.cos(a) * .5, Math.sin(a) * .5, -.7), v(Math.cos(a) * far, Math.sin(a) * far, -.7)}, .13, .01, 6, i % 2 == 0 ? 0xFFE08A : 0xFFB04A, .5); }
                glow(0, 0, -.5, 1.4, GOLD, .9); hue = 1; wisp(0, .30, .2, 1.45, WispFace.PROUD, 0, 0, .05, STILL, 20); hue = 0; }
            case "k_shadow" -> { double[][] c = new double[26][]; glow(0, 0, -.8, 1.4, 0x8A4CE0, .9);
                place(move(0, 0, -.5), turn(2, 24)); for (int i = 0; i < 13; i++) { double a = Math.toRadians(62 + i * (236.0 / 12)), b = Math.toRadians(298 - i * (236.0 / 12)); c[i] = v(Math.cos(a) * 1.12, Math.sin(a) * 1.12, 0); c[13 + i] = v(Math.cos(b) * .86 + .30, Math.sin(b) * .98, 0); }
                for (int i = 0; i < 12; i++) facet(c[i], c[i + 1], c[24 - i], c[25 - i], i % 2 == 0 ? 0xB8A0E8 : 0x9A80D0, .25, .6); place();
                hue = 2; wisp(.12, .30, .2, 1.4, WispFace.CURIOUS, 14, 20, .1, STILL, 20); hue = 0; spark(.90, .56, 1, .17, 0xF0E4FF); }
            case "k_keeper" -> { for (int k = 0; k < 2; k++) { double r = .78 + k * .30; double[][] o = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; o[i] = v(Math.cos(a) * r, Math.sin(a) * r, -.6); } rod(o, .05, .05, 6, k == 0 ? 0xD8F6FF : 0x5FC8F0, 1); }
                glow(0, 0, -.7, 1.4, 0x4FC8FF, .8); hue = 3; wisp(0, .30, .2, 1.45, WispFace.PROUD, 0, 0, .05, STILL, 30); hue = 0; }
            case "k_binder" -> { glow(0, 0, -.8, 1.4, 0x72D46A, .7);
                for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6 + .1; leaf(Math.cos(a) * .98, Math.sin(a) * .98, -.5, Math.toDegrees(a) - 90 + (i % 2 == 0 ? 24 : -24), .30); }
                hue = 4; wisp(0, .30, .2, 1.4, WispFace.JOY, 0, 0, .05, STILL, 30); hue = 0;
                ball(-.62, -.72, .2, .13, 7, 0xF58AAC, .2, .6); ball(.66, -.66, .2, .12, 7, 0xFFE08A, .2, .6); }
            // ---- orders
            case "find" -> { ore(.42, -.62, .56, GOLD); wisp(-.32, .16, .3, 1.12, WispFace.CURIOUS, 18, 60, -.45, v(-.05, 0, 0), 30); spark(.72, .12, 1.2, .17, 0xFFF3C8); }
            case "wood" -> { log(-.34, -.78, .1, .29, .55, -24); log(.36, -.78, .1, .29, .55, -24); log(.02, -.30, .1, .29, .55, -24); wisp(.02, .42, -.1, .82, WispFace.JOY, 4, 4, .05, STILL, 30); }
            case "mine" -> { place(move(.18, .16, -.2), turn(2, -40), turn(1, 15), size(.98)); pickaxe(IRON); place(); ore(-.30, -.50, .56, 0xFF9A5A); spark(-.2, .28, 1.2, .18, 0xFFF3C8); }
            case "crop" -> {
                glow(0, .1, -.8, 1.2, GOLD, .3);
                Random o = new Random(3);
                for (int i = 0; i < 13; i++) {
                    double u = (i - 6) / 6.0, z = (i % 3 - 1) * .16, tx = u * .72, ty = .62 - .28 * u * u + (i % 3) * .1;
                    rod(new double[][]{v(-u * .34, -1.0, z), v(0, -.32, z), v(tx * .62, .2, z), v(tx, ty - .3, z)}, .032, .026, 5, 0xC89A40, .2);
                    for (int k = 0; k < 5; k++) for (int e = -1; e <= 1; e += 2) crystal(tx * (.96 + k * .035) + e * .03, ty - .38 + k * .115, z + .03, .055, .20, -e * 26 - u * 14, 0, (k + i) % 2 == 0 ? 0xF7CC5A : 0xE0A436, .1);
                }
                for (int k = 0; k < 3; k++) rod(new double[][]{v(-.17, -.36 + k * .06, .25), v(0, -.38 + k * .06, .33), v(.17, -.36 + k * .06, .25)}, .05, .05, 6, RED, .4);
                box(-.2, -.40, -.2, .2, -.2, .24, RED);
            }
            case "follow" -> { wisp(0, -.34, .2, 1.5, WispFace.JOY, 8, 8, .05, v(-.04, 0, 0), 20); spark(-.78, .42, 1, .17, 0xFFF3C8); spark(.8, .1, 1, .13, 0xFFF3C8); }
            case "tree" -> { fire(0, -.62, .3, .27, v(0, .5, 0), 25);
                for (int e = -1; e <= 1; e++) { rod(new double[][]{v(e * .1, -.2, 0), v(e * .42, .22, 0), v(e * .74, .56 + (e == 0 ? .2 : 0), 0)}, .05, .035, 6, BRASS, .8); int q = e < 0 ? GOLD : e == 0 ? 0xFF6A4A : TEAL; glow(e * .74, .56 + (e == 0 ? .2 : 0), .3, .5, q, .5); ball(e * .74, .56 + (e == 0 ? .2 : 0), .05, .2, 8, q, .35, 1); } }
            // ---- distortion of gear: whole, and eaten by the Darkness
            case "w_tool", "w_tool_dark" -> { boolean d = name.endsWith("dark"); place(turn(2, -40), turn(1, 18), size(1.06)); pickaxe(d ? 0x7C5EB4 : 0xC4CCDA, 1.45); place();
                if (d) blight(new double[][]{{-.32, .76, 24}, {.46, .50, -20}, {.74, .02, -50}, {-.14, -.18, -56}, {-.46, -.58, 46}}); }
            case "w_blade", "w_blade_dark" -> { boolean d = name.endsWith("dark");
                place(turn(2, -42), turn(1, 20));
                double[][] e = {{-.19, -.38}, {-.17, .82}, {0, 1.16}, {.17, .82}, {.19, -.38}};
                for (int z = -1; z <= 1; z += 2) for (int i = 0; i < 4; i++) { double[] a = e[i], b = e[i + 1]; boolean tip = i == 1 || i == 2;
                    facet(v(a[0], a[1], 0), v(b[0], b[1], 0), v(0, tip ? .84 : b[1], z * .08), v(0, tip ? .84 : a[1], z * .08), i < 2 ? (d ? 0x5A4490 : 0x98A2B4) : d ? 0x9474D0 : 0xE4EAF4, d ? .1 : 0, 1); }
                rod(new double[][]{v(-.44, -.34, 0), v(0, -.42, 0), v(.44, -.34, 0)}, .09, .09, 7, d ? IRON_D : BRASS, .9);
                rod(new double[][]{v(0, -.44, 0), v(0, -.88, 0)}, .085, .08, 7, WOOD_D, .3); ball(0, -.96, 0, .14, 8, d ? 0x6A4E9C : GOLD, .1, 1); place();
                if (d) blight(new double[][]{{.52, .62, -34}, {.20, .10, 40}, {-.06, .02, -60}, {-.42, -.18, 40}, {-.62, -.72, 60}}); }
            case "w_armor", "w_armor_dark" -> { boolean d = name.endsWith("dark");
                int steel = d ? 0x7C5EB4 : 0xB4BECE, dim = d ? 0x4A3878 : 0x7E8798, trim = d ? 0x8A78A8 : BRASS;
                place(move(0, -.04, 0), turn(1, -18), turn(0, 6));
                double[][] half = {{.24, .74}, {.56, .80}, {.60, .34}, {.50, .02}, {.54, -.62}, {.26, -.80}};
                double[][] o = new double[12][]; for (int i = 0; i < 6; i++) { o[i] = half[i]; o[11 - i] = new double[]{-half[i][0], half[i][1]}; }
                plate(o, -.22, .26, .20, .74, dim, steel, d ? .06 : 0, .9);
                rod(new double[][]{v(-.26, .74, .02), v(-.14, .56, .20), v(.14, .56, .20), v(.26, .74, .02)}, .06, .06, 7, trim, .9);
                rod(new double[][]{v(0, .52, .26), v(0, -.02, .36), v(0, -.74, .14)}, .05, .04, 6, trim, .9);
                rod(new double[][]{v(-.54, -.44, .04), v(0, -.50, .26), v(.54, -.44, .04)}, .07, .07, 7, trim, .9);
                for (int s = -1; s <= 1; s += 2) { double[][] was = at;
                    at = Preview.mul(at, Preview.mul(move(s * .74, .56, .02), Preview.mul(turn(2, -s * 24), new double[][]{{.32, 0, 0, 0}, {0, .28, 0, 0}, {0, 0, .34, 0}}))); ball(0, 0, 0, 1, 10, steel, d ? .06 : 0, .9);
                    at = Preview.mul(was, Preview.mul(move(s * .80, .40, .02), turn(2, -s * 24))); box(-.26, -.06, -.28, .26, .04, .28, trim); at = was; }
                place();
                if (d) blight(new double[][]{{-.70, .70, 26}, {.26, .22, -30}, {.72, .66, -24}, {-.30, -.12, 40}, {.12, -.60, -20}, {-.46, -.62, 50}}); }
            // ---- «Лучи»
            case "mitt" -> {
                place(turn(2, 14), turn(1, -16));
                box(-.44, -1.02, -.30, .46, -.62, .30, 0xB8502C); box(-.48, -.70, -.34, .50, -.58, .34, BRASS);
                double[][] was = at; at = Preview.mul(at, new double[][]{{.52, 0, 0, .02}, {0, .84, 0, .12}, {0, 0, .36, 0}}); ball(0, 0, 0, 1, 14, 0x8A5234, .04, .2);
                at = Preview.mul(was, Preview.mul(move(.56, -.02, .04), Preview.mul(turn(2, -38), new double[][]{{.20, 0, 0, 0}, {0, .42, 0, 0}, {0, 0, .24, 0}}))); ball(0, 0, 0, 1, 12, 0x9A5E3C, .04, .2);
                at = Preview.mul(was, move(.13, .06, 0)); plate(heart(.30), .30, .30, .36, .44, 0xD8642C, 0xFFB454, .5, .9); place();
            }
            case "r_spark" -> {
                double[][] o = new double[16][]; for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8 + Math.PI / 2, k = i % 4 == 0 ? 1.08 : i % 4 == 2 ? .52 : .26; o[i] = new double[]{Math.cos(a) * k, Math.sin(a) * k}; }
                glow(0, 0, -.6, 1.4, GOLD, .7); place(turn(1, -16)); plate(o, -.1, .06, .22, .42, 0xFFB43C, 0xFFE28A, .25, .8); place(); spark(-.62, .62, .8, .16, 0xFFF3C8); spark(.66, -.62, .8, .13, 0xFFF3C8);
            }
            case "r_flame" -> {
                rock(-.34, -.86, .1, .24, ASH_D, 2); rock(.34, -.88, .1, .24, ASH_D, 3); rock(0, -.94, .4, .26, ASH, 4);
                fire(-.34, -.46, 0, .24, v(.05, .5, 0), 12); fire(.36, -.46, 0, .24, v(-.05, .5, 0), 32); fire(0, -.38, .25, .44, v(0, 1.0, 0), 51);
            }
            case "r_sun" -> {
                glow(0, 0, -.6, 1.4, GOLD, .8);
                for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6 + .1, far = i % 2 == 0 ? 1.08 : .90; rod(new double[][]{v(Math.cos(a) * .60, Math.sin(a) * .60, 0), v(Math.cos(a) * far, Math.sin(a) * far, 0)}, .13, .01, 6, i % 2 == 0 ? 0xFFC24A : 0xFF9A3A, .6); }
                ball(0, 0, 0, .56, 14, 0xFFD86A, .35, .9);
            }
            case "r_pick" -> { place(turn(2, -38), turn(1, 18)); pickaxe(0xB8C0D0); place(); rock(.62, -.74, .2, .26, ASH, 7); ball(.60, -.66, .44, .08, 6, GOLD, .5, 1); spark(-.80, .72, .8, .15, 0xFFF3C8); }
            case "r_hand" -> {
                place(move(0, -.30, 0), turn(1, -14), turn(2, 6));
                box(-.36, -.62, -.12, .36, -.34, .16, BRASS); box(-.33, -.36, -.10, .33, .22, .13, IRON);
                double[] h = {.50, .64, .60, .44};
                for (int i = 0; i < 4; i++) { double x = -.25 + i * .167, u = (i - 1.5) * .09; rod(new double[][]{v(x, .18, .02), v(x + u * .6, .18 + h[i] * .5, .06), v(x + u, .18 + h[i], .02)}, .084, .062, 7, i % 2 == 0 ? 0x9CA2B0 : IRON, .8); ball(x + u * .55, .18 + h[i] * .46, .07, .085, 7, BRASS, 0, .8); }
                rod(new double[][]{v(.28, -.18, .04), v(.52, .06, .12), v(.62, .32, .1)}, .10, .07, 7, 0x9CA2B0, .8);
                place(); fire(0, -.44, .55, .17, v(0, .38, 0), 40);
            }
            case "r_heart" -> { glow(0, 0, -.6, 1.35, 0xFF5A4A, .5); place(move(0, .0, 0), turn(1, -16)); plate(heart(1.02), -.28, .16, .24, .66, 0xA82A30, 0xF05048, .12, 1); place(); spark(-.48, .48, 1, .2, 0xFFFFFF); }
            case "r_sword" -> {
                place(turn(2, -42), turn(1, 20));
                double[][] e = {{-.15, -.38}, {-.13, .82}, {0, 1.14}, {.13, .82}, {.15, -.38}};
                for (int z = -1; z <= 1; z += 2) for (int i = 0; i < 4; i++) { double[] a = e[i], b = e[i + 1]; facet(v(a[0], a[1], 0), v(b[0], b[1], 0), v(0, i == 1 || i == 2 ? .86 : b[1], z * .07), v(0, i == 1 || i == 2 ? .86 : a[1], z * .07), i < 2 ? 0x6E5AA0 : 0xA998E0, .08, 1); }
                rod(new double[][]{v(-.42, -.36, 0), v(0, -.42, 0), v(.42, -.36, 0)}, .075, .075, 7, BRASS, .9); ball(-.44, -.35, 0, .10, 7, GOLD, 0, 1); ball(.44, -.35, 0, .10, 7, GOLD, 0, 1);
                rod(new double[][]{v(0, -.44, 0), v(0, -.88, 0)}, .075, .07, 7, 0x4A2E3A, .3); ball(0, -.96, 0, .12, 8, 0xB06AF0, .3, 1); place(); spark(.42, .62, .9, .17, 0xF0E4FF);
            }
            case "r_feather" -> {
                place(turn(2, -32), turn(1, 16));
                double[][] q = new double[13][]; for (int i = 0; i < 13; i++) { double u = i / 12.0; q[i] = v(.22 * Math.sin(u * 2.2) - .12, -1.08 + u * 2.12, 0); }
                for (int s = -1; s <= 1; s += 2) for (int i = 3; i < 12; i++) { double u = i / 12.0, w = .40 * Math.sin(Math.PI * Math.min(1, (u - .16) / .84) * .94 + .1); double[] a = q[i], b = q[i + 1];
                    facet(a, b, v(b[0] + s * w * .92, b[1] + .16, -.14), v(a[0] + s * w, a[1] + .10, -.16), (i + (s > 0 ? 1 : 0)) % 2 == 0 ? 0xB9A6E6 : 0x8E78C8, .06, .3); }
                rod(q, .045, .015, 6, CREAM, .6); place();
            }
            case "r_shield" -> { draw("shield"); }
            case "r_moon" -> {
                double[][] c = new double[26][]; glow(-.1, 0, -.6, 1.3, 0x9A6BD8, .7);
                place(turn(2, 24), turn(1, -10));
                for (int i = 0; i < 13; i++) { double a = Math.toRadians(62 + i * (236.0 / 12)), b = Math.toRadians(298 - i * (236.0 / 12)); double x = Math.cos(b), y = Math.sin(b); c[i] = v(Math.cos(a) * .94, Math.sin(a) * .94, 0); c[13 + i] = v(x * .70 + .28, y * .80, 0); }
                for (int i = 0; i < 12; i++) { double[] a = c[i], b = c[i + 1], p = c[25 - i], n = c[24 - i], ma = v((a[0] + p[0]) / 2, (a[1] + p[1]) / 2, .20), mb = v((b[0] + n[0]) / 2, (b[1] + n[1]) / 2, .20);
                    facet(a, b, mb, ma, i % 2 == 0 ? 0xE6DCF8 : 0xCFC0EE, .15, .6); facet(ma, mb, n, p, i % 2 == 0 ? 0xA894D8 : 0x9480C8, .1, .6); }
                place(); spark(.52, .30, .8, .22, 0xFFF3C8); spark(.68, -.34, .8, .13, 0xF0E4FF);
            }
            case "r_food" -> {
                place(move(0, -.14, 0), turn(0, 24), turn(2, 14), turn(1, 20));
                double[][] was = at; at = Preview.mul(at, new double[][]{{1.0, 0, 0, 0}, {0, .56, 0, 0}, {0, 0, .62, 0}}); ball(0, 0, 0, .98, 12, 0xC88242, .04, .25); at = was;
                for (int i = -1; i <= 1; i++) rod(new double[][]{v(i * .42 - .16, .42 - Math.abs(i) * .06, .24), v(i * .42, .50 - Math.abs(i) * .07, .02), v(i * .42 + .14, .42 - Math.abs(i) * .06, -.22)}, .07, .05, 6, 0xF6D69A, .1);
                place(); glow(0, .2, .6, .9, GOLD, .22);
                for (int i = 0; i < 3; i++) for (int k = 0; k < 7; k++) glow(-.36 + i * .36 + Math.sin(k * .9 + i) * .06, .52 + k * .08, .3, .10, CREAM, .32);
            }
            case "r_home" -> { draw("home"); }
            case "r_crystal" -> {
                rock(0, -.86, -.1, .62, ASH_D, 9); glow(0, 0, -.6, 1.3, TEAL, .55);
                crystal(0, -.65, 0, .32, 1.62, -4, 0, 0x5FD8E4, .22); crystal(-.38, -.62, .1, .22, 1.05, 24, 0, 0x3FA8C8, .2); crystal(.40, -.62, .1, .23, 1.2, -24, 0, 0x8CEBEE, .2); crystal(.68, -.66, .2, .14, .6, -46, 0, 0x3FA8C8, .2);
                spark(-.1, .82, 1, .2, 0xFFFFFF);
            }
            case "r_bond" -> {
                for (int e = -1; e <= 1; e += 2) {
                    place(move(e * .34, e * .10, 0), turn(2, 20), turn(1, e * 34));
                    double[][] o = new double[25][]; for (int i = 0; i < 25; i++) { double a = i * Math.PI / 12; o[i] = v(Math.cos(a) * .52, Math.sin(a) * .52, 0); }
                    rod(o, .125, .125, 8, e < 0 ? BRASS : 0x5FB85A, .9);
                }
                place(); glow(0, 0, .4, .5, GOLD, .5); spark(0, .02, .9, .2, 0xFFF3C8);
            }
            case "r_paw" -> {
                glow(0, 0, -.5, 1.3, 0x72D46A, .6);
                double[][] p = {{0, -.34, .46, .40}, {-.62, .10, .19, .25}, {-.24, .52, .20, .27}, {.24, .52, .20, .27}, {.62, .10, .19, .25}};
                for (double[] q : p) { place(move(q[0], q[1], 0), new double[][]{{q[2], 0, 0, 0}, {0, q[3], 0, 0}, {0, 0, .22, 0}}); ball(0, 0, 0, 1, 12, q[2] > .3 ? 0x6FC867 : 0x8ADB7C, .15, .6); }
                place();
            }
            case "r_leaf" -> {
                place(turn(2, -28), turn(1, 18));
                double[][] o = new double[20][]; for (int i = 0; i < 20; i++) { double a = i * Math.PI / 10, y = Math.cos(a), w = .56 * Math.pow(Math.abs(Math.sin(a)), 1.25) * (1 - .22 * y); o[i] = new double[]{Math.signum(Math.sin(a)) * w, y * 1.02}; }
                for (int i = 0; i < 10; i++) { double[] a = o[i], b = o[i + 1]; for (int s = -1; s <= 1; s += 2) facet(v(s * a[0], a[1], -.1), v(s * b[0], b[1], -.1), v(0, b[1] - .12, .10), v(0, a[1] - .12, .10), i % 2 == 0 ? 0x5FB85A : 0x4DA04C, .06, .4); }
                rod(new double[][]{v(0, .84, .12), v(0, 0, .15), v(0, -.98, .10), v(.10, -1.24, .05)}, .02, .055, 6, 0xC8E8A0, .4); place(); spark(-.60, .56, .9, .14, 0xEFFFD8);
            }
            // ---- skills of the four classes (tools/gui/class_art.py)
            case "c_veil" -> {
                glow(.1, .1, -.8, 1.3, 0x8A4CE0, .6);
                place(move(-.06, .12, 0), turn(1, -22));
                box(-.46, -.14, -.42, .46, .74, .42, 0x4A3A66);
                for (int e = -1; e <= 1; e += 2) { box(e * .23 - .11, .20, .42, e * .23 + .11, .32, .45, 0xF0DCFF); glow(e * .23, .26, .6, .34, 0xC890FF, .8); }
                for (int k = 0; k < 3; k++) { double[][] o = new double[17][]; for (int i = 0; i < 17; i++) { double a = i * Math.PI / 8; o[i] = v(Math.cos(a) * (.60 + k * .05), -.02 - k * .19 + Math.sin(a + k) * .04, Math.sin(a) * (.56 + k * .05)); } rod(o, .125, .125, 7, k % 2 == 0 ? 0x7A48C0 : 0x5A2F98, .4); }
                rod(new double[][]{v(.34, -.40, .50), v(.52, -.68, .56), v(.44, -.94, .58), v(.60, -1.16, .5)}, .15, .10, 6, 0x7A48C0, .4);
                place();
                double[][] bits = {{.62, .62, .13}, {.80, .36, .10}, {.72, .92, .08}, {.94, .70, .06}, {.86, .06, .07}, {1.02, .28, .05}, {.50, .98, .07}};
                for (double[] b : bits) { box(b[0] - b[2], b[1] - b[2], .2, b[0] + b[2], b[1] + b[2], .3 + b[2], 0x6A3CB0); glow(b[0], b[1], .5, b[2] * 3, 0xA868FF, .5); }
            }
            case "c_flare" -> {
                glow(0, 0, -.8, 1.5, GOLD, .9);
                for (int i = 0; i < 14; i++) { double a = i * Math.PI / 7 + .1, far = i % 2 == 0 ? 1.34 : 1.02; rod(new double[][]{v(Math.cos(a) * .5, Math.sin(a) * .5, -.7), v(Math.cos(a) * far, Math.sin(a) * far, -.7)}, .12, .01, 6, i % 2 == 0 ? 0xFFD870 : 0xFF9A3A, .4); }
                Preview.ambient = 1.05F; Preview.lamp = new double[]{-1.5, 1.5, 3, .4};
                Preview.block("light_lantern_full", Preview.mul(move(0, -.86, 0), Preview.mul(turn(0, 10), Preview.mul(turn(1, 28), size(1.7)))));
                glow(0, -.1, 1.2, 1.0, 0xFFE8A0, .55);
                spark(-.80, .62, 1, .20, 0xFFF3C8); spark(.84, .50, 1, .16, 0xFFF3C8); spark(.66, -.80, 1, .18, 0xFFF3C8);
            }
            case "c_bow" -> {
                glow(0, 0, -.8, 1.3, 0x4FC8FF, .7);
                place(turn(2, -40), turn(1, 14));
                for (int e = -1; e <= 1; e += 2) { double[][] o = new double[9][]; for (int i = 0; i < 9; i++) { double u = i / 8.0; o[i] = v(-.52 + .62 * u * u + .06 * Math.sin(u * 6), e * (.10 + u * .98), 0); } rod(o, .115, .045, 7, 0x3E93B8, .9); ball(o[8][0], o[8][1], 0, .085, 7, GOLD, .1, 1); }
                box(-.62, -.16, -.11, -.42, .16, .11, BRASS);
                rod(new double[][]{v(.10, 1.08, 0), v(.34, 0, 0), v(.10, -1.08, 0)}, .016, .016, 5, 0xD8F6FF, 1);
                rod(new double[][]{v(.34, 0, .05), v(-.96, 0, .05)}, .04, .03, 6, 0xBFF2FF, 1);
                glow(-1.0, 0, .3, .62, 0x7FE0FF, .9); at = Preview.mul(at, move(-.86, 0, .05)); at = Preview.mul(at, turn(2, 90)); lathe(new double[][]{{.17, 0}, {.10, .20}, {0, .44}}, 6, 0xE8FCFF, .6, 1);
                place(); spark(.58, .74, .8, .14, 0xDFF8FF);
            }
            case "c_bloom" -> {
                glow(0, 0, -.8, 1.3, 0x72D46A, .55);
                double[][] o = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; o[i] = v(Math.cos(a) * (.80 + .05 * Math.sin(a * 5)), Math.sin(a) * (.80 + .05 * Math.cos(a * 4)), .10 * Math.sin(a * 6)); }
                rod(o, .11, .11, 7, 0x4F7A34, .2);
                double[][] q = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; q[i] = v(Math.cos(a) * (.80 + .11 * Math.sin(a * 6)), Math.sin(a) * (.80 + .11 * Math.sin(a * 6)), .13 * Math.cos(a * 6)); }
                rod(q, .06, .06, 6, 0x7A5A34, .2);
                for (int i = 0; i < 10; i++) { double a = i * Math.PI / 5 + .15; rod(new double[][]{v(Math.cos(a) * .84, Math.sin(a) * .84, .05), v(Math.cos(a + .10) * 1.20, Math.sin(a + .10) * 1.20, .12)}, .075, .005, 5, 0xE4D9B0, .6); }
                was2 = at; at = Preview.mul(move(0, -.02, .1), size(.62)); leaf(); at = was2;
                for (int i = 0; i < 5; i++) { double a = i * 1.257 + .8; ball(Math.cos(a) * .80, Math.sin(a) * .80, .22, .085, 6, i % 2 == 0 ? 0xF07A8A : 0xFFE08A, .3, .8); }
            }
            case "c_beam" -> {
                for (int i = 0; i < 9; i++) glow(0, 1.1 - i * .24, -.3, .52, 0x5FD0FF, .55);
                lathe(new double[][]{{.20, 1.5}, {.17, .1}}, 10, 0xBFF2FF, .8, .5);
                box(-.17, -.24, -.12, .17, .14, .12, 0x3A6E8E); box(-.17, .16, -.17, .17, .50, .17, 0xD0A488); box(-.33, -.24, -.10, -.18, .13, .10, 0xD0A488); box(.18, -.24, -.10, .33, .13, .10, 0xD0A488); box(-.16, -.66, -.1, -.01, -.25, .1, 0x3C4250); box(.01, -.66, -.1, .16, -.25, .1, 0x3C4250);
                for (int k = 0; k < 2; k++) { double[][] o = new double[25][]; for (int i = 0; i < 25; i++) { double a = i * Math.PI / 12, r = .62 + k * .36; o[i] = v(Math.cos(a) * r, -.70 + Math.sin(a) * r * .28, Math.sin(a) * r * .6); } rod(o, .035, .035, 6, 0x9CEBFF, 1); }
                glow(0, .0, .6, 1.0, 0x7FE0FF, .5); spark(-.62, .40, 1, .16, 0xE8FCFF); spark(.58, .82, 1, .14, 0xE8FCFF);
            }
            case "c_watch" -> {
                glow(0, 0, -.7, 1.3, 0x4FC8FF, .5);
                double[][] o = new double[28][]; for (int i = 0; i < 28; i++) { double a = i * Math.PI / 14; o[i] = new double[]{Math.cos(a) * 1.10, Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), 1.25) * .62}; }
                place(turn(1, -8)); plate(o, -.16, .14, .16, .82, BRASS, 0xE8E4DA, .1, .7);
                ball(0, 0, .02, .44, 16, 0x2F9CC8, .25, 1); glow(0, 0, .62, .62, 0x7FE0FF, .55); ball(0, 0, .30, .22, 12, 0x101820, 0, 1); place();
                spark(-.14, .16, 1.2, .18, 0xFFFFFF);
                for (int i = 0; i < 5; i++) { double a = Math.PI / 2 + (i - 2) * .36; rod(new double[][]{v(Math.cos(a) * .92, Math.sin(a) * .74, 0), v(Math.cos(a) * 1.22, Math.sin(a) * 1.06, 0)}, .06, .01, 6, GOLD, .8); }
            }
            case "c_ember" -> {
                glow(0, -.1, -.8, 1.3, 0xFF9A50, .5);
                lathe(new double[][]{{.34, -1.02}, {.42, -.94}, {.20, -.80}, {.18, -.62}, {.62, -.46}, {.78, -.14}, {.70, -.14}}, 10, BRASS, 0, .8);
                rock(0, -.12, 0, .50, 0x4A3030, 11); rock(-.30, -.06, .24, .24, 0x5A3428, 4); rock(.30, -.04, .22, .22, 0x6A3A28, 6);
                for (double[] q : new double[][]{{-.16, .02, .50}, {.18, -.06, .52}, {.02, .20, .42}}) { ball(q[0], q[1], q[2], .10, 6, 0xFFB050, .7, 1); glow(q[0], q[1], .75, .3, FIRE, .6); }
                fire(0, .34, .1, .34, v(0, .9, 0), 51);
                double[][] o = new double[25][]; for (int i = 0; i < 25; i++) { double a = i * Math.PI / 12; o[i] = v(Math.cos(a) * 1.12, -.52 + Math.sin(a) * .26, Math.sin(a) * .8); } rod(o, .03, .03, 6, 0x7FE0FF, 1);
            }
            case "c_sprout" -> {
                glow(0, .1, -.8, 1.3, 0x72D46A, .55);
                rock(0, -.92, 0, .62, 0x5A4030, 9);
                rod(new double[][]{v(0, -.60, .2), v(.04, -.16, .2), v(-.02, .26, .2)}, .075, .05, 7, 0x6FA848, .3);
                double[][][] put = {Preview.mul(move(-.42, .34, .2), Preview.mul(turn(2, 56), size(.60))), Preview.mul(move(.42, .46, .2), Preview.mul(turn(2, -34), size(.70))), Preview.mul(move(.32, -.16, .3), Preview.mul(turn(2, -62), size(.40)))};
                for (double[][] m : put) { at = m; leaf(); }
                place(); spark(-.62, .92, .9, .17, 0xEFFFD8); spark(.92, -.10, .9, .13, 0xEFFFD8); spark(.10, 1.0, .9, .12, 0xEFFFD8);
            }
            case "c_hour" -> {
                glow(0, 0, -.8, 1.3, 0x8A4CE0, .6); place(turn(2, -14), turn(0, 10));
                for (int e = -1; e <= 1; e += 2) lathe(new double[][]{{.0, e * 1.06}, {.66, e * 1.06}, {.70, e * .98}, {.66, e * .88}, {0, e * .88}}, 12, BRASS, 0, .8);
                for (int i = 0; i < 3; i++) { double a = i * Math.PI * 2 / 3 + .5; rod(new double[][]{v(Math.cos(a) * .60, -.94, Math.sin(a) * .60), v(Math.cos(a) * .60, .94, Math.sin(a) * .60)}, .05, .05, 6, BRASS_D, .8); }
                lathe(new double[][]{{.46, -.88}, {.44, -.56}, {.07, 0}, {.30, .36}, {.34, .44}}, 12, 0x8E5BD8, .25, 1); lathe(new double[][]{{.34, .44}, {.44, .62}, {.46, .88}}, 12, 0x4A4266, 0, 1);
                glow(0, -.45, .7, .7, 0xB070FF, .5); place(); spark(.18, .14, 1.2, .16, 0xF0E4FF);
            }
            // ---- the great skills of each class, by the ids of game/Rays
            case "n_l1" -> {
                glow(0, .1, -.6, 1.3, GOLD, .7);
                for (int e = -1; e <= 1; e += 2) {
                    place(move(e * .50, -.52, .1), turn(2, e * -30), turn(0, -18));
                    box(-.30, -.34, -.14, .30, .16, .14, 0xD8A080); box(-.34, -.62, -.18, .34, -.32, .18, BRASS);
                    for (int i = 0; i < 4; i++) { double x = -.225 + i * .15; rod(new double[][]{v(x, .12, 0), v(x, .36 + (i % 3 == 0 ? 0 : .08), .10), v(x, .50 + (i % 3 == 0 ? 0 : .10), .26)}, .075, .06, 6, i % 2 == 0 ? 0xE0AC8C : 0xD8A080, .2); }
                }
                place(); fire(0, .16, .35, .36, v(0, .95, 0), 51); spark(-.72, .62, 1, .15, 0xFFF3C8); spark(.74, .74, 1, .12, 0xFFF3C8);
            }
            case "n_l2" -> {
                glow(0, 0, -.8, 1.4, GOLD, .7);
                rod(new double[][]{v(-1.3, .52, -.1), v(-.1, .06, -.1)}, .10, .08, 6, 0xFFF6D8, 1);
                int[] c = {0xFF9A3A, 0xFFC24A, 0xFFE88A};
                for (int i = 0; i < 3; i++) rod(new double[][]{v(.1, 0, -.1), v(1.3, -.22 - i * .30, -.1)}, .06, .10, 6, c[i], 1);
                place(turn(1, -24), turn(2, 6)); lathe(new double[][]{{0, -1.02}, {.52, -.34}, {.52, .34}, {0, 1.02}}, 6, 0xFFE9B0, .22, 1); place();
                spark(-.16, .42, 1.1, .24, 0xFFFFFF);
            }
            case "n_lb" -> {
                glow(0, 0, -.8, 1.5, 0xFFF0C0, 1);
                for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8 + .1, far = i % 2 == 0 ? 1.30 : .84; rod(new double[][]{v(Math.cos(a) * .3, Math.sin(a) * .3, -.5), v(Math.cos(a) * far, Math.sin(a) * far, -.5)}, .15, .01, 6, i % 2 == 0 ? 0xFFF6D0 : 0xFFC24A, .4); }
                double[][] o = new double[24][]; for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12; o[i] = new double[]{Math.cos(a) * .86, Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), 1.2) * .46}; }
                plate(o, 0, .14, .12, .80, BRASS_D, 0x3A2A4A, 0, .7);
                rod(new double[][]{v(-.78, .02, .24), v(-.36, -.16, .36), v(0, -.21, .40), v(.36, -.16, .36), v(.78, .02, .24)}, .055, .055, 6, 0xFFE9BE, .5);
                for (int i = -2; i <= 2; i++) rod(new double[][]{v(i * .27, -.19 + Math.abs(i) * .05, .36), v(i * .37, -.52 + Math.abs(i) * .09, .40)}, .045, .015, 5, 0xFFE9BE, .5);
            }
            case "n_l3" -> {
                glow(0, 0, -.7, 1.4, FIRE, .7);
                place(turn(2, -42), turn(1, 20));
                double[][] e = {{-.21, -.38}, {-.19, .82}, {0, 1.18}, {.19, .82}, {.21, -.38}};
                for (int z = -1; z <= 1; z += 2) for (int i = 0; i < 4; i++) { double[] a = e[i], b = e[i + 1]; boolean tip = i == 1 || i == 2; facet(v(a[0], a[1], 0), v(b[0], b[1], 0), v(0, tip ? .84 : b[1], z * .09), v(0, tip ? .84 : a[1], z * .09), i < 2 ? 0xE09038 : 0xFFE6A0, .2, 1); }
                rod(new double[][]{v(-.46, -.30, 0), v(0, -.42, 0), v(.46, -.30, 0)}, .09, .06, 7, BRASS, .9); rod(new double[][]{v(0, -.44, 0), v(0, -.86, 0)}, .08, .075, 7, 0x5A2E22, .3); ball(0, -.96, 0, .13, 8, GOLD, .3, 1);
                place(); fire(.20, .30, .35, .17, v(.1, .55, 0), 12); fire(.52, .62, .3, .15, v(.1, .5, 0), 33); fire(-.10, -.04, .4, .15, v(.05, .5, 0), 51);
            }
            case "n_l4" -> {
                glow(0, 0, -.8, 1.5, GOLD, .8);
                for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6 + .26, far = i % 2 == 0 ? 1.30 : 1.08; rod(new double[][]{v(Math.cos(a) * .7, Math.sin(a) * .7, -.5), v(Math.cos(a) * far, Math.sin(a) * far, -.5)}, .10, .01, 6, i % 2 == 0 ? 0xFFD870 : 0xFF9A3A, .5); }
                place(turn(1, -16)); plate(heart(.88), -.2, .16, .24, .66, 0xB87A20, 0xFFC84A, .2, 1); place(); fire(0, -.18, .62, .18, v(0, .36, 0), 47); spark(-.42, .42, 1.1, .20, 0xFFFFFF);
            }
            case "n_l7" -> {
                glow(-.2, .1, -.9, 1.5, GOLD, .9);
                for (int k = 0; k < 2; k++) {
                    double x = k == 0 ? -.24 : .66, y = k == 0 ? -.14 : .66, r = k == 0 ? .54 : .27; int n = k == 0 ? 12 : 8;
                    for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n + .1, far = r * (i % 2 == 0 ? 1.85 : 1.55); rod(new double[][]{v(x + Math.cos(a) * r, y + Math.sin(a) * r, 0), v(x + Math.cos(a) * far, y + Math.sin(a) * far, 0)}, r * .22, .01, 6, i % 2 == 0 ? 0xFFC24A : 0xFF9A3A, .6); }
                    glow(x, y, -.1, r * 2.2, k == 0 ? GOLD : 0xFFF3C8, .7); ball(x, y, .1, r, 14, k == 0 ? 0xFFD86A : 0xFFF6D8, .35, .9);
                }
            }
            case "n_s1" -> {
                glow(0, 0, -.8, 1.3, 0x8A4CE0, .55);
                for (int k = 0; k < 2; k++) {
                    double x = k == 0 ? -.40 : .42, y = k == 0 ? -.46 : .36, q = k == 0 ? 1 : .82; int c = k == 0 ? 0xB490F0 : 0x7A56B8;
                    place(move(x, y, k == 0 ? .3 : 0), turn(2, k == 0 ? 14 : 4), size(q));
                    double[][] o = new double[20][]; for (int i = 0; i < 20; i++) { double a = i * Math.PI / 10; o[i] = new double[]{Math.sin(a) * (.25 + .05 * Math.cos(a)), Math.cos(a) * .40}; }
                    at = Preview.mul(at, move(0, .20, 0)); plate(o, 0, .08, .08, .8, 0x4A3070, c, .15, .6);
                    at = Preview.mul(at, move(0, -.62, 0)); for (double[] p : o) { p[0] *= .72; p[1] *= .42; } plate(o, 0, .08, .08, .8, 0x4A3070, c, .15, .6);
                }
                place(); double[][] m = {{-.90, .52, .2}, {-.66, .72, .15}, {.92, -.30, .2}, {.70, -.56, .16}, {.44, -.80, .12}}; for (double[] q : m) for (int k = 0; k < 4; k++) glow(q[0] + k * .09, q[1] + (k % 2) * .06, .3, q[2] * 1.6, 0xC8B0F0, .32);
            }
            case "n_s2" -> {
                glow(0, -.1, -1, 1.3, 0x8A4CE0, .7);
                Preview.ambient = 1.5F; Preview.lamp = new double[]{-1.5, 1.5, 3, .4};
                Preview.block("dark_lantern_full", Preview.mul(move(0, -1.08, 0), Preview.mul(turn(0, 10), Preview.mul(turn(1, 28), size(2.15)))));
                glow(0, -.2, 1.2, .7, 0xB070FF, .35);
            }
            case "n_s3" -> {
                glow(0, 0, -1, 1.4, 0x8A4CE0, .7);
                Preview.ambient = 1.6F; Preview.lamp = new double[]{-1.5, 1.5, 3, .4};
                Preview.block("dark_blade", Preview.mul(turn(2, -42), Preview.mul(turn(1, 20), Preview.mul(size(1.12), move(0, -.62, 0)))));
                glow(.42, .46, 1.2, .5, 0xC890FF, .4); spark(.72, -.40, 1, .15, 0xF0E4FF); spark(-.70, .52, 1, .12, 0xF0E4FF);
            }
            case "n_s4" -> {
                glow(0, 0, -.8, 1.3, 0x8A4CE0, .6);
                double[][] s = new double[22][]; for (int i = 0; i <= 10; i++) { double u = i / 10.0, x = u < .45 ? .82 - .10 * Math.sin(u * 7) : .76 * Math.pow(Math.cos((u - .45) / .55 * Math.PI / 2), .7), y = .86 - u * 1.86; s[i] = new double[]{x, y}; s[21 - i] = new double[]{-x, y}; }
                place(turn(1, -18), move(0, .06, 0)); plate(s, -.2, .16, .12, .80, 0x5A3E92, 0x241A38, 0, .9);
                for (int r = 0; r < 5; r++) for (int i = 0; i < 4 - r / 2 - r / 4; i++) { double n = 4 - r / 2 - r / 4, x = (i - (n - 1) / 2) * .34, y = .54 - r * .30; double[][] o = {{x - .19, y + .16}, {x + .19, y + .16}, {x + .15, y - .10}, {x, y - .24}, {x - .15, y - .10}};
                    double[] mid = v(x, y, .30); for (int k = 0; k < 5; k++) facet(v(o[k][0], o[k][1], .14 - r * .004), v(o[(k + 1) % 5][0], o[(k + 1) % 5][1], .14 - r * .004), mid, mid, (r + i) % 2 == 0 ? 0x6E4AB0 : 0x55388C, .05, .9); }
                place(); spark(-.36, .62, 1, .17, 0xF0E4FF);
            }
            case "n_s7" -> {
                glow(-.1, .1, -.9, 1.4, 0x9A6BD8, .8);
                double[][] c = new double[26][];
                place(move(-.10, .16, -.4), turn(2, 24)); for (int i = 0; i < 13; i++) { double a = Math.toRadians(62 + i * (236.0 / 12)), b = Math.toRadians(298 - i * (236.0 / 12)); c[i] = v(Math.cos(a) * 1.05, Math.sin(a) * 1.05, 0); c[13 + i] = v(Math.cos(b) * .80 + .28, Math.sin(b) * .90, 0); }
                for (int i = 0; i < 12; i++) facet(c[i], c[i + 1], c[24 - i], c[25 - i], i % 2 == 0 ? 0xE6DCF8 : 0xCFC0EE, .3, .6);
                double[][] o = new double[24][]; for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12; o[i] = new double[]{Math.sin(a) * (.52 + .06 * Math.cos(a)), Math.cos(a) * .72}; }
                place(move(.20, -.22, .2), turn(1, -20), turn(2, -8)); plate(o, 0, .14, .26, .62, 0x8E7CB8, 0xEFE8FA, .05, .9);
                rod(new double[][]{v(-.56, .10, .06), v(-.86, .02, -.1), v(-1.0, -.26, -.1)}, .06, .03, 5, 0x7A48C0, .4); rod(new double[][]{v(.54, .10, .06), v(.76, -.06, -.1), v(.80, -.40, -.1)}, .06, .03, 5, 0x7A48C0, .4);
                place(); spark(.70, .74, .8, .17, 0xF0E4FF);
            }
            case "n_k1" -> {
                glow(0, 0, -.8, 1.3, 0x4FC8FF, .6); place(move(0, -.10, 0), turn(0, 22));
                lathe(new double[][]{{.36, -.92}, {.40, -.80}, {.26, -.70}, {.72, -.44}, {.98, .02}, {1.02, .10}, {.90, .10}, {.84, .02}}, 14, BRASS, 0, .9); lathe(new double[][]{{.88, .02}, {0, .06}}, 14, 0x2F8FBE, .4, 1);
                for (double[] q : new double[][]{{-.36, .10, .16, .27}, {.34, .12, .10, .24}, {0, .14, -.34, .25}, {.02, .18, .40, .22}}) { ball(q[0], q[1], q[2], q[3], 8, 0x8CE4FA, .35, 1); glow(q[0], q[1] + .06, q[2] + .3, q[3] * 1.7, 0x8CE4FA, .4); }
                place(); for (int i = 0; i < 3; i++) for (int k = 0; k < 8; k++) glow(-.36 + i * .36 + Math.sin(k * .9 + i) * .07, .42 + k * .09, .3, .11, 0xDFF8FF, .32);
            }
            case "n_k2" -> {
                glow(0, 0, -.8, 1.3, 0x4FC8FF, .6);
                for (int e = -1; e <= 1; e += 2) {
                    place(turn(2, 40), move(0, e * .56, e * .07), turn(1, e > 0 ? 0 : 180), turn(0, e > 0 ? 180 : 0));
                    box(-.27, -.62, -.24, .27, -.20, .24, e > 0 ? 0x3E7EA8 : 0x9A6A36); box(-.31, -.26, -.28, .31, -.12, .28, e > 0 ? 0x9CEBFF : GOLD); box(-.20, -.14, -.16, .20, .34, .16, e > 0 ? 0xD8A080 : 0xE8BE98);
                    for (int i = 0; i < 4; i++) rod(new double[][]{v(-.17 + i * .11, .26, .04), v(-.17 + i * .11, .52, .20), v(-.17 + i * .11, .60, .02)}, .065, .055, 6, i % 2 == 0 ? 0xE0AC8C : 0xCE9676, .2);
                    rod(new double[][]{v(.18, .04, .06), v(.30, .26, .16), v(.20, .46, .20)}, .075, .06, 6, 0xD8A080, .2);
                }
                place(); spark(-.60, .56, 1, .18, 0xE8FCFF); spark(.64, -.58, 1, .15, 0xE8FCFF); glow(0, 0, .7, .6, 0x9CEBFF, .35);
            }
            case "n_k3" -> {
                glow(0, 0, -.8, 1.5, 0xFFB860, .7);
                for (int k = 0; k < 2; k++) { place(turn(0, 66 + k * 8), turn(2, k * 40)); double r = .92 + k * .26; double[][] o = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; o[i] = v(Math.cos(a) * r, Math.sin(a) * r, 0); } rod(o, .05, .05, 6, k == 0 ? BRASS : 0x7FE0FF, .9); }
                place(turn(1, 20)); ball(0, 0, 0, .60, 14, 0xFFC860, .4, 1); place();
                for (int i = 0; i < 6; i++) { double a = i * 1.05 + .3; place(turn(2, Math.toDegrees(a)), move(0, 0, .44)); box(-.16, .20, -.06, .16, .44, .06, i % 2 == 0 ? 0x4A5A70 : 0x3A4658); }
                place(); glow(0, 0, .8, .8, 0xFFE2A0, .55); spark(-.12, .14, 1.2, .26, 0xFFFFFF);
            }
            case "n_k7" -> {
                glow(0, 0, -.8, 1.5, 0x4FC8FF, .8);
                for (int e = -1; e <= 1; e += 2) { double[][] o = new double[11][]; for (int i = 0; i < 11; i++) { double u = i / 10.0; o[i] = v(e * (.30 + .86 * Math.sin(u * 2.5)), -1.06 + u * 2.06, -.1); } rod(o, .11, .05, 7, 0x3E93B8, .9); ball(o[10][0], o[10][1], -.1, .10, 7, GOLD, .1, 1); }
                rod(new double[][]{v(-.32, -1.05, 0), v(.32, -1.05, 0)}, .13, .13, 7, BRASS, .9);
                place(move(0, .04, .1), turn(1, -16)); plate(heart(.68), -.16, .14, .22, .64, 0x1F6E98, 0x5FD0F4, .2, 1); place(); spark(-.32, .36, 1.1, .20, 0xFFFFFF); spark(0, 1.08, .8, .17, 0xDFF8FF);
            }
            case "n_b1" -> {
                glow(0, 0, -.8, 1.3, 0x72D46A, .6); place(move(0, .04, 0), turn(2, -16), turn(0, 10));
                lathe(new double[][]{{.10, .92}, {.30, .80}, {.42, .50}, {.50, .02}, {.72, -.36}, {.80, -.52}, {.70, -.54}}, 14, BRASS, 0, 1); lathe(new double[][]{{.515, .02}, {.55, -.06}, {.53, -.14}}, 14, 0x5FB85A, .1, .8); ball(0, -.62, .1, .19, 9, GOLD, .1, 1);
                double[][] o = new double[17][]; for (int i = 0; i < 17; i++) { double a = i * Math.PI / 8; o[i] = v(Math.cos(a) * .18, 1.04 + Math.sin(a) * .16, 0); } rod(o, .055, .055, 6, BRASS_D, .9);
                place(); for (int e = -1; e <= 1; e += 2) for (int k = 0; k < 2; k++) { double[][] w = new double[7][]; for (int i = 0; i < 7; i++) { double a = Math.toRadians((i - 3) * 13), r = .96 + k * .26; w[i] = v(e * Math.cos(a) * r, Math.sin(a) * r - .22, .2); } rod(w, .035, .035, 5, 0xC8F0B0, .8); }
            }
            case "n_bh" -> { draw("crop"); glow(0, -.2, -1, 1.2, 0x72D46A, .5); }
            case "n_bl" -> {
                glow(0, 0, -.8, 1.4, 0x72D46A, .6);
                place(move(0, -.36, .1), turn(0, 16), turn(1, 30)); box(-.58, -.46, -.58, .58, .22, .58, 0x3E7A48); box(-.64, .16, -.64, .64, .40, .64, 0x5FA85A); box(-.12, -.47, -.65, .12, .42, .65, GOLD); box(-.65, -.47, -.12, .65, .42, .12, GOLD);
                for (int e = -1; e <= 1; e += 2) rod(new double[][]{v(0, .42, 0), v(e * .30, .72, 0), v(e * .46, .54, 0), v(0, .42, 0)}, .075, .075, 6, GOLD, .7);
                place(move(0, .70, .3), turn(1, -14)); plate(heart(.34), -.08, .10, .12, .66, 0xA82A30, 0xF05048, .15, 1); place(); glow(0, .70, .1, .7, 0xFF7A6A, .5); spark(-.72, .50, 1, .16, 0xEFFFD8); spark(.74, .66, 1, .13, 0xEFFFD8);
            }
            case "n_bt" -> {
                glow(0, 0, -.8, 1.3, 0x72D46A, .5);
                double[][] s = new double[22][]; for (int i = 0; i <= 10; i++) { double u = i / 10.0, x = u < .45 ? .78 : .78 * Math.pow(Math.cos((u - .45) / .55 * Math.PI / 2), .75), y = .80 - u * 1.74; s[i] = new double[]{x + (i % 2) * .05, y}; s[21 - i] = new double[]{-x - (i % 2) * .05, y}; }
                place(turn(1, -18), move(0, .06, 0)); plate(s, -.2, .16, .10, .84, 0x4A3020, 0x8A5E38, 0, .15);
                for (int i = -2; i <= 2; i++) rod(new double[][]{v(i * .27, .66, .12), v(i * .25 + .04, .1, .20), v(i * .15, -.54 + Math.abs(i) * .10, .14)}, .035, .03, 5, 0x5A3820, 0);
                double[][] t = {{-.72, .56, 30}, {.72, .56, -30}, {-.78, .10, 70}, {.78, .10, -70}, {-.56, -.42, 118}, {.56, -.42, -118}, {-.26, .80, 10}, {.28, .80, -10}};
                for (double[] q : t) crystal(q[0], q[1], .0, .10, .46, q[2], 0, 0xE4D9B0, .05);
                double[][] was = at; at = Preview.mul(was, Preview.mul(move(.12, -.06, .28), Preview.mul(turn(2, -26), size(.46)))); leaf(); place();
            }
            case "n_b7" -> {
                glow(0, 0, -.8, 1.4, 0x72D46A, .7);
                for (int e = -1; e <= 1; e += 2) { place(move(e * .34, 0, 0), turn(1, e * 28)); double[][] o = new double[33][], q = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; o[i] = v(Math.cos(a) * .62, Math.sin(a) * .78, .05 * Math.sin(a * 5)); q[i] = v(Math.cos(a) * (.62 + .08 * Math.sin(a * 6)), Math.sin(a) * (.78 + .08 * Math.sin(a * 6)), .10 * Math.cos(a * 6)); }
                    rod(o, .10, .10, 7, e < 0 ? 0x4F7A34 : 0x7A5A34, .2); rod(q, .05, .05, 6, e < 0 ? 0x9AD06A : 0xC89A60, .3);
                    for (int i = 0; i < 4; i++) { double a = i * 1.5 + .7; double[][] was = at; at = Preview.mul(was, Preview.mul(move(Math.cos(a) * .72, Math.sin(a) * .88, .1), Preview.mul(turn(2, Math.toDegrees(a) - 90 + 30), size(.20)))); leaf(); at = was; } }
                place(); glow(0, 0, .5, .7, GOLD, .7); ball(0, 0, .30, .20, 10, 0xFFE28A, .5, 1); spark(0, 0, .9, .40, 0xFFFBE8);
            }
            // ---- games at the Forge, the Still and the Workshop (tools/gui/game_art.py)
            case "g_anvil" -> {
                glow(0, -.05, -1.2, 1.5, FIRE, .45);
                for (int i = 0; i < 9; i++) rock(-1.15 + i * .29, -1.0 - (i % 2) * .08, .1 + (i % 3) * .16, .20 + (i % 3) * .03, i % 2 == 0 ? ASH_D : 0x5A3A34, 20 + i);
                for (int i = 0; i < 4; i++) glow(-.8 + i * .52, -.92, .8, .3, FIRE, .6);
                place(move(0, -.16, 0), turn(0, 16), turn(1, -24));
                box(-.46, -.74, -.30, .46, -.58, .30, IRON_D); box(-.24, -.58, -.18, .24, -.22, .18, IRON_D); box(-.56, -.22, -.27, .56, .10, .27, 0x6A6F7E);
                rod(new double[][]{v(-.54, -.04, 0), v(-.82, -.01, 0), v(-1.08, .05, 0)}, .21, .03, 10, 0x6A6F7E, .8);
                box(-.60, .10, -.29, .60, .15, .29, IRON);
                box(-.36, .15, -.10, .36, .28, .10, 0xFFB648);
                at = Preview.mul(at, move(0, .22, 0)); glow(0, 0, .2, .85, FIRE, .75); glow(0, 0, .25, .42, 0xFFE9A8, .8); place();
                for (double[] q : new double[][]{{-.62, .52, .06}, {.58, .62, .08}, {.30, .84, .05}, {-.28, .78, .07}, {.86, .30, .05}}) spark(q[0], q[1], .9, q[2] * 1.6, 0xFFF3C8);
            }
            case "g_flask" -> {
                rim = 0x9A6BD8;
                glow(0, .05, -1.2, 1.5, 0x6A48A8, .4);
                for (int e = -1; e <= 1; e += 2) { rod(new double[][]{v(e * .98, -1.05, -.3), v(e * .92, -.3, -.3), v(e * .70, .30, -.3)}, .06, .045, 8, BRASS, .9); ball(e * .70, .32, -.3, .08, 8, GOLD, 0, 1); }
                for (int i = 0; i < 5; i++) fire(-.36 + i * .18, -1.02 + (i % 2) * .03, .2, .12, v(0, .30, 0), 14 + i * 9);
                double[][] o = new double[33][]; for (int i = 0; i < 33; i++) { double a = i * Math.PI / 16; o[i] = v(Math.cos(a) * .72, Math.sin(a) * .72 - .04, .0); }
                ball(0, -.04, -.35, .69, 22, 0x2C2440, .25, .5);
                rod(o, .035, .035, 6, 0xCFE6F2, 1);
                rod(new double[][]{v(-.14, .66, 0), v(-.13, 1.02, 0)}, .035, .035, 6, 0xCFE6F2, 1); rod(new double[][]{v(.14, .66, 0), v(.13, 1.02, 0)}, .035, .035, 6, 0xCFE6F2, 1);
                rod(new double[][]{v(-.20, 1.03, 0), v(.20, 1.03, 0)}, .05, .05, 6, BRASS, .9);
                glow(-.36, .34, .6, .22, 0xFFFFFF, .55); glow(-.44, .16, .6, .12, 0xFFFFFF, .5);
                rim = 0xFFB060;
            }
            case "g_c0", "g_c1", "g_c2", "g_c3" -> {
                int i = name.charAt(3) - '0', c = new int[]{0xFFC24A, 0x4FD0DC, 0xE85A48, 0xA878F0}[i];
                glow(0, 0, -.8, 1.45, c, .6); rock(0, -.98, 0, .5, ASH_D, 40 + i);
                if (i == 0) crystal(0, -.78, .1, .40, 1.72, 0, 20, c, .25);
                if (i == 1) { crystal(-.30, -.74, .1, .28, 1.40, 14, 0, c, .25); crystal(.32, -.74, .1, .28, 1.40, -14, 0, 0x8CEBEE, .25); }
                if (i == 2) { crystal(0, -.76, 0, .26, 1.60, 0, 0, c, .25); crystal(-.30, -.72, .15, .22, 1.02, 34, 0, 0xFF8A62, .25); crystal(.30, -.72, .15, .22, 1.02, -34, 0, 0xFF8A62, .25); }
                if (i == 3) { place(move(0, .06, .1), turn(1, 18)); lathe(new double[][]{{0, -.82}, {.56, -.08}, {.48, .22}, {0, .82}}, 6, c, .22, .9); place(); }
                spark(-.36, .62, 1, .17, 0xFFFFFF);
            }
            default -> throw new IllegalArgumentException(name);
        }
    }

    /** A round frame seen from the front, for the picture inside it. */
    static void frame(int metal, int stud) {
        double[][] was = at;
        place(turn(0, 90));
        // y looks at the viewer now
        lathe(new double[][]{{1.02, -.1}, {1.04, .06}, {1.10, .13}, {1.20, .13}, {1.27, .05}, {1.28, -.1}}, 40, metal, 0, .8);
        at = was;
        place();
        for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4 + Math.PI / 8; ball(Math.cos(a) * 1.16, Math.sin(a) * 1.16, .12, .055, 8, stud, 0, 1); }
    }

    /** 0 = a round frame, 1 = the last node of a path (a crown of rays), 2 = a diamond for a node between two paths. */
    static void raysFrame(int kind) {
        double[][] was = at;
        int metal = 0xD6D2CC, stud = 0xFFFFFF;
        double k = kind == 1 ? .84 : 1;
        place(kind == 2 ? turn(2, 0) : move(0, 0, 0), turn(0, 90));
        if (kind == 2) lathe(new double[][]{{1.06, -.1}, {1.08, .06}, {1.13, .12}, {1.22, .12}, {1.30, .04}, {1.31, -.1}}, 4, metal, .05, .8);
        else lathe(new double[][]{{1.0 * k, -.1}, {1.02 * k, .06}, {1.09 * k, .13}, {1.20 * k, .13}, {1.27 * k, .05}, {1.28 * k, -.1}}, 40, metal, .05, .8);
        at = was;
        place();
        if (kind == 2) for (int i = 0; i < 4; i++) { double a = i * Math.PI / 2; ball(Math.cos(a) * 1.2, Math.sin(a) * 1.2, .1, .10, 8, stud, .1, 1); }
        if (kind == 0) for (int i = 0; i < 4; i++) { double a = i * Math.PI / 2 + Math.PI / 4; ball(Math.cos(a) * 1.15, Math.sin(a) * 1.15, .12, .075, 8, stud, .1, 1); }
        if (kind == 1) for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, c = Math.cos(a), s = Math.sin(a);
            rod(new double[][]{v(c * 1.04, s * 1.04, 0), v(c * (i % 3 == 0 ? 1.32 : 1.20), s * (i % 3 == 0 ? 1.32 : 1.20), 0)}, .11, .01, 6, stud, .8);
        }
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        String[][] all = {{"ore", "E8B04A"}, {"pull", "E8B04A"}, {"zeal", "E8B04A"}, {"vein", "E8B04A"}, {"fetch", "E8B04A"}, {"dash", "E8704A"}, {"mark", "E8704A"}, {"sheaf", "E8704A"}, {"shield", "E8704A"},
                {"balls", "E8704A"}, {"ward", "5FC8D8"}, {"home", "5FC8D8"}, {"wick", "5FC8D8"}, {"warmth", "5FC8D8"}, {"find", "E8B04A"}, {"wood", "72D46A"}, {"mine", "E8704A"}, {"crop", "D8C44A"}, {"follow", "5FC8D8"}, {"tree", "C08AE8"},
                {"ram", "FFA850"}, {"heat", "FFA850"}, {"burn", "FFA850"}, {"finish", "E8704A"}, {"mail", "FFD25C"}, {"saver", "FFD25C"}, {"dome", "FFD25C"}, {"glow", "A878F0"}, {"stash", "A878F0"},
                {"aura", "7FD8F4"}, {"bless", "7FD8F4"}, {"grow", "8AE070"}, {"rich", "8AE070"}, {"trees", "8AE070"}, {"feast", "8AE070"}, {"thorn", "C8D870"}, {"prick", "C8D870"}, {"petal", "F0A0C0"},
                {"k_light", "FFD27A"}, {"k_shadow", "A878F0"}, {"k_keeper", "7FD8F4"}, {"k_binder", "8AE070"},
                {"r_spark", "FFD9A0"}, {"r_flame", "FFD9A0"}, {"r_sun", "FFD9A0"}, {"r_pick", "FFD9A0"}, {"wick", "5FC8D8"}, {"r_hand", "FFD9A0"}, {"r_heart", "FFD9A0"}, {"mark", "E8704A"}, {"r_sword", "C8A8FF"}, {"r_feather", "C8A8FF"},
                {"r_shield", "E8704A"}, {"r_moon", "C8A8FF"}, {"r_food", "FFD9A0"}, {"r_home", "5FC8D8"}, {"r_crystal", "9CEBF4"}, {"r_bond", "FFD9A0"}, {"r_paw", "B8F0A0"}, {"r_leaf", "C8F0A0"},
                {"g_anvil", "FFB060"}, {"g_flask", "9A6BD8"}, {"g_c0", "FFC24A"}, {"g_c1", "4FD0DC"}, {"g_c2", "E85A48"}, {"g_c3", "A878F0"},
                {"c_veil", "A878F0"}, {"c_flare", "FFD27A"}, {"c_bow", "7FD8F4"}, {"c_bloom", "B8F0A0"}, {"c_beam", "7FD8F4"}, {"c_watch", "7FD8F4"}, {"c_ember", "FFB060"}, {"c_sprout", "B8F0A0"}, {"c_hour", "A878F0"},
                {"n_l1", "FFD27A"}, {"n_l2", "FFD27A"}, {"n_lb", "FFD27A"}, {"n_l3", "FFD27A"}, {"n_l4", "FFD27A"}, {"n_l7", "FFD27A"}, {"n_s1", "A878F0"}, {"n_s2", "A878F0"}, {"n_s3", "A878F0"}, {"n_s4", "A878F0"}, {"n_s7", "A878F0"}, {"n_k1", "7FD8F4"}, {"n_k2", "7FD8F4"}, {"n_k3", "7FD8F4"}, {"n_k7", "7FD8F4"}, {"n_b1", "B8F0A0"}, {"n_bh", "B8F0A0"}, {"n_bl", "B8F0A0"}, {"n_bt", "B8F0A0"}, {"n_b7", "B8F0A0"},
                {"w_tool", "FFD9A0"}, {"w_blade", "FFD9A0"}, {"w_armor", "FFD9A0"}, {"w_tool_dark", "9A50F0"}, {"w_blade_dark", "9A50F0"}, {"w_armor_dark", "9A50F0"}};
        Set<String> only = new HashSet<>(Arrays.asList(a).subList(1, a.length));
        for (String[] s : all) {
            if (!only.isEmpty() && !only.contains(s[0])) continue;
            rim = Integer.parseInt(s[1], 16);
            Preview.begin(512, 512, camera, new double[]{0, 0, 0}, 23.6, mix(rim, 0x0C0912, .86));
            Preview.ambient = .9F;
            place();
            glow(0, .1, -2, 2.0, rim, .34);
            draw(s[0]);
            ImageIO.write(Preview.end(), "png", new File(out, s[0] + ".png"));
        }
        if (!only.isEmpty()) return;
        int[][] metals = {{BRASS, GOLD}, {IRON_D, 0x6A6E7C}, {0xFFD27A, 0xFFF3C8}};
        for (int k = 0; k < 3; k++) {
            rim = 0xFFB060;
            Preview.begin(512, 512, new double[]{0, 0, 6}, new double[]{0, 0, 0}, 25, 0);
            frame(metals[k][0], metals[k][1]);
            BufferedImage f = Preview.cut(Preview.end());
            ImageIO.write(f, "png", new File(out, "frame" + k + ".png"));
        }
        // A thing for the bag, cut out: tools/models/wear.py makes a small picture of it.
        rim = 0xFFD9A0;
        Preview.begin(512, 512, new double[]{0, 0, 6}, new double[]{0, 0, 0}, 25, 0);
        Preview.ambient = 1.0F;
        draw("mitt");
        ImageIO.write(Preview.cut(Preview.end()), "png", new File(out, "ember_mitt.png"));
        // «Лучи»: frames of plain light metal, the screen gives them the colour of the path.
        for (int k = 0; k < 3; k++) {
            rim = 0xFFFFFF;
            Preview.begin(512, 512, new double[]{0, 0, 6}, new double[]{0, 0, 0}, 25, 0);
            raysFrame(k);
            ImageIO.write(Preview.cut(Preview.end()), "png", new File(out, "rays_frame" + k + ".png"));
        }
    }
}
