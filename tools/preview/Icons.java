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
        glow(x, y + .1, z - .4, k * 1.0, FIRE, .5);
        CoreShape.Sink to = Preview.sink(c, k * 3.4);
        CoreShape.Sink red = feel != WispFace.ANGER ? to : new CoreShape.Sink() {
            int hot(int q) { return mix(q, (q >> 16 & 255) << 16 | (q >> 8 & 255) * 2 / 5 << 8 | (q & 255) / 3, .5); }
            public void solid(float[] p, float nx, float ny, float nz, int rgb, float g) { to.solid(p, nx, ny, nz, hot(rgb), g); }
            public void light(float[] p, int rgb, float a0, float a1, float a2, float a3) { to.light(p, hot(rgb), a0, a1, a2, a3); }
        };
        WispShape.draw(red, 3, 0, false, 0, (float) time, f, eyes, face, sway, new float[]{(float) cam[0], (float) cam[1], (float) cam[2]});
    }

    static void fire(double x, double y, double z, double r, double[] back, double time) {
        glow(x, y, z - .2, r * 4, FIRE, .55);
        double[] cam = Preview.sub(camera, v(x, y, z));
        WispShape.bolt(Preview.sink(v(x, y, z), 1), (float) r, (float) time, new float[]{(float) back[0], (float) back[1], (float) back[2]}, new float[]{(float) cam[0], (float) cam[1], (float) cam[2]});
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

    static void pickaxe(int head) {
        rod(new double[][]{v(0, -1.0, 0), v(0, .62, 0)}, .085, .075, 8, WOOD, .15);
        box(-.13, .44, -.13, .13, .74, .13, BRASS_D);
        double[][] arc = new double[11][];
        for (int i = 0; i < 11; i++) { double u = -1 + i / 5.0; arc[i] = v(u * .86, .66 - .34 * u * u, 0); }
        rod(Arrays.copyOfRange(arc, 5, 11), .13, .02, 6, head, .9);
        double[][] l = new double[6][];
        for (int i = 0; i < 6; i++) l[i] = arc[5 - i];
        rod(l, .13, .02, 6, head, .9);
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

    static double[][] heart(double k) {
        double[][] o = new double[26][];
        for (int i = 0; i < 26; i++) { double a = i * Math.PI * 2 / 26; o[i] = new double[]{k * 16 * Math.pow(Math.sin(a), 3) / 16, k * (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a) + 2) / 16}; }
        return o;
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

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        String[][] all = {{"ore", "E8B04A"}, {"pull", "E8B04A"}, {"zeal", "E8B04A"}, {"vein", "E8B04A"}, {"fetch", "E8B04A"}, {"dash", "E8704A"}, {"mark", "E8704A"}, {"sheaf", "E8704A"}, {"shield", "E8704A"},
                {"balls", "E8704A"}, {"ward", "5FC8D8"}, {"home", "5FC8D8"}, {"wick", "5FC8D8"}, {"warmth", "5FC8D8"}, {"find", "E8B04A"}, {"wood", "72D46A"}, {"mine", "E8704A"}, {"crop", "D8C44A"}, {"follow", "5FC8D8"}, {"tree", "C08AE8"}};
        for (String[] s : all) {
            rim = Integer.parseInt(s[1], 16);
            Preview.begin(512, 512, camera, new double[]{0, 0, 0}, 23.6, mix(rim, 0x0C0912, .86));
            Preview.ambient = .9F;
            place();
            glow(0, .1, -2, 2.0, rim, .34);
            draw(s[0]);
            ImageIO.write(Preview.end(), "png", new File(out, s[0] + ".png"));
        }
        int[][] metals = {{BRASS, GOLD}, {IRON_D, 0x6A6E7C}, {0xFFD27A, 0xFFF3C8}};
        for (int k = 0; k < 3; k++) {
            rim = 0xFFB060;
            Preview.begin(512, 512, new double[]{0, 0, 6}, new double[]{0, 0, 0}, 25, 0);
            frame(metals[k][0], metals[k][1]);
            BufferedImage f = Preview.cut(Preview.end());
            ImageIO.write(f, "png", new File(out, "frame" + k + ".png"));
        }
    }
}
