import com.google.gson.*;
import com.snowikss.fadedworld.client.model.*;
import com.snowikss.fadedworld.entity.*;
import net.minecraft.client.model.geom.ModelPart;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;

/** Draws the mod's real model classes without the game. Usage: see run.sh. */
public class Preview {
    static final String ASSETS = "mod/src/main/resources/assets/fadedworld/";
    static final int SS = 2;

    // ---------------------------------------------------------------- rasteriser
    static int W, H;
    static float[] color, depth;
    static double[] eye, fwd, right, upv;
    static double focal;
    static double[] lamp;              // a point light: x, y, z, strength
    static float ambient = 0.35F;

    static void begin(int w, int h, double[] from, double[] at, double fov, int rgb) {
        W = w * SS; H = h * SS;
        color = new float[W * H * 3]; depth = new float[W * H];
        Arrays.fill(depth, 1e9F);
        for (int i = 0; i < W * H; i++) for (int k = 0; k < 3; k++) color[i * 3 + k] = rgb >> (16 - 8 * k) & 255;
        eye = from; fwd = norm(sub(at, from)); right = norm(cross(fwd, new double[]{0, 1, 0})); upv = cross(right, fwd);
        focal = H / 2.0 / Math.tan(Math.toRadians(fov) / 2);
        lamp = null; ambient = 0.35F;
    }

    static double NEAR = .02;          // what is closer is cut away
    interface Shader { int at(double u, double v); }   // argb

    /** mode 0 = cutout, 1 = translucent, 2 = additive */
    static void quad(double[][] p, double[][] uv, Shader sh, double[] light, int mode) {
        for (int t = 0; t < 2; t++) {
            int[] id = t == 0 ? new int[]{0, 1, 2} : new int[]{0, 2, 3};
            double[][] s = new double[3][];
            boolean bad = false;
            for (int i = 0; i < 3; i++) {
                double[] d = sub(p[id[i]], eye);
                double z = dot(d, fwd);
                if (z < NEAR) bad = true;
                s[i] = new double[]{W / 2.0 + dot(d, right) / z * focal, H / 2.0 - dot(d, upv) / z * focal, 1 / z};
            }
            if (bad) continue;
            double ar = (s[1][0] - s[0][0]) * (s[2][1] - s[0][1]) - (s[1][1] - s[0][1]) * (s[2][0] - s[0][0]);
            if (Math.abs(ar) < 1e-9) continue;
            int x0 = (int) Math.max(0, Math.floor(Math.min(s[0][0], Math.min(s[1][0], s[2][0])))), x1 = (int) Math.min(W - 1, Math.ceil(Math.max(s[0][0], Math.max(s[1][0], s[2][0]))));
            int y0 = (int) Math.max(0, Math.floor(Math.min(s[0][1], Math.min(s[1][1], s[2][1])))), y1 = (int) Math.min(H - 1, Math.ceil(Math.max(s[0][1], Math.max(s[1][1], s[2][1]))));
            double g1 = (s[2][1] - s[0][1]) / ar, g2 = -(s[1][1] - s[0][1]) / ar; double[] slope = {-g1 - g2, g1, g2};
            for (int y = y0; y <= y1; y++) { double qx = x0 + .5 - s[0][0], qy = y + .5 - s[0][1], h1 = (qx * (s[2][1] - s[0][1]) - qy * (s[2][0] - s[0][0])) / ar, h2 = ((s[1][0] - s[0][0]) * qy - (s[1][1] - s[0][1]) * qx) / ar, lo = 0, hi = x1 - x0; double[] base = {1 - h1 - h2, h1, h2};
            for (int i = 0; i < 3; i++) if (Math.abs(slope[i]) > 1e-12) { double c = -base[i] / slope[i]; if (slope[i] > 0) lo = Math.max(lo, c - 1); else hi = Math.min(hi, c + 1); }      // the part of the row inside
            for (int x = x0 + (int) Math.ceil(lo), end = x0 + (int) Math.floor(hi); x <= end; x++) {
                double px = x + .5, py = y + .5;
                double b1 = ((px - s[0][0]) * (s[2][1] - s[0][1]) - (py - s[0][1]) * (s[2][0] - s[0][0])) / ar;
                double b2 = ((s[1][0] - s[0][0]) * (py - s[0][1]) - (s[1][1] - s[0][1]) * (px - s[0][0])) / ar;
                double b0 = 1 - b1 - b2;
                if (b0 < 0 || b1 < 0 || b2 < 0) continue;
                double iz = b0 * s[0][2] + b1 * s[1][2] + b2 * s[2][2];
                float z = (float) (1 / iz);
                int i = y * W + x;
                if (z > depth[i] + (mode == 2 ? 0.002F : 0)) continue;
                double w0 = b0 * s[0][2] / iz, w1 = b1 * s[1][2] / iz, w2 = b2 * s[2][2] / iz;
                int c = sh.at(w0 * uv[id[0]][0] + w1 * uv[id[1]][0] + w2 * uv[id[2]][0], w0 * uv[id[0]][1] + w1 * uv[id[1]][1] + w2 * uv[id[2]][1]);
                float a = (c >>> 24) / 255F;
                if (a < 0.1F && mode < 2) continue;
                for (int k = 0; k < 3; k++) {
                    float v = (c >> (16 - 8 * k) & 255) * (float) light[k];
                    if (mode == 2) color[i * 3 + k] = Math.min(255, color[i * 3 + k] + v * a);
                    else if (mode == 1) color[i * 3 + k] = color[i * 3 + k] * (1 - a) + v * a;
                    else color[i * 3 + k] = v;
                }
                if (mode < 2) depth[i] = z;
            } }
        }
    }

    static BufferedImage end() {
        int w = W / SS, h = H / SS;
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int rgb = 0;
            for (int k = 0; k < 3; k++) {
                float s = 0;
                for (int q = 0; q < SS * SS; q++) s += color[((y * SS + q / SS) * W + x * SS + q % SS) * 3 + k];
                rgb = rgb << 8 | Math.min(255, (int) (s / (SS * SS)));
            }
            o.setRGB(x, y, rgb);
        }
        return o;
    }

    static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] norm(double[] a) { double l = Math.sqrt(dot(a, a)); return l < 1e-12 ? new double[]{0, 1, 0} : new double[]{a[0] / l, a[1] / l, a[2] / l}; }

    /** The game's two fixed lights plus the lamp fading with distance. */
    /** The colour of the light from the sky: night by default. */
    static double[] tint = {.85, .9, 1};

    static double[] lampTint = {1, .78, .5};
    static double edgeGlow = 0;                                        // the home world: the Light stands all round it
    static double[] shade(double[] n, double[] at) {
        double l = Math.min(1, 0.4 + 0.6 * (Math.max(0, dot(n, norm(new double[]{.2, 1, -.7}))) + Math.max(0, dot(n, norm(new double[]{-.2, 1, .7})))));
        double k = ambient, r = k * tint[0], g = k * tint[1], b = k * tint[2];
        if (lamp != null) {
            double[] d = sub(new double[]{lamp[0], lamp[1], lamp[2]}, at);
            double s = lamp[3] / (1 + dot(d, d) * .22);
            r += s * lampTint[0]; g += s * lampTint[1]; b += s * lampTint[2];
        }
        if (edgeGlow > 0) { double e = Math.pow(Math.min(1, Math.hypot(at[0], at[2]) / 92), 5) * edgeGlow; r += e * 1.1; g += e * .72; b += e * .35; }
        return new double[]{Math.min(1, l * r), Math.min(1, l * g), Math.min(1, l * b)};
    }

    // ---------------------------------------------------------------- entity models
    record Tex(BufferedImage i, int w, int h) implements Shader {
        public int at(double u, double v) {
            int x = (int) Math.floor(u / w * i.getWidth()), y = (int) Math.floor(v / h * i.getHeight());
            if (i != last) { last = i; lastPixels = PIXELS.computeIfAbsent(i, q -> q.getRGB(0, 0, q.getWidth(), q.getHeight(), null, 0, q.getWidth())); }
            return lastPixels[Math.max(0, Math.min(i.getHeight() - 1, y)) * i.getWidth() + Math.max(0, Math.min(i.getWidth() - 1, x))];
        }
        static final Map<BufferedImage, int[]> PIXELS = new WeakHashMap<>(); static BufferedImage last; static int[] lastPixels;
    }

    static double[][] mul(double[][] a, double[][] b) {
        double[][] o = new double[3][4];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) o[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j] + (j == 3 ? a[i][3] : 0);
        return o;
    }
    static double[] apply(double[][] m, double x, double y, double z) {
        double[] o = new double[3];
        for (int i = 0; i < 3; i++) o[i] = m[i][0] * x + m[i][1] * y + m[i][2] * z + m[i][3];
        return o;
    }

    record Face(double[][] p, double[][] uv, double[] n) {}

    static void collect(ModelPart p, double[][] m, List<Face> out) {
        if (!p.visible) return;
        double cx = Math.cos(p.xRot), sx = Math.sin(p.xRot), cy = Math.cos(p.yRot), sy = Math.sin(p.yRot), cz = Math.cos(p.zRot), sz = Math.sin(p.zRot);
        double[][] r = {{cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, p.x}, {sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, p.y}, {-sy, cy * sx, cy * cx, p.z}};
        for (int i = 0; i < 3; i++) { r[i][0] *= p.xScale; r[i][1] *= p.yScale; r[i][2] *= p.zScale; }
        m = mul(m, r);
        for (float[] c : p.cubes) {
            double g = c[8], x0 = c[2] - g, y0 = c[3] - g, z0 = c[4] - g, x1 = c[2] + c[5] + g, y1 = c[3] + c[6] + g, z1 = c[4] + c[7] + g, w = c[5], h = c[6], d = c[7];
            double[] a7 = {x0, y0, z0}, a0 = {x1, y0, z0}, a1 = {x1, y1, z0}, a2 = {x0, y1, z0}, a3 = {x0, y0, z1}, a4 = {x1, y0, z1}, a5 = {x1, y1, z1}, a6 = {x0, y1, z1};
            double u0 = c[0], u1 = u0 + d, u2 = u1 + w, u22 = u2 + w, u3 = u2 + d, u4 = u3 + w, v0 = c[1], v1 = v0 + d, v2 = v1 + h;
            face(out, m, new double[][]{a4, a3, a7, a0}, u1, v0, u2, v1, 0, -1, 0);
            face(out, m, new double[][]{a1, a2, a6, a5}, u2, v1, u22, v0, 0, 1, 0);
            face(out, m, new double[][]{a7, a3, a6, a2}, u0, v1, u1, v2, -1, 0, 0);
            face(out, m, new double[][]{a0, a7, a2, a1}, u1, v1, u2, v2, 0, 0, -1);
            face(out, m, new double[][]{a4, a0, a1, a5}, u2, v1, u3, v2, 1, 0, 0);
            face(out, m, new double[][]{a3, a4, a5, a6}, u3, v1, u4, v2, 0, 0, 1);
        }
        for (ModelPart k : p.children.values()) collect(k, m, out);
    }

    static void face(List<Face> out, double[][] m, double[][] p, double u1, double v1, double u2, double v2, double nx, double ny, double nz) {
        if (u1 == u2 || v1 == v2) return;
        double eu = Math.signum(u2 - u1) * 1e-3, ev = Math.signum(v2 - v1) * 1e-3;     // the last row must not show the neighbour in the texture
        u1 += eu; u2 -= eu; v1 += ev; v2 -= ev;
        double[][] q = new double[4][];
        for (int i = 0; i < 4; i++) q[i] = apply(m, p[i][0], p[i][1], p[i][2]);
        double[] o = apply(m, 0, 0, 0);
        out.add(new Face(q, new double[][]{{u2, v1}, {u1, v1}, {u1, v2}, {u2, v2}}, norm(sub(apply(m, nx, ny, nz), o))));
    }

    static void entity(ModelPart root, String tex, int tw, int th, double x, double y, double z, double yaw, double scale, boolean translucent) throws Exception {
        double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a), k = scale / 16;
        // the same steps as LivingEntityRenderer: turn, flip x and y, lift by 1.501 blocks
        double[][] turn = {{c, 0, s, x}, {0, 1, 0, y}, {-s, 0, c, z}};
        double[][] flip = {{-k, 0, 0, 0}, {0, -k, 0, 1.501 * scale}, {0, 0, k, 0}};
        List<Face> f = new ArrayList<>();
        collect(root, mul(turn, flip), f);
        Tex t = new Tex(ImageIO.read(new File(ASSETS + "textures/entity/" + tex + ".png")), tw, th), e = new Tex(new File(ASSETS + "textures/entity/" + tex + "_eyes.png").exists() ? ImageIO.read(new File(ASSETS + "textures/entity/" + tex + "_eyes.png")) : new BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB), tw, th);
        for (Face q : f) quad(q.p, q.uv, t, shade(q.n, q.p[0]), translucent ? 1 : 0);
        for (Face q : f) quad(q.p, q.uv, e, new double[]{1, 1, 1}, 2);
    }

    // ---------------------------------------------------------------- the Core and blocks
    static void core(double x, double y, double z, float glow, float rush, float time) {
        double[] c = {x, y + CoreShape.center(glow, time), z};
        double[] cam = sub(eye, c);
        CoreShape.core(sink(c, 1), glow, rush, time, new float[]{(float) cam[0], (float) cam[1], (float) cam[2]}, true);
    }

    static CoreShape.Sink sink(double[] c, double scale) {
        return new CoreShape.Sink() {
            double[][] pts(float[] v) {
                double[][] p = new double[4][];
                for (int i = 0; i < 4; i++) p[i] = new double[]{c[0] + v[i * 3] * scale, c[1] + v[i * 3 + 1] * scale, c[2] + v[i * 3 + 2] * scale};
                return p;
            }
            public void solid(float[] v, float nx, float ny, float nz, int rgb, float glow) {
                double[][] p = pts(v);
                double[] l = shade(new double[]{nx, ny, nz}, p[0]);
                for (int i = 0; i < 3; i++) l[i] += (1 - l[i]) * glow;
                quad(p, new double[4][2], (a, b) -> 0xFF000000 | rgb, l, 0);
            }
            public void light(float[] v, int rgb, float a0, float a1, float a2, float a3) {
                quad(pts(v), new double[][]{{a0, 0}, {a1, 0}, {a2, 0}, {a3, 0}}, (a, b) -> (int) (Math.max(0, Math.min(1, a)) * 255) << 24 | rgb, new double[]{1, 1, 1}, 2);
            }
        };
    }

    static void block(String model, double x, double y, double z) throws Exception {
        block(model, new double[][]{{1, 0, 0, x}, {0, 1, 0, y}, {0, 0, 1, z}});
    }

    /** m places the block; its middle is at 0, .5, 0. */
    static void block(String model, double[][] m) throws Exception {
        JsonObject j = JsonParser.parseString(Files.readString(Path.of(ASSETS + "models/block/" + model + ".json"))).getAsJsonObject();
        Map<String, Tex> tex = new HashMap<>();
        for (var e : j.getAsJsonObject("textures").entrySet()) if (e.getValue().getAsString().startsWith("fadedworld:")) tex.put("#" + e.getKey(), frame(ImageIO.read(new File(ASSETS + "textures/" + e.getValue().getAsString().split(":")[1] + ".png"))));
        for (var el : j.getAsJsonArray("elements")) {
            JsonObject o = el.getAsJsonObject();
            double[] a = arr(o, "from"), b = arr(o, "to");
            for (var fe : o.getAsJsonObject("faces").entrySet()) {
                JsonObject f = fe.getValue().getAsJsonObject();
                if (!tex.containsKey(f.get("texture").getAsString())) continue;     // a texture of the game itself
                double[] uv = arr(f, "uv");
                double[][] p; double[] n;
                switch (fe.getKey()) {
                    case "up" -> { p = new double[][]{{a[0], b[1], a[2]}, {b[0], b[1], a[2]}, {b[0], b[1], b[2]}, {a[0], b[1], b[2]}}; n = new double[]{0, 1, 0}; }
                    case "down" -> { p = new double[][]{{a[0], a[1], b[2]}, {b[0], a[1], b[2]}, {b[0], a[1], a[2]}, {a[0], a[1], a[2]}}; n = new double[]{0, -1, 0}; }
                    case "north" -> { p = new double[][]{{b[0], b[1], a[2]}, {a[0], b[1], a[2]}, {a[0], a[1], a[2]}, {b[0], a[1], a[2]}}; n = new double[]{0, 0, -1}; }
                    case "south" -> { p = new double[][]{{a[0], b[1], b[2]}, {b[0], b[1], b[2]}, {b[0], a[1], b[2]}, {a[0], a[1], b[2]}}; n = new double[]{0, 0, 1}; }
                    case "west" -> { p = new double[][]{{a[0], b[1], a[2]}, {a[0], b[1], b[2]}, {a[0], a[1], b[2]}, {a[0], a[1], a[2]}}; n = new double[]{-1, 0, 0}; }
                    default -> { p = new double[][]{{b[0], b[1], b[2]}, {b[0], b[1], a[2]}, {b[0], a[1], a[2]}, {b[0], a[1], b[2]}}; n = new double[]{1, 0, 0}; }
                }
                if (o.has("rotation")) {
                    JsonObject r = o.getAsJsonObject("rotation");
                    double[] c = arr(r, "origin");
                    double t = Math.toRadians(r.get("angle").getAsDouble());
                    int ax = "xyz".indexOf(r.get("axis").getAsString()), i1 = (ax + 1) % 3, i2 = (ax + 2) % 3;
                    for (double[] q : p) { double u = q[i1] - c[i1], v = q[i2] - c[i2]; q[i1] = c[i1] + u * Math.cos(t) - v * Math.sin(t); q[i2] = c[i2] + u * Math.sin(t) + v * Math.cos(t); }
                    double u = n[i1], v = n[i2]; n[i1] = u * Math.cos(t) - v * Math.sin(t); n[i2] = u * Math.sin(t) + v * Math.cos(t);
                }
                for (int i = 0; i < 4; i++) p[i] = apply(m, p[i][0] / 16 - .5, p[i][1] / 16, p[i][2] / 16 - .5);
                double[] zero = apply(m, 0, 0, 0);
                n = norm(sub(apply(m, n[0], n[1], n[2]), zero));
                double lit = o.has("forge_data") ? o.getAsJsonObject("forge_data").get("block_light").getAsInt() / 15.0 : 0;
                double[] l = shade(n, p[0]);
                for (int i = 0; i < 3; i++) l[i] += (1 - l[i]) * lit;
                quad(p, new double[][]{{uv[0], uv[1]}, {uv[2], uv[1]}, {uv[2], uv[3]}, {uv[0], uv[3]}}, tex.get(f.get("texture").getAsString()), l, 0);
            }
        }
    }

    /** The first frame of an animated texture. */
    static Tex frame(BufferedImage i) { return new Tex(i.getHeight() > i.getWidth() ? i.getSubimage(0, 0, i.getWidth(), i.getWidth()) : i, 16, 16); }

    static double[][] turn(int axis, double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return axis == 0 ? new double[][]{{1, 0, 0, 0}, {0, c, -s, 0}, {0, s, c, 0}} : axis == 1 ? new double[][]{{c, 0, s, 0}, {0, 1, 0, 0}, {-s, 0, c, 0}} : new double[][]{{c, -s, 0, 0}, {s, c, 0, 0}, {0, 0, 1, 0}};
    }
    static double[][] move(double x, double y, double z) { return new double[][]{{1, 0, 0, x}, {0, 1, 0, y}, {0, 0, 1, z}}; }

    /** The display transform of a model, the way the game applies it. */
    static double[][] display(String model, String where) throws Exception {
        JsonObject d = JsonParser.parseString(Files.readString(Path.of(ASSETS + "models/block/" + model + ".json"))).getAsJsonObject().getAsJsonObject("display").getAsJsonObject(where);
        double[] t = arr(d, "translation"), r = arr(d, "rotation"), k = arr(d, "scale");
        double[][] m = mul(mul(mul(move(t[0] / 16, t[1] / 16, t[2] / 16), turn(0, r[0])), turn(1, r[1])), turn(2, r[2]));
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) m[i][j] *= k[j];
        return mul(m, move(0, -.5, 0));
    }

    /** What the player sees: field of view 70, the item in the right hand. */
    static BufferedImage handShot(String model, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.62, 0}, new double[]{0, 1.42, -1}, 70, 0x100E18);
        ambient = .7F; lamp = new double[]{.6, 1.5, -.9, .35};
        ground("gloom_grass_top", 0, -3, 6);
        eye = new double[3]; fwd = new double[]{0, 0, -1}; right = new double[]{1, 0, 0}; upv = new double[]{0, 1, 0};
        java.util.Arrays.fill(depth, 1e9F);
        lamp = new double[]{.3, .2, 0, .3};
        double[][] hand = move(.56, -.52, -.72), held = mul(hand, display(model, "firstperson_righthand"));
        block(model, held);
        // the arm of client/HoldingArm: the same grips and the same ways of the arm
        boolean lantern = model.contains("lantern"), glaive = model.contains("glaive");
        double[] grip = lantern ? new double[]{0, 15.4 / 16, 0} : glaive ? GLAIVE : BLADE;
        arm(apply(held, grip[0], grip[1], grip[2]), lantern ? HANG : HOLD);
        return end();
    }

    /** Both hands empty, as client/HoldingArm draws them. */
    static BufferedImage emptyShot(int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.62, 0}, new double[]{0, 1.42, -1}, 70, 0x100E18);
        ambient = .7F; lamp = new double[]{.6, 1.5, -.9, .35};
        ground("gloom_grass_top", 0, -3, 6);
        eye = new double[3]; fwd = new double[]{0, 0, -1}; right = new double[]{1, 0, 0}; upv = new double[]{0, 1, 0};
        java.util.Arrays.fill(depth, 1e9F);
        lamp = new double[]{.3, .2, 0, .3};
        for (int side = -1; side <= 1; side += 2) {
            double[] f = p3("empty", -.02, .07, 0), way = p3("emptyWay", .55, -.5, .6);
            arm(new double[]{side * (.56 + f[0]), -.52 + f[1], -.72 + f[2]}, new double[]{side * way[0], way[1], way[2]}, p3("emptyScale", .56, 0, 0)[0]);
        }
        return end();
    }

    static final double[] GLAIVE = p3("glaive", 0, .2, 0), BLADE = p3("blade", 0, -.15, 0), HANG = p3("hang", .75, -.42, .5), HOLD = p3("hold", .42, -.72, .55);

    static double[] p3(String key, double x, double y, double z) {
        String v = System.getProperty(key);
        return v == null ? new double[]{x, y, z} : java.util.Arrays.stream(v.split(",")).mapToDouble(Double::parseDouble).toArray();
    }

    /** A plain arm whose fist is closed around a point; it goes the given way from the fist to the elbow. */
    static void arm(double[] fist, double[] way) { arm(fist, way, Double.parseDouble(System.getProperty("armScale", ".68"))); }

    static void arm(double[] fist, double[] way, double k) {
        double[] y = norm(new double[]{-way[0], -way[1], -way[2]}), x = norm(new double[]{y[1], -y[0], 0}), z = {x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]};
        double[][] m = new double[3][4];
        for (int i = 0; i < 3; i++) { m[i][0] = x[i]; m[i][1] = y[i]; m[i][2] = z[i]; m[i][3] = fist[i]; }
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) m[i][j] *= k;
        solid(m, -2, -2, -2, 2, 2, 2, 0xC99C7C); solid(m, -2, -10, -2, 2, -2, 2, 0x4E586A);
    }

    /** A plain figure that carries it, the arm raised a little as in the game. */
    static BufferedImage carryShot(String model, double yaw, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.35, 3.4}, new double[]{0, 1.0, 0}, 40, 0x14121C);
        ambient = .8F; lamp = new double[]{.9, 1.1, 1.0, .45};
        ground("gloom_grass_top", 0, 0, 3);
        double[][] body = mul(mul(move(0, 1.501 * .9375, 0), turn(1, 180 - yaw)), new double[][]{{-.9375, 0, 0, 0}, {0, -.9375, 0, 0}, {0, 0, .9375, 0}});
        double[][] arm = mul(mul(body, move(-5 / 16.0, 2 / 16.0, 0)), turn(0, -18));
        solid(body, -4, 0, -2, 4, 12, 2, 0x5A6478); solid(body, -4, -8, -4, 4, 0, 4, 0xA98A72); solid(body, -3.9, 12, -2, 0, 24, 2, 0x3C4250); solid(body, 0, 12, -2, 3.9, 24, 2, 0x3C4250); solid(body, 4, 0, -2, 8, 12, 2, 0x4E586A);
        solid(arm, -3, -2, -2, 1, 10, 2, 0x4E586A);
        block(model, mul(mul(mul(arm, turn(0, -90)), mul(turn(1, 180), move(1 / 16.0, .125, -.625))), display(model, "thirdperson_righthand")));
        return end();
    }

    static void solid(double[][] m, double x0, double y0, double z0, double x1, double y1, double z1, int rgb) {
        double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) c[i] = apply(m, ((i & 1) == 0 ? x0 : x1) / 16, ((i & 2) == 0 ? y0 : y1) / 16, ((i & 4) == 0 ? z0 : z1) / 16);
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        double[][] nn = {{0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}};
        double[] o = apply(m, 0, 0, 0);
        for (int i = 0; i < 6; i++) quad(new double[][]{c[f[i][0]], c[f[i][1]], c[f[i][2]], c[f[i][3]]}, new double[4][2], (u, v) -> 0xFF000000 | rgb, shade(norm(sub(apply(m, nn[i][0], nn[i][1], nn[i][2]), o)), c[f[i][0]]), 0);
    }

    static BufferedImage standShot(String model, double angle, int w, int h) throws Exception {
        double a = Math.toRadians(angle);
        begin(w, h, new double[]{Math.sin(a) * 2.1, .95, Math.cos(a) * 2.1}, new double[]{0, .48, 0}, 30, 0x14121C);
        ambient = .85F; lamp = new double[]{Math.sin(a + .6), 1.3, Math.cos(a + .6), .35};
        ground("gloom_grass_top", 0, 0, 3);
        block(model, 0, 0, 0);
        return end();
    }

    static final String[] CANDLES = {"full", "low", "out", "short_full", "short_low", "short_out", "stub"};

    static BufferedImage buildShot(String model, double angle) throws Exception {
        double a = Math.toRadians(angle);
        begin(800, 800, new double[]{Math.sin(a) * 3.0, 1.75, Math.cos(a) * 3.0}, new double[]{0, .46, 0}, 30, 0x14121C);
        ambient = .95F; lamp = new double[]{Math.sin(a + .6) * 1.6, 1.5, Math.cos(a + .6) * 1.6, .35};
        ground("gloom_grass_top", 0, 0, 4);
        block(model, 0, 0, 0);
        return end();
    }

    /** A model alone on nothing, almost without perspective: lanterns.py turns it into a slot icon. */
    static BufferedImage iconShot(String model, double angle) throws Exception {
        double a = Math.toRadians(angle);
        begin(512, 512, new double[]{Math.sin(a) * 9, 2.6, Math.cos(a) * 9}, new double[]{0, .485, 0}, 6.3, 0);
        ambient = model.startsWith("dark") || model.startsWith("strange") ? 1.1F : .72F; lamp = new double[]{Math.sin(a - .7) * 1.5, 1.6, Math.cos(a - .7) * 1.5, .3};
        block(model, 0, 0, 0);
        return cut(end());
    }

    /** Drops everything where nothing was drawn. */
    static BufferedImage cut(BufferedImage rgb) {
        BufferedImage o = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 512; y++) for (int x = 0; x < 512; x++) if (depth[y * SS * W + x * SS] < 1e8F) o.setRGB(x, y, 0xFF000000 | rgb.getRGB(x, y));
        return o;
    }

    /** fly: how fast it moves to the right, in blocks a tick. */
    static BufferedImage wispShot(float level, int learned, float time, double yaw, double fly, int w, int h) {
        begin(w, h, new double[]{.12, .22, 1.35}, new double[]{0, -.05, 0}, 42, 0x14121C);
        double a = Math.toRadians(yaw);
        WispShape.draw(sink(new double[3], 1), level, learned, false, time, new float[]{(float) Math.sin(a), .1F, (float) Math.cos(a)}, new float[]{(float) -fly * 2, 0, 0}, new float[]{.12F, .22F, 1.35F});
        return end();
    }

    /** One feeling: the camera a little above, the face three quarters to it, the eyes on something at its side. */
    static BufferedImage feelShot(int feel, float time, double yaw, double eyes, double down, int wear, int w, int h) {
        begin(w, h, new double[]{.12, .22, 1.35}, new double[]{0, -.03, 0}, 38, 0x14121C);
        double a = Math.toRadians(yaw), b = Math.toRadians(eyes);
        float[] f = {(float) Math.sin(a), .06F, (float) Math.cos(a)}, look = {(float) Math.sin(b), (float) down, (float) Math.cos(b)}, sway = {-.03F, 0, 0};
        if (feel == WispFace.DREAD) sway[0] = -.16F;
        if (feel == WispFace.ANGER) sway[0] = -.08F;
        WispFace face = WispFace.of(feel);
        float tall = face.tall(time), wide = (float) Math.sqrt(1 / tall), bow = face.tilt(time) * WispShape.height(3, time) * 1.1F;
        sway[0] -= f[2] * bow; sway[2] += f[0] * bow;
        CoreShape.Sink to = sink(new double[3], 1), posed = new CoreShape.Sink() {
            float[] move(float[] v) {
                float[] o = new float[12];
                for (int i = 0; i < 12; i += 3) {
                    float x = v[i] * wide, y = v[i + 1] * tall;
                    o[i] = x + face.shake(time);
                    o[i + 1] = y + face.hop(time);
                    o[i + 2] = v[i + 2] * wide;
                }
                return o;
            }
            int tint(int c) {
                int pale = (c >> 8 & 255) << 16 | ((c >> 16 & 255) * 2 + (c >> 8 & 255)) / 3 << 8 | c >> 16 & 255;
                int red = (c >> 16 & 255) << 16 | (c >> 8 & 255) * 2 / 5 << 8 | (c & 255) / 3;
                return feel == WispFace.DREAD ? CoreShape.mix(c, pale, .5F) : feel == WispFace.ANGER ? CoreShape.mix(c, red, .5F) : feel == WispFace.SLEEP ? CoreShape.mix(c, 0x401810, .35F) : c;
            }
            public void solid(float[] v, float nx, float ny, float nz, int rgb, float glow) { to.solid(move(v), nx, ny, nz, tint(rgb), glow); }
            public void light(float[] v, int rgb, float a0, float a1, float a2, float a3) { to.light(move(v), tint(rgb), a0, a1, a2, a3); }
        };
        WispShape.draw(posed, 3, WispShape.learned(1, 0, 0), false, wear, time, f, look, face, sway, new float[]{.12F, .22F, 1.35F});
        if (wear != 0) WispWear.draw(posed, wear, 3, time, f, sway);
        return end();
    }

    static BufferedImage wearShot(int kind, float level, int learned, float time, double yaw, int w, int h) {
        begin(w, h, new double[]{.12, .22, 1.35}, new double[]{0, -.03, 0}, 36, 0x14121C);
        double a = Math.toRadians(yaw);
        float[] f = {(float) Math.sin(a), .06F, (float) Math.cos(a)}, sway = {-.03F, 0, 0};
        WispShape.draw(sink(new double[3], 1), level, learned, false, kind, time, f, sway, new float[]{.12F, .22F, 1.35F});
        WispWear.draw(sink(new double[3], 1), kind, level, time, f, sway);
        return end();
    }

    /** Worn armour on a plain figure. show: which slots, letters of "hclf"; hold: a weapon model or null. */
    static ModelPart armor(boolean light, String show, double swing) {
        ModelPart r = (light ? com.snowikss.fadedworld.client.model.mesh.DawnArmorMesh.create() : com.snowikss.fadedworld.client.model.mesh.DuskArmorMesh.create()).bakeRoot();
        for (ModelPart limb : r.children.values()) for (var e : limb.children.entrySet()) {
            String n = e.getKey();
            e.getValue().visible = show.indexOf(n.charAt(n.length() - 1)) >= 0;
        }
        r.getChild("right_leg").xRot = (float) swing; r.getChild("left_leg").xRot = (float) -swing;
        r.getChild("right_arm").xRot = (float) -armLift; r.getChild("left_arm").xRot = (float) swing;
        return r;
    }

    /** How far the right arm of a figure is raised, radians, and what it holds in a class portrait. */
    static double armLift = .32;
    static String inHand;

    /** A real skin (64x64) for the figures instead of the plain one: SKIN=file.png tools/preview/run.sh ... */
    static BufferedImage skin;

    static void entity(ModelPart root, BufferedImage tex, int tw, int th, double x, double y, double z, double yaw, double scale) {
        double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a), k = scale / 16;
        List<Face> f = new ArrayList<>();
        collect(root, mul(new double[][]{{c, 0, s, x}, {0, 1, 0, y}, {-s, 0, c, z}}, new double[][]{{-k, 0, 0, 0}, {0, -k, 0, 1.501 * scale}, {0, 0, k, 0}}), f);
        Tex t = new Tex(tex, tw, th);
        for (Face q : f) quad(q.p, q.uv, t, shade(q.n, q.p[0]), 0);
    }

    /** The body of a player; old = the short sheet of armour, where the left limbs mirror the right ones. */
    static ModelPart human(float grow, boolean old) {
        var mesh = new net.minecraft.client.model.geom.builders.MeshDefinition();
        var root = mesh.getRoot();
        var fat = new net.minecraft.client.model.geom.builders.CubeDeformation(grow);
        java.util.function.Supplier<net.minecraft.client.model.geom.builders.CubeListBuilder> b = net.minecraft.client.model.geom.builders.CubeListBuilder::create;
        root.addOrReplaceChild("head", b.get().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, fat), net.minecraft.client.model.geom.PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", b.get().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4, fat), net.minecraft.client.model.geom.PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", b.get().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, fat), net.minecraft.client.model.geom.PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", b.get().texOffs(old ? 40 : 32, old ? 16 : 48).addBox(-1, -2, -2, 4, 12, 4, fat), net.minecraft.client.model.geom.PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", b.get().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4, fat), net.minecraft.client.model.geom.PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", b.get().texOffs(old ? 0 : 16, old ? 16 : 48).addBox(-2, 0, -2, 4, 12, 4, fat), net.minecraft.client.model.geom.PartPose.offset(1.9F, 12, 0));
        return net.minecraft.client.model.geom.builders.LayerDefinition.create(mesh, 64, old ? 32 : 64).bakeRoot();
    }

    static void knight(boolean light, String show, String hold, double x, double z, double yaw, double swing) throws Exception {
        double k = .9375, a = Math.toRadians(180 - yaw);
        double[][] body = mul(new double[][]{{Math.cos(a), 0, Math.sin(a), x}, {0, 1, 0, 0}, {-Math.sin(a), 0, Math.cos(a), z}}, new double[][]{{-k, 0, 0, 0}, {0, -k, 0, 1.501 * k}, {0, 0, k, 0}});
        double deg = 180 / Math.PI;
        double[][] ra = mul(mul(body, move(-5 / 16.0, 2 / 16.0, 0)), turn(0, -armLift * deg)), la = mul(mul(body, move(5 / 16.0, 2 / 16.0, 0)), turn(0, swing * deg));
        if (skin != null) {
            ModelPart r = human(0, false);
            r.getChild("right_arm").xRot = (float) -armLift;
            r.getChild("left_arm").xRot = r.getChild("right_leg").xRot = (float) swing;
            r.getChild("left_leg").xRot = (float) -swing;
            entity(r, skin, 64, 64, x, 0, z, yaw, k);
        } else {
        solid(body, -4, 0, -2, 4, 12, 2, 0x5A6478); solid(body, -4, -8, -4, 4, 0, 4, 0xB08D72);
        solid(body, -4.1, -8.1, -4.1, 4.1, -6, 4.1, 0x4A3628); solid(body, -2.9, -4.4, -4.1, -1.1, -3.4, -4, 0xE8E8F0); solid(body, 1.1, -4.4, -4.1, 2.9, -3.4, -4, 0xE8E8F0);
        solid(body, -1.9, -4.4, -4.15, -1.1, -3.4, -4, 0x3A4A7A); solid(body, 1.1, -4.4, -4.15, 1.9, -3.4, -4, 0x3A4A7A);
        double[][] rl = mul(mul(body, move(-1.9 / 16, 12 / 16.0, 0)), turn(0, swing * deg)), ll = mul(mul(body, move(1.9 / 16, 12 / 16.0, 0)), turn(0, -swing * deg));
        solid(ra, -3, -2, -2, 1, 10, 2, 0xA98A72); solid(la, -1, -2, -2, 3, 10, 2, 0xA98A72); solid(rl, -2, 0, -2, 2, 12, 2, 0x3C4250); solid(ll, -2, 0, -2, 2, 12, 2, 0x3C4250);
        }
        entity(armor(light, show, swing), light ? "dawn_armor" : "dusk_armor", 128, 128, x, 0, z, yaw, k, false);
        if (hold != null) block(hold, mul(mul(mul(ra, turn(0, -90)), mul(turn(1, 180), move(1 / 16.0, .125, -.625))), display(hold, "thirdperson_righthand")));
    }

    static BufferedImage knightShot(boolean light, String show, String hold, double yaw, double swing, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.45, 4.6}, new double[]{0, 1.12, 0}, 34, 0x14121C);
        ambient = 1.0F; lamp = new double[]{1.4, 2.0, 2.2, .5};
        ground("gloom_grass_top", 0, 0, 4);
        knight(light, show, hold, 0, 0, yaw, swing);
        return end();
    }

    /** The clothes and the glow of a path. under: null for a plain figure, or the letters of the worn armour, "L" or "D" first. */
    static void garb(int path, String under, double x, double z, double yaw, double swing, float amount, float age, boolean aura) throws Exception {
        boolean light = under == null || under.charAt(0) == 'L';
        knight(light, under == null ? "" : under.substring(1), inHand, x, z, yaw, swing);
        ModelPart r = PathGarb.MESHES.get(path).get().bakeRoot();
        PathGarb.move(r, path, under == null ? PathGarb.BARE : PathGarb.THICK, 1.2F, amount, age, (float) swing, (float) -swing);
        r.getChild("left_arm").xRot = (float) swing;
        r.getChild("right_arm").xRot = (float) -armLift;
        entity(r, PathGarb.TEXTURES[path], 128, 128, x, 0, z, yaw, .9375, false);
        if (!aura) return;
        double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a);
        // the camera's right and top, turned into the space of the body
        float[] rt = {(float) (c * right[0] - s * right[2]), (float) right[1], (float) (s * right[0] + c * right[2])}, up = {(float) (c * upv[0] - s * upv[2]), (float) upv[1], (float) (s * upv[0] + c * upv[2])};
        CoreShape.Sink to = sink(new double[]{x, 0, z}, .9375);
        List<Runnable> late = new ArrayList<>();
        PathAura.draw(new CoreShape.Sink() {
            float[] turn(float[] v) {
                float[] o = new float[12];
                for (int i = 0; i < 12; i += 3) { o[i] = (float) (c * v[i] + s * v[i + 2]); o[i + 1] = v[i + 1]; o[i + 2] = (float) (-s * v[i] + c * v[i + 2]); }
                return o;
            }
            public void solid(float[] v, float nx, float ny, float nz, int rgb, float glow) { to.solid(turn(v), (float) (c * nx + s * nz), ny, (float) (-s * nx + c * nz), rgb, glow); }
            public void light(float[] v, int rgb, float a0, float a1, float a2, float a3) { late.add(() -> to.light(turn(v), rgb, a0, a1, a2, a3)); }
        }, path, age, rt, up, 1);
        late.forEach(Runnable::run);
    }

    /** The scout's pack on a figure; how far the camera is. */
    static BufferedImage packShot(String under, double yaw, float amount, double far, int w, int h) throws Exception {
        begin(w, h, new double[]{0, far < 3 ? 1.55 : 1.45, far}, new double[]{0, far < 3 ? 1.13 : 1.0, 0}, far < 3 ? 32 : 37, 0x14121C);
        ambient = .95F; lamp = new double[]{1.2, 2.0, 2.0, .5};
        ground("gloom_grass_top", 0, 0, 4);
        knight(under == null || under.charAt(0) == 'L', under == null ? "" : under.substring(1), null, 0, 0, yaw, amount * .6);
        ModelPart r = com.snowikss.fadedworld.client.model.mesh.PackMesh.create().bakeRoot();
        PackShape.move(r, under == null ? PathGarb.BARE : PathGarb.THICK, 1.2F, amount, 200);
        entity(r, PackShape.TEXTURE, 128, 32, 0, 0, 0, yaw, .9375, false);
        return end();
    }

    static BufferedImage garbShot(int path, String under, double yaw, float amount, float age, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.45, 5.0}, new double[]{0, 1.18, 0}, 34, 0x14121C);
        ambient = .95F; lamp = new double[]{1.4, 2.0, 2.2, .5};
        ground("gloom_grass_top", 0, 0, 4);
        garb(path, under, 0, 0, yaw, amount * .6, amount, age, true);
        return end();
    }

    /** The coat of leaves of the Grower's key skill, as client/CallingClient puts it over a player. */
    static BufferedImage grownShot(double yaw, double swing) throws Exception {
        begin(560, 800, new double[]{0, 1.45, 4.6}, new double[]{0, .98, 0}, 32, 0x14121C);
        ambient = 1.0F; lamp = new double[]{1.4, 2.0, 2.2, .5};
        ground("gloom_grass_top", 0, 0, 4);
        knight(true, "", null, 0, 0, yaw, swing);
        ModelPart r = human(.45F, true);
        r.getChild("left_arm").xRot = r.getChild("right_leg").xRot = (float) swing;
        r.getChild("right_arm").xRot = r.getChild("left_leg").xRot = (float) -swing;
        entity(r, "overgrown", 64, 32, 0, 0, 0, yaw, .9375, false);
        return end();
    }

    // ---------------------------------------------------------------- portraits of the four classes for the choice screen

    /** A picture standing upright and always turned to the camera, pixels of the given rows; '.' is nothing. */
    static void sprig(double x, double z, double size, String[] rows, Map<Character, Integer> ink, double lit) {
        int n = rows.length;
        double k = size / n;
        for (int j = 0; j < n; j++) for (int i = 0; i < rows[j].length(); i++) {
            Integer c = ink.get(rows[j].charAt(i));
            if (c == null) continue;
            double u = (i - rows[j].length() / 2.0) * k, v = (n - 1 - j) * k;
            double[][] p = {{x + u, v + k, z}, {x + u + k, v + k, z}, {x + u + k, v, z}, {x + u, v, z}};
            double[] l = shade(new double[]{0, .8, .6}, p[0]);
            for (int q = 0; q < 3; q++) l[q] += (1 - l[q]) * lit;
            quad(p, new double[4][2], (a, b) -> 0xFF000000 | c, l, 0);
        }
    }

    /** A soft light standing in the air, turned to the camera. */
    static void halo(double x, double y, double z, double r, int rgb, double a) {
        double[][] p = new double[4][];
        int[][] c = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        double[][] uv = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        for (int i = 0; i < 4; i++) p[i] = new double[]{x + (right[0] * c[i][0] + upv[0] * c[i][1]) * r, y + (right[1] * c[i][0] + upv[1] * c[i][1]) * r, z + (right[2] * c[i][0] + upv[2] * c[i][1]) * r};
        quad(p, uv, (u, v) -> { double d = Math.max(0, 1 - Math.sqrt(u * u + v * v)); return (int) (255 * a * d * d) << 24 | rgb; }, new double[]{1, 1, 1}, 2);
    }

    static final String[] WHEAT = {".y.y..y.", "yy.yy.yy", ".yoy.oy.", ".oyyoy..", "..go.go.", ".g.g.g..", ".g.gg.g.", ".g.g..g."},
            FLOWER = {"..r..", ".rwr.", "..r..", "..g..", ".gg..", "..gg.", "..g.."}, TUFT = {"...g......g.", ".g.g..h...g.", ".g.hg.h.g.g.", ".h.hg.hgg.h.", "gh.hggh.ghh.", ".hgghgh.hhg."},
            SPROUT = {"....lL....", "..lLLlll..", ".LllldlLl.", "llLldLllLl", "lLdlllLdll", ".llLldlLl.", "..dllLld..", "....bB....", "....bB....", "...bbB...."};

    static BufferedImage classShot(int path, int part) throws Exception {
        double[][] glow = {{0xFFB050, .30}, {0x8A4CE0, .34}, {0x4FC8FF, .34}, {0x9CF070, .28}};
        begin(480, 720, new double[]{0, 1.25, 4.7}, new double[]{0, 1.03, 0}, 33, part == 2 ? 0 : new int[]{0x1C130F, 0x0F0A18, 0x0C141E, 0x10180F}[path]);
        ambient = path == 1 ? .80F : .95F;
        lamp = new double[]{path == 2 ? 1.2 : 1.4, 1.7, 1.9, path == 1 ? .25 : .5};
        if (part != 2) halo(0, 1.25, -2.2, 2.6, (int) glow[path][0], glow[path][1]);
        java.util.Random r = new java.util.Random(7 + path);
        inHand = null; armLift = .32;
        if (part == 2) {
            if (path != 3) return end();
            Map<Character, Integer> f = Map.of('r', 0xE8685A, 'w', 0xFFE9A0, 'g', 0x5FA048), t = Map.of('g', 0x4F7F3C, 'h', 0x3E6A34);
            for (int i = 0; i < 34; i++) sprig(-1.3 + r.nextDouble() * 2.6, .45 + r.nextDouble() * .8, .10 + r.nextDouble() * .09, TUFT, t, .05);
            for (int i = 0; i < 4; i++) sprig((i % 2 == 0 ? -1 : 1) * (.42 + r.nextDouble() * .4), .5 + r.nextDouble() * .5, .24, FLOWER, f, .2);
            return end();
        }
        switch (path) {
            case 0 -> {
                ground("sick_soil_top_1", 0, -2, 4);
                // the clean ground runs out from under his feet
                for (int i = 0; i < 2; i++) ground("ash_soil", 0, 1.2 - i, 1);
                whisperer(-1.25, -2.3, 20, 40, .3F); whisperer(1.35, -2.7, -20, 90, .3F);
                inHand = "light_lantern_full"; armLift = 1.15;
                if (part == 0) garb(0, null, 0, 0, 20, .28, .4F, 230, true);
                if (part == 0) halo(-.42, 1.02, .75, .95, 0xFFC060, .55);
            }
            case 1 -> {
                ground("gloom_grass_top", 0, -1, 5);
                double[] keep = {ambient}; ambient = .45F;
                whisperer(1.0, -1.9, 200, 40, .3F);
                ambient = (float) keep[0];
                armLift = -.5;
                if (part == 0) garb(1, null, -.05, 0, -24, -.55, .8F, 330, true);
                for (int i = 0; i < 26; i++) halo(-.7 + r.nextDouble() * 1.4, r.nextDouble() * .9, .45 + r.nextDouble() * .4, .16 + r.nextDouble() * .2, 0x5A2CA8, .35);
            }
            case 2 -> {
                ground("gloom_grass_top", 0, -1, 5);
                core(-1.12, 0, -1.25, 1.4F, 0F, 40);
                halo(-1.0, 1.3, -.6, 1.2, 0xFFB860, .40);
                armLift = 1.5;
                if (part == 0) garb(2, null, .22, .1, -26, .15, .2F, 262, true);
            }
            default -> {
                ground("gloom_grass_top", 0, -2, 5);
                Map<Character, Integer> w = Map.of('y', 0xE8C04C, 'o', 0xB98A2E, 'g', 0x5E8A3A), f = Map.of('r', 0xE8685A, 'w', 0xFFE9A0, 'g', 0x5FA048), t = Map.of('g', 0x4F7F3C, 'h', 0x3E6A34), l = Map.of('l', 0x4E8A40, 'L', 0x66A850, 'd', 0x386A34, 'b', 0x6A4A30, 'B', 0x523824);
                for (int i = 0; i < 9; i++) for (int j = 0; j < 3; j++) sprig(-1.9 + i * .48 + r.nextDouble() * .1, -1.4 - j * .5, .62, WHEAT, w, .15);
                for (int i = 0; i < 70; i++) sprig(-1.4 + r.nextDouble() * 2.8, -1.0 + r.nextDouble() * 2.3, .10 + r.nextDouble() * .09, TUFT, t, .05);
                for (int i = 0; i < 7; i++) sprig((i % 2 == 0 ? -1 : 1) * (.42 + r.nextDouble() * .5), -.4 + r.nextDouble() * 1.3, .24, FLOWER, f, .2);
                sprig(-.98, -.9, 1.15, SPROUT, l, .05);
                if (part == 0) garb(3, null, -.08, 0, 16, .3, .4F, 300, true);
                warmling(1, 1, .80, -.35, -24, 30, 0);
            }
        }
        inHand = null; armLift = .32;
        return end();
    }

    static BufferedImage pieceShot(boolean light, char slot) throws Exception {
        double y = slot == 'h' ? (light ? 1.80 : 1.72) : slot == 'c' ? 1.10 : slot == 'l' ? .52 : .19, fov = slot == 'h' ? (light ? 7.8 : 7.4) : slot == 'c' ? 9.6 : slot == 'l' ? 7.6 : 6.2;
        double side = slot == 'f' ? 2.6 : slot == 'h' ? 3 : 1.4;
        begin(512, 512, new double[]{side, y + (slot == 'f' ? 2.4 : 1), 8.2}, new double[]{0, y, 0}, fov, 0);
        ambient = light ? .95F : 1.9F; lamp = new double[]{-1.2, y + .6, 1.4, .3};
        ModelPart m = armor(light, "" + slot, 0);
        if (slot == 'c') { m.getChild("right_arm").zRot = .22F; m.getChild("left_arm").zRot = -.22F; m.getChild("right_arm").xRot = m.getChild("left_arm").xRot = 0; }
        if (slot == 'l') { m.getChild("right_leg").zRot = .2F; m.getChild("left_leg").zRot = -.2F; for (String n : new String[]{"tabard_l", "tabard_b_l", "front_end_l", "front2_end_l"}) if (m.getChild("body").children.containsKey(n)) m.getChild("body").getChild(n).visible = false; }
        if (slot == 'f') { m.getChild("right_leg").x -= 2.4F; m.getChild("left_leg").x += 2.4F; m.getChild("left_leg").z -= 1.5F; }
        entity(m, light ? "dawn_armor" : "dusk_armor", 128, 128, 0, 0, 0, 0, .9375, false);
        return cut(end());
    }

    /** A weapon on nothing, laid across the slot. */
    static BufferedImage weaponIcon(String model, double fov, double mid) throws Exception {
        begin(512, 512, new double[]{0, 0, 14}, new double[3], fov, 0);
        ambient = model.contains("glaive") ? 1.0F : 1.35F;
        block(model, mul(turn(2, -45), mul(turn(1, 14), move(0, -mid / 16, 0))));
        return cut(end());
    }

    static BufferedImage weaponShot(String model, double yaw, double mid, double size, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 0, 9}, new double[3], size, 0x14121C);
        ambient = 1.0F; lamp = new double[]{1, 1, 2, .3};
        block(model, mul(turn(1, yaw), move(0, -mid / 16, 0)));
        return end();
    }

    /** The Star of crossroads: four glass rays in the colours of the paths, held by a brass ring round a live ember. */
    static void star(CoreShape.Sink o, boolean light) {
        int[] glass = {0xF2B23C, 0x9A55E0, 0x45C4DA, 0x74D062};      // the paths of the tree clockwise from the top left
        double[] turn = {135, 45, -45, -135};
        for (int i = 0; i < 4; i++) {
            spike(o, turn[i], .20, .98, .185, .16, glass[i], .45F);
            spike(o, turn[i] + 45, .20, .52, .10, .10, 0xB98238, 0);
        }
        int n = 28;
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n, b = (i + 1) * 2 * Math.PI / n;
            float[][] p = new float[8][];
            for (int k = 0; k < 8; k++) { double t = k % 2 == 0 ? a : b, r = k % 4 < 2 ? .27 : .40, z = k < 4 ? .19 : -.19; p[k] = new float[]{(float) (Math.cos(t) * r), (float) (Math.sin(t) * r), (float) z}; }
            int c = i % 7 == 0 ? 0xF0C878 : 0xB98238;
            q(o, p[0], p[1], p[3], p[2], 0, 0, 1, c, 0); q(o, p[2], p[3], p[7], p[6], (float) Math.cos(a), (float) Math.sin(a), 0, 0x8A5A28, 0); q(o, p[0], p[1], p[5], p[4], (float) -Math.cos(a), (float) -Math.sin(a), 0, 0x5E3A1C, 0);
        }
        int m = 10;
        for (int j = 0; j < m; j++) for (int i = 0; i < n; i++) {
            float[][] p = new float[4][];
            for (int k = 0; k < 4; k++) { double t = (i + (k == 1 || k == 2 ? 1 : 0)) * 2 * Math.PI / n, u = (j + (k > 1 ? 1 : 0)) * Math.PI / 2 / m; p[k] = new float[]{(float) (Math.cos(t) * Math.cos(u) * .27), (float) (Math.sin(t) * Math.cos(u) * .27), (float) (Math.sin(u) * .24 + .03)}; }
            q(o, p[0], p[1], p[2], p[3], 0, 1, 0, CoreShape.mix(0xE8641E, 0xFFF6CE, (j + .5F) / m), 1);
        }
        if (light) for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12;
            o.light(new float[]{0, 0, .3F, (float) Math.cos(a) * .8F, (float) Math.sin(a) * .8F, .3F, (float) Math.cos(b) * .8F, (float) Math.sin(b) * .8F, .3F, 0, 0, .3F}, 0xFFB050, .4F, 0, 0, .4F);
        }
    }

    static void q(CoreShape.Sink o, float[] a, float[] b, float[] c, float[] d, float nx, float ny, float nz, int rgb, float glow) {
        o.solid(new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]}, nx, ny, nz, rgb, glow);
    }

    /** A cut ray: widest near the ring, four facets of different brightness. */
    static void spike(CoreShape.Sink o, double deg, double from, double to, double wide, double thick, int rgb, float glow) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a), mid = from + (to - from) * .42;
        java.util.function.BiFunction<Double, Double, float[]> at = (r, w) -> new float[]{(float) (c * r - s * w), (float) (s * r + c * w), 0};
        float[] in = at.apply(from, 0.0), tip = at.apply(to, 0.0), l = at.apply(mid, wide), r = at.apply(mid, -wide), ridge = at.apply(mid, 0.0);
        ridge[2] = (float) thick;
        // the facet that looks up is the bright one
        float up = (float) c;
        int hi = CoreShape.mix(rgb, 0xFFFFFF, .42F), lo = CoreShape.mix(rgb, 0x100818, .38F), one = up >= 0 ? hi : lo, two = up >= 0 ? lo : hi;
        q(o, l, tip, ridge, ridge, 0, 1, 0, one, glow); q(o, in, l, ridge, ridge, 0, 1, 0, CoreShape.mix(one, rgb, .5F), glow);
        q(o, r, tip, ridge, ridge, 0, 1, 0, two, glow); q(o, in, r, ridge, ridge, 0, 1, 0, CoreShape.mix(two, rgb, .5F), glow);
    }

    static double[] arr(JsonObject o, String k) { JsonArray a = o.getAsJsonArray(k); double[] d = new double[a.size()]; for (int i = 0; i < d.length; i++) d[i] = a.get(i).getAsDouble(); return d; }

    static void ground(String tex, double cx, double cz, int r) throws Exception {
        Tex t = new Tex(ImageIO.read(new File(ASSETS + "textures/block/" + tex + ".png")), 1, 1);
        for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) for (int q = 0; q < 16; q++) {
            double x = cx + i - .5 + q % 4 / 4.0, z = cz + j - .5 + q / 4 / 4.0, u = q % 4 / 4.0, v = q / 4 / 4.0;
            double[] l = shade(new double[]{0, 1, 0}, new double[]{x, 0, z});
            quad(new double[][]{{x, 0, z}, {x + .25, 0, z}, {x + .25, 0, z + .25}, {x, 0, z + .25}}, new double[][]{{u, v}, {u + .25, v}, {u + .25, v + .25}, {u, v + .25}}, t, l, 0);
        }
    }

    // ---------------------------------------------------------------- scenes
    static WhispererModel whisperer = new WhispererModel(WhispererModel.createBodyLayer().bakeRoot());
    static WeeperModel weeper = new WeeperModel(WeeperModel.createBodyLayer().bakeRoot());
    static EchoModel echo = new EchoModel(EchoModel.createBodyLayer().bakeRoot());

    static void whisperer(double x, double z, double yaw, float age, float walk) throws Exception {
        whisperer.setupAnim(new WhispererEntity(), age * .3F, walk, age, 0, 0);
        entity(whisperer.root(), "whisperer", 128, 64, x, 0, z, yaw, 1, true);
    }

    static void weeper(double x, double z, double yaw, float age, float walk, float hide, boolean guardian) throws Exception {
        WeeperEntity e = new WeeperEntity(); e.hide = hide; e.lunge = walk > 0.9F ? 1 : 0; e.guardian = guardian;
        weeper.prepareMobModel(e, 0, 0, 0);
        weeper.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(weeper.root(), "weeper", 128, 64, x, 0, z, yaw, guardian ? 1.25 : 1, false);
    }

    /** Act 1, tools/models/workers.py: 0 the Gardener, 1 the Scout, 2 the Porter. */
    static class Shade extends net.minecraft.world.entity.Entity implements ShadeWorker {
        float work, load;
        public float workAmount(float p) { return work; }
        public float loadAmount(float p) { return load; }
        int job, rest; float idle;
        public int jobKind() { return job; }
        public int idleKind() { return rest; }
        public float idleAmount(float p) { return idle; }
    }
    static final ModelPart[] SHADES = {com.snowikss.fadedworld.client.model.mesh.ShadeGardenerMesh.create().bakeRoot(), com.snowikss.fadedworld.client.model.mesh.ShadeScoutMesh.create().bakeRoot(), com.snowikss.fadedworld.client.model.mesh.ShadePorterMesh.create().bakeRoot()};
    static final List<net.minecraft.client.model.HierarchicalModel<Shade>> SHADE = List.of(new ShadeGardenerModel<>(SHADES[0]), new ShadeScoutModel<>(SHADES[1]), new ShadePorterModel<>(SHADES[2]));

    static void worker(int kind, double x, double z, double yaw, float age, float swing, float walk, float work, float load) throws Exception {
        Shade e = new Shade(); e.work = work; e.load = load;
        var m = SHADE.get(kind);
        m.prepareMobModel(e, swing, walk, 0);
        m.setupAnim(e, swing, walk, age, 0, 0);
        entity(SHADES[kind], new String[]{"shade_gardener", "shade_scout", "shade_porter"}[kind], kind == 2 ? 320 : 160, kind == 2 ? 176 : 128, x, 0, z, yaw, 1, false);
    }

    static final com.snowikss.fadedworld.client.model.ShadeNamelessModel<Shade> LITTLE = new com.snowikss.fadedworld.client.model.ShadeNamelessModel<>(com.snowikss.fadedworld.client.model.ShadeNamelessModel.createBodyLayer().bakeRoot());
    static double LITTLE_Y = 0;
    static int LITTLE_DYE = 0, LITTLE_JOB = 0, LITTLE_REST = 0; static float LITTLE_IDLE = 0;
    static void little(double x, double z, double yaw, float age, float swing, float walk, float work, float load, float look) throws Exception {
        Shade e = new Shade(); e.work = work; e.load = load; e.job = LITTLE_JOB; e.rest = LITTLE_REST; e.idle = LITTLE_IDLE; LITTLE.prepareMobModel(e, swing, walk, 0); LITTLE.setupAnim(e, swing, walk, age, look, 0); entity(LITTLE.root(), "shade_nameless" + new String[]{"", "_1", "_2"}[LITTLE_DYE], 256, 64, x, LITTLE_Y, z, yaw, 1, false);
    }
    static void worker(int kind, double x, double z, double yaw) throws Exception { worker(kind, x, z, yaw, 60, 0, 0, kind == 1 ? .001F : 0, 0); }

    static float ease(double v) { float k = (float) Math.max(0, Math.min(1, v)); return k * k * (3 - 2 * k); }

    /** One frame of the film, 30 a second: each of the three comes in from the right and sets to work. */
    static BufferedImage workerFilm(int kind, int f) throws Exception {
        float age = f * 20 / 30F;
        double go = new double[]{44, 34, 56}[kind], from = new double[]{-2.6, -3.4, -3.4}[kind], k = Math.min(1, age / go), x = from * (1 - k);
        float slow = ease((go - age) / 5), walk = new float[]{.4F, .9F, .45F}[kind] * slow, swing = Math.min(age, (float) go) * new float[]{.4F, .9F, .45F}[kind];
        double yaw = -90 + 48 * ease((age - go + 4) / 10), since = age - go;
        begin(960, 720, new double[]{0, 1.8, 7.2}, new double[]{0, 1.32, 0}, 29, 0x17121F);
        ambient = 1; lamp = new double[]{.6, 2.6, 4.2, .9};
        ground("gloom_grass_top", 0, 0, 7);
        if (kind == 0) {
            float work = ease((since - 6) / 14) * ease((92 - since) / 12);
            worker(0, x, 0, yaw, age, swing, walk, work, 0);
            double a = Math.toRadians(yaw), sx = -Math.sin(a) * 1.2 - .12, sz = Math.cos(a) * 1.2;
            ModelPart gift = com.snowikss.fadedworld.client.model.mesh.ShadeGardenerMesh.create().bakeRoot().getChild("torso").getChild("arm_l").getChild("fore_l").getChild("hand_l").getChild("gift");
            for (int i = 0; i < 4; i++) {
                float g = ease((since - 26 - i * 9) / 22);
                if (g < .05F) continue;
                gift.x = gift.z = 0; gift.y = 24; gift.xRot = (float) Math.PI; gift.yRot = i * 1.4F; gift.zRot = .12F * (i - 1.5F); gift.xScale = gift.yScale = gift.zScale = g;
                entity(new ModelPart(List.of(), Map.of("g", gift), net.minecraft.client.model.geom.PartPose.offset(0, 0, 0)), "shade_gardener", 160, 128, sx + (i - 1.5) * .3, 0, sz + (i % 2) * .28, 0, 1, false);
            }
            if (work > .9F) for (int i = 0; i < 16; i++) {
                double q = (age * .11 + i * .0625) % 1, px = sx + (i * 7 % 5 - 2) * .05 * (1 + q * 2), pz = sz - .18 + (i * 3 % 4) * .05 + q * .15, py = .86 * (1 - q * q);
                solid(move(px, py, pz), -.3, -.7, -.3, .3, .7, .3, 0xA88CD8);
            }
        } else if (kind == 1) {
            float sniff = ease((since - 4) / 8) * ease((44 - since) / 8), look = ease((since - 50) / 8);
            worker(1, x, .2, yaw, age, swing, walk, look, sniff);
        } else {
            float load = since < 10 ? 1 : ease((18 - since) / 8), work = ease((since - 22) / 8);
            worker(2, x, 0, yaw, age, swing, walk, work, load);
            double a = Math.toRadians(yaw);
            if (since > 14) {      // a crate, half done
                double[][] c = mul(move(-Math.sin(a) * 1.5 - .42, 0, Math.cos(a) * 1.5), turn(1, 20));
                for (int i = 0; i < 4; i++) solid(c, -7, .4 + i * 3.2, -7, 7, 3.4 + i * 3.2, 7, new int[]{0xB08A58, 0xA27C4C, 0xB8925E, 0xA88252}[i]);
                for (int i = 0; i < 4; i++) { double u = i % 2 * 12.4 - 7.4, v = i / 2 * 12.4 - 7.4; solid(c, u, 0, v, u + 2.4, 13.6, v + 2.4, 0x7C5A3A); }
                solid(c, -7.6, 13.2, -7.6, 7.6, 14.2, 7.6, 0xC09A64);
            }
        }
        return end();
    }

    // ---- act 1, tools/models/radiants.py: the creatures of the Light, posed here because nothing moves them yet
    static ModelPart part(ModelPart root, String name) {
        for (var e : root.children.entrySet()) {
            if (e.getKey().equals(name)) return e.getValue();
            ModelPart p = part(e.getValue(), name);
            if (p != null) return p;
        }
        return null;
    }

    /** pose: "arm_r -60 0 10; head 5 0 0", degrees added to the rest pose; "name + x y z" moves a part. */
    static void radiant(String name, String pose, double x, double y, double z, double yaw) throws Exception {
        String cls = "";
        for (String w : name.split("_")) cls += Character.toUpperCase(w.charAt(0)) + w.substring(1);
        var def = (net.minecraft.client.model.geom.builders.LayerDefinition) Class.forName("com.snowikss.fadedworld.client.model.mesh.Light" + cls + "Mesh").getMethod("create").invoke(null);
        ModelPart root = def.bakeRoot();
        for (String one : pose.split(";")) {
            String[] q = one.trim().split(" +");
            if (q.length < 4) continue;
            ModelPart p = Objects.requireNonNull(part(root, q[0]), q[0]);
            boolean move = q[1].equals("+");
            float a = Float.parseFloat(q[move ? 2 : 1]), b = Float.parseFloat(q[move ? 3 : 2]), c = Float.parseFloat(q[move ? 4 : 3]), d = (float) Math.PI / 180;
            if (move) { p.x += a; p.y += b; p.z += c; } else { p.xRot += a * d; p.yRot += b * d; p.zRot += c * d; }
        }
        BufferedImage t = ImageIO.read(new File(ASSETS + "textures/entity/light_" + name + ".png"));
        entity(root, "light_" + name, t.getWidth() / 2, t.getHeight() / 2, x, y, z, yaw, 1, false);
    }

    /** A flat ring of light on the ground, for the blow of the bell. */
    static void wave(double x, double y, double z, double r0, double r1, double a0, int rgb) {
        for (int i = 0; i < 64; i++) {
            double a = i * Math.PI / 32, b = (i + 1) * Math.PI / 32;
            quad(new double[][]{{x + Math.sin(a) * r0, y, z + Math.cos(a) * r0}, {x + Math.sin(b) * r0, y, z + Math.cos(b) * r0}, {x + Math.sin(b) * r1, y, z + Math.cos(b) * r1}, {x + Math.sin(a) * r1, y, z + Math.cos(a) * r1}},
                new double[][]{{0, 0}, {0, 0}, {a0, 0}, {a0, 0}}, (u, v) -> (int) (Math.max(0, Math.min(1, u)) * 255) << 24 | rgb, new double[]{1, 1, 1}, 2);
        }
    }

    static final String[] FIGHT = {
        "torso 20 0 0; head -14 0 0; arm_r -44 0 4; fore_r -8 0 0; hand_r -104 0 0; lamp 62 0 0; arm_l 26 0 -14; leg_r -26 0 0; shin_r 18 0 0; leg_l 22 0 0",
        "body -24 0 0; body + 0 -9 0; chest -6 0 0; neck 26 0 0; skull 44 0 0; jaw 26 0 0; arm_r -62 0 14; fore_r -24 0 0; hand_r 22 0 0; arm_l -78 0 -14; fore_l -14 0 0; hand_l 22 0 0; leg_r 52 0 0; shin_r -40 0 0; leg_l 40 0 0; shin_l -34 0 0; tail 24 0 0",
        "chest -8 0 0; head -16 0 0; arm_r 10 0 4; fore_r 0 0 66; mallet_r 10 0 0; arm_l 14 0 -4; fore_l 12 0 -62; body 0 0 3",
        "torso 20 0 0; head -18 0 0; arm_l -40 0 6; fore_l 8 0 0; hand_l 14 0 0; arm_r 42 0 8; fore_r -40 0 0; leg_r 30 0 0; shin_r 10 0 0; leg_l -36 0 0; shin_l 24 0 0; hips 6 0 0"};
    static final String[] RADIANT = {"lamplighter", "hound", "bellringer", "knight"};

    static class Being extends net.minecraft.world.entity.Entity implements LightBeing {
        float strike, alert;
        public float strikeAmount(float p) { return strike; }
        public float alertAmount(float p) { return alert; }
    }
    static final String[] BEINGS = {"lamplighter", "hound", "bellringer", "knight", "moth_deer", "lamp_cat"};

    static void being(int kind, double x, double y, double z, double yaw, float age, float swing, float walk, float strike, float alert) throws Exception {
        ModelPart[] r = {null};
        LightBeingModel<Being> m = switch (kind) {
            case 0 -> new LightLamplighterModel<>(LightLamplighterModel.createBodyLayer().bakeRoot());
            case 1 -> new LightHoundModel<>(LightHoundModel.createBodyLayer().bakeRoot());
            case 2 -> new LightBellringerModel<>(LightBellringerModel.createBodyLayer().bakeRoot());
            case 3 -> new LightKnightModel<>(LightKnightModel.createBodyLayer().bakeRoot());
            case 4 -> new LightMothDeerModel<>(LightMothDeerModel.createBodyLayer().bakeRoot());
            default -> new LightLampCatModel<>(LightLampCatModel.createBodyLayer().bakeRoot());
        };
        Being e = new Being(); e.strike = strike; e.alert = alert;
        m.prepareMobModel(e, swing, walk, 0);
        m.setupAnim(e, swing, walk, age, 0, 0);
        BufferedImage t = ImageIO.read(new File(ASSETS + "textures/entity/light_" + BEINGS[kind] + ".png"));
        entity(m.root(), "light_" + BEINGS[kind], t.getWidth() / 2, t.getHeight() / 2, x, y, z, yaw, 1, false);
    }

    /** A shadow that gets it: pressed flat by flat (0..1), its hat thrown up by hat pixels. */
    static void victim(int kind, double x, double y, double z, double yaw, float age, float flat, float hat, float look) throws Exception {
        Shade e = new Shade(); e.work = look;
        var m = SHADE.get(kind);
        m.prepareMobModel(e, 0, 0, 0);
        m.setupAnim(e, 0, 0, age, 0, 0);
        ModelPart r = SHADES[kind];
        r.yScale = 1 - .62F * flat; r.xScale = r.zScale = 1 + .22F * flat; r.y = 24 * .62F * flat;
        if (hat > 0) { ModelPart h = part(r, "hat"); h.y -= hat; h.zRot += hat * .09F; }
        entity(r, new String[]{"shade_gardener", "shade_scout", "shade_porter"}[kind], kind == 2 ? 320 : 160, kind == 2 ? 176 : 128, x, y, z, yaw, 1, false);
    }

    static class Beast extends Being implements NightBeast { float air; public float airAmount(float p) { return air; } }

    /** A beast of the night side; burnt: its second picture. */
    static void beast(NightBeastModel.Kind kind, boolean burnt, double x, double y, double z, double yaw, float age, float swing, float walk, float strike, float alert, float air) throws Exception {
        var m = new NightBeastModel<Beast>(kind.layer().bakeRoot(), kind);
        Beast e = new Beast(); e.strike = strike; e.alert = alert; e.air = air;
        m.prepareMobModel(e, swing, walk, 0);
        m.setupAnim(e, swing, walk, age, 0, 0);
        String name = kind.texture + (burnt ? "_burnt" : "");
        BufferedImage t = ImageIO.read(new File(ASSETS + "textures/entity/" + name + ".png"));
        entity(m.root(), name, t.getWidth() / 2, t.getHeight() / 2, x, y, z, yaw, 1, false);
    }

    /** One beast: rest from three sides, burnt, then walking, threatening, striking. */
    static BufferedImage beastSheet(String which) throws Exception {
        var kind = NightBeastModel.Kind.valueOf(which.toUpperCase());
        double size = new double[]{2.6, 2.3, 1.2, 1.9, .8}[kind.ordinal()];
        BufferedImage[] all = new BufferedImage[12];
        for (int i = 0; i < 12; i++) {
            begin(460, 420, new double[]{0, size * .75, size * 2.9}, new double[]{0, size * .40, 0}, 27, 0x17131F);
            ambient = .95F; lamp = new double[]{1.5, 2.6, 2.6, .3};
            ground("gloom_grass_top", 0, 0, 3);
            double yaw = new double[]{0, -50, -90, 150, -40, -90, -90, -90, -60, -90, -90, -90}[i];
            float strike = i >= 9 ? new float[]{.34F, .50F, .56F}[i - 9] : 0;
            beast(kind, i == 4 || i == 8, 0, 0, 0, yaw, 20 + i * 3, i >= 5 && i < 8 ? i * 1.7F : 0, i == 7 ? 1 : i == 5 || i == 6 ? .4F : 0, strike, i == 8 ? 1 : 0, kind.ordinal() % 3 == 1 && i == 7 ? 1 : 0);
            all[i] = end();
        }
        return rows(row(Arrays.copyOfRange(all, 0, 4)), row(Arrays.copyOfRange(all, 4, 8)), row(Arrays.copyOfRange(all, 8, 12)));
    }

    /** The beasts of the night side at home, 25 frames a second: 0..150 by the pool, 150..300 the fox and the round birds. */
    static BufferedImage beastFilm(int f) throws Exception {
        plan(); HOME.removeIf(t -> Math.hypot(t.x + 5, t.z - 21) < 5.5 || t.x > -7 && t.x < 8 && t.z > 20 && t.z < 34 && !t.n.equals("lamp"));
        float age = f * .8F; boolean two = f >= 150; double k = two ? (f - 150) / 150.0 : f / 150.0;
        if (two) begin(1280, 720, new double[]{1.5 - .5 * k, .95 + .1 * k, 29.3}, new double[]{-.1, .62 + .45 * ease((f - 236) / 30.0), 25}, 34, 0);
        else begin(1280, 720, new double[]{1.6 - 1.0 * k, 1.55, 30.6}, new double[]{-.2 - .3 * k, 1.0, 23.5}, 38, 0);
        night(new double[]{-3, 2.6, 25.5, .9}); homeWorld(200, 3, age, true, 32); dusk("pool2", -5, 0, 20.6, -14, 1, 1, age);
        var S = NightBeastModel.Kind.SNAIL; double go = Math.max(0, age * .022); beast(S, false, 4.0 - go, 0, 21.9, 84, age, (float) go * 4, .25F, 0, 0, 0);
        shine(4.0 - go, 1.3, 21.9, 1.0, 0x88B8FF, .25);
        double w = ease((f - 30) / 60.0); beast(NightBeastModel.Kind.HERON, false, -3.5 + 1.3 * w, 0, 23.0 + .5 * w, -68, age, (float) (w * 1.39 * 4), (float) (.35 * ease((f - 28) / 8.0) * (1 - ease((f - 86) / 8.0))), 0, 0, 0);
        if (!two) {
            double h = Math.max(0, (f - 20) / 18.0), at = Math.floor(h) + ease(Math.min(1, Math.max(0, (h % 1 - .2) / .58))); boolean on = f > 20 && f < 20 + 18 * 4; if (!on) at = f <= 20 ? 0 : 4;
            beast(NightBeastModel.Kind.TOAD, false, 2.7 - at * .62, 0, 25.4 + at * .28, 65 - 40 * ease((f - 92) / 10.0), age, (float) (5.2 * (h % 1)), on ? .6F : 0, 0, 0, 0);
        } else beast(NightBeastModel.Kind.TOAD, false, .22, 0, 23.2, 25, age, 0, 0, 0, 0, 0);
        if (two) {
            int q = f - 150; double in = Math.min(1, q / 52.0); float creep = (float) (1 - ease((q - 46) / 8.0)), s = q < 70 || q > 102 ? 0 : (q - 70) / 32F;
            double leap = ease((q - 82) / 9.0), x = -3.4 + 2.1 * in + 1.0 * leap;
            beast(NightBeastModel.Kind.FOX, false, x, 0, 25.9, -84, age + 30, (float) ((x + 3.4) * 4), .3F * creep, s, (float) (.8 * ease((q - 20) / 14.0) * (1 - ease((q - 62) / 8.0))), 0);
        }
        for (int i = 0; i < 7; i++) {
            double a = rnd(i, 1, 77) * 6.28, x = .25 + .62 * (i % 3) + (i / 3 % 2) * .3 + .1 * rnd(i, 2, 77), z = 25.0 + .62 * (i / 3) + .2 * rnd(i, 3, 77), fly = two ? Math.max(0, (f - 150 - 78 - 1.5 * i) / 25.0) : 0, yaw = Math.toDegrees(a) * 1.7; if (!two) break;
            float air = (float) ease(fly * 5); double d = Math.toRadians(-110 + 32 * i), away = fly * 1.5 + fly * fly * .4; if (fly > 0) yaw = Math.toDegrees(Math.atan2(-Math.cos(d), 1)) + 0;
            beast(NightBeastModel.Kind.PUFF, false, x + away * Math.cos(d), fly * 1.25 + .1 * Math.sin(fly * 6 + i) * air, z + .5 * away * Math.sin(d), yaw, age + i * 37, 0, 0, 0, 0, air);
        }
        for (int i = 0; i < 10; i++) shine(7 * (rnd(i, 1, 88) - .5) + .3 * Math.sin(age * .03 + i), .4 + 1.8 * rnd(i, 2, 88), 23 + 3 * rnd(i, 3, 88), .025, 0xC8E8FF, 1);
        return end();
    }

    /** The nameless shades at their jobs: the camera goes along them. 25 frames a second, 0..275. */
    static BufferedImage jobsFilm(int f) throws Exception {
        plan(); HOME.removeIf(t -> Math.hypot(t.x + 5, t.z - 21) < 5.5 || t.x > -8 && t.x < 9 && t.z > 19.5 && t.z < 34 && !t.n.equals("lamp"));
        float age = f * .8F; double k = ease((f - 12) / 250.0), cx = -4.3 + 8.4 * k;
        begin(1280, 720, new double[]{cx + .3, 1.15, 28.0}, new double[]{cx, .55, 24}, 33, 0); night(new double[]{cx - 1, 2.6, 26, .9}); homeWorld(200, 3, age, true, 32);
        dusk("pool2", -7.4, 0, 20.4, -14, 1, 1, age); dusk("menhir", -3.1, 0, 22.9, 20, .8, 1, age); dusk("blooms", -.9, 0, 23.5, 0, 1, 1, age); dusk("lamp", 3.0, 0, 21.8, 0, 1, 1, age); dusk("piece", -4.95, 0, 25.3, 10, 1, 1, age);
        for (int i = 0; i < 3; i++) prop(1.3 + .32 * i, 0, 23.9, 1.55 + .32 * i, .62 + .12 * (i % 2), 24.15, 0x5A4A78, 0, 3); prop(1.15, .30, 24.15, 2.3, .42, 24.22, 0x7A68A0, 0, 3);
        job(1, 0, 1, -4.6, 24.6, 35, age, 1); job(2, 2, 1, -2.25, 23.75, 72, age, 1); job(3, 0, 1, -.1, 24.3, 82, age + 20, 1); job(4, 1, 1, 1.05, 24.55, -58, age, 1); job(5, 2, 1, 3.2, 23.9, 30, age, 1); job(6, 0, 1, 4.9, 24.3, 22, age + 62 - 190 + 130, 1);
        LITTLE_IDLE = 1; LITTLE_REST = 1; LITTLE_DYE = 1; little(-1.55, 25.4, 22, age, 0, 0, 0, 0, 0); LITTLE_REST = 2; LITTLE_DYE = 2; little(2.35, 25.5, -12, age, 0, 0, 0, 0, 0); LITTLE_IDLE = LITTLE_REST = LITTLE_DYE = 0;
        for (int i = 0; i < 12; i++) shine(11 * (rnd(i, 1, 88) - .5) + .3 * Math.sin(age * .03 + i), .4 + 1.8 * rnd(i, 2, 88), 23 + 3 * rnd(i, 3, 88), .025, 0xC8E8FF, 1);
        return end();
    }
    static void job(int j, int dye, float work, double x, double z, double yaw, float age, float scale) throws Exception { LITTLE_JOB = j; LITTLE_DYE = dye; little(x, z, yaw, age, 0, 0, work, 0, 0); LITTLE_JOB = LITTLE_DYE = 0; }

    /** One frame, 25 a second. */
    static BufferedImage beingFilm(int kind, int f) throws Exception {
        float age = f * 20 / 25F;
        double go = new double[]{46, 30, 54, 50, 40, 46}[kind], from = new double[]{-3.6, -5, -3.4, -3.8, -3.2, -2.2}[kind], stop = new double[]{-1.1, -1.9, -.5, -1.0, -.3, 0}[kind];
        double k = Math.min(1, age / go), x = from + (stop - from) * k, since = age - go;
        float slow = ease((go - age) / 4), full = new float[]{.45F, 1, .3F, .4F, .45F, .2F}[kind], walk = full * slow, swing = Math.min(age, (float) go) * full;
        begin(960, 720, new double[]{0, 1.8, 7.6}, new double[]{kind == 1 ? .2 : 0, new double[]{1.72, 1.45, 1.35, 1.35, 1.1, 1.1}[kind], 0}, new double[]{37, 35, 31, 32, 31, 22}[kind], 0x100D15);
        ambient = 1; lamp = new double[]{.3, 2.8, 4.4, .9};
        ground("gloom_grass_top", 0, 0, 8);
        double yaw = -90 + 32 * ease((since + 4) / 8);
        float period = new float[]{34, 36, 40, 40, 1, 1}[kind], at = (float) since - 10, s = kind < 4 && at > 0 && at < period * 2 ? (at % period) / (period - 6) : 0;
        if (s >= 1) s = 0;
        int blow = (int) (at / period);
        float sinceHit = at - blow * period - .53F * (period - 6);
        boolean struck = at > 0 && blow < 2 && sinceHit > 0;
        switch (kind) {
            case 0 -> {
                being(0, x, 0, 0, yaw - 12, age, swing, walk, s, 0);
                float flat = struck ? 1 - ease(sinceHit / 11) : 0;
                if (struck && sinceHit > 3) flat += .22F * (float) (Math.sin(sinceHit * .9) * Math.exp(-sinceHit * .12));
                victim(1, 1.35, 0, .45, 62, age, Math.max(-.2F, flat), 0, 0);
            }
            case 1 -> {
                float track = ease((since - 0) / 5) * ease((16 - since) / 5);
                float fly = s > .45F ? ease((s - .45) / .3) : 0;
                double hop = s > .45F && s < .95F ? Math.sin((s - .45) / .5 * Math.PI) : 0;
                double ahead = at < 0 ? 0 : Math.min(blow, 1) * 1.5 + (blow < 2 ? fly * 1.5 : 1.5);
                being(1, x + ahead, hop * .55, ahead * .1, -74, age, swing, walk, s, track);
            }
            case 2 -> {
                being(2, x, 0, 0, yaw + 44, age, swing, walk, s, 0);
                if (struck) for (int i = 0; i < 3; i++) { double q = sinceHit * .17 - i * .35; if (q > 0 && q < 3.4) wave(x, .03 + i * .01, 0, .6 + q, .9 + q * 1.06, .8 * (1 - q / 3.4), 0xFFC060); }
                float up = struck && sinceHit > 6 && sinceHit < 22 ? (float) Math.sin((sinceHit - 6) / 16 * Math.PI) : 0;
                victim(0, 2.0, up * .22, -.3, 48, age, 0, up * 15, 0);
            }
            case 3 -> {
                being(3, x, 0, 0, yaw - 8, age, swing, walk, s, ease(since / 6) * ease((8 - at) / 6));
                double slide = (blow >= 1 && at > 0 ? .6 : 0) + (struck ? ease(sinceHit / 9) * .6 : blow >= 2 ? .6 : 0);
                float tip = struck ? (float) (Math.sin(sinceHit * .5) * Math.exp(-sinceHit * .14)) : 0;
                victim(2, .95 + slide, Math.max(0, tip) * .14, .1, 58, age, tip * .12F, 0, 0);
            }
            case 4 -> {
                float scare = ease((since - 46) / 3);
                being(4, x, scare * .12 * Math.max(0, Math.sin((since - 46) * .5) * Math.exp(-(since - 46) * .1)), 0, -90 + 62 * ease((since + 4) / 10), since < 0 ? age : (float) (since * 1.0 + 10), swing, walk, 0, scare);
            }
            default -> being(5, x, 0, .6, -90 + 66 * ease((since + 2) / 10), age, swing, walk, 0, ease((since - 34) / 10));
        }
        return end();
    }

    // ---- act 1, tools/models/darkness.py: a quiet picture, the Darkness washing her hair by a waterfall
    static final String STILL = "tools/preview/still/";
    static BufferedImage blockTex(String n) throws Exception { return ImageIO.read(new File(ASSETS + "textures/block/" + n + ".png")); }

    static double rnd(int x, int y, int s) { int h = x * 374761393 + y * 668265263 + s * 1274126177; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535.0; }
    static double soft(double x, double y, int s) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y); double a = x - i, b = y - j; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b);
        return (rnd(i, j, s) * (1 - a) + rnd(i + 1, j, s) * a) * (1 - b) + (rnd(i, j + 1, s) * (1 - a) + rnd(i + 1, j + 1, s) * a) * b;
    }

    /** A box of rock in world blocks, the texture laid by the world; far rock sinks into the night. */
    static void rock(BufferedImage side, BufferedImage top, double x0, double y0, double z0, double x1, double y1, double z1) {
        Shader s = (u, v) -> side.getRGB(Math.floorMod((int) Math.floor(u * 16), 16), Math.floorMod((int) Math.floor(v * 16), 16)), t = (u, v) -> top.getRGB(Math.floorMod((int) Math.floor(u * 16), 16), Math.floorMod((int) Math.floor(v * 16), 16));
        double q = .5;
        for (double a = x0; a < x1 - 1e-6; a += q) for (double b = y0; b < y1 - 1e-6; b += q) {
            double a1 = Math.min(x1, a + q), b1 = Math.min(y1, b + q);
            quad(new double[][]{{a, b1, z1}, {a1, b1, z1}, {a1, b, z1}, {a, b, z1}}, new double[][]{{a, -b1}, {a1, -b1}, {a1, -b}, {a, -b}}, s, dim(new double[]{0, 0, 1}, a, b, z1), 0);
        }
        for (double a = z0; a < z1 - 1e-6; a += q) for (double b = y0; b < y1 - 1e-6; b += q) for (double x : new double[]{x0, x1}) {
            double a1 = Math.min(z1, a + q), b1 = Math.min(y1, b + q);
            quad(new double[][]{{x, b1, a}, {x, b1, a1}, {x, b, a1}, {x, b, a}}, new double[][]{{a, -b1}, {a1, -b1}, {a1, -b}, {a, -b}}, s, dim(new double[]{x == x0 ? -1 : 1, 0, 0}, x, b, a), 0);
        }
        for (double a = x0; a < x1 - 1e-6; a += q) for (double b = z0; b < z1 - 1e-6; b += q) {
            double a1 = Math.min(x1, a + q), b1 = Math.min(z1, b + q);
            quad(new double[][]{{a, y1, b}, {a1, y1, b}, {a1, y1, b1}, {a, y1, b1}}, new double[][]{{a, b}, {a1, b}, {a1, b1}, {a, b1}}, t, dim(new double[]{0, 1, 0}, a, y1, b), 0);
        }
    }
    static double[] dim(double[] n, double x, double y, double z) {
        double[] l = shade(n, new double[]{x, y, z}); double k = Math.max(.42, Math.min(1, 1 + (z + .5) * .14)) + 1.1 * Math.exp(-Math.hypot(Math.hypot(x + 2.5, z + 3.2), (y - 1.2) * .5) * .75);
        return new double[]{l[0] * k * .92, l[1] * k * .97, l[2] * k * 1.22};
    }

    static void stillWoman(double x, double y, double z, double yaw, double mirror) throws Exception {
        ModelPart root = com.snowikss.fadedworld.client.model.mesh.DarknessWaterMesh.create().bakeRoot();
        ModelPart face = part(root, "face"); face.xScale = face.yScale = face.zScale = .5F;
        double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a), k = 1 / 16.0;
        List<Face> f = new ArrayList<>();
        collect(root, mul(new double[][]{{c, 0, s, x}, {0, 1, 0, y}, {-s, 0, c, z}}, new double[][]{{-k, 0, 0, 0}, {0, -k, 0, 1.5}, {0, 0, k, 0}}), f);
        Tex t = new Tex(ImageIO.read(new File(STILL + "darkness_water.png")), 256, 256), e = new Tex(ImageIO.read(new File(STILL + "darkness_water_eyes.png")), 256, 256);
        for (int pass = 0; pass < 2; pass++) for (Face q : f) {
            double[][] p = q.p;
            if (mirror > -1e8) { p = new double[4][]; for (int i = 0; i < 4; i++) p[i] = new double[]{q.p[i][0], 2 * mirror - q.p[i][1], q.p[i][2]}; if (Math.max(Math.max(p[0][1], p[1][1]), Math.max(p[2][1], p[3][1])) > mirror) continue; }
            double[] l = shade(q.n, q.p[0]), cool = {l[0] * .97, l[1] * .97, l[2] * 1.05};
            quad(p, q.uv, pass == 0 ? t : e, pass == 0 ? cool : new double[]{1, 1, 1}, pass * 2);
        }
    }

    static void flat(double x0, double z0, double x1, double z1, double y, Shader s, int mode) {
        quad(new double[][]{{x0, y, z0}, {x1, y, z0}, {x1, y, z1}, {x0, y, z1}}, new double[][]{{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}}, s, new double[]{1, 1, 1}, mode);
    }
    static int argb(double a, double r, double g, double b) { return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | (int) Math.max(0, Math.min(255, r)) << 16 | (int) Math.max(0, Math.min(255, g)) << 8 | (int) Math.max(0, Math.min(255, b)); }

    static BufferedImage waterfall(int w, int h, double[] from, double[] to, double fov) throws Exception {
        begin(w, h, from, to, fov, 0x0B0B16);
        ambient = .80F; lamp = new double[]{-.7, 2.7, 2.3, 1.15};
        double wy = .42;
        BufferedImage stone = blockTex("shaded_stone"), moss = blockTex("gloom_grass_top"), side = blockTex("gloom_grass_side");
        // the sky over the cliff
        for (int i = 0; i < 90; i++) { double x = -14 + 28 * rnd(i, 1, 5), y = 4 + 8 * rnd(i, 2, 5), r = .018 + .03 * rnd(i, 3, 5), b = 90 + 150 * rnd(i, 4, 5);
            quad(new double[][]{{x - r, y + r, -11}, {x + r, y + r, -11}, {x + r, y - r, -11}, {x - r, y - r, -11}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> argb(1, b * .85, b * .85, b), new double[]{1, 1, 1}, 0); }
        // cliff in steps, a gap for the fall at x -3.4 .. -1.4
        for (int i = -9; i < 9; i++) {
            boolean gap = i >= -4 && i < -1;
            double top = gap ? 4.5 : 5 + Math.floor(3 * rnd(i, 7, 3)) * .5 + Math.abs(i + 2.5) * .12, z = gap ? -4.4 : -3.9 + Math.floor(rnd(i, 8, 3) * 3) * .5;
            rock(stone, moss, i, -1, z - 2, i + 1, top, z);
            if (!gap && rnd(i, 9, 3) > .35) rock(stone, moss, i, -1, z, i + 1, 1 + Math.floor(rnd(i, 10, 3) * 5) * .5, z + .5);
        }
        rock(stone, moss, -6.5, -1, -3.2, -4.5, 1.1, -1.6); rock(stone, moss, -4.9, -1, -3.3, -4, .75, -2.2); rock(stone, moss, -1, -1, -3.4, .2, 1.3, -2.4);
        // her bank
        rock(stone, moss, -.2, -1, -2.6, 6, .88, .3); rock(stone, moss, 1.0, -1, .2, 6, .88, .9); rock(stone, moss, 2, -1, .9, 6, .8, 1.9); rock(stone, moss, 1.9, .8, -2.8, 5, 1.6, -1.2);
        rock(stone, moss, -2.0, -1, 1.7, -1.4, .56, 2.2); rock(stone, moss, -4.2, -1, .4, -3.3, .62, 1.2);
        // pale flowers of the quiet grove
        BufferedImage petal = blockTex("quiet_petal"), stem = blockTex("quiet_stem");
        double[][] fl = {{1.55, .88, -.5, .9}, {1.9, .88, .3, .7}, {2.5, .88, -.2, 1.15}, {2.1, .88, -1.0, 1.0}, {2.9, .88, .6, .8}, {1.3, .88, -1.6, .8}, {3.3, .88, -.7, 1.1}, {-5.3, 1.1, -2, .9}, {-4.8, 1.1, -2.6, .7}, {-.5, 1.3, -2.8, .8}, {2.7, 1.6, -2, .7}, {3.6, 1.6, -1.7, .9}};
        for (double[] p : fl) {
            double s = p[3] * .5;
            rock(stem, stem, p[0] - .02, p[1], p[2] - .02, p[0] + .02, p[1] + s, p[2] + .02);
            for (int i = 0; i < 4; i++) { double a = i * Math.PI / 2 + p[0]; double px = p[0] + Math.cos(a) * .09, pz = p[2] + Math.sin(a) * .09; rock(petal, petal, px - .045, p[1] + s - .02, pz - .045, px + .045, p[1] + s + .03 + .05 * (i % 2), pz + .045); }
            quad(new double[][]{{p[0] - .3, p[1] + s + .3, p[2] + .08}, {p[0] + .3, p[1] + s + .3, p[2] + .08}, {p[0] + .3, p[1] + s - .3, p[2] + .08}, {p[0] - .3, p[1] + s - .3, p[2] + .08}}, new double[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}, (u, v) -> argb(Math.pow(Math.max(0, 1 - Math.hypot(u, v)), 2) * .55, 170, 140, 230), new double[]{1, 1, 1}, 2);
        }
        double hx = .28, hy = .0, hz = .02, turn = YAW;
        stillWoman(hx, hy, hz, turn, wy);
        stillWoman(hx, hy, hz, turn, -1e9);
        // the fall: streaks in pixels, whiter at the edges of the steps
        for (int lay = 0; lay < 2; lay++) {
            int l = lay; double fz = -3.7 + lay * .18, fx = -4 + lay * .25, fw = 3 - lay * .5;
            quad(new double[][]{{fx, 4.65 - lay * .1, fz}, {fx + fw, 4.65 - lay * .1, fz}, {fx + fw, wy, fz + .25}, {fx, wy, fz + .25}}, new double[][]{{0, 0}, {fw, 0}, {fw, 4.2}, {0, 4.2}}, (u, v) -> {
                int x = (int) Math.floor(u * 16), y = (int) Math.floor(v * 16);
                double n = soft(x * .8, y * .07 + rnd(x, 0, 9) * 3, 11 + l) * .6 + soft(x * .33, y * .16, 21 + l) * .4, k = Math.pow(n, 1.8) * 1.5, foam = Math.max(0, v - 3.2) * .5;
                k = Math.min(1, k + foam * soft(x * .5, y * .5, 31));
                double edge = Math.min(1, Math.min(u, fw - u) * 4 + rnd(x, y / 6, 41) * .5);
                return argb((l == 0 ? .92 : .5 * n + foam * .4) * edge, 50 + 170 * k, 66 + 165 * k, 118 + 135 * k);
            }, new double[]{.92, .92, 1}, 1);
        }
        double bx = -2.5, bz = -3.2, ta = Math.toRadians(180 - turn), cx = hx - Math.cos(ta) * 8.6 / 16 - Math.sin(ta) * 9 / 16, cz = hz + Math.sin(ta) * 8.6 / 16 - Math.cos(ta) * 9 / 16;
        // the pool: quiet, darker near us, rings round the fall, her feet and the hair
        for (double x = -9; x < 6; x += .5) for (double z = -4; z < 5.5; z += .5) flat(x, z, x + .5, z + .5, wy, (u, v) -> {
            double a = Math.floor(u * 16) / 16, b = Math.floor(v * 16) / 16;
            double d = Math.hypot(a - bx, (b - bz) * 1.25), e = Math.hypot(a - cx, b - cz);
            double rip = Math.sin(d * 9 - soft(a * 2, b * 2, 51) * 3) * Math.exp(-d * .42), rip2 = Math.sin(e * 19) * Math.exp(-e * 1.5) * (e < .12 ? 0 : 1);
            double n = soft(a * 1.2, b * 5, 52) * .5 + soft(a * 3, b * 9, 53) * .5, glint = n > .74 ? .28 : 0;
            double k = .16 + .10 * n + glint * .7 + Math.max(0, rip) * .45 + Math.max(0, rip2) * .55 + Math.max(0, 1.25 - d) * .8;
            return argb(.60 + .3 * Math.min(1, Math.max(0, rip) + Math.max(0, 1.2 - d)) + .2 * Math.max(0, rip2), 22 + 190 * k, 30 + 195 * k, 62 + 200 * k);
        }, 1);
        // petals on the water, drops from the hair, mist over the fall
        for (int i = 0; i < 9; i++) { double x = -3 + 4 * rnd(i, 1, 61), z = .9 + 2.2 * rnd(i, 2, 61); if (x > .7 && z < 2) continue; flat(x, z, x + .11, z + .07, wy + .012, (u, v) -> 0xFFC8B4E6, 0); }
        for (int i = 0; i < 10; i++) {
            double x = cx - .12 + .26 * rnd(i, 1, 71), y = wy + .03 + .62 * rnd(i, 2, 71), z = cz + .1 * rnd(i, 3, 71) + .12, r = .007, g = .022;
            quad(new double[][]{{x - r, y + g, z}, {x + r, y + g, z}, {x + r, y - g, z}, {x - r, y - g, z}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> argb(.8, 190, 205, 245), new double[]{1, 1, 1}, 1);
        }
        for (int i = 0; i < 16; i++) {
            double x = -4.4 + 3.8 * rnd(i, 1, 81), y = wy + .1 + 1.1 * rnd(i, 2, 81) * rnd(i, 3, 81), z = -3 + 1.2 * rnd(i, 4, 81), r = .7 + .8 * rnd(i, 5, 81);
            quad(new double[][]{{x - r, y + r * .6, z}, {x + r, y + r * .6, z}, {x + r, y - r * .6, z}, {x - r, y - r * .6, z}}, new double[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}, (u, v) -> argb(Math.pow(Math.max(0, 1 - Math.hypot(u, v)), 2) * .22, 150, 165, 215), new double[]{1, 1, 1}, 2);
        }
        return end();
    }
    static double YAW = Double.parseDouble(System.getProperty("yaw", "34"));

    /** The Hound alone, 25 frames a second: it stalks, points, rakes (0..119); then it runs in and rakes again (120..189). */
    static BufferedImage houndFilm(int f) throws Exception {
        boolean second = f >= 120;
        float age = f * 20 / 25F, t = (second ? f - 120 : f) * 20 / 25F;
        double x, yaw; float swing, walk, strike = 0, alert = 0;
        if (!second) {
            float m = Math.min(t, 42), stop = ease((t - 38) / 5);
            x = -2.95 + .055 * m; swing = m * .22F; walk = .22F * (1 - stop);
            alert = ease((t - 42) / 5) * (1 - ease((t - 60) / 5));
            float q = (t - 62) / 28; if (q > 0 && q < 1) strike = q;
            x += .75 * ease((q - .41) / .14) + .45 * ease((q - .58) / .14);
            yaw = -66 + 14 * ease((t - 42) / 8);
        } else {
            float m = Math.min(t, 17);
            x = -6.0 + .29 * m; swing = m; walk = 1 - ease((t - 15) / 4);
            float q = (t - 15) / 26 + .2F; if (t > 15 && q < 1) strike = q;
            x += 1.3 * (1 - Math.pow(1 - Math.max(0, Math.min(1, (t - 17) / 14)), 2));
            yaw = -78 + 26 * ease((t - 20) / 8);
        }
        begin(960, 720, new double[]{0, 1.55, 6.4}, new double[]{0, 1.1, 0}, 31, 0x100D15);
        ambient = 1; lamp = new double[]{.3, 2.8, 4.4, .9};
        ground("gloom_grass_top", 0, 0, 8);
        being(1, x, 0, 0, yaw, age, swing, walk, strike, alert);
        return end();
    }

    // ---- act 1, tools/models/giant.py: the Light when it stands up
    static final double GIANT = 1.65;
    static void giant(String pose, double x, double y, double z, double yaw) throws Exception {
        ModelPart root = com.snowikss.fadedworld.client.model.mesh.LightGiantMesh.create().bakeRoot();
        for (String one : pose.split(";")) {
            String[] q = one.trim().split(" +"); if (q.length < 4) continue;
            ModelPart p = Objects.requireNonNull(part(root, q[0]), q[0]); boolean mv = q[1].equals("+"); int o = mv ? 2 : 1;
            float a = Float.parseFloat(q[o]), b = Float.parseFloat(q[o + 1]), c = Float.parseFloat(q[o + 2]), d = (float) Math.PI / 180;
            if (mv) { p.x += a; p.y += b; p.z += c; } else { p.xRot += a * d; p.yRot += b * d; p.zRot += c * d; }
        }
        entity(root, "light_giant", 512, 512, x, y, z, yaw, GIANT, false);
    }

    /** 0 from below, as on Alex's picture; 1 whole, with the three shadows at its feet; 2 turned about; 3 the head alone. */
    static BufferedImage giantShot(int kind, double yaw, String pose, int w, int h) throws Exception {
        switch (kind) {
            case 0 -> begin(w, h, new double[]{-.7, 4.2, 8}, new double[]{.1, 7.0, 0}, 47, 0x0A070A);
            case 1 -> begin(w, h, new double[]{0, 1.7, 18}, new double[]{0, 4.6, 0}, 33, 0x0C090C);
            default -> begin(w, h, new double[]{0, 4.2, 19}, new double[]{0, 4.8, 0}, 33, 0x141017);
        }
        ambient = kind > 1 ? .95F : .72F; lamp = new double[]{0, 6.4, 3, kind > 1 ? .5 : .8};
        ground("gloom_grass_top", 0, 0, 9);
        giant(pose, 0, 0, kind == 1 ? -2 : 0, yaw);
        if (kind == 1) { worker(0, -3.0, 1.6, 148); worker(1, .5, 3.0, 160); worker(2, 3.5, 1.4, 212); }
        return end();
    }

    static class GiantStub extends Being implements LightGiant {
        int move, lostR, lostL; float rise = 1, broken, phase;
        public int feathersLost(boolean right) { return right ? lostR : lostL; }
        public float phaseAmount(float p) { return phase; }
        public int move() { return move; }
        public float riseAmount(float p) { return rise; }
        public float brokenAmount(float p) { return broken; }
    }
    static LightGiantModel<GiantStub> giantModel;

    /** A bar of light between two points, seen from everywhere: two crossed sheets, white inside. */
    static void bar(double[] a, double[] b, double w, double glow, int rgb) { bar(a, b, w, glow, rgb, .04); }

    /** soft: how much of its length it takes to fade in and out. */
    static void bar(double[] a, double[] b, double w, double glow, int rgb, double soft) {
        double[] d = norm(sub(b, a)), s = norm(cross(d, sub(eye, a))), q = cross(d, s);
        for (double[] o : new double[][]{s, q}) for (int lay = 0; lay < 2; lay++) {
            double k = w * (lay == 0 ? 1 : .42), g = glow * (lay == 0 ? .8 : 1); int c = lay == 0 ? rgb : 0xFFF6DC;
            quad(new double[][]{{a[0] - o[0] * k, a[1] - o[1] * k, a[2] - o[2] * k}, {b[0] - o[0] * k, b[1] - o[1] * k, b[2] - o[2] * k}, {b[0] + o[0] * k, b[1] + o[1] * k, b[2] + o[2] * k}, {a[0] + o[0] * k, a[1] + o[1] * k, a[2] + o[2] * k}},
                new double[][]{{0, -1}, {1, -1}, {1, 1}, {0, 1}}, (u, v) -> (int) (255 * Math.max(0, Math.min(1, g * (1 - v * v) * Math.min(1, Math.min(u, 1 - u) / soft)))) << 24 | c & 0xFFFFFF, new double[]{1, 1, 1}, 2);
        }
    }

    /** How he lives. Ticks: his head from near 0-70, the heavy walk 70-226, with the hammer: two steps and a blow 226-330. */
    static BufferedImage giantFilm4(int f) throws Exception {
        if (giantModel == null) giantModel = new LightGiantModel<>(LightGiantModel.createBodyLayer().bakeRoot());
        float t = f * 20 / 25F; int part = t < 70 ? 0 : t < 226 ? 1 : 2;
        GiantStub e = new GiantStub(); e.phase = part == 2 ? 1 : 0;
        // slow to start, slow to stop; the way is counted in blocks
        float s = part == 1 ? t - 70 : t - 226, go = 0, walk = 0, pace = .098F;
        if (part > 0) { float end = part == 1 ? 999 : 44; for (float k = 0; k < Math.min(s, end + 14); k += .1F) go += .1F * pace * ease(k / 16 + .25F) * (1 - ease((k - end) / 14)); walk = part == 1 ? 1 : ease(s / 4 + .6F) * (1 - ease((s - end - 2) / 14)); }
        float limb = go * 4 + (part == 1 ? 0 : 5);
        double z0 = part == 1 ? -7.5 : -7.5, gz = part == 0 ? 0 : z0 + go, shake = 0, since = 99;
        float q = (s - 58) / 38;
        if (part == 2 && q > 0 && q < 1) { e.move = 3; e.strike = q; }
        if (part == 2 && q > .54F) { since = s - 58 - .54 * 38; shake = Math.exp(-since * .15) * .24; }
        double fall = limb / 8.3 - Math.floor(limb / 8.3);          // since the last footfall, in steps
        if (walk > 0) shake += walk * Math.exp(-fall * 7) * .055;
        double sx = Math.sin(t * 2.3) * shake, sy = Math.cos(t * 3.1) * shake;
        if (part == 0) begin(960, 720, new double[]{-3.6 + t * .016, 8.3, 7.4}, new double[]{-.35, 8.6, 0}, 44, 0x1B1622);
        else if (part == 1) begin(960, 720, new double[]{-10.2 + sx, 1.4 + sy, 8.0}, new double[]{-.6 + sx, 4.7 + sy, gz - .6}, 42, 0x1B1622);
        else begin(960, 720, new double[]{2.6 + sx, 2.0 + sy, 15.5}, new double[]{.2 + sx, 4.9 + sy, -1}, 42, 0x1B1622);
        ambient = .95F; lamp = new double[]{-3, 7, gz + 4, 1.0};
        ground("gloom_grass_top", 0, -2, 15);
        giantModel.prepareMobModel(e, limb, walk, 0);
        giantModel.setupAnim(e, limb, walk, t, 0, 0);
        entity(giantModel.root(), "light_giant", 512, 512, 0, 0, gz, part == 0 ? 6 : 0, GIANT, false);
        if (part > 0) for (int n = 0; n < 2; n++) {                 // every footfall presses a ring of dust and sparks out of the ground
            double step = Math.floor(limb / 8.3) - n, ago = (limb / 8.3 - step) * 21; if (step < (part == 1 ? 0 : 1) || ago > 22 || walk < .3 && ago < 3) continue;
            double x = (step % 2 == 0 ? -.82 : .82), z = z0 + (step * 8.3 - (part == 1 ? 0 : 5)) / 4 + 1.3, k = ago / 22;
            wave(x, .04, z, .5 + k * 1.3, .8 + k * 2.1, .75 * (1 - k) * (1 - k), 0xFFB858);
        }
        if (since < 99) hammerMark(0, gz + 4.3, since);
        if (part == 2) {
            double hop = since > 2 && since < 18 ? Math.sin((since - 2) / 16 * Math.PI) : fall < .35 ? walk * Math.sin(fall / .35 * Math.PI) * .10 : 0;
            victim(0, -4.2, hop * .8, 3.4, 156, t, 0, (float) (hop * 24), 0); victim(1, 3.0, hop, 4.6, 196, t, 0, 0, 0); victim(2, 5.0, hop * .5, 2.0, 214, t, 0, 0, 0);
        }
        return end();
    }

    /** Where the hammer has come down: rings, and the ground splits and burns for a while. */
    static void hammerMark(double ix, double iz, double since) {
        for (int i = 0; i < 3; i++) { double q = since * .36 - i * .7; if (q > 0 && q < 8) wave(ix, .04 + i * .01, iz, .5 + q, .9 + q * 1.06, .9 * (1 - q / 8), 0xFFC060); }
        for (int ray = 0; ray < 7; ray++) {
            double a = ray * .9 + .25, x = ix, z = iz, len = Math.min(1, since / 5), glow = Math.max(0, 1 - since / 46);
            for (int s = 0; s < 6 && s < len * 6; s++) {
                double b = a + (rnd(ray, s, 91) - .5) * 1.1, nx = x + Math.cos(b) * .55, nz = z + Math.sin(b) * .55, w = .11 * (1 - s / 6.5), px = -Math.sin(b) * w, pz = Math.cos(b) * w;
                quad(new double[][]{{x - px, .035, z - pz}, {nx - px, .035, nz - pz}, {nx + px, .035, nz + pz}, {x + px, .035, z + pz}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> argb(glow, 255, 176, 70), new double[]{1, 1, 1}, 2);
                x = nx; z = nz;
            }
        }
    }

    /** A great blade of light, standing on its point: four faces from white to gold, and a glow round it. */
    static void lightBlade(double[] tip, double[] dir, double len, double w, double glow) {
        double[] s = norm(cross(dir, new double[]{.3, .1, 1})), q = cross(dir, s);
        java.util.function.BiFunction<Double, Double, double[]> at = (k, r) -> new double[]{tip[0] - dir[0] * len * k, tip[1] - dir[1] * len * k, tip[2] - dir[2] * len * k};
        double[] mid = at.apply(.30, 0D), neck = at.apply(.80, 0D), top = at.apply(1D, 0D);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2, b = a + Math.PI / 2;
            double[] u = {(s[0] * Math.cos(a) + q[0] * Math.sin(a) * .45), (s[1] * Math.cos(a) + q[1] * Math.sin(a) * .45), (s[2] * Math.cos(a) + q[2] * Math.sin(a) * .45)}, v = {(s[0] * Math.cos(b) + q[0] * Math.sin(b) * .45), (s[1] * Math.cos(b) + q[1] * Math.sin(b) * .45), (s[2] * Math.cos(b) + q[2] * Math.sin(b) * .45)};
            double[][] ring = {mid, neck}; double[] r = {w, w * .42};
            double[][] e = new double[4][];
            for (int k = 0; k < 2; k++) { e[k * 2] = new double[]{ring[k][0] + u[0] * r[k], ring[k][1] + u[1] * r[k], ring[k][2] + u[2] * r[k]}; e[k * 2 + 1] = new double[]{ring[k][0] + v[0] * r[k], ring[k][1] + v[1] * r[k], ring[k][2] + v[2] * r[k]}; }
            double lit = i % 2 == 0 ? 1 : .86;
            java.util.function.DoubleFunction<Integer> col = k -> 0xFF000000 | (int) (255 * lit) << 16 | (int) ((246 - 76 * Math.abs(k)) * lit) << 8 | (int) ((206 - 140 * Math.abs(k)) * lit);
            double[][] uv = {{-1, 0}, {1, 0}, {1, 1}, {-1, 1}};
            quad(new double[][]{e[0], e[1], tip, tip}, uv, (x, y) -> col.apply(Math.floor(x * 4) / 4), new double[]{1, 1, 1}, 0);
            quad(new double[][]{e[0], e[1], e[3], e[2]}, uv, (x, y) -> col.apply(Math.floor(x * 4) / 4), new double[]{1, 1, 1}, 0);
            quad(new double[][]{e[2], e[3], top, top}, uv, (x, y) -> col.apply(.2), new double[]{1, 1, 1}, 0);
        }
        bar(new double[]{top[0] - dir[0] * 1.6, top[1] - dir[1] * 1.6, top[2] - dir[2] * 1.6}, new double[]{tip[0] + dir[0] * .8, tip[1] + dir[1] * .8, tip[2] + dir[2] * .8}, w * 2.3, .6 * glow, 0xFFA030, .5);
    }

    /** Something of his has hit the ground: a pillar of light, a burst, stones in the air, and a pit that glows for a while. */
    static void impact(double x, double z, double ago, double k, int seed) {
        double f = Math.max(0, 1 - ago / 11);
        if (k < 1) { if (f > 0) { double h = 3.4 + 2.2 * rnd(seed, 3, 5); bar(new double[]{x, -h * .7, z}, new double[]{x, h * (.5 + .5 * Math.min(1, ago / 4)), z}, 1.25 * f, .9 * f, 0xFF9A34, .5); bar(new double[]{x, -h * .5, z}, new double[]{x, h * .7, z}, .6 * f, f, 0xFFE8B0, .5); } }
        else if (f > 0) { bar(new double[]{x, -7 * k, z}, new double[]{x, 22 * k, z}, 2.0 * k * f, f, 0xFFB048, .5); bar(new double[]{x, -7 * k, z}, new double[]{x, 26 * k, z}, .8 * k * f, f, 0xFFF0C8, .5); }
        for (int i = 0; i < 2; i++) { double q = ago * .42 - i * .9; if (q > 0 && q < 6) wave(x, .05 + i * .01, z, (.3 + q * .9) * k, (.8 + q * 1.05) * k, 1 - q / 6, 0xFFD890); }
        if (ago < 13) for (int i = 0; i < 16; i++) {                 // the burst
            double a = i * 2.4 + seed, up = .35 + rnd(i, seed, 7) * 1.1, r = (.3 + ago * .26 * (.6 + rnd(i, seed, 8))) * k, n = (1.5 - ago * .09) * k, c = Math.cos(a), s = Math.sin(a), y = r * up;
            bar(new double[]{x + c * r, y, z + s * r}, new double[]{x + c * (r + n), y + n * up, z + s * (r + n)}, .26 * k, 1 - ago / 13, i % 3 == 0 ? 0xFFE8B0 : 0xFF9C34, .5);
        }
        if (ago < 26) for (int i = 0; i < 9; i++) {                  // stones
            double a = i * 2.4 + seed * 1.7, v = .16 + .20 * rnd(i, seed, 9), y = .2 + ago * (.34 + .26 * rnd(i, seed, 10)) * Math.sqrt(k) - .021 * ago * ago, px = x + Math.cos(a) * v * ago * k, pz = z + Math.sin(a) * v * ago * k, w = (.14 + .20 * rnd(i, seed, 11)) * k, t = ago * .4 + i;
            if (y < 0) continue;
            double[] ux = {Math.cos(t) * w, Math.sin(t) * w, 0}, uy = {-Math.sin(t) * w * .6, Math.cos(t) * w * .6, w * .8}, uz = norm(cross(ux, uy));
            for (int side = -1; side <= 1; side += 2) for (int ax = 0; ax < 3; ax++) {
                double[] n = ax == 0 ? ux : ax == 1 ? uy : new double[]{uz[0] * w, uz[1] * w, uz[2] * w}, p = ax == 0 ? uy : ux, q = ax == 2 ? uy : new double[]{uz[0] * w, uz[1] * w, uz[2] * w};
                double[][] c = new double[4][]; for (int j = 0; j < 4; j++) { int m = j == 1 || j == 2 ? 1 : -1, o = j > 1 ? 1 : -1; c[j] = new double[]{px + n[0] * side + p[0] * m + q[0] * o, y + n[1] * side + p[1] * m + q[1] * o, pz + n[2] * side + p[2] * m + q[2] * o}; }
                int tone = ax == 1 ? 0xFF4A3C4C : 0xFF2C2430; quad(c, new double[4][2], (u, h) -> tone, new double[]{1, 1, 1}, 0);
            }
        }
        double warm = Math.min(1, ago / 2) * Math.max(0, 1 - ago / 52), R = 2.1 * k;
        if (warm > 0) {
            flat(x - R, z - R, x + R, z + R, .035, (u, v) -> { double d = Math.hypot(u - x, v - z) / R, n = rnd((int) Math.floor(u * 8), (int) Math.floor(v * 8), seed); return argb(warm * Math.max(0, Math.min(1, (1 - d) * 1.7 - n * .55)), 255, (int) (110 + 130 * Math.max(0, 1 - d * 1.5)), (int) (30 + 130 * Math.max(0, 1 - d * 2))); }, 2);
            for (int ray = 0; ray < 7; ray++) { double a = ray * .9 + seed, px = x, pz = z; for (int j = 0; j < 6; j++) { double b = a + (rnd(ray, j, seed) - .5) * 1.1, nx = px + Math.cos(b) * .5 * k, nz = pz + Math.sin(b) * .5 * k, w = .12 * k * (1 - j / 6.5), ox = -Math.sin(b) * w, oz = Math.cos(b) * w; quad(new double[][]{{px - ox, .04, pz - oz}, {nx - ox, .04, nz - oz}, {nx + ox, .04, nz + oz}, {px + ox, .04, pz + oz}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> argb(warm, 255, 176, 70), new double[]{1, 1, 1}, 2); px = nx; pz = nz; } }
        }
    }

    /** The third phase. Ticks: the stone bursts 6-76 and he rises, feathers rain down 92-134, the ray 142-196, and our arrows 206-250. */
    static BufferedImage giantFilm3(int f) throws Exception {
        if (giantModel == null) giantModel = new LightGiantModel<>(LightGiantModel.createBodyLayer().bakeRoot());
        float t = f * 20 / 25F;
        GiantStub e = new GiantStub();
        float bare = Math.max(0, Math.min(1, (t - 6) / 70)), light = ease((bare - .3F) / .4F), up = ease((t - 30) / 48);
        e.phase = 1 + bare;
        float q1 = (t - 92) / 60, q2 = (t - 162) / 56;
        if (q1 > 0 && q1 < 1) { e.move = 5; e.strike = q1; } else if (q2 > 0 && q2 < 1) { e.move = 6; e.strike = q2; }
        double[][] shots = {{234, 6.6, 4.0, 0}, {244, -6.4, 4.4, 1}, {252, 4.6, 7.0, 0}};      // when it is let go, where on the wing it strikes, whose
        double hurt = 0;
        for (double[] h : shots) { double ago = t - h[0] - 5; if (ago > 0) { hurt += Math.exp(-ago * .16) * Math.sin(Math.min(1, ago / 3) * Math.PI / 2); if (h[1] > 0) e.lostL++; else e.lostR++; } }
        double gz = -4.5, gy = 5.2 * up + .25 * up * Math.sin(t * .09) + .35 * up * Math.sin(t * .13) - .7 * hurt, blast = t - 27, flash = blast > 0 ? Math.exp(-blast * .09) : 0, since = t - 92 - .47 * 60;
        double[][] land = {{-5.0, 2.6}, {5.2, .6}, {-1.9, 4.4}, {2.9, 3.0}, {-7.4, -1.2}, {7.2, 3.6}};   // six blades, each falls in its own beat
        float ray = ease((q2 - .50F) / .05F) * (1 - ease((q2 - .84F) / .08F));
        double shake = flash * .18 + ray * .07, booms = 0;
        for (int i = 0; i < 6; i++) { double ago = since - 9 - i * 4; if (ago > 0) booms += Math.exp(-ago * .28); }
        shake += booms * .17;
        double sx = Math.sin(t * 2.3) * shake, sy = Math.cos(t * 3.1) * shake;
        boolean near = t >= 218 && t < 239;                         // over the shoulder of the one who aims
        if (near) begin(960, 720, new double[]{.2 - (t - 218) * .012, 1.05, 4.9}, new double[]{-3.0, 1.75, 6.9}, 34, 0x241A22);
        else begin(960, 720, new double[]{sx + .5, 1.3 + sy, 15}, new double[]{sx * .6, 4.6 + 3.3 * up + sy, gz + 2}, 47 + 11 * up, light > .5 ? 0x1C1420 : 0x151019);
        ambient = .84F + .08F * light; lamp = new double[]{0, 6 + gy * .5, gz + 4, .9 + 2.6 * flash + 1.1 * light + 1.1 * ray + 1.0 * booms};
        ground("gloom_grass_top", 0, -2, 15);
        giantModel.prepareMobModel(e, 0, 0, 0);
        giantModel.setupAnim(e, 0, 0, t + 224, 0, 0);
        entity(giantModel.root(), "light_giant", 512, 512, 0, gy, gz, 6 * (1 - up) + 9 * hurt, GIANT * (1 + .242 * up), false);
        for (int i = 0; i < 3; i++) { double q = blast * .5 - i * .8; if (q > 0 && q < 11) wave(0, .05, gz, .6 + q, 1.7 + q * 1.1, 1 - q / 11, 0xFFE8B8); }
        if (light > 0) { double g = light * (.34 + .05 * Math.sin(t * .3)); flat(-7, gz - 7, 7, gz + 7, .03, (u, v) -> argb(g * Math.pow(Math.max(0, 1 - Math.hypot(u, v - gz) / 7), 1.6), 255, 190, 96), 2); }
        if (up > 0 && up < 1) for (int i = 0; i < 4; i++) { double k = (t * .05 + i / 4.0) % 1; wave(0, .04, gz, .6 + k * 3, 1.0 + k * 3.6, .5 * (1 - k) * Math.sin(up * Math.PI), 0xFFB050); }
        if (since > -16) for (int i = 0; i < 6; i++) {               // his feathers melt into six blades over his head, and they come down one after another
            double k = i - 2.5, born = ease((float) ((since + 16 - Math.abs(k) * 1.2) / 12)), go = (since - 4 - i * 4) / 5, ago = since - 9 - i * 4;
            double[] from = {Math.signum(k) * (2.7 + Math.abs(k) * 2.2), gy + 9.6 - Math.abs(k) * 1.0, gz + .8}, to = {land[i][0], -.7, land[i][1]}, dir = norm(sub(to, from));
            if (born <= 0) continue;
            if (ago < 0) {
                double g = Math.max(0, go); g *= g; double[] tip = {from[0] + (to[0] - from[0]) * g, from[1] + (to[1] - from[1]) * g, from[2] + (to[2] - from[2]) * g};
                lightBlade(tip, dir, 4.6 * born, .62 * born, 1);
                if (go > 0) { bar(new double[]{tip[0] - dir[0] * 13, tip[1] - dir[1] * 13, tip[2] - dir[2] * 13}, new double[]{tip[0] - dir[0] * 2, tip[1] - dir[1] * 2, tip[2] - dir[2] * 2}, .9, .85, 0xFF9A30, .45); double w = 1 - go; flat(to[0] - 2, to[2] - 2, to[0] + 2, to[2] + 2, .05, (u, v) -> argb(.8 * Math.pow(Math.max(0, 1 - Math.hypot(u - to[0], v - to[2]) / 2), .7) * (1 - w * .6), 255, 190, 90), 2); }
            } else {
                double left = 1 - ease((float) ((since - 44 - i * .7) / 9));
                if (left > 0) lightBlade(to, dir, 4.6, .62 * left, left);
                impact(land[i][0], land[i][1], ago, 1, i);
            }
        }
        if (ray > 0) {
            double k = ease((q2 - .50F) / .36F), x = -6.5 + 13 * k, z = 2.2 + .6 * Math.sin(k * 5); double[] heart = {.1, gy + 7.1, gz + 1.9}, to = {x, .05, z};
            bar(heart, to, 1.55 * ray * (1 + .08 * Math.sin(t * 2.7)), .8 * ray, 0xFF8A24); bar(heart, to, .8 * ray, ray, 0xFFE0A0);
            for (int i = 0; i < 5; i++) {                            // knots of light run down it
                double q = (t * .16 + i * .2) % 1; double[] m = {heart[0] + (to[0] - heart[0]) * q, heart[1] + (to[1] - heart[1]) * q, heart[2] + (to[2] - heart[2]) * q}, d = norm(sub(to, heart));
                bar(new double[]{m[0] - d[0] * .7, m[1] - d[1] * .7, m[2] - d[2] * .7}, new double[]{m[0] + d[0] * .7, m[1] + d[1] * .7, m[2] + d[2] * .7}, 1.9 * ray, .8 * ray, 0xFFC868, .5);
            }
            for (int i = 0; i < 3; i++) { double q = (t * .16 + i / 3.0) % 1; wave(x, .06, z, .3 + q * 2.0, .8 + q * 2.6, ray * (1 - q), 0xFFD080); }
            for (int i = 0; i < 10; i++) { double a = i * 2.4 + t * .7, q = (t * .13 + i * .37) % 1, c = Math.cos(a), w = Math.sin(a); bar(new double[]{x + c * q * 1.6, q * 2.2 - q * q * 1.2, z + w * q * 1.6}, new double[]{x + c * (q * 1.6 + .5), q * 2.2 - q * q * 1.2 + .5 * (1 - q), z + w * (q * 1.6 + .5)}, .13, ray * (1 - q), 0xFFC060); }
        }
        if (q2 > .5F) for (int i = 0; i < 15; i++) {                 // where it has passed, the ground bursts open behind it
            double p = i / 14.0, x = -6.5 + 13 * p, z = 2.2 + .6 * Math.sin(p * 5), hit = 0; while (hit < 1 && ease((float) (hit / .36)) < p) hit += .005;
            double ago = (q2 - .5 - hit) * 56 - 3; if (ago > 0 && q2 < 2) impact(x, z, ago, .42, 20 + i);
        }
        // ---- the two of us with the bows, and the scout who runs errands between us
        double[][] us = {{-3.5, 7.4}, {3.9, 6.8}};
        for (int i = 0; i < 2; i++) {
            double aim = ease((t - 218 - i * 5) / 8);
            armLift = .32 + 1.62 * aim;
            knight(false, "hclf", "dusk_bow", us[i][0], us[i][1], 180 + (i == 0 ? -34 : 40) * (1 - .5 * aim), .12 * Math.sin(t * .1 + i));
        }
        armLift = .32;
        victim(1, .3, ray > 0 ? Math.max(0, 1 - Math.abs(.3 - (-6.5 + 13 * ease((q2 - .50F) / .36F))) / 2.6) * 1.4 : 0, 4.2, 178, t, (float) (flash * .3), 0, 0);
        for (double[] h : shots) {
            double go = (t - h[0]) / 5, ago = t - h[0] - 5; double[] from = {us[(int) h[3]][0] + (h[3] == 0 ? .5 : .4), 1.75, us[(int) h[3]][1] - .9}, to = {h[1], gy + 5.2 + h[2], gz + .8};
            if (go > 0 && go < 1) { double[] d = norm(sub(to, from)), tip = {from[0] + (to[0] - from[0]) * go, from[1] + (to[1] - from[1]) * go + Math.sin(go * Math.PI) * .6, from[2] + (to[2] - from[2]) * go}; bar(new double[]{tip[0] - d[0] * 3.2, tip[1] - d[1] * 3.2 - .2, tip[2] - d[2] * 3.2}, tip, .15, 1, 0x9A3CFF); }
            if (ago > 0 && ago < 14) for (int i = 0; i < 11; i++) {  // dark sparks where it struck, and the feather comes down in pieces
                double a = i * 2.4, r0 = ago * .16, r1 = r0 + .9 * (1 - ago / 14), c = Math.cos(a), s = Math.sin(a), z = to[2] + Math.sin(i * 1.7) * .6;
                bar(new double[]{to[0] + c * r0, to[1] + s * r0, z}, new double[]{to[0] + c * r1, to[1] + s * r1, z}, .09, 1 - ago / 14, 0xA04CFF);
            }
            if (ago > 0 && ago < 34) for (int i = 0; i < 5; i++) {
                double y = to[1] + (i - 2) * .8 - ago * ago * .008 - ago * .05 * (1 + i % 2), x = to[0] + Math.sin(ago * .2 + i * 2) * .5 + (i - 2) * .35, a = ago * .25 + i; if (y < .1) continue;
                bar(new double[]{x - Math.cos(a) * .45, y - Math.sin(a) * .45, to[2] + 1}, new double[]{x + Math.cos(a) * .45, y + Math.sin(a) * .45, to[2] + 1}, .14, 1 - ago / 34, 0xFFB048);
            }
        }
        return end();
    }

    /** The second phase. Ticks: breaks down and takes the hammer 8-96, comes nearer 98-130, smashes 134-170, swings 178-212. */
    static BufferedImage giantFilm2(int f) throws Exception {
        if (giantModel == null) giantModel = new LightGiantModel<>(LightGiantModel.createBodyLayer().bakeRoot());
        float t = f * 20 / 25F;
        GiantStub e = new GiantStub();
        e.phase = Math.max(0, Math.min(1, (t - 8) / 88));
        float go = Math.max(0, Math.min(20, t - 98)), walk = .3F * ease((t - 97) / 5) * (1 - ease((t - 126) / 6));
        float[][] blow = {{134, 36}, {178, 34}};
        double since = 99; int kind = -1;
        for (int i = 0; i < 2; i++) { float q = (t - blow[i][0]) / blow[i][1]; if (q > 0 && q < 1) { e.move = 3 + i; e.strike = q; } if (q > .53F) { kind = i; since = t - blow[i][0] - .53 * blow[i][1]; } }
        double gz = -3.6 + go * .27 * .25 * 1.65, locked = t - 78, flash = locked > 0 ? Math.exp(-locked * .13) : 0;
        double shake = (kind == 0 ? Math.exp(-since * .15) * .22 : 0) + flash * .07;
        begin(960, 720, new double[]{Math.sin(t * 2.3) * shake - .8, 2.5 + Math.cos(t * 3.1) * shake, 17.5}, new double[]{Math.sin(t * 2.3) * shake - .4, 5.1 + Math.cos(t * 3.1) * shake, 0}, 41, 0x0C090C);
        ambient = .74F; lamp = new double[]{-1, 7, gz + 4, .9 + 1.8 * flash};
        ground("gloom_grass_top", 0, -2, 12);
        giantModel.prepareMobModel(e, go * .27F, walk, 0);
        giantModel.setupAnim(e, go * .27F, walk, t, 0, 0);
        entity(giantModel.root(), "light_giant", 512, 512, 0, 0, gz, 8, GIANT, false);
        if (flash > .03) for (int i = 0; i < 2; i++) { double q = locked * .42 - i; if (q > 0 && q < 9) wave(0, .05, gz, .6 + q, 1.3 + q * 1.08, .8 * (1 - q / 9), 0xFFE0A0); }
        double ix = 0, iz = gz + 4.3;                          // where the hammer lands
        if (kind == 0) {
            hammerMark(ix, iz, since);
        }
        double hop = kind == 0 && since > 2 && since < 18 ? Math.sin((since - 2) / 16 * Math.PI) : 0;
        float duck = ease((t - 190) / 4) * (1 - ease((t - 206) / 6));
        float hat = (float) (hop * 24), fear = ease((t - 80) / 10);
        victim(0, -4.0 - fear * .3, hop * .8, 2.6 + fear * .5, 156, t, duck * .85F, hat, 0);
        victim(1, 1.1, hop * 1.0, 3.6 + fear * .6, 176, t, duck * .6F, 0, 0);
        victim(2, 4.0 + fear * .3, hop * .5, 2.3 + fear * .5, 206, t, duck * .75F, 0, 0);
        return end();
    }

    /** Ticks of the film: gets up 0-62, comes nearer 66-118, slams 122-164, sweeps 170-208, gathers and bursts 214-268, loses armour 236-.. */
    static BufferedImage giantFilm(int f) throws Exception {
        if (giantModel == null) giantModel = new LightGiantModel<>(LightGiantModel.createBodyLayer().bakeRoot());
        float t = f * 20 / 25F;
        GiantStub e = new GiantStub();
        e.rise = Math.max(0, Math.min(1, (t - 6) / 54));
        float go = Math.max(0, Math.min(52, t - 66)), walk = .3F * ease((t - 65) / 6) * (1 - ease((t - 112) / 7));
        float[][] blow = {{122, 42}, {170, 38}, {214, 54}};
        double since = -1; int kind = -1;
        for (int i = 0; i < 3; i++) { float q = (t - blow[i][0]) / blow[i][1]; if (q > 0 && q < 1) { e.move = i; e.strike = q; } if (q > .53F) { kind = i; since = t - blow[i][0] - .53 * blow[i][1]; } }
        e.broken = ease((t - 243) / 34) * .8F;
        // 1.65 * 7 * 4 * .62 / .62 pixels to a round: the feet do not slide
        double gz = -6.2 + go * .27 * 17 / .62 / 7 / 16 * 1.65 * 0.62;
        double hit = kind == 0 ? since : 99, shake = Math.exp(-hit * .16) * .16 + (kind == 2 ? Math.exp(-since * .12) * .10 : 0) + (t < 60 && t > 6 ? .012 : 0);
        double near = ease((t - 64) / 60);
        begin(960, 720, new double[]{Math.sin(t * 2.3) * shake - .4, 2.1 + Math.cos(t * 3.1) * shake, 14.6}, new double[]{Math.sin(t * 2.3) * shake, 4.4 + Math.cos(t * 3.1) * shake, 0}, 36, 0x0C090C);
        ambient = .74F; lamp = new double[]{0, 8 - 6 * (1 - e.rise), gz + 4, .9 + (kind == 2 ? 1.6 * Math.exp(-since * .1) : 0)};
        ground("gloom_grass_top", 0, -2, 12);
        giantModel.prepareMobModel(e, go * .27F, walk, 0);
        giantModel.setupAnim(e, go * .27F, walk, t, 0, 0);
        entity(giantModel.root(), "light_giant", 512, 512, 0, 0, gz, 8, GIANT, false);
        if (t > 4 && t < 66) for (int i = 0; i < 3; i++) { double k = (t * .03 + i / 3.0) % 1, a = .5 * Math.sin(Math.min(1, (t - 4) / 20) * Math.PI / 2) * (1 - ease((t - 50) / 14)); wave(0, .03, gz, 1.0 + k * 1.6, 1.3 + k * 1.9, a * (1 - k), 0xFFB050); }
        if (kind == 0 && since < 24) for (int i = 0; i < 3; i++) { double q = since * .33 - i * .7; if (q > 0 && q < 8) wave(0, .04 + i * .01, gz + 2.6, .5 + q, .9 + q * 1.06, .9 * (1 - q / 8), 0xFFC060); }
        if (kind == 2 && since < 26) for (int i = 0; i < 2; i++) { double q = since * .45 - i; if (q > 0 && q < 9) wave(0, .05 + i * .01, gz, .6 + q, 1.6 + q * 1.1, .9 * (1 - q / 9), 0xFFE0A0); }
        // the three of ours: they hop from the slam, duck under the sweep, and are blown back by the last one
        double hop = kind == 0 && since > 3 && since < 17 ? Math.sin((since - 3) / 14 * Math.PI) : 0;
        float duck = ease((t - 184) / 4) * (1 - ease((t - 200) / 6));
        double slide = kind == 2 ? 1.5 * ease((float) (since / 12)) : 0;
        float hat = (float) (hop * 14 + (kind == 2 && since > 2 ? 22 * Math.sin(Math.min(1, (since - 2) / 22) * Math.PI) : 0)), scared = kind == 2 ? (float) Math.exp(-since * .1) * .25F : 0;
        victim(0, -3.0 - slide * .5, hop * .5, 1.9 + slide, 160, t, duck * .8F + scared, hat, 0);
        victim(1, .3, hop * .7, 3.3 + slide, 172, t, duck * .55F + scared, 0, 0);
        victim(2, 3.3 + slide * .5, hop * .3, 1.9 + slide, 203, t, duck * .7F + scared * .6F, 0, 0);
        return end();
    }

    // ---- the people of the Light's village
    static final String[] FOLK = {"candle_lady", "candle_elder", "candle_boy"};
    static final int[][] FOLK_TEX = {{192, 160}, {192, 144}, {160, 128}};
    static ModelPart folkMesh(int k) throws Exception {
        String cls = new String[]{"CandleLadyMesh", "CandleElderMesh", "CandleBoyMesh"}[k];
        return ((net.minecraft.client.model.geom.builders.LayerDefinition) Class.forName("com.snowikss.fadedworld.client.model.mesh." + cls).getMethod("create").invoke(null)).bakeRoot();
    }
    /** Warm stones of a village street: rows of cobbles, no two alike, moss and straw between them. */
    static void street(double cx, double cz, double r) {
        for (double x0 = cx - r; x0 < cx + r; x0 += .5) for (double z0 = cz - r; z0 < cz + r; z0 += .5) {
            double x = x0, z = z0; double[] l = shade(new double[]{0, 1, 0}, new double[]{x + .25, 0, z + .25});
            quad(new double[][]{{x, 0, z}, {x + .5, 0, z}, {x + .5, 0, z + .5}, {x, 0, z + .5}}, new double[][]{{x, z}, {x + .5, z}, {x + .5, z + .5}, {x, z + .5}}, (u, v) -> {
                int px = (int) Math.floor(u * 16), pz = (int) Math.floor(v * 16), row = Math.floorDiv(pz, 7), sh = (int) (rnd(row, 3, 5) * 7), wide = 7, cell = Math.floorDiv(px + sh, wide), ix = Math.floorMod(px + sh, wide), iz = Math.floorMod(pz, 7);
                double tone = .78 + .34 * rnd(cell, row, 21) + .10 * (rnd(px, pz, 22) - .5); int c;
                if (ix == 0 || iz == 0) { tone = .5 + .2 * rnd(px, pz, 23); c = rnd(cell, row, 24) > .6 ? 0x7A7A48 : 0x6A5644; }
                else { if (iz == 1 || ix == 1) tone *= 1.10; if (iz == 6 || ix == wide - 1) tone *= .86; c = rnd(cell, row, 25) > .72 ? 0xB08C72 : rnd(cell, row, 26) > .5 ? 0xA89478 : 0x9C8874; }
                return 0xFF000000 | (int) Math.min(255, (c >> 16 & 255) * tone) << 16 | (int) Math.min(255, (c >> 8 & 255) * tone) << 8 | (int) Math.min(255, (c & 255) * tone);
            }, l, 0);
        }
    }
    static final com.snowikss.fadedworld.client.model.CandleFolkModel<?>[] CANDLE_FOLK = new com.snowikss.fadedworld.client.model.CandleFolkModel<?>[3];
    @SuppressWarnings("unchecked")
    static void candle(int k, double x, double z, double yaw, float age, float swing, float walk, float see, float call, float look) throws Exception {
        if (CANDLE_FOLK[k] == null) CANDLE_FOLK[k] = new com.snowikss.fadedworld.client.model.CandleFolkModel<Being>(com.snowikss.fadedworld.client.model.CandleFolkModel.createBodyLayer(k).bakeRoot(), k);
        var m = (com.snowikss.fadedworld.client.model.CandleFolkModel<Being>) CANDLE_FOLK[k];
        Being e = new Being(); e.alert = see; e.strike = call;
        m.prepareMobModel(e, swing, walk, 0); m.setupAnim(e, swing, walk, age, look, 0);
        entity(m.root(), FOLK[k], FOLK_TEX[k][0], FOLK_TEX[k][1], x, 0, z, yaw, k == 1 ? .95 : .9, false);
    }
    /** A plain box of the street: rgb with a grain, glow 0..1 makes it its own light. */
    static void prop(double x0, double y0, double z0, double x1, double y1, double z1, int rgb, double glow, int grain) {
        double[][][] f = {{{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}}, {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}}, {{x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}}};
        double[][] n = {{0, 0, 1}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}};
        for (int i = 0; i < 4; i++) {
            double[] c = {(f[i][0][0] + f[i][2][0]) / 2, (f[i][0][1] + f[i][2][1]) / 2, (f[i][0][2] + f[i][2][2]) / 2}, l = shade(n[i], c);
            if (glow > 0) l = new double[]{glow, glow, glow};
            double a = i < 2 ? x1 - x0 : z1 - z0, b = i == 1 ? z1 - z0 : y1 - y0; int q = i;
            quad(f[i], new double[][]{{0, 0}, {a, 0}, {a, b}, {0, b}}, (u, v) -> {
                int px = (int) Math.floor(u * 16), py = (int) Math.floor(v * 16); double t = .86 + .24 * rnd(px + q * 31, py, grain) + (py == (int) (b * 16) - 1 ? .1 : 0);
                return 0xFF000000 | (int) Math.min(255, (rgb >> 16 & 255) * t) << 16 | (int) Math.min(255, (rgb >> 8 & 255) * t) << 8 | (int) Math.min(255, (rgb & 255) * t);
            }, l, 0);
        }
    }
    static void shine(double x, double y, double z, double r, int rgb, double k) {
        double[] a = new double[3], b = new double[3]; for (int i = 0; i < 3; i++) { a[i] = right[i] * r; b[i] = upv[i] * r; }
        double[] c = {x, y, z}; double[][] p = new double[4][3];
        for (int i = 0; i < 3; i++) { p[0][i] = c[i] - a[i] - b[i]; p[1][i] = c[i] + a[i] - b[i]; p[2][i] = c[i] + a[i] + b[i]; p[3][i] = c[i] - a[i] + b[i]; }
        quad(p, new double[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}, (u, v) -> { double d = Math.max(0, 1 - Math.hypot(u, v)); return (int) (255 * Math.min(1, d * d * k)) << 24 | rgb & 0xFFFFFF; }, new double[]{1, 1, 1}, 2);
    }
    static final String[] HOUSES = {"tall", "stub", "goose", "lamp", "heart", "hay", "chest", "chest_empty", "tree", "stall", "hives", "cart", "laundry", "garland", "bench", "crates", "festoon"};
    static final int[][] HOUSE_TEX = {{512, 320}, {512, 384}, {512, 312}, {96, 32}, {208, 128}, {128, 64}, {96, 48}, {96, 48}, {288, 160}, {224, 128}, {160, 64}, {176, 96}, {176, 64}, {128, 64}, {128, 64}, {128, 64}, {96, 32}};
    static final ModelPart[] HOUSE = new ModelPart[17];
    static ModelPart part2(ModelPart p, String n) { try { return p.getChild(n); } catch (Exception e) { return null; } }
    /** age moves the flame, the sign and the threads of glass. */
    static final com.snowikss.fadedworld.client.model.HouseQuads[] HOUSE_STILL = new com.snowikss.fadedworld.client.model.HouseQuads[17];
    static final Tex[] HOUSE_STILL_TEX = new Tex[17];
    /** Drawn as the game would: one picture with the glow in it, and a least light for every quad. */
    static void still(int k, double x, double z, double yaw) throws Exception {
        if (HOUSE_STILL[k] == null) {
            HOUSE_STILL[k] = com.snowikss.fadedworld.client.model.HouseQuads.read(new java.io.FileInputStream(ASSETS + "houses/" + file(k) + ".bin"));
            HOUSE_STILL_TEX[k] = new Tex(ImageIO.read(new File(ASSETS + "textures/block/" + file(k) + ".png")), 1, 1);
        }
        var q = HOUSE_STILL[k]; double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a);
        for (int i = 0; i < q.count; i++) {
            int o = i * 23; double[][] p = new double[4][], uv = new double[4][];
            for (int j = 0; j < 4; j++) { double px = q.data[o + j * 5], pz = q.data[o + j * 5 + 2]; p[j] = new double[]{x + c * px + s * pz, q.data[o + j * 5 + 1], z - s * px + c * pz}; uv[j] = new double[]{q.data[o + j * 5 + 3], q.data[o + j * 5 + 4]}; }
            double nx = q.data[o + 20], nz = q.data[o + 22]; double[] l = shade(new double[]{c * nx + s * nz, q.data[o + 21], -s * nx + c * nz}, p[0]);
            double g = q.light[i] / 15.0; for (int e = 0; e < 3; e++) l[e] += (1 - l[e]) * g;
            quad(p, uv, HOUSE_STILL_TEX[k], l, 0);
        }
    }
    static void house(int k, double x, double z, double yaw, float age) throws Exception {
        String n = HOUSES[k];
        if (HOUSE[k] == null) HOUSE[k] = ((net.minecraft.client.model.geom.builders.LayerDefinition) Class.forName("com.snowikss.fadedworld.client.model.mesh." + camel(file(k)) + "LiveMesh").getMethod("create").invoke(null)).bakeRoot();
        ModelPart r = HOUSE[k]; r.getAllParts().forEach(ModelPart::resetPose);
        com.snowikss.fadedworld.client.model.CandleHouse.live(r, age + k * 31, 0);
        still(k, x, z, yaw);
        entity(r, file(k), HOUSE_TEX[k][0], HOUSE_TEX[k][1], x, 0, z, yaw, 2, false);
    }
    static String file(int k) { return (k < 4 ? "candle_house_" : "candle_") + HOUSES[k]; }
    static String camel(String n) { String o = ""; for (String w : n.split("_")) o += Character.toUpperCase(w.charAt(0)) + w.substring(1); return o; }
    /** k, how high to look, how wide to see, yaw, a little from above. */
    static BufferedImage thing(int k, double y, double wide, double yaw, double up) throws Exception {
        begin(480, 480, new double[]{0, y + up, 12}, new double[]{0, y, 0}, 2 * Math.toDegrees(Math.atan(wide / 24)), 0x3A2A38);
        tint = new double[]{1, .93, .86}; ambient = .82F; lamp = new double[]{1, y + 2, 3.5, .8}; street(0, 0, 7);
        if (k == 5) { house(5, -1.7, -.2, 10, 20); house(15, -.55, -.2, 12, 20); house(6, .6, .1, 14, 20); house(7, 1.75, .1, 14, 20); } else house(k, 0, 0, yaw, 20);
        return end();
    }
    static BufferedImage houseShot(int k, double yaw, boolean near) throws Exception {
        double tall = k == 0 ? 6.2 : k == 1 ? 5 : 4.4;
        begin(640, 720, near ? new double[]{1.5, 2.4, 10.5} : new double[]{0, 4.2, 24}, near ? new double[]{.3, 2.2, 0} : new double[]{0, tall * .86, 0}, near ? 38 : 31, 0x3A2A38);
        tint = new double[]{1, .93, .86}; ambient = .86F; lamp = new double[]{3, 4, 9, 1.4};
        street(0, 0, 8); house(k, 0, 0, yaw, 20);
        return end();
    }
    /** An evening in the village of the Light, 25 frames a second. hush 0..1: everybody has felt somebody. */
    /** The square of the village with everything on it, 25 frames a second. */
    static BufferedImage squareFilm(int f) throws Exception {
        float age = f * 20 / 25F; double k = ease(f / 260.0), t = f / 260.0;
        double a = Math.toRadians(-34 + 62 * k), R = 17.5 - 7.3 * k, hx = .2, hz = -4;
        begin(1280, 720, new double[]{hx + R * Math.sin(a), 7.4 - 4.5 * k, hz + R * Math.cos(a)}, new double[]{hx + .3 * k, 2.9 - .7 * k, hz - 2.5 + 2.2 * k}, 46, 0);
        for (int y = 0; y < H; y++) { double c = Math.min(1, y / (H * .56)), q = c * c; for (int x = 0; x < W; x++) { double e = 1 - .25 * Math.abs(x / (double) W - .55); int i = (y * W + x) * 3; color[i] = (float) ((38 + 178 * q) * e); color[i + 1] = (float) ((34 + 84 * q) * e); color[i + 2] = (float) ((64 + 12 * q) * e); } }
        tint = new double[]{1, .9, .82}; ambient = .78F; lamp = new double[]{hx, 3.6, hz + 1.2, 1.15 + .05 * Math.sin(age * .5)};
        for (int i = 0; i < 150; i++) { double d = i * 2.4; shine(hx + 42 * Math.sin(d), 9 + 22 * rnd(i, 2, 82), hz + 42 * Math.cos(d), .12 + .12 * rnd(i, 3, 83), 0xFFE8C8, .5 + .5 * Math.sin(age * .08 + i * 2)); }
        street(0, -6, 30);
        for (int i = 0; i < 16; i++) { double d = i * Math.PI / 8 + .2, x = hx + 33 * Math.sin(d), z = hz + 33 * Math.cos(d), u = Math.cos(d), v = -Math.sin(d), w = 4 + 1.5 * rnd(i, 1, 85), h = 5 + 3 * rnd(i, 2, 85); int c = i % 2 == 0 ? 0xFF4A2F38 : 0xFF563640;
            quad(new double[][]{{x - w * u, 0, z - w * v}, {x + w * u, 0, z + w * v}, {x + w * u, h * .6, z + w * v}, {x - w * u, h * .6, z - w * v}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (p, q) -> Math.abs(p - .3) < .035 && Math.abs(q - .5) < .09 || Math.abs(p - .7) < .035 && Math.abs(q - .5) < .09 ? 0xFFFFB45C : c, new double[]{1, 1, 1}, 0);
            quad(new double[][]{{x - 1.1 * w * u, h * .6, z - 1.1 * w * v}, {x + 1.1 * w * u, h * .6, z + 1.1 * w * v}, {x + .2 * u, h * 1.2, z + .2 * v}, {x - .2 * u, h * 1.2, z - .2 * v}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (p, q) -> c - 0x0A0806, new double[]{1, 1, 1}, 0); }
        house(0, -9.6, -11.5, 34, age); house(1, 1.2, -17, 0, age); house(2, 11.6, -10.6, -38, age);
        house(4, hx, hz, 0, age); house(8, -5.9, -6.2, 0, age); house(9, 6.0, -7.4, -42, age); house(10, -10.6, -3.6, 62, age); house(11, 4.9, -.4, 118, age);
        house(12, 12.6, -2.6, -72, age); house(13, .9, -10.2, 0, age); house(14, -4.3, -2.2, 118, age);
        house(5, -5.0, -12.6, 20, age); house(5, -4.0, -12.9, 120, age); house(15, 6.8, -12.3, -20, age); house(5, 7.8, -13.0, 60, age); house(6, 3.9, -12.6, 5, age); house(7, -6.1, -11.6, 25, age); house(6, 9.3, -4.9, -60, age);
        house(3, -7.6, .6, 0, age); house(3, 8.3, 1.6, 0, age); house(3, -2.9, -9.2, 0, age); house(3, 4.3, -9.3, 0, age);
        // people of the square
        double lx = -6.6 + 4.6 * Math.min(1, f / 170.0); candle(0, lx, .2, -60 + 52 * ease((f - 160) / 24.0), age, (float) ((lx + 6.6) * 4), ease((170 - f) / 8.0), 0, 0, 0);
        candle(1, 3.9, -5.4, 120 - 70 * ease((f - 150) / 40.0), age + 40, 0, 0, 0, 0, 0);
        double bz = Math.min(1, f / 190.0), bx = 7.2 - 5.0 * bz; candle(2, bx, .5, 62 - 50 * ease((f - 180) / 24.0), age + 17, (float) ((7.2 - bx) * 4), ease((190 - f) / 8.0), 0, 0, 0);
        shine(hx, 2.3, hz, 2.6 * (1 + .05 * Math.sin(age * .4)), 0xFF9A3C, .36);
        for (int i = 0; i < 26; i++) { double q0 = age * .010 + rnd(i, 4, 92), q = q0 - Math.floor(q0), d = i * 2.4 + age * .02; shine(hx + (.4 + 1.3 * q) * Math.sin(d), 2.2 + 4.2 * q, hz + (.4 + 1.3 * q) * Math.cos(d), .05 + .03 * rnd(i, 5, 92), 0xFFC070, 2.2 * (1 - q)); }
        for (int i = 0; i < 70; i++) { double q0 = age * .010 * (.5 + rnd(i, 1, 71)) + rnd(i, 2, 72), q = q0 - Math.floor(q0); shine(-10 + 20 * rnd(i, 3, 73) + .3 * Math.sin(age * .03 + i), .2 + 4 * q, -12 + 15 * rnd(i, 4, 74), .03 + .03 * rnd(i, 5, 75), 0xFFC878, 1.5 * Math.sin(Math.PI * q)); }
        return end();
    }
    // ---- the home of the Darkness, tools/models/duskhome.py
    static final Map<String, com.snowikss.fadedworld.client.model.HouseQuads> DUSK = new HashMap<>();
    static final Map<String, Tex> DUSK_TEX = new HashMap<>();
    static double CUT = 0;            // what stands on this side is left out
    static final Map<String, ModelPart> DUSK_LIVE = new HashMap<>();
    /** grow: 0 not there yet, 1 whole; it comes up out of the ground with a little swing. */
    static void dusk(String n, double x, double y, double z, double yaw, double scale, double grow, float age) throws Exception {
        if (grow <= 0) return;
        String f = n.startsWith("beacon") || n.startsWith("house_") || n.startsWith("room_") || n.startsWith("loot_") || n.startsWith("wardrobe") || n.startsWith("dresser") || n.startsWith("chest") ? "candle_" + n : "dusk_" + n;
        if (!DUSK.containsKey(n)) {
            DUSK.put(n, com.snowikss.fadedworld.client.model.HouseQuads.read(new java.io.FileInputStream(ASSETS + "houses/" + f + ".bin")));
            DUSK_TEX.put(n, new Tex(ImageIO.read(new File(ASSETS + "textures/block/" + f + ".png")), 1, 1));
            DUSK_LIVE.put(n, ((net.minecraft.client.model.geom.builders.LayerDefinition) Class.forName("com.snowikss.fadedworld.client.model.mesh." + camel(f) + "LiveMesh").getMethod("create").invoke(null)).bakeRoot());
        }
        double g = Math.min(1, grow), up = scale * (1 - Math.pow(1 - g, 3) * (1 + 2.2 * g)) , side = scale * Math.min(1, ease(g * 1.5)); if (up < .01) return;
        var q = DUSK.get(n); Tex tex = DUSK_TEX.get(n); double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a);
        for (int i = 0; i < q.count; i++) {
            int o = i * 23; double[][] p = new double[4][], uv = new double[4][];
            for (int j = 0; j < 4; j++) { double px = q.data[o + j * 5] * side, pz = q.data[o + j * 5 + 2] * side; p[j] = new double[]{x + c * px + s * pz, y + q.data[o + j * 5 + 1] * up * DUSK_UP, z - s * px + c * pz}; uv[j] = new double[]{q.data[o + j * 5 + 3], q.data[o + j * 5 + 4]}; }
            if (CUT != 0 && p[0][0] * CUT > .95) continue;
            double nx = q.data[o + 20], nz = q.data[o + 22]; double[] l = shade(new double[]{c * nx + s * nz, q.data[o + 21], -s * nx + c * nz}, p[0]);
            double e0 = q.light[i] / 15.0; for (int e = 0; e < 3; e++) l[e] += (1 - l[e]) * e0;
            quad(p, uv, tex, l, 0);
        }
        if (g < 1 || scale != 1) return;
        ModelPart r = DUSK_LIVE.get(n); r.getAllParts().forEach(ModelPart::resetPose); com.snowikss.fadedworld.client.model.CandleHouse.live(r, age + n.hashCode() % 97, 0);
        BufferedImage t = ImageIO.read(new File(ASSETS + "textures/entity/" + f + ".png")); entity(r, f, t.getWidth() / 2, t.getHeight() / 2, x, y, z, yaw, 2, false);
    }
    static BufferedImage duskShot(String n, double yaw, double tall, double wideAt) throws Exception {
        begin(600, 600, new double[]{0, tall * .62 + 2, wideAt * 2.6}, new double[]{0, tall * .46, 0}, 28, 0x1C1A3A);
        tint = new double[]{.86, .9, 1.1}; ambient = .92F;
        for (double x = -wideAt; x < wideAt; x++) for (double z = -wideAt; z < wideAt; z++) { int c = rnd((int) Math.floor(x), (int) Math.floor(z), 7) > .5 ? 0xFF2A3850 : 0xFF2E3E54; quad(new double[][]{{x, 0, z}, {x + 1, 0, z}, {x + 1, 0, z + 1}, {x, 0, z + 1}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> c, new double[]{1, 1, 1}, 0); }
        dusk(n, 0, 0, 0, yaw, 1, 1, 20); return end();
    }
    static final int LAND = 90;
    static double smooth(double v) { v = Math.max(0, Math.min(1, v)); return v * v * (3 - 2 * v); }
    static boolean lake(double x, double z) { return Math.hypot((x - 47) / 1.25, z - 20) + 5 * soft(x * .12, z * .12, 411) < 21; }
    static int height(double x, double z) {
        double d = Math.hypot(x, z); if (lake(x, z)) return -2;
        double n = .65 * soft(x * .045 + 50, z * .045 + 50, 401) + .35 * soft(x * .11 + 90, z * .11 + 90, 402), h = (n * 15 - 3) * smooth((d - 30) / 26) + 7 * smooth((d - 58) / 16) * (n + .2);
        h *= smooth((Math.hypot((x - 47) / 1.25, z - 20) - 20) / 12); h -= 16 * smooth((d + 15 * soft(x * .07 + 9, z * .07 + 9, 403) + 4 * soft(x * .25, z * .25, 405) - 84) / 8); return (int) Math.round(h);
    }
    static final double[][] WAYS = {{0, 5, 0, 16}, {0, 16, -13, 9}, {0, 16, 14, 7}, {0, 12, 20, -9}, {0, 14, -23, -7}, {0, 16, 4, 34}, {4, 34, 20, 58}, {-13, 9, -40, 30}, {-40, 30, -58, 24}};
    static double way(double x, double z) { double b = 99; for (double[] w : WAYS) { double dx = w[2] - w[0], dz = w[3] - w[1], t = Math.max(0, Math.min(1, ((x - w[0]) * dx + (z - w[1]) * dz) / (dx * dx + dz * dz))); b = Math.min(b, Math.hypot(x - w[0] - t * dx, z - w[1] - t * dz)); } return b + .9 * (soft(x * .4, z * .4, 404) - .5); }
    static int mix(int a, int b, double k) { int o = 0xFF; for (int i = 2; i >= 0; i--) o = o << 8 | (int) ((a >> 8 * i & 255) * (1 - k) + (b >> 8 * i & 255) * k); return o; }
    static int tone(int c, double k) { int o = 0xFF; for (int i = 2; i >= 0; i--) o = o << 8 | (int) Math.min(255, (c >> 8 * i & 255) * k); return o; }
    /** Ground of one place; w: how far the night has woken it, e: how near the Light. */
    static int soil(double x, double z, double w, double e) {
        int px = (int) Math.floor(x * 8), pz = (int) Math.floor(z * 8); double g = rnd(px, pz, 421), f = rnd(px / 2, pz, 422), n = soft(x * .22, z * .22, 423);
        int dead = mix(0x4E4A5C, 0x6E6678, .6 * g + .4 * n), live = n > .62 ? mix(0x3E3C78, 0x6460A8, .5 * g + .5 * f) : mix(0x23505E, 0x4A8C88, .45 * g + .35 * f + .2 * n);
        if (g > .992) live = 0x9AE8E0; if (g < .006) live = 0xC890D0;
        double p = way(x, z); if (p < 1.25) { int k = (int) Math.floor(x * 1.4 + rnd((int) Math.floor(z * 1.4), 3, 424)), l = (int) Math.floor(z * 1.4); double u = x * 1.4 + rnd(l, 3, 424) - k, v = z * 1.4 - l; if (rnd(k, l, 425) < .82 && u > .1 && v > .1 && u < .92 && v < .92) { int c = mix(0x6E7094, 0xA4A6C4, rnd(k, l, 426) * .7 + .3 * g); live = c; dead = tone(mix(0x5A566A, 0x7E7888, rnd(k, l, 426)), .9); } }
        return mix(mix(dead, live, w), mix(0xC8A070, 0xF4DCA0, g), smooth((e - .84) / .13) * .9);
    }
    /** wake: how far from the tree the land has come alive. */
    static double woken(double x, double z, double wake) { return smooth((wake - Math.hypot(x, z) + 5 * soft(x * .25, z * .25, 431)) / 4); }
    static void homeLand(double wake, float age) {
        for (int xx = -LAND; xx < LAND; xx++) for (int zz = -LAND; zz < LAND; zz++) { final int x0 = xx, z0 = zz;
            double x = x0, z = z0, d = Math.hypot(x + .5, z + .5); if (d > LAND) continue; double y = height(x + .5, z + .5); if (y < -9) continue; double w = woken(x, z, wake), e = Math.min(1, (d + 15 * soft(x * .07 + 9, z * .07 + 9, 403) + 4 * soft(x * .25, z * .25, 405)) / 90);
            boolean wet = y < 0 && lake(x + .5, z + .5);
            quad(new double[][]{{x, y, z}, {x + 1, y, z}, {x + 1, y, z + 1}, {x, y, z + 1}}, new double[][]{{x, z}, {x + 1, z}, {x + 1, z + 1}, {x, z + 1}}, (u, v) -> soil(u, v, w, e), shade(new double[]{0, 1, 0}, new double[]{x, y, z}), 0);
            for (int k = 0; k < 4; k++) {
                int ax = k == 0 ? 1 : k == 1 ? -1 : 0, az = k == 2 ? 1 : k == 3 ? -1 : 0; double low = Math.hypot(x + ax + .5, z + az + .5) > LAND ? y - 12 : height(x + ax + .5, z + az + .5); if (low >= y) continue;
                double[] a = ax != 0 ? new double[]{x + (ax + 1) / 2, z, x + (ax + 1) / 2, z + 1} : new double[]{x, z + (az + 1) / 2, x + 1, z + (az + 1) / 2}; double top = y;
                quad(new double[][]{{a[0], low, a[1]}, {a[2], low, a[3]}, {a[2], y, a[3]}, {a[0], y, a[1]}}, new double[][]{{0, low}, {1, low}, {1, y}, {0, y}}, (u, v) -> {
                    int px = (int) Math.floor(u * 8), py = (int) Math.floor(v * 8); double g = rnd(px + x0 * 8 + z0 * 13, py, 441); if (top - v < .14 + .14 * rnd(px, x0 + z0, 442)) return soil(x + u, z, w, e); return mix(tone(mix(0x3C3850, 0x66607E, .6 * g + .4 * soft(u * 2 + x0, v * 2, 443)), 1), 0xE8C088, smooth((e - .86) / .12) * .8);
                }, shade(new double[]{ax, .2, az}, new double[]{x, y, z}), 0);
            }
            if (wet) { double l = soft(x * .3 + age * .02, z * .3, 451); quad(new double[][]{{x, -.35, z}, {x + 1, -.35, z}, {x + 1, -.35, z + 1}, {x, -.35, z + 1}}, new double[][]{{x, z}, {x + 1, z}, {x + 1, z + 1}, {x, z + 1}}, (u, v) -> { double q = soft(u * 1.3 + age * .03, v * 3.2 - age * .02, 452); int px = (int) Math.floor(u * 6), pz = (int) Math.floor(v * 6); boolean st = rnd(px, pz, 453) > .988 && Math.sin(age * .07 + px) > -.2; return st ? 0xFFE0F4FF : 0xD0000000 | mix(0x141A44, 0x4C7CB0, smooth((q - .35) * 1.8) * .75 + .1 * l) & 0xFFFFFF; }, new double[]{1, 1, 1}, 1); }
        }
    }
    /** The sky of the home: night above, and on every side the Light that has closed round it. */
    static void homeSky(float age) {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (depth[y * W + x] < 1e8F) continue; double a = (x + .5 - W / 2.0) / focal, b = (H / 2.0 - y - .5) / focal, dx = fwd[0] + right[0] * a + upv[0] * b, dy = fwd[1] + upv[1] * b, dz = fwd[2] + right[2] * a + upv[2] * b, l = Math.sqrt(dx * dx + dy * dy + dz * dz), e = dy / l; double az = Math.atan2(dx, -dz); double[] c;
            if (e > 0) {
                double ray = .5 + .5 * soft(az * 9 + age * .004, 3, 461) , g = Math.exp(-e * (7.5 - 3.2 * ray)), q = Math.exp(-e * 2.6); c = new double[]{22 + 70 * q + 190 * g, 20 + 30 * q + 150 * g, 58 + 62 * q + 40 * g};
                int i = (int) Math.floor(az * 260), j = (int) Math.floor(e * 260); if (e > .12 && rnd(i, j, 462) > .9975) { double k = (.5 + .5 * rnd(i, j, 463)) * (1 - g); c[0] += 190 * k; c[1] += 200 * k; c[2] += 210 * k; }
                double m = soft(az * 2.2 + e * 3, e * 5, 464) * soft(az * 7, e * 11 + 4, 465) * Math.min(1, e * 3); c[0] += 60 * m; c[1] += 34 * m; c[2] += 90 * m;
            } else {                                                                     // the sea of light round the land
                double t = (eye[1] + 9) / Math.max(.004, -e), wx = eye[0] + dx / l * t, wz = eye[2] + dz / l * t, n = .6 * soft(wx * .05 + age * .01, wz * .05, 466) + .4 * soft(wx * .16, wz * .16 + age * .012, 467), far = Math.min(1, t / 900); n = n * (1 - far) + .7 * far;
                n = smooth((n - .25) * 1.9); c = new double[]{188 + 62 * n, 104 + 104 * n, 50 + 82 * n}; double rim = Math.exp(-Math.max(0, Math.hypot(wx, wz) - 88) / 26) * 34; for (int k = 0; k < 3; k++) c[k] += rim * (k == 2 ? .7 : 1);
            }
            int i = (y * W + x) * 3; for (int k = 0; k < 3; k++) color[i + k] = (float) Math.min(255, c[k]);
        }
    }
    /** The wall of the Light: curtains that stand all round. */
    static double CURTAIN = .8;
    static void curtain(float age) {
        int n = 96; double R = LAND + 2;
        for (int i = 0; i < n; i++) { double a = 2 * Math.PI * i / n, b = 2 * Math.PI * (i + 1) / n; int i0 = i; double h = 26 + 16 * soft(i * .35, 5, 471);
            quad(new double[][]{{R * Math.sin(a), -9, R * Math.cos(a)}, {R * Math.sin(b), -9, R * Math.cos(b)}, {R * Math.sin(b), 50, R * Math.cos(b)}, {R * Math.sin(a), 50, R * Math.cos(a)}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> { double s = soft((i0 + u) * 1.7 + age * .01, v * .6, 472) * .6 + .4 * soft((i0 + u) * 6 - age * .016, 1, 473), k = Math.pow(1 - v, 2.6) * (.15 + .85 * s); return (int) (255 * Math.min(1, k * CURTAIN)) << 24 | 0xFFC874; }, new double[]{1, 1, 1}, 2); }
    }
    static void tuft(double x, double y, double z, double h, int c, int tip) {
        double a = rnd((int) (x * 9), (int) (z * 9), 481) * 3.14; for (int k = 0; k < 2; k++, a += 1.57) { double dx = .32 * Math.cos(a), dz = .32 * Math.sin(a); int s = (int) (x * 31 + z * 17);
            quad(new double[][]{{x - dx, y, z - dz}, {x + dx, y, z + dz}, {x + dx, y + h, z + dz}, {x - dx, y + h, z - dz}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> { int p = (int) (u * 8), q = (int) (v * 8); double top = .35 + .65 * rnd(p, s, 482); return v > top || rnd(p, s + 1, 483) > .62 ? 0 : v > top - .16 && tip != 0 ? tip : tone(c, .7 + .6 * v); }, shade(new double[]{0, 1, 0}, new double[]{x, y, z}), 0); }
    }
    static final class Thing { String n; double x, z, yaw, k, at; Thing(String n, double x, double z, double yaw, double k, double at) { this.n = n; this.x = x; this.z = z; this.yaw = yaw; this.k = k; this.at = at; } }
    static final List<Thing> HOME = new ArrayList<>();
    static void plan() {
        if (!HOME.isEmpty()) return;
        Object[][] near = {{"porter", -15.5, 5., 34.}, {"gardener", 16.5, 5., -42.}, {"scout", 20., -12., -26.}, {"gate", -25., -9., 52.}, {"seat", 3.5, 20., 0.}, {"lamp", -3.4, 11.5, 20.}, {"lamp", 4.2, 12.5, -40.}, {"lamp", -9.5, 14.5, 60.}, {"lamp", 10.5, 12.5, -60.}, {"lamp", -17.5, -2.5, 60.}, {"lamp", 8.2, 26., -30.}, {"lamp", 13.5, -4.5, -30.}, {"cap", -11.5, -13., 20.}, {"cap", 9.5, -16., 130.}, {"cap", -22., 15.5, 70.}, {"caps", -6.5, 17.5, 0.}, {"caps", 9., 18., 60.}, {"caps", -19.5, 1., 30.}, {"caps", 11.5, -.5, 90.}, {"caps", 22., -2., 20.}, {"willow", 27., 11., 0.}, {"willow", 30., 32., 80.}, {"willow", -27., 6.5, 130.}, {"menhir", -14., 22., 30.}, {"menhir", 13., 25., -20.}, {"menhir", -30., 21., 50.}, {"oak", 25., -20., 0.}, {"oak", -18., -21., 90.}, {"oak", -33.5, 27., 40.}, {"fir", -31., -17., 0.}, {"fir", 6., -27., 40.}, {"fir", -6., -29., 10.}, {"fir", 31., -8., 0.}};
        for (Object[] o : near) HOME.add(new Thing((String) o[0], (double) o[1], (double) o[2], (double) o[3], 1, Math.hypot((double) o[1], (double) o[2])));
        double[][] b = {{-8, 8.5}, {8, 9}, {-4.5, 15}, {-10, 2.5}, {11.5, 11}, {6, 15.5}, {-20, -5}, {17, -7}, {-13, 16}, {20, 14}, {-2, 24}, {8, 23}, {-16, 21}, {24, 5}, {-24, -1}, {-12, -7}, {13, -10}, {-21, 9.5}, {18, 20}, {-3, 30}};
        for (int i = 0; i < b.length; i++) HOME.add(new Thing("blooms", b[i][0], b[i][1], i * 53, 1, Math.hypot(b[i][0], b[i][1])));
        for (int i = -12; i <= 12; i++) for (int j = -12; j <= 12; j++) { double x = i * 6.6 + 5 * (rnd(i, j, 491) - .5), z = j * 6.6 + 5 * (rnd(i, j, 492) - .5), d = Math.hypot(x, z), q = rnd(i, j, 493); if (d < 34 || d > 79 || height(x, z) < -1 || Math.abs(x + 2) < 15 && z > 20 || lake(x, z) || lake(x + 3, z) || lake(x - 3, z) || way(x, z) < 3.5 || q < .2) continue; HOME.add(new Thing(q < .62 ? "fir" : q < .86 ? "oak" : q < .95 ? "cap" : q < .97 ? "willow" : "menhir", x, z, q * 3600, .85 + .5 * rnd(i, j, 494), d)); }
    }
    static boolean BARE = false;       // no tall grass before the camera of the flight
    static void homeWorld(double wake, double stage, float age, boolean alive, double tufts) throws Exception {
        plan();                       // near things first: what they hide is never painted
        int s = Math.min(2, (int) stage);
        treeAt(s, s == 0 ? 1 : .62 + .38 * (1 - Math.pow(1 - Math.min(1, (stage - s) * 4), 3)), age);
        for (Thing t : HOME) { double g = (wake - t.at + 2) / 9; if (t.n.equals("gate") || t.n.equals("menhir")) g = 1; dusk(t.n.equals("gate") && stage < 2 ? "gate_asleep" : t.n, t.x, height(t.x, t.z), t.z, t.yaw, t.k, g, age); }
        for (int i = 0; i < 2600 && tufts > 0; i++) { double a = i * 2.39996, d = 7.5 + Math.sqrt(i / 2600.0) * tufts, x = d * Math.sin(a) + rnd(i, 1, 495), z = d * Math.cos(a) + rnd(i, 2, 495); double w = woken(x, z, wake); if (BARE && x > -3 && x < 3.5 && z > 25 && z < 31 || way(x, z) < 1.3 || lake(x, z) || w < .1) continue; double q = rnd(i, 3, 495); tuft(x, height(x, z), z, (.3 + .45 * rnd(i, 4, 495)) * w, q < .6 ? 0x3C7C84 : q < .85 ? 0x5A58A4 : 0x8A5AA0, q < .08 ? 0xFFB8FFF0 : q > .96 ? 0xFFF0B0E0 : 0); }
        homeLand(wake, age); homeSky(age); curtain(age);
        if (alive) for (int i = 0; i < 140; i++) { double a = i * 2.39996, d = 4 + 26 * rnd(i, 1, 496); if (d > wake) continue; shine(d * Math.sin(a) + .6 * Math.sin(age * .02 + i), .5 + 5 * rnd(i, 2, 496) * rnd(i, 3, 496) + .5 * Math.sin(age * .03 + i * 2), d * Math.cos(a) + .6 * Math.cos(age * .017 + i), .10 + .07 * rnd(i, 4, 496), i % 4 == 0 ? 0xE0A0E8 : 0x90F0F0, .7 + .7 * Math.sin(age * .07 + i * 1.7)); }
    }
    static void treeAt(int s, double up, float age) throws Exception { if (up >= 1) { dusk("tree" + s, 0, 0, 0, 0, 1, 1, age); return; } DUSK_UP = up; dusk("tree" + s, 0, 0, 0, 0, 1, 1, age); DUSK_UP = 1; }
    static double DUSK_UP = 1;
    /** People of the home; where each of them works. */
    static void homeFolk(float age) throws Exception {
        worker(2, -9.2, 8.6, 130, age, 0, 0, 1, 0); worker(0, 11.6, 10.3, -150, age, 0, 0, 1, 0);
        Shade e = new Shade(); e.work = 1; SHADE.get(1).prepareMobModel(e, 0, 0, 0); SHADE.get(1).setupAnim(e, 0, 0, age, 0, 0); entity(SHADES[1], "shade_scout", 160, 128, 20.2, 5.95, -10.6, 12, 1, false);
        if (SHAWL == null) SHAWL = new com.snowikss.fadedworld.client.model.ShawledModel<Shade>(com.snowikss.fadedworld.client.model.ShawledModel.createBodyLayer().bakeRoot());
        Shade w = new Shade(); SHAWL.prepareMobModel(w, 0, 0, 0); SHAWL.setupAnim(w, 0, 0, age, 10, 0); entity(SHAWL.root(), "shawled", 256, 192, .6, 0, 17.6, 14, 1.05, false);
    }
    static com.snowikss.fadedworld.client.model.ShawledModel<Shade> SHAWL;
    static void night(double[] lampAt) { tint = new double[]{.80, .86, 1.16}; ambient = .80F; edgeGlow = 1; lampTint = new double[]{.55, .9, 1.1}; lamp = lampAt; }
    /** 0: from the door of the tree, 1: the whole world from the air, 2: first day. */
    static BufferedImage homeShot(int k, int w, int h) throws Exception {
        if (k == 1) { begin(w, h, new double[]{70, 78, 150}, new double[]{4, -6, 2}, 44, 0); night(null); CURTAIN = .45; homeWorld(200, 3, 30, false, 0); homeFolk(30); return end(); }
        begin(w, h, k == 0 ? new double[]{-5.5, 6.2, 39} : k == 2 ? new double[]{-5.5, 6.2, 39} : new double[]{-4.5, 2.4, 26}, k == 0 || k == 2 ? new double[]{.5, 8.6, 0} : new double[]{0, 4.6, 8}, 50, 0); night(new double[]{2, 4, 20, 1.1});
        homeWorld(k == 2 ? 0 : 200, k == 2 ? 0 : 3, 30, k != 2, 32); if (k != 2) homeFolk(30); return end();
    }
    /** The first day, the land wakes, people come, and then the whole world from above. 25 frames a second, 0..430. */
    static BufferedImage homeFilm(int f) throws Exception {
        float age = f * 20 / 25F; double wake = f < 25 ? 0 : 2 + 130 * Math.pow((f - 25) / 190.0, 1.7), stage = f < 70 ? 0 : f < 135 ? 1 + Math.min(.99, (f - 70) / 60.0) : 2 + (f - 135) / 60.0;
        double up = ease((f - 290) / 125.0), sway = ease(f / 290.0);
        double[] from = {-9 + 9 * sway + 62 * up, 5.2 - 1.6 * sway + 76 * up, 41 - 11 * sway + 112 * up}, at = {.3 + 3 * up, 7.6 + 1.2 * sway - 13.5 * up, 2 * up};
        begin(1280, 720, from, at, 52 - 7 * up, 0); night(new double[]{2, 4, 20, Math.min(1.1, wake * .04)}); CURTAIN = .8 - .35 * up;
        homeWorld(wake, stage, age, up < .5, up < .6 ? 32 : 0); if (f > 150) homeFolk(age);
        for (int c : new int[]{70, 135}) if (f >= c && f < c + 34) { double q = (f - c) / 34.0; shine(0, 9, 0, 10 + 14 * q, 0x9ADCF8, 1.1 * (1 - q) * (1 - q)); for (int i = 0; i < 60; i++) { double a = i * 2.39996, d = (5 + 12 * rnd(i, 1, 497)) * Math.sqrt(q) + 3; shine(d * Math.sin(a), 2 + 22 * rnd(i, 2, 497) * Math.sqrt(q), d * Math.cos(a), .35 * (1 - q) + .05, i % 3 == 0 ? 0xF0C0F0 : 0xB0F0FF, 2.4 * (1 - q)); } }
        return end();
    }
    /** The little one finds a piece of the night. 25 frames a second, 0..235. */
    static BufferedImage littleFilm(int f) throws Exception {
        plan(); HOME.removeIf(t -> Math.hypot(t.x + 5, t.z - 21) < 5.5 || t.x > -6 && t.x < 8 && t.z > 20 && t.z < 32 && !t.n.equals("lamp"));
        float age = f * .8F; double in = Math.min(1, f / 78.0), out = Math.max(0, (f - 176) / 90.0), x = 5.6 - 5.35 * in - 3.6 * out, z = 25 - 2.2 * out, yaw = 90 - 62 * ease((f - 128) / 16.0) + 84 * ease((f - 164) / 14.0);
        float walk = (1 - ease((f - 74) / 6.0)) + ease((f - 172) / 6.0), work = ease((f - 92) / 14.0) * (1 - ease((f - 118) / 12.0)), load = ease((f - 112) / 6.0), look = -28 * ease((f - 138) / 8.0) * (1 - ease((f - 158) / 8.0)) + 40 * ease((f - 20) / 10.0) * (1 - ease((f - 44) / 10.0));
        double cx = .9 - .5 * ease(f / 235.0); begin(1280, 720, new double[]{cx, 1.35, 29.6}, new double[]{cx - .9, .80, 24}, 33, 0); night(new double[]{-4, 2.2, 23, .8});
        homeWorld(200, 3, age, true, 32); dusk("pool2", -5, 0, 20.6, -14, 1, 1, age);
        if (load < .5) { dusk("piece", -.42, 0, 25, 30, 1, 1, age); for (int i = 0; i < 7; i++) { double q = (age * .018 + i / 7.0) % 1; shine(-.42 + .3 * Math.sin(i * 2.4 + age * .03), .15 + .9 * q, 25 + .3 * Math.cos(i * 2.4), .03, 0xC8E8FF, 1.6 * Math.sin(Math.PI * q)); } }
        little(x, z, yaw, age, age * .29F, walk, work, load, look); if (load > .5) shine(x - .3 * Math.sin(Math.toRadians(yaw)), .42, z + .34 * Math.cos(Math.toRadians(yaw)), .5, 0x88B8FF, .5);
        return end();
    }
    // ---- the vertical Short about the nameless one, 30 frames a second; cut by tools/nameless_cut.py
    static final int[] SHORT = {0, 75, 198, 345, 570};
    static double span(double f, double a, double b) { return ease((f - a) / (b - a)); }
    static BufferedImage shortFilm(int f, int w, int h) throws Exception {
        plan(); HOME.removeIf(t -> Math.hypot(t.x + 5, t.z - 21) < 5.5 || t.x > -7 && t.x < 9 && t.z > 12.8 && t.z < 34);
        int k = 0; while (k < 3 && f >= SHORT[k + 1]) k++; int g = f - SHORT[k]; float age = f * 20 / 30F + 60;
        if (k == 0) {                                                   // who is it
            double in = span(g, 0, 75); begin(w, h, new double[]{.25, .95, 21.0 - .45 * in}, new double[]{0, .76, 17}, 30, 0); night(new double[]{1.2, 2.2, 20, .9});
            homeWorld(200, 3, age, true, 32); little(0, 17, -4, age, 0, 0, 0, 0, (float) (-46 * (1 - span(g, 8, 18)) + 34 * span(g, 46, 54) * (1 - span(g, 62, 70))));
        } else if (k == 1) {                                            // everybody else has one
            double x = -4.2 + 2.6 * (span(g, 22, 32) + span(g, 50, 60) + span(g, 78, 90)), low = span(g, 78, 92);
            begin(w, h, new double[]{x + .2, 1.5 - .45 * low, 20.6 - 1.2 * low}, new double[]{x, 1.2 - .42 * low, 14}, 33, 0); night(new double[]{x + 1, 2.6, 18, .9});
            homeWorld(200, 3, age, true, 32); int[] who = {1, 2, 0};
            for (int i = 0; i < 3; i++) worker(who[i], -4.2 + 2.6 * i, 14, 6, age + i * 23, 0, 0, 0, 0);
            float hop = (float) (span(g, 74, 76) * (1 - span(g, 96, 100))); double lx = 3.6 + 1.9 * (1 - Math.min(1, Math.max(0, (g - 74) / 24.0)));
            little(lx, 14.3, 84 - 88 * span(g, 96, 104), age, age * .32F, hop, 0, 0, (float) (30 * span(g, 106, 110)) * (float) (1 - span(g, 116, 120)));
        } else if (k == 2) {                                            // what it has found
            double in = Math.min(1, g / 46.0), x = 1.9 - 1.65 * in; float walk = (float) (1 - span(g, 43, 47)), work = (float) (span(g, 56, 66) * (1 - span(g, 82, 92))), load = ease((g - 77) / 5.0);
            double near = span(g, 88, 120), cx = .35 - .2 * near; begin(w, h, new double[]{cx + .3, 1.5 - .25 * near, 30.4 - 1.5 * near}, new double[]{cx - .25, .84 - .14 * near, 24}, 32, 0); night(new double[]{-3, 2.2, 24, .9});
            homeWorld(200, 3, age, true, 32); dusk("pool2", -5, 0, 20.6, -14, 1, 1, age);
            if (load < .5) { dusk("piece", -.42, 0, 25, 30, 1, 1, age); for (int i = 0; i < 9; i++) { double q = (age * .018 + i / 9.0) % 1; shine(-.42 + .3 * Math.sin(i * 2.4 + age * .03), .15 + 1.1 * q, 25 + .3 * Math.cos(i * 2.4), .035, 0xC8E8FF, 1.8 * Math.sin(Math.PI * q)); } }
            double yaw = 90 - 70 * span(g, 94, 108); little(x, 25, yaw, age, age * .32F, walk, work, load, 0);
            if (load > .5) { double a = Math.toRadians(yaw); shine(x - .3 * Math.sin(a), .42, 25 + .34 * Math.cos(a), .5, 0x88B8FF, .5); }
            for (int i = 0; i < 26 && g >= 77 && g < 103; i++) { double q = (g - 77) / 26.0, a = i * 2.4; shine(x - .35 + .9 * Math.sin(a) * Math.sqrt(q), .5 + 1.1 * rnd(i, 1, 701) * Math.sqrt(q), 25 + .9 * Math.cos(a) * Math.sqrt(q), .05, 0xC8E8FF, 2.2 * (1 - q)); }
        } else {                                                        // and it is for you
            double in = Math.min(1, g / 84.0), z = 12.4 + 9.0 * in, near = span(g, 84, 224); float walk = (float) (1 - span(g, 80, 85));
            begin(w, h, new double[]{.3 - .2 * near, 1.05, 26.2 - .55 * near}, new double[]{0, 1.2 - .42 * span(g, 30, 100), 20}, 34, 0); night(new double[]{1, 2.3, z + 2.6, .9});
            homeWorld(200, 3, age, true, 32); double sway = .22 * Math.sin(g * .09) * walk, give = span(g, 92, 102);
            little(sway, z + .18 * give, 0, age, age * .32F, walk, (float) (.22 * give * (1 - span(g, 128, 142))), 1, (float) (20 * span(g, 150, 158) * (1 - span(g, 168, 176))));
            shine(sway, .42, z + .42 + .18 * give, .5 + .12 * give * (1 + .3 * Math.sin(age * .2)), 0x88B8FF, .5 + .2 * give);
        }
        return end();
    }
    // ---- the flight past the nameless ones, vertical, 30 frames a second, 0..480; cut by tools/flight_cut.py
    /** x, z, yaw, job, colour, rest (1 sleeps, 2 plays), its own time. */
    static final double[][] FLIGHT = {{-3.6, 15.6, 8, 1, 0, 0, 6}, {-3.0, 17.3, -6, 3, 1, 0, 20}, {-1.7, 18.3, -105, 2, 2, 0, 0}, {-1.5, 20.1, -50, 0, 1, 1, 9}, {.1, 20.9, -125, 4, 1, 0, 3}, {.2, 22.7, -48, 0, 2, 2, 5}, {1.5, 23.8, -30, 5, 2, 0, 40}, {1.9, 25.7, -50, 6, 0, 0, 50}};
    /** Where they come to look at you, and when they set off and arrive; the sleeper stays where it is. */
    static final double[][] FLOCK = {{-1.05, 25.5, 316, 392}, {-1.75, 24.3, 318, 388}, {-.45, 24.4, 322, 386}, null, {.75, 24.3, 326, 384}, {.2, 25.9, 334, 390}, {1.95, 24.2, 346, 380}, {1.45, 25.45, 352, 382}};
    static double[] along(double s) { s = Math.max(0, Math.min(6.999, s)); int i = (int) s; double q = s - i, x = 0, z = 0; for (int j = -1; j < 3; j++) { double[] p = FLIGHT[Math.max(0, Math.min(7, i + j))]; double w = new double[]{(1 - q) * (1 - q) * (1 - q), 3 * q * q * q - 6 * q * q + 4, -3 * q * q * q + 3 * q * q + 3 * q + 1, q * q * q}[j + 1] / 6; x += p[0] * w; z += p[1] * w; } return new double[]{x, z}; }
    static BufferedImage flightFilm(int f, int w, int h) throws Exception {
        plan(); HOME.removeIf(t -> t.x > -7.5 && t.x < 8 && t.z > 13 && t.z < 36);
        float age = f * 20 / 30F; double s = -.15 + 7.15 * Math.min(1, f / 345.0), out = ease((f - 312) / 78.0), still = Math.max(0, f - 360) / 120.0, weave = Math.sin(s * 1.5);
        double[] p = along(s + .1), q = along(s - .1); double in = 1 - ease(f / 40.0), cx = p[0] + 2.85 - .5 * in + .35 * weave, cz = p[1] + 1.35 + .25 * Math.cos(s * 1.5), cy = .98 + .12 * Math.sin(s * 1.1);
        double[] from = {cx + (.2 - cx) * out, cy + (1.5 - cy) * out, cz + (30.6 + .35 * still - cz) * out}, at = {q[0] + .1 + (.1 - q[0]) * out, .66 + (4.1 - .66) * out, q[1] + (19 - q[1]) * out};
        begin(w, h, from, at, 41 + 31 * out, 0); night(new double[]{p[0] + 1.2, 2.5, p[1] + 2.0, .95});
        BARE = true; homeWorld(200, 3, age, true, 32); BARE = false;
        dusk("piece", -3.72, 0, 16.4, 10, 1, 1, age); dusk("blooms", -3.75, 0, 18.1, 0, .9, 1, age); dusk("menhir", -3.0, 0, 20.4, 30, .7, 1, age); dusk("blooms", 2.6, 0, 21.2, 80, .8, 1, age); dusk("lamp", 4.6, 0, 22.0, -60, 1, 1, age);
        for (int i = 0; i < 3; i++) prop(.35 + .32 * i, 0, 20.0 - .0 * i, .6 + .32 * i, .62 + .12 * (i % 2), 20.22, 0x5A4A78, 0, 3); prop(.25, .30, 20.22, 1.3, .42, 20.3, 0x7A68A0, 0, 3);
        for (int i = 0; i < 8; i++) { double[] b = FLIGHT[i], g = FLOCK[i]; LITTLE_JOB = (int) b[3]; LITTLE_DYE = (int) b[4]; LITTLE_REST = (int) b[5];
            double x = b[0], z = b[1], yaw = b[2], go = 0, walk = 0;
            if (g != null) { double k = Math.max(0, Math.min(1, (f - g[2]) / (g[3] - g[2]))); go = ease((f - g[2] + 8) / 8.0); walk = k <= 0 ? 0 : ease((g[3] + 4 - f) / 5.0); x += (g[0] - b[0]) * k; z += (g[1] - b[1]) * k;
                double way = Math.toDegrees(Math.atan2(b[0] - g[0], g[1] - b[1])), you = Math.toDegrees(Math.atan2(g[0] - .2, 30.6 - g[1])); yaw += (way - yaw) * go; yaw += (you + 7 * Math.sin(i * 2.3) - yaw) * ease((f - g[3] + 6) / 10.0); }
            LITTLE_IDLE = b[5] == 1 ? 1 : b[5] == 2 ? (float) (1 - go) : 0;
            little(x, z, yaw, age + (float) b[6], (float) (f * Math.PI / 15 / 1.1), (float) walk, b[5] > 0 ? 0 : (float) (1 - go), b[5] == 2 ? (float) go : 0, 0); }
        LITTLE_JOB = LITTLE_DYE = LITTLE_REST = 0; LITTLE_IDLE = 0;
        for (int i = 0; i < 26; i++) shine(-5 + 9 * rnd(i, 1, 88) + .3 * Math.sin(age * .03 + i), .3 + 2.2 * rnd(i, 2, 88), 15 + 12 * rnd(i, 3, 88), .03, 0xC8E8FF, 1.1 + .5 * Math.sin(age * .1 + i));
        return end();
    }
    // ---- the insides of the Light's houses, tools/models/candlerooms.py
    static final String[] LOOT = {"candlestick", "honey", "clock", "mirror", "pie", "musicbox", "egg", "bell"};
    /** One house without its near wall: side -1 and 1 look at the long walls, 0 comes in by the door. open: what was searched, and nothing is left. */
    static BufferedImage lightRoom(String n, int side, boolean open, float age, int w, int h) throws Exception {
        double[] c = side == 0 ? new double[]{.1, 2.5, 7.0} : new double[]{side * 3.9, 2.0, 1.5}, a = side == 0 ? new double[]{0, 1.15, 0} : new double[]{-side * 1.9, 1.15, -.12};
        begin(w, h, c, a, side == 0 ? 46 : 50, 0x1A1210); tint = new double[]{1.08, .98, .86}; lampTint = new double[]{1.1, .8, .5}; lamp = new double[]{0, 2.5, 0, .9}; ambient = .80F; edgeGlow = 0; NEAR = .02;
        for (double x = -3.5; x < 3.5; x += .5) for (double z = -3.5; z < 3.5; z += .5) { double x0 = x, z0 = z; quad(new double[][]{{x, 0, z}, {x + .5, 0, z}, {x + .5, 0, z + .5}, {x, 0, z + .5}}, new double[][]{{x, z}, {x + .5, z}, {x + .5, z + .5}, {x, z + .5}}, (u, v) -> { int b = (int) Math.floor(u * 3), px = (int) Math.floor(v * 4 + rnd(b, 1, 611) * 9), py = (int) Math.floor(u * 16); return u * 3 - b < .09 ? 0xFF4A2E20 : tone(mix(0x8A5E3C, 0xBC8A58, .55 * rnd(px, b, 612) + .45 * rnd(px, py, 613)), 1); }, shade(new double[]{0, 1, 0}, new double[]{x, 0, z}), 0); }
        NEAR = side == 0 ? 3.7 : 2.55; dusk("house_" + n, 0, 0, 0, 0, 1, 1, age); CUT = side; dusk("room_" + n, 0, 0, 0, 0, 1, 1, age); int k = n.equals("tall") ? 0 : n.equals("stub") ? 2 : 5;
        for (String l : java.nio.file.Files.readAllLines(java.nio.file.Path.of("mod/src/main/resources/assets/fadedworld/houses/candle_room_" + n + "_places.txt"))) {
            if (l.startsWith("#") || l.startsWith("use_")) continue; String[] q = l.split(" "); String t = q[0];
            if (t.equals("loot")) { if (open) { k++; continue; } t = "loot_" + LOOT[k++ % 8]; } else if (open) t += t.equals("chest") ? "_empty" : "_open";
            dusk(t, -Double.parseDouble(q[1]), Double.parseDouble(q[2]), -Double.parseDouble(q[3]), Double.parseDouble(q[4]) + 180, 1, 1, age);
        }
        CUT = 0; for (int i = 0; i < 14; i++) shine(4.6 * (rnd(i, 1, 601) - .5) + .1 * Math.sin(age * .03 + i), .4 + 2.2 * rnd(i, 2, 601), 4.6 * (rnd(i, 3, 601) - .5), .025, 0xFFD890, .9);
        NEAR = .02; return end();
    }
    // ---- the Darkness at home, tools/models/duskroom.py
    static final class Home extends net.minecraft.world.entity.Entity implements com.snowikss.fadedworld.client.model.ShadeWorker { float talk, listen, busy; int chore; public float workAmount(float p) { return talk; } public float loadAmount(float p) { return listen; } public int chore() { return chore; } public float choreAmount(float p) { return busy; } }
    static com.snowikss.fadedworld.client.model.ShawledModel<Home> LADY;
    static void lady(int chore, float busy, double x, double z, double yaw, float age, float swing, float walk, float look) throws Exception {
        if (LADY == null) LADY = new com.snowikss.fadedworld.client.model.ShawledModel<Home>(com.snowikss.fadedworld.client.model.ShawledModel.createBodyLayer().bakeRoot());
        Home e = new Home(); e.chore = chore; e.busy = busy; LADY.prepareMobModel(e, swing, walk, 0); LADY.setupAnim(e, swing, walk, age, look, 0); entity(LADY.root(), "shawled", 256, 192, x, LADY_Y, z, yaw, 1, false);
    }
    /** Where she stands for it and which way she looks (x, z, yaw), and the camera for it. */
    static final double[][] CHORE = {{0, 0, 0}, {1.79, .38, -78}, {-.1, .5, -14}, {0, 0, 0}, {-2.20, .47, -102}, {-1.30, -.52, 112}, {-1.31, -1.74, 143}};
    static final double[][] CHORE_CAM = {{}, {2.75, 2.05, 2.9, 1.95, 1.5, .25}, {1.3, 1.9, 2.9, -.25, 1.0, .1}, {}, {.1, 1.9, 1.3, -2.1, .95, .45}, {-3.5, 2.2, .3, -1.45, 1.45, -.65}, {-3.5, 2.1, -.75, -1.3, 1.85, -1.95}};
static BufferedImage poseShot() throws Exception {
        begin(2000, 1300, new double[]{0, 2.2, 15}, new double[]{0, .1, 0}, 31, 0x3A3658); ambient = 1;
        int[] c = {1, 3, 3, 5, 5, 4, 6}; float[] t = {12, 50, 142, 55, 135, 10, 16};
        for (int i = 0; i < 7; i++) for (int j = 0; j < 2; j++) { LADY_Y = j == 0 ? 1.1 : -1.9; lady(c[i], 1, -4.9 + 1.63 * i, 0, j == 0 ? 15 : 80, t[i], 0, 0, 0); } LADY_Y = .09;
        return end();
    }
    static double LADY_Y = .09;
    static BufferedImage roomFilm(int f) throws Exception {
        int[] shot = {9, 2, 1, 5, 6, 3, 4}, len = {80, 75, 110, 110, 70, 100, 115}; float[] from = {0, 68, 72, 12, 0, 10, 150}; int i = 0; while (f >= len[i]) f -= len[i++];
        PAN = (f / (double) len[i] - .5) * (i == 0 ? .9 : .7); return roomShot(shot[i], from[i] + .8F * f, 1280, 720);
    }
    static double PAN = 0;
    static BufferedImage roomShot(int c, float age, int w, int h) throws Exception {
        if (c == 3) {
            begin(w, h, new double[]{10.4 + .5 * PAN, 2.1, 8.2 + PAN}, new double[]{7.0, 1.25, 9.7}, 52, 0); night(new double[]{9, 2.5, 9, .8}); homeWorld(200, 3, age, true, 32); LADY_Y = .0; lady(3, 1, 6.7, 9.9, -125, age, 0, 0, 0); LADY_Y = .09;
            double q = age % 150; if (q > 32 && q < 118) for (int i = 0; i < 26; i++) { double g = (age * .07 + i / 26.0) % 1; shine(7.52 + .28 * g + .02 * Math.sin(i * 5), 1.13 - 1.0 * g * g, 9.33 - .2 * g, .035 + .01 * g, 0x9AE8FF, 1.5); }
            return end();
        }
        double[] k = c == 9 ? new double[]{.2, 2.9, 6.8, 0, 1.3, -.6} : CHORE_CAM[c]; begin(w, h, new double[]{k[0] + PAN * (c == 6 ? .3 : 1), k[1], k[2] + PAN * (c == 6 || c == 5 ? .5 : 0)}, new double[]{k[3], k[4], k[5]}, c == 9 ? 48 : 56, 0x0C0A1C);
        night(new double[]{.4, 2.9, .3, .9}); edgeGlow = 0; ambient = .84F; NEAR = c == 9 ? 4.3 : c == 1 ? 1.5 : c == 5 ? 1.1 : c == 6 ? 1.95 : .05;
        NEAR = .02; for (double x = -4; x < 4; x += .5) for (double z = -4; z < 4.5; z += .5) { double x0 = x, z0 = z; quad(new double[][]{{x, .072, z}, {x + .5, .072, z}, {x + .5, .072, z + .5}, {x, .072, z + .5}}, new double[][]{{x, z}, {x + .5, z}, {x + .5, z + .5}, {x, z + .5}}, (u, v) -> { int b = (int) Math.floor(v * 3.2), px = (int) Math.floor(u * 4 + rnd(b, 1, 511) * 9), py = (int) Math.floor(v * 16); return v * 3.2 - b < .09 ? 0xFF3A3052 : tone(mix(0x7C7092, 0xA89CB8, .55 * rnd(px, b, 512) + .45 * rnd(px, py, 513)), 1); }, shade(new double[]{0, 1, 0}, new double[]{x, 0, z}), 0); } NEAR = c == 9 ? 4.3 : c == 1 ? 1.5 : c == 5 ? 1.1 : c == 6 ? 1.95 : .05;
        dusk("tree1", 0, 0, 0, 0, 1, 1, age); dusk("hearth", 0, 0, 0, 0, 1, 1, age); NEAR = .02;
        int a = c == 9 ? 2 : c; lady(a, 1, CHORE[a][0], CHORE[a][1], CHORE[a][2], age, 0, 0, 0);
        if (a == 1) steam(2.36, 1.28, .5, age); if (a == 5) { STEAM = .3; steam(-1.9, 1.1, -.85, age); STEAM = 1; }; if (a == 2) for (int i = 0; i < 14; i++) { double q = (age * .02 + i / 14.0) % 1, g = rnd(i, 4, 502) * 6.28; shine(CHORE[2][0] + .1 + (.5 + .5 * q) * Math.sin(g), .12 + .35 * q, CHORE[2][1] + .7 + (.3 + .4 * q) * Math.cos(g), .03 + .05 * q, 0xC8B8FF, .8 * Math.sin(Math.PI * q)); }
        for (int i = 0; i < 26; i++) shine(5.2 * (rnd(i, 1, 501) - .5) + .2 * Math.sin(age * .03 + i), .4 + 3 * rnd(i, 2, 501) + .2 * Math.sin(age * .04 + 2 * i), 5.2 * (rnd(i, 3, 501) - .5), .035, 0xB8E8FF, 1.1 + .6 * Math.sin(age * .08 + i));
        return end();
    }
    static double STEAM = 1;
    static void steam(double x, double y, double z, float age) { for (int i = 0; i < 12; i++) { double q = (age * .012 + i / 12.0) % 1; shine(x + .12 * Math.sin(age * .04 + i * 2) * (1 + q), y + .9 * q, z + .12 * Math.cos(age * .05 + i * 3) * (1 + q), .12 + .22 * q, 0xB8A8F0, STEAM * .55 * Math.sin(Math.PI * q)); } }
    static boolean wide = Boolean.getBoolean("wide");
    static BufferedImage villageFilm(int f) throws Exception {
        float age = f * 20 / 25F, hush = ease((f - 168) / 12.0);
        double in = ease(f / 245.0), push = ease((f - 168) / 40.0);
        if (wide) { double k = ease(f / 250.0); begin(1280, 720, new double[]{-5.5 + 5.2 * k, 8.6 - 5.6 * k, 20.5 - 6.5 * k}, new double[]{.4, 5.0 - 1.6 * k, -6}, 42, 0); hush = 0; }
        else begin(1280, 720, new double[]{-.5 + .6 * in, 1.75, 8.9 - .7 * in - .9 * push}, new double[]{.05 * in, 1.62, 0}, 28.5, 0);
        for (int y = 0; y < H; y++) { double k = Math.min(1, y / (H * .62)), q = k * k; float r = (float) (38 + 178 * q), g = (float) (34 + 84 * q), b = (float) (64 + 12 * q);
            for (int x = 0; x < W; x++) { double e = 1 - .25 * Math.abs(x / (double) W - .55); int i = (y * W + x) * 3; color[i] = (float) (r * e); color[i + 1] = (float) (g * e); color[i + 2] = (float) (b * e); } }
        tint = new double[]{1, .9, .82}; ambient = .80F - .10F * hush; lamp = new double[]{.2, 2.7, 3.2, .75 + .03 * Math.sin(age * .5)};
        for (int i = 0; i < 90; i++) { double x = -34 + 68 * rnd(i, 1, 81), y = 9 + 20 * rnd(i, 2, 82); shine(x, y, -34, .10 + .12 * rnd(i, 3, 83), 0xFFE8C8, .5 + .5 * Math.sin(age * .08 + i * 2)); }
        street(0, -4, wide ? 31 : 15);
        // roofs against the sky, far off: only their outline, the houses themselves are not made yet
        double[][] roofs = {{-9.5, 3.4, 2.2}, {-6.0, 2.6, 1.6}, {-3.2, 3.6, 2.0}, {.4, 2.7, 1.8}, {3.6, 3.8, 2.1}, {7.2, 2.8, 2.2}, {10.4, 3.5, 2}};
        for (int i = 0; i < roofs.length; i++) { double x = roofs[i][0] * 2.6, t = roofs[i][1] * 2.1, w = roofs[i][2] * 1.9, z = -27 - i % 2; int c = i % 2 == 0 ? 0xFF4A2F38 : 0xFF5E3A3C;
            quad(new double[][]{{x - w, 0, z}, {x + w, 0, z}, {x + w, t * .62, z}, {x - w, t * .62, z}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> c, new double[]{1, 1, 1}, 0);
            quad(new double[][]{{x - w - .3, t * .6, z + .05}, {x + w + .3, t * .6, z + .05}, {x + .25, t * 1.25, z + .05}, {x - .25, t * 1.25, z + .05}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> c - 0x0A0806, new double[]{1, 1, 1}, 0);
            for (int j = 0; j < 2; j++) { double wx = x - w * .45 + j * w * .9, wy = t * .36; quad(new double[][]{{wx - .16, wy - .22, z + .1}, {wx + .16, wy - .22, z + .1}, {wx + .16, wy + .22, z + .1}, {wx - .16, wy + .22, z + .1}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> Math.abs(u - .5) < .07 || Math.abs(v - .5) < .05 ? 0xFF6A3A24 : 0xFFFFC46A, new double[]{1, 1, 1}, 0); shine(wx, wy, z + .2, .8, 0xFF9A40, .5); } }
        house(0, -7.6, -9.2, 24, age); house(1, .7, -13.2, -3, age); house(2, 8.6, -9.0, -24, age);
        // posts, a rope of little lights between them
        double[][] posts = {{-4.1, -2.4}, {0 - 1.25, -3.2}, {1.15, -3.2}, {4.1, -2.4}};
for (double[] p : posts) house(3, p[0], p[1], 0, age);
        for (int i = 0; i < 3; i++) { double[] a = posts[i], b = posts[i + 1]; double[] old = null;
            for (int j = 0; j <= 10; j++) { double k = j / 10.0, y = 3.0 - 1.9 * k * (1 - k) * (i == 1 ? .6 : 1) + .02 * Math.sin(age * .07 + j), sw = .05 * Math.sin(age * .06 + j * .8 + i); double[] p = {a[0] + (b[0] - a[0]) * k, y, a[1] + (b[1] - a[1]) * k + sw};
                if (old != null) { double[] o = old; quad(new double[][]{{o[0], o[1] - .018, o[2]}, {p[0], p[1] - .018, p[2]}, {p[0], p[1] + .018, p[2]}, {o[0], o[1] + .018, o[2]}}, new double[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}, (u, v) -> 0xFF4A3026, new double[]{1, 1, 1}, 0); }
                old = p;
                if (j % 2 == 1) { double q = (.92 + .08 * Math.sin(age * .4 + j * 3 + i)) * (1 - .55 * hush); prop(p[0] - .055, p[1] - .2, p[2] - .055, p[0] + .055, p[1] - .06, p[2] + .055, j % 4 == 1 ? 0xFFD080 : 0xFFB45C, q, 9); prop(p[0] - .07, p[1] - .07, p[2] - .07, p[0] + .07, p[1] - .02, p[2] + .07, 0xB07A30, 0, 8); shine(p[0], p[1] - .13, p[2] + .1, .42, 0xFF9C3C, .55 * q); } } }
        // the breath of the big candles: light on the air, sparks going up
        for (double[] c : new double[][]{{-5.43, 11.9, -9.5, 2.6}, {.9, 9.6, -13.2, 3.4}, {10.44, 9.1, -10.1, 2.3}}) {
            shine(c[0], c[1], c[2] + 1, c[3] * (1 + .04 * Math.sin(age * .4 + c[0])), 0xFF9A3C, .42);
            for (int i = 0; i < 9; i++) { double t = age * .011 + rnd(i, (int) c[3], 91), q = t - Math.floor(t); shine(c[0] + .9 * q * Math.sin(i * 2 + age * .03), c[1] + .4 + 3.2 * q, c[2] + .9 * q * Math.cos(i * 3), .07, 0xFFB860, 2.2 * (1 - q)); }
        }
        // the three of them
        double go = 118, a = Math.min(f, go) / go, lx = -4.9 + 3.35 * a; float stopL = ease((go - f) / 8);
        double gb = 138, b = Math.max(0, Math.min(f - 14, gb - 14)) / (gb - 14), bx = 5.0 - 3.35 * b; float stopB = f < 14 ? 1 : ease((gb - f) / 8);
        candle(1, .12, -1.15, 8 + 10 * Math.sin(age * .02) * (1 - hush) - 10 * hush, age + 40, 0, 0, .5F * hush, 0, 0);
        candle(0, lx, .1, -56 + 50 * ease((f - go + 8) / 20), age, (float) ((lx + 4.9) * 4), stopL, .5F * hush, 0, -6 * hush);
        candle(2, bx, .55, 56 - 48 * ease((f - gb + 8) / 20), age + 17, (float) ((5.0 - bx) * 4), stopB, .5F * hush, 0, 5 * hush);
        // dust in the warm air, sparks from the flames
        for (int i = 0; i < 46; i++) { double t = age * .012 * (.5 + rnd(i, 1, 71)) * (1 - .0 * hush) + rnd(i, 2, 72), y = .2 + 3.2 * (t - Math.floor(t)), x = -5 + 10 * rnd(i, 3, 73) + .3 * Math.sin(age * .03 + i), z = -2.5 + 5.5 * rnd(i, 4, 74); shine(x, y, z, .028 + .03 * rnd(i, 5, 75), 0xFFC878, 1.5 * Math.sin(Math.PI * (t - Math.floor(t))) * (1 - .5 * hush)); }
        return end();
    }
    static BufferedImage candlePose(int k, int pose, double yaw) throws Exception {
        begin(400, 520, new double[]{.1, 1.9, 7.5}, new double[]{.1, 1.62, 0}, 29, 0x3A2A30);
        ambient = .96F; tint = new double[]{1, .93, .84}; lamp = new double[]{1.8, 2.8, 2.8, .45};
        street(0, 0, 3);
        candle(k, 0, 0, yaw, 31 + pose * 7, pose * 1.1F, pose > 0 && pose < 3 ? 1 : 0, pose == 3 ? 1 : 0, pose == 4 ? 1 : 0, 0);
        return end();
    }

    static BufferedImage candleShot(int k, double yaw, int w, int h) throws Exception {
        double tall = new double[]{3.0, 2.3, 2.3}[k];
        begin(w, h, new double[]{k == 2 ? .25 : 0, tall * .62, 6.4}, new double[]{k == 2 ? .25 : 0, tall * .48, 0}, new double[]{31, 25, 23}[k], 0x3A2A30);
        ambient = .92F; tint = new double[]{1, .93, .84}; lamp = new double[]{1.8, 2.8, 2.8, .45};
        street(0, 0, 3);
        entity(folkMesh(k), FOLK[k], FOLK_TEX[k][0], FOLK_TEX[k][1], 0, 0, 0, yaw, 1, false);
        return end();
    }

    static BufferedImage radiantShot(String name, String pose, double yaw, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.9, 6.4}, new double[]{0, 1.5, 0}, 38, 0x17131F);
        ambient = .95F; lamp = new double[]{1.5, 2.6, 2.6, .3};
        ground("gloom_grass_top", 0, 0, 3);
        radiant(name, pose, 0, 0, 0, yaw);
        return end();
    }

    /** The two who do no harm: as they are, and the deer frightened. */
    static BufferedImage gentle() throws Exception {
        begin(1800, 900, new double[]{0, 1.6, 8}, new double[]{0, 1.25, 0}, 24.5, 0x131018);
        ambient = .95F; lamp = new double[]{.3, 2.8, 4, .8};
        ground("gloom_grass_top", 0, 0, 7);
        radiant("moth_deer", "", -2.1, 0, -.2, -54);
        radiant("lamp_cat", "", -.05, 0, 1.2, 24);
        radiant("moth_deer", CALM, 2.05, 0, -.4, 26);
        return end();
    }
    static final String CALM = "wing_r 34 -72 0; wing_l 34 72 0; under_r 4 -66 0; under_l 4 66 0; neck -8 0 0; skull -6 -16 0; arm_l 14 0 0; ear_r 0 0 24; ear_l 0 0 -24; tail -50 0 0";

    static BufferedImage radiants(boolean fight) throws Exception {
        begin(2000, 960, new double[]{0, 1.9, 10.4}, new double[]{0, 1.62, 0}, 26.5, 0x100D15);
        ambient = .92F; lamp = new double[]{.3, 3, 5, .9};
        ground("gloom_grass_top", 0, 0, 8);
        double[] x = {-3.55, -1.3, 1.2, 3.6}, yaw = fight ? new double[]{-38, -52, 8, 30} : new double[]{-14, 46, 6, 16};
        for (int i = 0; i < 4; i++) {
            if (fight && i == 2) for (int k = 0; k < 3; k++) wave(x[i], .03 + k * .01, 0, .75 + k * .45, 1.0 + k * .45, .75 - k * .2, 0xFFC060);
            radiant(RADIANT[i], fight ? FIGHT[i] : "", x[i], 0, 0, yaw[i]);
        }
        return end();
    }

    static BufferedImage workerShot(int kind, double yaw, int w, int h) throws Exception {
        boolean low = kind == 1;
        begin(w, h, new double[]{0, low ? 1.3 : 1.7, 5}, new double[]{0, low ? .75 : 1.4, 0}, low ? 32 : 44, 0x17131F);
        ambient = .95F; lamp = new double[]{1.5, 2.6, 2.6, .3};
        ground("gloom_grass_top", 0, 0, 3);
        worker(kind, 0, 0, yaw);
        return end();
    }

    /** The same three, seen by the Light or by themselves. */
    static BufferedImage workersShot(boolean light) throws Exception {
        begin(1800, 960, new double[]{0, 1.7, 8.2}, new double[]{0, 1.5, 0}, 27.5, light ? 0x0B0C10 : 0x17121F);
        ambient = light ? 1.0F : 1.0F; lamp = light ? new double[]{.5, 3, 4, .45} : new double[]{.6, 2.6, 4.2, .9};
        ground("gloom_grass_top", 0, 0, 7);
        if (light) { weeper(-2.45, 0, 14, 90, 0, 0, false); horde("skulker", 0, 0, .3, 52, 100, 0, 1, 0, 0); glutton(2.3, 0, -14, 157, 0, 0, 0); }
        else { worker(0, -2.45, 0, 14); worker(1, -.1, .2, 48); worker(2, 2.3, 0, -14); }
        return end();
    }

    static GluttonModel glutton = new GluttonModel(GluttonModel.createBodyLayer().bakeRoot());
    static FoldedModel folded = new FoldedModel(FoldedModel.createBodyLayer().bakeRoot());

    static void glutton(double x, double z, double yaw, float age, float walk, float open, float reach) throws Exception {
        GluttonEntity e = new GluttonEntity(); e.open = open; e.reach = reach;
        glutton.prepareMobModel(e, 0, 0, 0);
        glutton.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(glutton.root(), "glutton", 256, 128, x, 0, z, yaw, 1, false);
    }

    static void folded(double x, double z, double yaw, float age, float walk, float heap, float stand) throws Exception {
        FoldedEntity e = new FoldedEntity(); e.heap = heap; e.stand = stand;
        folded.prepareMobModel(e, 0, 0, 0);
        folded.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(folded.root(), "folded", 128, 48, x, 0, z, yaw, 1, false);
    }

    /** a and b: how far the belly is open and the arms raised, or how much of a heap it is and how far it stands. */
    static BufferedImage shadeShot(boolean fat, double yaw, float age, float walk, float a, float b, int w, int h, double dist) throws Exception {
        begin(w, h, new double[]{0, 1.7, dist}, new double[]{0, fat ? 1.5 : 1.75, 0}, 45, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.8, 2.4, 2.8, .6};
        ground("gloom_grass_top", 0, 0, 3);
        if (fat) glutton(0, 0, yaw, age, walk, a, b); else folded(0, 0, yaw, age, walk, a, b);
        return end();
    }

    static BufferedImage riftShot(float sealed, float time, double[] from, double[] at, double fov, int w, int h) throws Exception {
        begin(w, h, from, at, fov, 0x0A0814);
        ambient = .55F; lamp = new double[]{0, 2, .8, .9};
        ground("gloom_grass_top", 0, 0, 14);
        for (double[] t : new double[][]{{-6, -5}, {7, -7}, {-9, 3}, {10, 1}}) {
            solid(move(t[0], 0, t[1]), -4, 0, -4, 4, 80, 4, 0x3A2C24);
            solid(move(t[0], 0, t[1]), -36, 60, -36, 36, 105, 36, 0x24361E);
        }
        double[][] b = mul(move(2.3, 1.501 * .9375, 1.6), new double[][]{{-.9375, 0, 0, 0}, {0, -.9375, 0, 0}, {0, 0, .9375, 0}});
        solid(b, -4, 0, -2, 4, 12, 2, 0x5A6478); solid(b, -4, -8, -4, 4, 0, 4, 0x6B4A34); solid(b, -8, 0, -2, -4, 12, 2, 0x4E586A); solid(b, 4, 0, -2, 8, 12, 2, 0x4E586A); solid(b, -3.9, 12, -2, 3.9, 24, 2, 0x3C4250);
        RiftShape.draw(sink(new double[3], 1), 1, sealed, time, new float[]{(float) from[0], (float) from[1], (float) from[2]}, 70);
        return end();
    }

    static SlumbererModel slumberer = new SlumbererModel(SlumbererModel.createBodyLayer().bakeRoot());

    /** The giant on a bright meadow, a plain figure beside it for the size. */
    static BufferedImage slumberShot(double yaw, float age, float stir, float watch, double[] from, double[] at, double fov, int w, int h) throws Exception {
        begin(w, h, from, at, fov, 0xB9BFD6);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            float k = y / (float) H;
            int i = (y * W + x) * 3;
            color[i] = 150 + 95 * k; color[i + 1] = 165 + 45 * k; color[i + 2] = 215 - 45 * k;
        }
        ambient = 1.0F;
        Random rnd = new Random(4);
        double q = .125;
        for (double x = -11; x < 11; x += q) for (double z = -9; z < 11; z += q) {
            int g = rnd.nextInt(38), c = (78 + g) << 16 | (118 + g) << 8 | (52 + g / 2);
            double[] l = shade(new double[]{0, 1, 0}, new double[]{x, 0, z});
            double dark = x * x / 36 + (z + 1) * (z + 1) / 26 < 1 ? .62 : 1;
            for (int i = 0; i < 3; i++) l[i] *= dark;
            quad(new double[][]{{x, 0, z}, {x + q, 0, z}, {x + q, 0, z + q}, {x, 0, z + q}}, new double[4][2], (u, v) -> 0xFF000000 | c, l, 0);
        }
        SlumbererEntity e = new SlumbererEntity(); e.stir = stir; e.watch = watch;
        slumberer.prepareMobModel(e, 0, 0, 0);
        slumberer.setupAnim(e, 0, 0, age, 0, 0);
        entity(slumberer.root(), "slumberer", 512, 128, 0, 0, -1, yaw, 3, false);
        double[][] b = mul(move(4.4, 1.501 * .9375, 5.2), new double[][]{{-.9375, 0, 0, 0}, {0, -.9375, 0, 0}, {0, 0, .9375, 0}});
        solid(b, -4, 0, -2, 4, 12, 2, 0x5A6478); solid(b, -4, -8, -4, 4, 0, 4, 0x6B4A34); solid(b, -8, 0, -2, -4, 12, 2, 0x4E586A); solid(b, 4, 0, -2, 8, 12, 2, 0x4E586A); solid(b, -3.9, 12, -2, 3.9, 24, 2, 0x3C4250);
        return end();
    }

    static GuideModel guide = new GuideModel(GuideModel.createBodyLayer().bakeRoot());
    static CandlerModel candler = new CandlerModel(CandlerModel.createBodyLayer().bakeRoot());

    static void guide(double x, double z, double yaw, float age, float walk, int lit, float bow) throws Exception {
        GuideEntity e = new GuideEntity(); e.lit = lit; e.bow = bow;
        guide.prepareMobModel(e, 0, 0, 0);
        guide.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(guide.root(), "guide", 256, 64, x, 0, z, yaw, 1, false);
    }

    static void candler(double x, double z, double yaw, float age, float walk, int candles, float offer) throws Exception {
        CandlerEntity e = new CandlerEntity(); e.candles = candles; e.offer = offer; e.gift = offer > 0;
        candler.prepareMobModel(e, 0, 0, 0);
        candler.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(candler.root(), "candler", 128, 96, x, 0, z, yaw, 1, false);
    }

    static BufferedImage lightShot(boolean big, double yaw, float age, float walk, int n, float k, int w, int h) throws Exception {
        begin(w, h, new double[]{0, big ? 2.6 : 1.6, big ? 8.6 : 4.2}, new double[]{0, big ? 2.3 : 1.05, 0}, 45, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.8, 2.8, 2.8, .6};
        ground("gloom_grass_top", 0, 0, 4);
        if (big) guide(0, 0, yaw, age, walk, n, k); else candler(0, 0, yaw, age, walk, n, k);
        return end();
    }

    static final int[][] FAUNA_SIZE = {{128, 64}, {160, 64}, {96, 48}, {128, 64}, {128, 64}};
    static FaunaModel[] faunas = new FaunaModel[5];

    static void fauna(int kind, double x, double z, double yaw, float age, float walk, float graze) throws Exception {
        if (faunas[kind] == null) faunas[kind] = new FaunaModel(FaunaModel.create(kind).bakeRoot(), kind);
        FaunaEntity e = new FaunaEntity(); e.graze = graze;
        faunas[kind].prepareMobModel(e, 0, 0, 0);
        faunas[kind].setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(faunas[kind].root(), FaunaModel.NAME[kind], FAUNA_SIZE[kind][0], FAUNA_SIZE[kind][1], x, 0, z, yaw, 1, false);
    }

    static void meadow(int rgb, int spread) {
        Random rnd = new Random(4);
        double q = .125;
        for (double x = -9; x < 9; x += q) for (double z = -14; z < 6; z += q) {
            int g = rnd.nextInt(spread), c = ((rgb >> 16 & 255) + g) << 16 | ((rgb >> 8 & 255) + g) << 8 | ((rgb & 255) + g / 2);
            quad(new double[][]{{x, 0, z}, {x + q, 0, z}, {x + q, 0, z + q}, {x, 0, z + q}}, new double[4][2], (u, v) -> 0xFF000000 | c, shade(new double[]{0, 1, 0}, new double[]{x, 0, z}), 0);
        }
    }

    static BufferedImage faunaShot(int kind, double yaw, float walk, float graze) throws Exception {
        begin(420, 420, new double[]{0, 1.7, 3.9}, new double[]{0, .85, 0}, 42, 0x15141D);
        ambient = bright; lamp = new double[]{1.8, 2.8, 2.8, .6};
        ground("gloom_grass_top", 0, 0, 3);
        fauna(kind, 0, 0, yaw, 100, walk, graze);
        return end();
    }

    static MenderModel mender = new MenderModel(MenderModel.createBodyLayer().bakeRoot());
    static HillockModel hillock = new HillockModel(HillockModel.createBodyLayer().bakeRoot());
    static SkyRayModel skyRay = new SkyRayModel(SkyRayModel.createBodyLayer().bakeRoot());

    static void mender(double x, double z, double yaw, float age, float walk, int patches, float work) throws Exception {
        MenderEntity e = new MenderEntity(); e.patches = patches; e.work = work;
        mender.prepareMobModel(e, 0, 0, 0);
        mender.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(mender.root(), "mender", 160, 96, x, 0, z, yaw, 1.1, false);
    }

    static void hillock(double x, double z, double yaw, float age, float walk, int garden, float rest) throws Exception {
        HillockEntity e = new HillockEntity(); e.garden = garden; e.rest = rest;
        hillock.prepareMobModel(e, 0, 0, 0);
        hillock.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(hillock.root(), "hillock", 320, 112, x, 0, z, yaw, 1.4, false);
    }

    static void skyRay(double x, double y, double z, double yaw, float age, boolean young, float bank, float tired, float pitch) throws Exception {
        SkyRayEntity e = new SkyRayEntity(); e.young = young; e.bank = bank; e.tired = tired;
        skyRay.prepareMobModel(e, 0, 0, 0);
        skyRay.setupAnim(e, 0, 0, age, 0, pitch);
        entity(skyRay.root(), "sky_ray", 256, 64, x, y, z, yaw, young ? .4 : 1.9, false);
    }

    /** 0 = Mender, 1 = Hillock, 2 = Sky Ray from above, 3 = from below, 4 = the young one. */
    static BufferedImage kindShot(int who, double yaw, float age, float walk, int n, float k, int w, int h) throws Exception {
        double[] from = who == 0 ? new double[]{0, 2.1, 5.6} : who == 1 ? new double[]{0, 3.2, 9.5} : who == 2 ? new double[]{0, 8, 11} : who == 3 ? new double[]{0, -5, 10} : new double[]{0, 1.6, 2.6};
        double[] at = {0, who == 0 ? 1.35 : who == 1 ? 1.6 : who == 4 ? .3 : 1.6, 0};
        begin(w, h, from, at, 45, 0x15141D);
        ambient = bright; lamp = new double[]{1.8, 3.4, 3.4, .7};
        if (who < 2 || who == 4) ground("gloom_grass_top", 0, 0, 5);
        if (who == 0) mender(0, 0, yaw, age, walk, n, k);
        else if (who == 1) hillock(0, 0, yaw, age, walk, n, k);
        else skyRay(0, 0, 0, yaw, age, who == 4, 0, k, 0);
        return end();
    }

    static SurveyorModel surveyor = new SurveyorModel(SurveyorModel.createBodyLayer().bakeRoot());
    static WonderModel[] wonder = {new WonderModel(WonderModel.create(0).bakeRoot(), 0), new WonderModel(WonderModel.create(1).bakeRoot(), 1), new WonderModel(WonderModel.create(2).bakeRoot(), 2)};

    static void surveyor(double x, double z, double yaw, float age, float walk, int act) throws Exception {
        SurveyorEntity e = new SurveyorEntity(); e.act = act;
        surveyor.prepareMobModel(e, 0, 0, 0);
        surveyor.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(surveyor.root(), "surveyor", 192, 96, x, 0, z, yaw, 1, false);
    }

    static void wonder(int kind, double x, double z, double yaw, int pose, float open) throws Exception {
        WonderEntity e = new WonderEntity(); e.pose = pose; e.open = open;
        wonder[kind].prepareMobModel(e, 0, 0, 0);
        wonder[kind].setupAnim(e, 0, 0, 100, 0, 0);
        entity(wonder[kind].root(), WonderEntity.NAME[kind], 128, kind == 1 ? 64 : 96, x, 0, z, yaw, 1, false);
    }

    static UmbraModel umbra = new UmbraModel(UmbraModel.createBodyLayer().bakeRoot());

    static void umbra(double x, double z, double yaw, float age, int act, float look, float down) throws Exception {
        UmbraEntity e = new UmbraEntity(); e.act = act;
        umbra.prepareMobModel(e, 0, 0, 0);
        umbra.setupAnim(e, 0, 0, age, look, down);
        entity(umbra.root(), "umbra", 192, 128, x, 0, z, yaw, 1, true);
    }

    static BufferedImage umbraShot(double yaw, int act, double height, double dist, int w, int h) throws Exception {
        begin(w, h, new double[]{0, height, dist}, new double[]{0, dist < 3 ? height : 1.3, 0}, 40, 0x10101A);
        ambient = bright; lamp = new double[]{1.8, 2.8, 2.8, .4};
        ground("gloom_grass_top", 0, 0, 4);
        umbra(0, 0, yaw, 130, act, 0, 0);
        return end();
    }

    /** kind -1 is the Surveyor. */
    static BufferedImage outsideShot(int kind, double yaw, int pose, float open, float walk, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.9, kind < 0 ? 5.6 : kind == 2 ? 5.4 : 4.9}, new double[]{0, kind < 0 ? 1.6 : kind == 1 ? 1.2 : .9, 0}, 45, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.8, 2.8, 2.8, .6};
        ground("gloom_grass_top", 0, 0, 4);
        if (kind < 0) surveyor(0, 0, yaw, 121, walk, pose); else wonder(kind, 0, 0, yaw, pose, open);
        return end();
    }

    static MothModel moth = new MothModel(MothModel.createBodyLayer().bakeRoot());
    static RingerModel ringer = new RingerModel(RingerModel.createBodyLayer().bakeRoot());

    static void moth(double x, double y, double z, double yaw, float age, float down, float dive, float gust) throws Exception {
        MothEntity e = new MothEntity(); e.down = down; e.dive = dive; e.gust = gust;
        moth.prepareMobModel(e, 0, 0, 0);
        moth.setupAnim(e, 0, 0, age, 0, 0);
        entity(moth.root(), "moth", 256, 128, x, y, z, yaw, 1, false);
    }

    static void ringer(double x, double z, double yaw, float age, float walk, float raise, float struck, float daze, float charge) throws Exception {
        RingerEntity e = new RingerEntity(); e.raise = raise; e.struck = struck; e.daze = daze; e.charge = charge;
        ringer.prepareMobModel(e, 0, 0, 0);
        ringer.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(ringer.root(), "ringer", 256, 160, x, 0, z, yaw, 1, false);
    }

    static BufferedImage mothShot(double yaw, float age, float down, float dive, float gust) throws Exception {
        begin(760, 760, new double[]{0, 2.2, 7.6}, new double[]{0, down > 0 ? 1.0 : 1.9, 0}, 46, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.8, 2.8, 3.2, .6};
        ground("gloom_grass_top", 0, 0, 5);
        moth(0, 0, 0, yaw, age, down, dive, gust);
        return end();
    }

    static BufferedImage ringerShot(double yaw, float age, float walk, float raise, float struck, float daze, float charge) throws Exception {
        begin(620, 800, new double[]{0, 1.9, 6.4}, new double[]{0, 1.75, 0}, 46, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.8, 2.8, 3.2, .6};
        ground("gloom_grass_top", 0, 0, 4);
        ringer(0, 0, yaw, age, walk, raise, struck, daze, charge);
        return end();
    }

    static BufferedImage extinctShot(int w, int h, double yaw, double[] from, double[] at, double fov) throws Exception {
        begin(w, h, from, at, fov, 0x08070C);
        ambient = bright; lamp = new double[]{1.8, 4.2, 4.6, .9};
        ground("gloom_grass_top", 0, 0, 7);
        entity(com.snowikss.fadedworld.client.model.mesh.ExtinctMesh.create().bakeRoot(), "extinct", 256, 160, 0, 0, 0, yaw, 1.7, false);
        return end();
    }

    /** raise, both arms, daze, draw, struck. */
    static BufferedImage extinctPose(double yaw, float age, float walk, float raise, float both, float daze, float draw, float struck) throws Exception {
        begin(560, 760, new double[]{0, 3, 14}, new double[]{0, 3.2, 0}, 44, 0x08070C);
        ambient = bright; lamp = new double[]{1.8, 4.2, 4.6, .9};
        ground("gloom_grass_top", 0, 0, 7);
        var e = new com.snowikss.fadedworld.entity.ExtinctEntity(); e.raise = raise; e.both = both; e.daze = daze; e.draw = draw; e.struck = struck;
        var m = new com.snowikss.fadedworld.client.model.ExtinctModel(com.snowikss.fadedworld.client.model.mesh.ExtinctMesh.create().bakeRoot());
        m.prepareMobModel(e, 0, 0, 0);
        m.setupAnim(e, age * .5F, walk, age, 0, 0);
        entity(m.root(), "extinct", 256, 160, 0, 0, 0, yaw, 1.7, false);
        return end();
    }

    static BufferedImage beasts() throws Exception {
        begin(1500, 1000, new double[]{0, 1.5, 9.4}, new double[]{0, 2.05, 0}, 44, 0x08070C);
        ambient = bright; lamp = new double[]{.4, 2.6, 4.2, .7};
        ground("gloom_grass_top", 0, 0, 7);
        moth(-2.2, .5, -.4, 14, 107, 0, 0, 0);
        ringer(2.6, .2, -22, 157, .25F, 0, 0, 0, 0);
        return end();
    }

    static DustlingModel dustling = new DustlingModel(DustlingModel.createBodyLayer().bakeRoot());
    static SkulkerModel skulker = new SkulkerModel(SkulkerModel.createBodyLayer().bakeRoot());
    static SooterModel sooter = new SooterModel(SooterModel.createBodyLayer().bakeRoot());
    static KnockerModel knocker = new KnockerModel(KnockerModel.createBodyLayer().bakeRoot());

    /** a, b and c: open, leap, down; tense; aim, choke; lean, knock (c above zero puts the lamp out). */
    static void horde(String kind, double x, double y, double z, double yaw, float age, float walk, float a, float b, float c) throws Exception {
        switch (kind) {
            case "dustling" -> {
                DustlingEntity e = new DustlingEntity(); e.open = a; e.leap = b; e.down = c;
                dustling.prepareMobModel(e, 0, 0, 0);
                dustling.setupAnim(e, age * .5F, walk, age, 0, 0);
                entity(dustling.root(), kind, 128, 64, x, y, z, yaw, 1, false);
            }
            case "skulker" -> {
                SkulkerEntity e = new SkulkerEntity(); e.tense = a;
                skulker.prepareMobModel(e, 0, 0, 0);
                skulker.setupAnim(e, age * .5F, walk, age, 0, 0);
                entity(skulker.root(), kind, 128, 32, x, y, z, yaw, 1, false);
            }
            case "sooter" -> {
                SooterEntity e = new SooterEntity(); e.aim = a; e.choke = b;
                sooter.prepareMobModel(e, 0, 0, 0);
                sooter.setupAnim(e, age * .5F, walk, age, 0, 0);
                entity(sooter.root(), kind, 128, 64, x, y, z, yaw, 1, false);
            }
            default -> {
                KnockerEntity e = new KnockerEntity(); e.lean = a; e.knock = b; e.lit = c == 0;
                knocker.prepareMobModel(e, 0, 0, 0);
                knocker.setupAnim(e, age * .5F, walk, age, 0, 0);
                entity(knocker.root(), kind, 128, 32, x, y, z, yaw, 1, false);
            }
        }
    }

    static BufferedImage hordeShot(String kind, double yaw, float age, float walk, float a, float b, float c) throws Exception {
        double far = kind.equals("dustling") ? 5.4 : 4.2, mid = kind.equals("dustling") ? 1.45 : kind.equals("skulker") ? .75 : 1.1;
        begin(620, 720, new double[]{0, mid + .35, far}, new double[]{0, mid, 0}, 44, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.8, 2.4, 2.8, .6};
        ground("gloom_grass_top", 0, 0, 4);
        horde(kind, 0, b > 0 && kind.equals("dustling") ? .5 : 0, 0, yaw, age, walk, a, b, c);
        return end();
    }

    static void echo(double x, double z, double yaw, float age, float walk) throws Exception {
        echo.setupAnim(new ShadowEcho(), age * .5F, walk, age, 0, 0);
        entity(echo.all, "shadow_echo", 128, 32, x, 0, z, yaw, .94, true);
    }

    static BufferedImage rows(BufferedImage... a) {
        int h = 0; for (var i : a) h += i.getHeight();
        BufferedImage o = new BufferedImage(a[0].getWidth(), h, BufferedImage.TYPE_INT_RGB); h = 0;
        for (var i : a) { o.getGraphics().drawImage(i, 0, h, null); h += i.getHeight(); }
        return o;
    }

    static BufferedImage row(BufferedImage... a) {
        int w = 0; for (var i : a) w += i.getWidth();
        BufferedImage o = new BufferedImage(w, a[0].getHeight(), BufferedImage.TYPE_INT_RGB);
        int x = 0; for (var i : a) { o.getGraphics().drawImage(i, x, 0, null); x += i.getWidth(); }
        return o;
    }

    /** A plain grey figure of a player's size, for scale. */
    static void figure(double x, double z) {
        double[][] b = {{-.25, 0, -.125, .25, .75, .125}, {-.5, .75, -.125, .5, 1.4, .125}, {-.25, 1.4, -.25, .25, 1.88, .25}};
        for (double[] q : b) for (int f = 0; f < 6; f++) {
            int ax = f / 2, i1 = (ax + 1) % 3, i2 = (ax + 2) % 3;
            double[] n = new double[3]; n[ax] = f % 2 * 2 - 1;
            double[][] p = new double[4][3];
            for (int k = 0; k < 4; k++) { p[k][ax] = q[ax + f % 2 * 3]; p[k][i1] = q[i1 + (k == 1 || k == 2 ? 3 : 0)]; p[k][i2] = q[i2 + (k > 1 ? 3 : 0)]; }
            for (double[] v : p) { v[0] += x; v[2] += z; }
            quad(p, new double[4][2], (u, v) -> 0xFF8C8C96, shade(n, p[0]), 0);
        }
    }

    static BufferedImage coreShot(float glow, float rush, float time, int w, int h) throws Exception {
        begin(w, h, new double[]{3.6, 2.6, 8.2}, new double[]{0, 2.75, 0}, 46, 0x07060B);
        ambient = .42F; lamp = new double[]{0, CoreShape.center(glow, 0) * .6, 0, new double[]{0, .35, .8, 1.6, 2.6}[(int) glow]};
        ground("gloom_grass_top", 0, 0, 7);
        figure(1.9, 1.2);
        block(glow < .5 ? "core_dormant" : "core_lit", 0, 0, 0);
        core(0, 0, 0, glow, rush, time);
        return end();
    }

    static BufferedImage machineShot(MachineModel.Kind k, int w, int h) throws Exception {
        begin(w, h, new double[]{1.7, 2.2, 2.8}, new double[]{0, .85, 0}, 40, 0x0D0C13);
        ambient = .8F; lamp = new double[]{-1.4, 2.2, 1.8, .6};
        ground("gloom_grass_top", 0, 0, 3);
        MachineModel m = new MachineModel(k, k.mesh.get().bakeRoot());
        m.animate(47, 1, 3);
        entity(m.root, k.texture, 128, 64, 0, 0, 0, 0, 1, false);
        return end();
    }

    static float bright = .75F;

    static BufferedImage mobShot(String kind, double yaw, float age, float walk, float hide, int w, int h, double dist) throws Exception {
        begin(w, h, new double[]{0, 1.9, dist}, new double[]{0, kind.equals("echo") ? 1.0 : 1.62, 0}, 45, 0x0D0C13);
        ambient = bright; lamp = new double[]{1.6, 2.4, 2.6, .55};
        ground("gloom_grass_top", 0, 0, 3);
        switch (kind) {
            case "whisperer" -> whisperer(0, 0, yaw, age, walk);
            case "weeper" -> weeper(0, 0, yaw, age, walk, hide, false);
            case "guardian" -> weeper(0, 0, yaw, age, walk, hide, true);
            default -> echo(0, 0, yaw, age, walk);
        }
        return end();
    }

    static void warmling(int kind, int mood, double x, double z, double yaw, float age, float walk) throws Exception {
        warmling(kind, mood, x, 0, z, yaw, age, walk);
    }

    static void warmling(int kind, int mood, double x, double y, double z, double yaw, float age, float walk) throws Exception {
        WarmlingModel m = new WarmlingModel(WarmlingModel.createBodyLayer().bakeRoot());
        Warmling e = new Warmling(); e.kind = kind; e.mood = mood;
        m.setupAnim(e, age * .6F, walk, age, 0, 0);
        entity(m.root(), "warmling", 128, 128, x, y, z, yaw, 1, false);
    }

    /** One frame of getting ready for a fight; after that two swings. */
    static BufferedImage armShot(int kind, int gear, int f, int w, int h) throws Exception {
        begin(w, h, new double[]{.75, 1.0, 2.75}, new double[]{0, .68, 0}, 34, 0x171420);
        ambient = .8F; lamp = new double[]{.9, 1.6, 1.5, .55};
        ground("gloom_grass_top", 0, 0, 3);
        WarmlingModel m = new WarmlingModel(WarmlingModel.createBodyLayer().bakeRoot());
        Warmling e = new Warmling(); e.kind = kind; e.gear = gear;
        e.armed = f > 118 ? Math.max(0, 66 - (f - 118) * 3) : Math.max(0, Math.min(66, f - 12));
        int s = f - 84;
        m.attackTime = s >= 0 && s < 24 ? s % 12 / 8F : 0;
        if (m.attackTime >= 1) m.attackTime = 0;
        m.setupAnim(e, 0, 0, f, 0, 0);
        entity(m.root(), "warmling", 128, 128, 0, 0, 0, 12, 1, false);
        return end();
    }

    /** SPOILERS: one of the quiet place, for the look and for the four poses. */
    static BufferedImage stillShot(int pose, double yaw, int w, int h) throws Exception {
        begin(w, h, new double[]{0, 1.7, 4.4}, new double[]{0, 1.1, 0}, 36, 0x121826);
        ambient = 1.0F; lamp = new double[]{1.4, 2.4, 2.4, .5};
        ground("gloom_grass_top", 0, 0, 3);
        StillkinModel m = new StillkinModel(StillkinModel.createBodyLayer().bakeRoot());
        Stillkin e = new Stillkin(); e.pose = pose;
        m.setupAnim(e, 0, 0, 40, 0, 0);
        entity(m.root(), "stillkin", 128, 128, 0, 0, 0, yaw, 1, true);
        return end();
    }

    static BufferedImage stillFace(int pose, double yaw) throws Exception {
        begin(460, 620, new double[]{0, 1.75, 2.1}, new double[]{0, 1.6, 0}, 36, 0x121826);
        ambient = 1.0F; lamp = new double[]{1.4, 2.4, 2.4, .5};
        StillkinModel m = new StillkinModel(StillkinModel.createBodyLayer().bakeRoot());
        Stillkin e = new Stillkin(); e.pose = pose;
        m.setupAnim(e, 0, 0, 40, 0, 0);
        entity(m.root(), "stillkin", 128, 128, 0, 0, 0, yaw, 1, true);
        return end();
    }

    static BufferedImage quietSheet() throws Exception {
        String[] names = {"silent_wood_shut", "silent_wood_open", "quiet_hollow", "hush_bloom_1", "hush_bloom_2", "quiet_fruit_0", "quiet_fruit_1", "quiet_fruit_2", "quiet_sprout"};
        BufferedImage[] r = new BufferedImage[names.length];
        for (int i = 0; i < r.length; i++) {
            begin(230, 260, new double[]{-1.3, 1.5, -2.6}, new double[]{0, .5, 0}, 34, 0x121826);
            ambient = 1.0F; lamp = new double[]{-1, 2, -1.6, .4};
            ground("gloom_grass_top", 0, 0, 3);
            block(names[i], 0, 0, 0);
            r[i] = end();
        }
        return row(r);
    }

    static void bird(boolean aloft, double x, double y, double z, double yaw, float age) throws Exception {
        AshBirdModel m = new AshBirdModel(AshBirdModel.createBodyLayer().bakeRoot());
        AshBird e = new AshBird(); e.aloft = aloft;
        m.setupAnim(e, 0, 0, age, 0, 0);
        entity(m.root(), "ash_bird", 32, 32, x, y, z, yaw, 1, false);
    }

    static BufferedImage folkShot(int first, double turn) throws Exception {
        begin(1300, 420, new double[]{0, 1.1, 4.2}, new double[]{0, .5, 0}, 26, 0x1B1822);
        ambient = .85F; lamp = new double[]{0, 2, 2.4, .5};
        ground("gloom_grass_top", 0, 0, 4);
        for (int i = 0; i < 4; i++) warmling(first + i, turn == 0 ? 0 : i + 1, -2 + i * 1.15, 0, turn + i * 8, 50 + i * 9, 0);
        bird(false, 2.35, 0, .3, 50, 10);
        bird(true, 2.3, .9, 0, 40, 4);
        return end();
    }

    static BufferedImage nestShot(double x, double z) throws Exception {
        begin(520, 420, new double[]{x, 1.4, z}, new double[]{0, .45, 0}, 32, 0x1B1822);
        ambient = .85F; lamp = new double[]{x * .6, 2, z * .6, .5};
        ground("gloom_grass_top", 0, 0, 4);
        block("warm_nest_2_lit", 0, 0, 0); block("warm_nest_1", 1.3, 0, .3); block("warm_nest_0", -1.3, 0, .3);
        return end();
    }

    /** All pieces of the village on one sheet, each next to a neighbour for scale. */
    static BufferedImage villageSheet() throws Exception {
        String[] names = {"fire_pit", "stump", "bench", "table", "well", "steps", "lamp", "forge", "anvil", "rack", "woodpile", "stall", "garden", "birdhouse", "clothesline", "signpost", "barrel", "statue", "oven", "counter"};
        int c = 6, w = 300, h = 330;
        BufferedImage o = new BufferedImage(c * w, 4 * h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < names.length; i++) {
            boolean big = names[i].equals("forge");
            begin(w, h, new double[]{-1.5, big ? 2.2 : 1.7, big ? -4 : -2.9}, new double[]{big ? 0 : .3, big ? .8 : .6, 0}, 34, 0x1B1822);
            ambient = .95F; lamp = new double[]{-1, 2, -1.6, .4};
            ground("gloom_grass_top", 0, 0, 3);
            block("village_" + names[i], 0, 0, 0);
            warmling(i % 8, 0, big ? 1.7 : 1.05, 0, 180, 40, 0);
            o.getGraphics().drawImage(end(), i % c * w, i / c * h, null);
        }
        return o;
    }

    /** The furniture for guests, the same way. */
    static BufferedImage guestSheet() throws Exception {
        String[] names = {"stool", "armchair", "sofa", "tea_table", "daybed", "floor_lamp", "shelf", "rug", "rocking_horse"};
        int c = 6, w = 300, h = 330;
        BufferedImage o = new BufferedImage(c * w, 2 * h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < names.length; i++) {
            boolean big = names[i].equals("forge");
            begin(w, h, new double[]{-1.5, big ? 2.2 : 1.7, big ? -4 : -2.9}, new double[]{big ? 0 : .3, big ? .8 : .6, 0}, 34, 0x1B1822);
            ambient = .95F; lamp = new double[]{-1, 2, -1.6, .4};
            ground("gloom_grass_top", 0, 0, 3);
            block("guest_" + names[i], 0, 0, 0);
            warmling(i % 8, 0, big ? 1.7 : 1.05, 0, 180, 40, 0);
            o.getGraphics().drawImage(end(), i % c * w, i / c * h, null);
        }
        return o;
    }

    public static void main(String[] a) throws Exception {
        if (System.getProperty("skin") != null) skin = ImageIO.read(new File(System.getProperty("skin")));
        File out = new File(a[0]); out.mkdirs();
        for (String s : a[1].split(",")) {
            if (s.equals("arm")) {
                for (int f = 0; f < 150; f++) ImageIO.write(armShot(0, 2, f, 480, 480), "png", new File(out, String.format("arm%03d.png", f)));
                continue;
            }
            if (s.startsWith("light")) {     // light<kind>_<first frame>_<last frame>
                String[] q = s.substring(5).split("_");
                int step = Integer.getInteger("step", 1);
                for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += step) ImageIO.write(q[0].equals("h") ? houndFilm(f) : q[0].equals("g") ? giantFilm(f) : q[0].equals("j") ? giantFilm2(f) : q[0].equals("k") ? giantFilm3(f) : q[0].equals("m") ? giantFilm4(f) : beingFilm(Integer.parseInt(q[0]), f), "png", new File(out, String.format("light%s_%03d.png", q[0], f)));
                continue;
            }
            if (s.startsWith("square_")) {
                String[] q = s.split("_");
                for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.getInteger("step", 1)) ImageIO.write(squareFilm(f), "png", new File(out, String.format("square_%03d.png", f)));
                continue;
            }
            if (s.startsWith("homef_")) { String[] q = s.split("_"); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.getInteger("step", 1)) ImageIO.write(homeFilm(f), "png", new File(out, String.format("home_%03d.png", f))); continue; }
            if (s.startsWith("lroom_")) { String[] q = s.split("_"); ImageIO.write(lightRoom(q[1], Integer.parseInt(q[2]), q.length > 3, 10, 960, 640), "png", new File(out, s + ".png")); continue; }
            if (s.equals("chores")) { ImageIO.write(poseShot(), "png", new File(out, s + ".png")); continue; }
            if (s.startsWith("flight_")) { String[] q = s.split("_"); int big = Integer.parseInt(q[4]); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.parseInt(q[3])) if (!new File(out, String.format("f%04d.png", f)).exists()) ImageIO.write(flightFilm(f, 1080 / big, 1920 / big), "png", new File(out, String.format("f%04d.png", f))); continue; }
            if (s.startsWith("short_")) { String[] q = s.split("_"); int big = Integer.parseInt(q[4]); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.parseInt(q[3])) if (!new File(out, String.format("f%04d.png", f)).exists()) ImageIO.write(shortFilm(f, 1080 / big, 1920 / big), "png", new File(out, String.format("f%04d.png", f))); continue; }
            if (s.startsWith("littlef_")) { String[] q = s.split("_"); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f++) ImageIO.write(littleFilm(f), "png", new File(out, String.format("f%04d.png", f))); continue; }
            if (s.startsWith("roomf_")) { String[] q = s.split("_"); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f++) ImageIO.write(roomFilm(f), "png", new File(out, String.format("f%04d.png", f))); continue; }
            if (s.startsWith("room_")) { String[] q = s.split("_"); ImageIO.write(roomShot(Integer.parseInt(q[1]), Float.parseFloat(q[2]), 960, 720), "png", new File(out, s + ".png")); continue; }
            if (s.startsWith("home:")) { int k = Integer.parseInt(s.substring(5)); ImageIO.write(homeShot(k, 1600, 900), "png", new File(out, "home" + k + ".png")); continue; }
            if (s.startsWith("beastf_")) { String[] q = s.split("_"); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.getInteger("step", 1)) ImageIO.write(beastFilm(f), "png", new File(out, String.format("f%04d.png", f))); continue; }
            if (s.startsWith("jobsf_")) { String[] q = s.split("_"); for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.getInteger("step", 1)) ImageIO.write(jobsFilm(f), "png", new File(out, String.format("f%04d.png", f))); continue; }
            if (s.startsWith("beast_")) { ImageIO.write(beastSheet(s.substring(6)), "png", new File(out, s + ".png")); continue; }
            if (s.startsWith("dusk:")) { String[] q = s.split(":"); ImageIO.write(duskShot(q[1], Double.parseDouble(q[2]), Double.parseDouble(q[3]), Double.parseDouble(q[4])), "png", new File(out, q[1] + "_" + q[2] + ".png")); continue; }
            if (s.startsWith("village_")) {  // village_<first frame>_<last frame>
                String[] q = s.split("_");
                for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += Integer.getInteger("step", 1)) ImageIO.write(villageFilm(f), "png", new File(out, String.format("village_%03d.png", f)));
                continue;
            }
            if (s.startsWith("film")) {      // film<kind>_<first frame>_<last frame>
                String[] q = s.substring(4).split("_");
                int step = Integer.getInteger("step", 1);
                for (int f = Integer.parseInt(q[1]); f < Integer.parseInt(q[2]); f += step) ImageIO.write(workerFilm(Integer.parseInt(q[0]), f), "png", new File(out, String.format("film%s_%03d.png", q[0], f)));
                continue;
            }
            if (s.equals("walk")) {
                // kind, mood, speed in blocks a tick, lane, start: a stroll, a slow one who has just marvelled at something, a run
                double[][] go = {{0, 0, .1, .15, 0}, {2, 0, .1, .15, 1.5}, {7, 12, .05, 1.0, 3}, {4, 0, .25, -.8, 2}};
                for (int f = 0; f < 120; f++) {
                    begin(900, 420, new double[]{2.6, 1.25, 4.0}, new double[]{.1, .42, .1}, 30, 0x171420);
                    ambient = .95F; lamp = new double[]{0, 2, 2.4, .5};
                    ground("gloom_grass_top", 0, 0, 5);
                    for (double[] g : go) {
                        WarmlingModel m = new WarmlingModel(WarmlingModel.createBodyLayer().bakeRoot());
                        Warmling e = new Warmling(); e.kind = (int) g[0]; e.mood = (int) g[1];
                        float limb = (float) Math.min(1, g[2] * 4);
                        m.setupAnim(e, limb * f, limb, f, 0, 0);
                        entity(m.root(), "warmling", 128, 128, (g[4] + g[2] * f) % 6 - 3, 0, g[3], -90, 1, false);
                    }
                    ImageIO.write(end(), "png", new File(out, String.format("walk%03d.png", f)));
                }
                continue;
            }
            if (s.equals("work")) {
                for (int f = 0; f < 120; f++) {
                    begin(900, 420, new double[]{0, 1.15, 4.4}, new double[]{0, .5, 0}, 26, 0x171420);
                    ambient = .85F; lamp = new double[]{0, 2, 2.4, .5};
                    ground("gloom_grass_top", 0, 0, 4);
                    warmling(4, 7, -1.6, -.2, 25, f / 1F, 0);
                    block("village_oven", .35, 0, -.5);
                    warmling(2, 6, -.35, .15, 100, f, 0);
                    block("village_stump", 1.5, 0, 0);
                    warmling(0, 5, 1.5, 5 / 16.0, 0, 10, f, 0);
                    ImageIO.write(end(), "png", new File(out, String.format("work%03d.png", f)));
                }
                continue;
            }
            if (s.equals("wisp_move")) {
                // hangs, darts to the right, comes back; the tip follows with the same lag as in the game
                float x = 0, lag = 0;
                for (int f = 0; f < 120; f++) {
                    float to = f < 40 ? 0 : f < 75 ? .55F : -.1F, v = (to - x) * .10F;
                    x += v; lag += (-v * 3.2F - lag) * .22F;
                    begin(640, 480, new double[]{.25, .25, 1.9}, new double[]{.22, .10, 0}, 34, 0x14121C);
                    WispShape.draw(sink(new double[]{x, Math.sin(f * .11) * .02, 0}, 1), 4, WispShape.learned(2, 1, 1), false, 300 + f, new float[]{.15F, .05F, .98F}, new float[]{lag, 0, 0}, new float[]{.25F - x, .25F, 1.9F});
                    ImageIO.write(end(), "png", new File(out, String.format("wisp_move%03d.png", f)));
                }
                continue;
            }
            if (s.equals("wear_icons")) {
                String[] names = {"wisp_scarf", "wisp_crown", "wisp_goggles", "wisp_snuffer"};
                for (int k = 1; k <= 4; k++) {
                    begin(512, 512, new double[]{0, .32, 1.35}, new double[]{0, .12, 0}, 27, 0);
                    WispWear.draw(sink(new double[3], 1), k, 3, 300, new float[]{k == 1 ? -.5F : .1F, 0, k == 1 ? .87F : .99F}, new float[3]);
                    ImageIO.write(cut(end()), "png", new File(out, names[k - 1] + ".png"));
                }
                continue;
            }
            if (s.equals("candle_icons")) {
                for (String n : CANDLES) ImageIO.write(iconShot("strange_candle_" + n, 28), "png", new File(out, "strange_candle_" + n + ".png"));
                continue;
            }
            if (s.equals("star_icon") || s.equals("star_big")) {
                boolean big = s.equals("star_big");
                begin(512, 512, new double[]{.5, .75, 4}, new double[3], big ? 34 : 29, big ? 0x14121C : 0);
                ambient = 1.05F; lamp = new double[]{-1.2, 1.5, 2.2, .35};
                star(sink(new double[3], 1), big);
                ImageIO.write(big ? end() : cut(end()), "png", new File(out, s + ".png"));
                continue;
            }
            if (s.equals("pack_icon")) {
                begin(512, 512, new double[]{1.9, 2.0, -6}, new double[]{.0, 1.15, -.3}, 10.5, 0);
                ambient = 1.35F; lamp = new double[]{1.2, 2.2, -2.2, .5};
                ModelPart r = com.snowikss.fadedworld.client.model.mesh.PackMesh.create().bakeRoot();
                PackShape.move(r, PathGarb.BARE, 0, 0, 0);
                r.getChild("body").getChild("straps").visible = false;
                for (String n : new String[]{"sway_lamp", "maps", "coil", "pole_r", "pole_l"}) r.getChild("body").getChild("bag").getChild(n).visible = false;     // too small for a slot, and the lamp makes a face of it
                entity(r, PackShape.TEXTURE, 128, 32, 0, 0, 0, 0, .9375, false);
                ImageIO.write(cut(end()), "png", new File(out, s + ".png"));
                continue;
            }
            if (s.equals("lantern_icons")) {
                for (String n : new String[]{"light", "dark"}) for (String t : new String[]{"full", "low", "out"})
                    ImageIO.write(iconShot(n + "_lantern_" + t, n.equals("light") ? 22 : 45), "png", new File(out, n + "_lantern_" + t + ".png"));
                continue;
            }
            if (s.equals("shard_icons")) {
                String[] n = {"helmet", "chestplate", "leggings", "boots"};
                for (int k = 0; k < 8; k++) ImageIO.write(pieceShot(k < 4, "hclf".charAt(k % 4)), "png", new File(out, (k < 4 ? "dawn_" : "dusk_") + n[k % 4] + ".png"));
                ImageIO.write(weaponIcon("dawn_glaive", 8.6, 13), "png", new File(out, "dawn_glaive.png"));
                ImageIO.write(weaponIcon("moth_glaive", 8.6, 13), "png", new File(out, "moth_glaive.png"));
                ImageIO.write(weaponIcon("dark_blade", 7.4, 10), "png", new File(out, "dark_blade.png"));
                ImageIO.write(weaponIcon("dusk_blade", 6.2, 4.2), "png", new File(out, "dusk_blade.png"));
                ImageIO.write(weaponIcon("dusk_bow", 8, 8), "png", new File(out, "dusk_bow.png"));
                ImageIO.write(weaponIcon("bell_blade", 6.6, 7), "png", new File(out, "bell_blade.png"));
                continue;
            }
            if (s.equals("gear")) {
                BufferedImage[] r = new BufferedImage[4];
                for (int k = 0; k < 4; k++) r[k] = armShot(new int[]{0, 2, 4, 7}[k], k == 1 ? 1 : 2, 80, 400, 400);
                ImageIO.write(row(r), "png", new File(out, "gear.png"));
                continue;
            }
            BufferedImage i = switch (s) {
                case "core" -> row(coreShot(0, 0, 40, 420, 560), coreShot(1, 0, 60, 420, 560), coreShot(2, 0, 90, 420, 560), coreShot(3, 0, 120, 420, 560), coreShot(4, 0, 300, 420, 560));
                case "whisperer" -> row(mobShot("whisperer", 0, 100, 0, 0, 520, 900, 4.6), mobShot("whisperer", 40, 150, .6F, 0, 520, 900, 4.6), mobShot("whisperer", 165, 60, 0, 0, 520, 900, 4.6));
                case "weeper" -> row(mobShot("weeper", 0, 100, 0, 0, 520, 900, 4.8), mobShot("weeper", 40, 157, .55F, 0, 520, 900, 4.8), mobShot("weeper", 40, 157, 1, 0, 520, 900, 4.8), mobShot("weeper", 25, 90, 0, 1, 520, 900, 4.8), mobShot("weeper", 160, 60, 0, 0, 520, 900, 4.8));
                case "mobs" -> { bright = 1.15F; yield row(mobShot("weeper", 8, 100, 0, 0, 480, 860, 5.0), mobShot("weeper", 40, 157, .7F, 0, 560, 860, 5.0), mobShot("whisperer", 0, 100, 0, 0, 480, 860, 5.0), mobShot("whisperer", 40, 150, .5F, 0, 480, 860, 5.0)); }
                case "gentle" -> gentle();
                case "rad4", "rad5" -> { String k = s.equals("rad4") ? "moth_deer" : "lamp_cat"; yield row(radiantShot(k, "", 0, 480, 600), radiantShot(k, "", 50, 480, 600), radiantShot(k, "", 90, 480, 600), radiantShot(k, "", 150, 480, 600), radiantShot(k, s.equals("rad4") ? CALM : "", -35, 480, 600)); }
                case "house0", "house1", "house2" -> { int k = s.charAt(5) - '0'; yield row(houseShot(k, 28, false), houseShot(k, -145, false), houseShot(k, 14, true)); }
                case "heart" -> row(thing(4, 1.7, 5, 20, 1.5), thing(4, 1.5, 4.4, 60, 5), thing(5, .9, 4.6, 0, 1.5), thing(8, 3.4, 8.2, 20, 1));
                case "things1" -> row(thing(9, 1.6, 4.8, 20, 1.5), thing(10, .8, 3.6, 18, 1.5), thing(11, .8, 4.4, 50, 2), thing(14, .7, 3.4, 15, 1.5));
                case "things2" -> row(thing(12, 1.3, 6, 10, 1.5), thing(13, 2, 8, 8, 1));
                case "candle_arms" -> { BufferedImage[] o = new BufferedImage[6]; for (int j = 0; j < 6; j++) { int k = j / 2;
                    begin(520, 520, new double[]{j % 2 == 0 ? .5 : -3.4, new double[]{2.0, 1.5, 1.3}[k], j % 2 == 0 ? 7.5 : 6.6}, new double[]{0, new double[]{1.75, 1.15, .95}[k], 0}, 13.5, 0x3A2A30); ambient = .96F; tint = new double[]{1, .93, .84}; lamp = new double[]{1.8, 2.8, 2.8, .45};
                    candle(k, 0, 0, 0, 31, 0, 0, 0, 0, 0); o[j] = end(); } yield row(o); }
                case "candle_poses0", "candle_poses1", "candle_poses2" -> { int k = s.charAt(12) - '0'; yield row(candlePose(k, 0, 15), candlePose(k, 1, 60), candlePose(k, 2, 60), candlePose(k, 3, 15), candlePose(k, 4, 15)); }
                case "candle0", "candle1", "candle2" -> { int k = s.charAt(6) - '0'; yield row(candleShot(k, 0, 480, 640), candleShot(k, 38, 480, 640), candleShot(k, -70, 480, 640), candleShot(k, 155, 480, 640)); }
                case "radiants" -> radiants(false);
                case "radiants_fight" -> radiants(true);
                case "rad0", "rad1", "rad2", "rad3" -> { int k = s.charAt(3) - '0'; yield row(radiantShot(RADIANT[k], "", 0, 480, 600), radiantShot(RADIANT[k], "", 50, 480, 600), radiantShot(RADIANT[k], "", 150, 480, 600), radiantShot(RADIANT[k], FIGHT[k], -45, 480, 600), radiantShot(RADIANT[k], FIGHT[k], 0, 480, 600)); }
                case "worker_faces" -> {
                    BufferedImage[] r = new BufferedImage[3];
                    for (int k = 0; k < 3; k++) {
                        double y = new double[]{2.25, 1.0, 2.05}[k], z = k == 1 ? .9 : 0;
                        begin(560, 560, new double[]{.1, y + .1, z + 3}, new double[]{0, y, z}, new double[]{24, 24, 30}[k], 0x17131F);
                        ambient = 1; lamp = new double[]{.6, 2.6, 4.2, .9};
                        worker(k, 0, 0, 12); r[k] = end();
                    }
                    yield row(r);
                }
                case "workers_light" -> workersShot(true);
                case "workers_true" -> workersShot(false);
                case "worker0", "worker1", "worker2" -> { int k = s.charAt(6) - '0'; yield row(workerShot(k, 0, 480, 640), workerShot(k, 40, 480, 640), workerShot(k, 90, 480, 640), workerShot(k, 155, 480, 640)); }
                case "glutton" -> { bright = 1.1F; yield row(shadeShot(true, 0, 100, 0, 0, 0, 560, 760, 5), shadeShot(true, 35, 157, .5F, 0, 0, 560, 760, 5), shadeShot(true, 20, 157, 0, 1, 1, 560, 760, 5), shadeShot(true, 150, 157, 0, 0, 0, 560, 760, 5)); }
                case "newcomers" -> {
                    begin(1200, 760, new double[]{.2, 1.35, 5.2}, new double[]{.25, 1.25, 0}, 44, 0x07060B);
                    ambient = .62F; lamp = new double[]{1.5, 1.0, 2.9, .62};
                    ground("gloom_grass_top", 0, 0, 5);
                    glutton(-1.05, -.3, 14, 157, 0, 0, 0);
                    folded(1.75, .5, -28, 100, 0, 1, 0);
                    yield end();
                }
                case "rift" -> row(riftShot(0, 100, new double[]{1, 1.9, 9}, new double[]{.4, 2.3, 0}, 42, 760, 700), riftShot(.8F, 140, new double[]{-5, 2.4, 6}, new double[]{0, 1.8, 0}, 42, 600, 700), riftShot(0, 100, new double[]{6, 2, 34}, new double[]{0, 11, 0}, 50, 600, 700));
                case "slumberer" -> {
                    double[] from = {1.2, 2.6, 17}, at = {0, 2.7, 0};
                    yield row(slumberShot(0, 35, 0, 0, from, at, 38, 760, 640), slumberShot(0, 35, 1, 0, from, at, 38, 760, 640), slumberShot(0, 35, 1, 1, from, at, 38, 760, 640));
                }
                case "slumberer_side" -> row(slumberShot(0, 35, 0, 0, new double[]{-11, 5, 11}, new double[]{0, 2, 0}, 42, 760, 640), slumberShot(0, 35, 1, 1, new double[]{11, 5, 11}, new double[]{0, 2, 0}, 42, 760, 640), slumberShot(0, 35, 0, 0, new double[]{-3, 6, -17}, new double[]{0, 2, 0}, 42, 760, 640));
                case "guide" -> { bright = 1.1F; yield row(lightShot(true, 90, 100, 0, 6, 0, 640, 800), lightShot(true, 35, 157, 1, 4, 0, 640, 800), lightShot(true, 0, 100, 0, 0, 0, 480, 800), lightShot(true, 60, 105, 0, 3, 1, 640, 800)); }
                case "surveyor" -> { bright = 1.1F; yield row(outsideShot(-1, 20, 0, 0, 0, 560, 760), outsideShot(-1, 60, 0, 0, 1, 560, 760), outsideShot(-1, 75, 1, 0, 0, 560, 760), outsideShot(-1, 40, 2, 0, 0, 560, 760), outsideShot(-1, 10, 3, 0, 0, 560, 760), outsideShot(-1, 160, 0, 0, 0, 560, 760)); }
                case "umbra" -> { bright = 1.1F; yield row(umbraShot(0, 0, 1.4, 4.6, 560, 860), umbraShot(35, 0, 1.4, 4.6, 560, 860), umbraShot(150, 0, 1.4, 4.6, 560, 860), umbraShot(-25, 1, 1.4, 4.6, 560, 860)); }
                case "umbra_teaser" -> {
                    begin(1000, 1200, new double[]{.1, 1.5, 3.9}, new double[]{0, 1.25, 0}, 40, 0x0B0B12);
                    ambient = .92F; lamp = new double[]{1.5, 2.6, 2.4, .5};
                    ground("gloom_grass_top", 0, 0, 7);
                    umbra(0, 0, 24, 157, 0, -14, 2);
                    BufferedImage whole = end();
                    begin(1000, 1200, new double[]{.3, 1.95, 2.1}, new double[]{0, 1.72, 0}, 40, 0x0B0B12);
                    ambient = .95F; lamp = new double[]{1.5, 2.6, 2.4, .5};
                    umbra(0, 0, -20, 130, 1, 22, 0);
                    yield row(whole, end());
                }
                case "night" -> row(buildShot("night_nook", 205), buildShot("night_pool_1", 28), buildShot("night_pool_2", 28), buildShot("night_curtain_hem", 28));
                case "night_scene" -> {
                    begin(1500, 860, new double[]{.1, 1.75, 5.2}, new double[]{.1, 1.0, 0}, 42, 0x0B0B12);
                    ambient = .9F; lamp = new double[]{.4, 2.4, 2.6, .5};
                    ground("gloom_grass_top", 0, 0, 7);
                    block("night_nook", mul(move(-1.7, 0, .6), turn(1, 160)));
                    block("night_pool_1", 0, 0, 1.0);
                    block("night_pool_2", 1.3, 0, .2);
                    for (int q = 0; q < 3; q++) { block("night_curtain", 2.0 + q, 1, -1); block("night_curtain_hem", 2.0 + q, 0, -1); }
                    umbra(-.35, -1.2, 10, 157, 0, 0, 4);
                    yield end();
                }
                case "waterfall" -> waterfall(1600, 1200, new double[]{-.9, 1.8, 5.3}, new double[]{-.42, 1.3, 0}, 33);
                case "waterfall_near" -> waterfall(900, 900, new double[]{-.5, 1.9, 3.2}, new double[]{0, 1.45, 0}, 32);
                case "giant" -> row(giantShot(2, 24, "", 700, 900), giantShot(2, 90, "", 560, 900), giantShot(2, 205, "", 700, 900));
                case "giant_low" -> giantShot(0, 14, "head 4 -6 -3", 1200, 1200);
                case "giant_full" -> giantShot(1, 12, "head 10 0 -4; arm_r -10 0 5; fore_r -16 0 0; arm_l -6 0 -5; fore_l -22 0 0; leg_r -8 0 0; leg_l 7 0 0", 1500, 1300);
                case "umbra_face" -> { bright = 1.1F; yield row(umbraShot(0, 0, 1.85, 1.9, 700, 700), umbraShot(35, 2, 1.85, 1.9, 700, 700)); }
                case "outside" -> {
                    begin(1500, 860, new double[]{.2, 1.6, 7.6}, new double[]{.1, 1.45, 0}, 44, 0x07060B);
                    ambient = .62F; lamp = new double[]{-.6, 2.2, 2.6, .7};
                    ground("gloom_grass_top", 0, 0, 7);
                    surveyor(-1.0, .9, 38, 121, 0, 3);
                    wonder(1, 1.6, -.9, -16, 0, 0);
                    wonder(0, -3.3, -.5, 40, 1, 0);
                    wonder(2, 3.6, .9, -10, 0, 0);
                    yield end();
                }
                case "wonders" -> { bright = 1.1F; yield row(outsideShot(0, 25, 0, 0, 0, 460, 620), outsideShot(0, 40, 1, 0, 0, 460, 620), outsideShot(0, 30, 2, 0, 0, 460, 620), outsideShot(1, 20, 0, 0, 0, 560, 620), outsideShot(1, 20, 0, .7F, 0, 560, 620), outsideShot(2, 20, 0, 0, 0, 700, 620)); }
                case "lights" -> {
                    begin(1200, 760, new double[]{.3, 1.5, 7.9}, new double[]{.1, 2.4, 0}, 46, 0x07060B);
                    ambient = .56F; lamp = new double[]{.6, 1.9, 2.2, .8};
                    ground("gloom_grass_top", 0, 0, 7);
                    guide(-1.0, -.6, 28, 157, 0, 2, 0);
                    candler(2.0, 1.2, -24, 100, 0, 7, 0);
                    yield end();
                }
                case "woolback", "stout", "strider", "palehorn", "burrower" -> { bright = 1.1F; int f = Arrays.asList(FaunaModel.NAME).indexOf(s); yield row(faunaShot(f, 35, 0, 0), faunaShot(f, 0, 0, 0), faunaShot(f, 70, .6F, 0), faunaShot(f, 75, 0, 1), faunaShot(f, 150, 0, 0)); }
                case "fauna_light" -> {
                    begin(1500, 640, new double[]{0, 1.7, 7.0}, new double[]{0, .95, 0}, 34, 0xA8B4C4);
                    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { float q = y / (float) H; int o = (y * W + x) * 3; color[o] = 150 + 90 * q; color[o + 1] = 160 + 60 * q; color[o + 2] = 190 - 20 * q; }
                    ambient = 1; meadow(0x4E7634, 24);
                    fauna(1, .2, -1.0, -32, 100, 0, 0); fauna(0, -2.3, .5, 40, 100, .3F, 0); fauna(0, -3.6, -1.9, 100, 130, 0, 1); fauna(2, 2.4, .9, -30, 100, 0, 0); fauna(2, 3.4, -1.0, 60, 90, 0, 1);
                    yield end();
                }
                case "fauna_dark" -> {
                    begin(1500, 640, new double[]{0, 1.7, 7.0}, new double[]{0, 1.25, 0}, 34, 0x0B0A12);
                    ambient = .75F; lamp = new double[]{.2, 2.6, 3.0, .7};
                    ground("gloom_grass_top", 0, 0, 14);
                    fauna(3, -1.2, -.6, 42, 100, 0, 0); fauna(3, -3.4, -2.4, 80, 130, 0, 1); fauna(4, 1.7, .7, -35, 100, .3F, 0); fauna(4, 3.6, -1.6, 50, 90, 0, 1);
                    yield end();
                }
                case "kindly" -> {
                    begin(1500, 960, new double[]{0, 1.5, 11.5}, new double[]{0, 3.5, 0}, 50, 0x0A0A14);
                    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { float q = Math.max(0, y / (float) H - .1F); int o = (y * W + x) * 3; color[o] = 9 + 22 * q; color[o + 1] = 9 + 20 * q; color[o + 2] = 20 + 38 * q; }
                    Random r = new Random(9);
                    for (int n = 0; n < 260; n++) { int at = (r.nextInt(H * 6 / 10) * W + r.nextInt(W - 2)) * 3; float v = 70 + r.nextInt(150); for (int q = 0; q < 6; q++) { color[at + q] = v; color[at + W * 3 + q] = v; } }
                    ambient = .85F; lamp = new double[]{.4, 3.0, 4.2, .9};
                    ground("gloom_grass_top", 0, 0, 14);
                    hillock(-3.1, .4, 30, 100, 0, 63, 0);
                    mender(2.7, 1.6, -22, 108, 0, 6, .6F);
                    skyRay(.8, 6.9, -4.5, -38, 128, false, .25F, 0, -22);
                    skyRay(5.4, 4.6, .8, -30, 100, true, 0, 0, -20);
                    yield end();
                }
                case "mender_face" -> { bright = 1.1F; begin(700, 700, new double[]{.5, 2.5, 2.6}, new double[]{0, 2.35, 0}, 45, 0x15141D); ambient = bright; mender(0, 0, 10, 100, 0, 0, 0); yield end(); }
                case "mender" -> { bright = 1.1F; yield row(kindShot(0, 0, 100, 0, 0, 0, 560, 760), kindShot(0, 40, 157, .3F, 3, 0, 560, 760), kindShot(0, 15, 108, 0, 6, 1, 560, 760), kindShot(0, 145, 100, 0, 6, 0, 620, 760)); }
                case "hillock" -> { bright = 1.1F; yield row(kindShot(1, 0, 100, 0, 63, 0, 700, 700), kindShot(1, 40, 157, 1, 21, 0, 760, 700), kindShot(1, 35, 100, 0, 63, 1, 760, 700), kindShot(1, 150, 100, 0, 63, 0, 760, 700)); }
                case "sky_ray" -> { bright = 1.1F; yield row(kindShot(2, 35, 100, 0, 0, 0, 860, 640), kindShot(3, 20, 130, 0, 0, 0, 860, 640), kindShot(4, 30, 100, 0, 0, 0, 480, 640), kindShot(4, 30, 100, 0, 0, 1, 480, 640)); }
                case "extinct" -> { bright = 1.0F; double[] e = {0, 3, 13}, t = {0, 3.4, 0}; yield row(extinctShot(700, 900, 0, e, t, 44), extinctShot(700, 900, 38, e, t, 44), extinctShot(700, 900, 155, e, t, 44)); }
                case "extinct_poses" -> { bright = 1.0F; yield row(extinctPose(20, 60, .5F, 0, 0, 0, 0, 0), extinctPose(20, 100, 0, 1, 0, 0, 0, 0), extinctPose(20, 100, 0, 1, 0, 0, 0, 1), extinctPose(20, 100, 0, 0, 1, 0, 0, 0), extinctPose(20, 100, 0, 0, 1, 0, 0, 1), extinctPose(35, 100, 0, 0, 0, 1, 0, 0), extinctPose(15, 100, 0, 0, 0, 0, 1, 0)); }
                case "extinct_teaser" -> { bright = .75F; yield extinctShot(1200, 1300, 20, new double[]{.8, 1.3, 11}, new double[]{0, 3.7, 0}, 47); }
                case "dustling" -> { bright = 1.1F; yield row(hordeShot(s, 0, 100, 0, 0, 0, 0), hordeShot(s, 40, 157, .5F, 0, 0, 0), hordeShot(s, 155, 100, 0, 0, 0, 0), hordeShot(s, 10, 100, 0, 1, 0, 0), hordeShot(s, 40, 100, 0, 1, 1, 0), hordeShot(s, 30, 100, 0, 1, 0, 1)); }
                case "skulker" -> { bright = 1.1F; yield row(hordeShot(s, 0, 100, 0, 0, 0, 0), hordeShot(s, 50, 100, 0, 0, 0, 0), hordeShot(s, 90, 100, 0, 1, 0, 0), hordeShot(s, 70, 106, 1, 0, 0, 0), hordeShot(s, 150, 112, 1, 0, 0, 0)); }
                case "sooter" -> { bright = 1.1F; yield row(hordeShot(s, 0, 100, 0, 0, 0, 0), hordeShot(s, 45, 157, .5F, 0, 0, 0), hordeShot(s, 15, 100, 0, 1, 0, 0), hordeShot(s, 40, 100, 0, 0, 1, 0), hordeShot(s, 155, 100, 0, 0, 0, 0)); }
                case "knocker" -> { bright = 1.1F; yield row(hordeShot(s, 0, 100, 0, 0, 0, 0), hordeShot(s, 50, 157, .5F, 0, 0, 0), hordeShot(s, 80, 100, 0, 0, 1, 1), hordeShot(s, 0, 100, 0, 1, 0, 0), hordeShot(s, 155, 100, 0, 0, 0, 1)); }
                case "horde" -> {
                    begin(1500, 860, new double[]{0, 1.25, 7.2}, new double[]{0, 1.45, 0}, 38, 0x07060B);
                    ambient = .60F; lamp = new double[]{.3, 1.5, 3.2, .75};
                    ground("gloom_grass_top", 0, 0, 7);
                    horde("dustling", -.35, 0, -.9, 6, 100, 0, 1, 0, 0);
                    horde("skulker", -2.35, 0, .7, 48, 100, 0, 1, 0, 0);
                    horde("sooter", 2.25, 0, .2, -24, 157, .2F, 0, 0, 0);
                    yield end();
                }
                case "beasts" -> { bright = .62F; yield beasts(); }
                case "candles" -> { BufferedImage[] r = new BufferedImage[CANDLES.length]; for (int k = 0; k < r.length; k++) r[k] = buildShot("strange_candle_" + CANDLES[k], 28); yield row(r); }
                case "trophies" -> row(buildShot("trophy_moth", 205), buildShot("trophy_bell", 205), buildShot("trophy_sun", 205), buildShot("lure_bowl", 28), buildShot("lure_bowl_lit", 28));
                case "strike" -> { bright = 1.1F; yield row(ringerShot(0, 100, 0, 1, 0, 0, 0), ringerShot(0, 101, 0, 1, 1, 0, 0), ringerShot(40, 100, 0, 1, 0, 0, 0)); }
                case "moth" -> { bright = 1.1F; yield row(mothShot(0, 100, 0, 0, 0), mothShot(40, 110, 0, 0, 0), mothShot(150, 100, 0, 0, 0), mothShot(60, 104, 0, 1, 0), mothShot(35, 100, 1, 0, 0)); }
                case "ringer" -> { bright = 1.1F; yield row(ringerShot(0, 100, 0, 0, 0, 0, 0), ringerShot(35, 157, .4F, 0, 0, 0, 0), ringerShot(15, 100, 0, 1, 0, 0, 0), ringerShot(20, 100, 0, 0, 0, 1, 0), ringerShot(150, 100, 0, 0, 0, 0, 0)); }
                case "candler" -> { bright = 1.1F; yield row(lightShot(false, 0, 100, 0, 9, 1, 560, 760), lightShot(false, 40, 157, .3F, 9, 0, 560, 760), lightShot(false, 90, 100, 0, 5, 1, 560, 760), lightShot(false, 160, 100, 0, 9, 0, 560, 760)); }
                case "folded" -> { bright = 1.2F; yield row(shadeShot(false, 30, 100, 0, 1, 0, 560, 760, 5), shadeShot(false, 40, 157, .8F, 0, 0, 560, 760, 5), shadeShot(false, 0, 100, 0, 0, 1, 560, 760, 5.6), shadeShot(false, 70, 130, 0, 0, 1, 560, 760, 5.6)); }
                case "guardian" -> row(mobShot("guardian", 0, 100, 0, 0, 520, 900, 5.6), mobShot("guardian", 40, 157, .7F, 0, 520, 900, 5.6));
                case "echo" -> row(mobShot("echo", 0, 100, 0, 0, 520, 900, 3.8), mobShot("echo", 40, 157, .7F, 0, 520, 900, 3.8), mobShot("echo", 165, 60, .3F, 0, 520, 900, 3.8));
                case "machines" -> {
                    BufferedImage[] r = new BufferedImage[5];
                    for (var k : MachineModel.Kind.values()) r[k.ordinal()] = machineShot(k, 460, 620);
                    yield row(r);
                }
                case "folk" -> folkShot(0, 0);
                case "folk2" -> folkShot(4, 0);
                case "folk3" -> folkShot(0, 25);
                case "village" -> villageSheet();
                case "guest" -> guestSheet();
                case "stillkin_new" -> row(stillShot(0, 0, 420, 620), stillShot(0, 40, 420, 620), stillShot(0, 160, 420, 620), stillFace(0, 28));
                case "stillkin_face" -> row(stillFace(0, 0), stillFace(0, 32), stillFace(0, 75), stillFace(2, 20));
                case "stillkin" -> row(stillShot(0, 0, 420, 620), stillShot(0, 40, 420, 620), stillShot(0, 160, 420, 620), stillShot(1, 40, 420, 620), stillShot(2, 30, 420, 620), stillShot(3, 40, 420, 620));
                case "quiet" -> quietSheet();
                case "nest" -> row(nestShot(1.3, -3), nestShot(-1.6, 3));
                case "lanterns" -> row(standShot("light_lantern_full", 25, 900, 1000), standShot("dark_lantern_full", 40, 900, 1000));
                case "lantern_states" -> row(standShot("light_lantern_full", 40, 300, 380), standShot("light_lantern_low", 40, 300, 380), standShot("light_lantern_out", 40, 300, 380), standShot("dark_lantern_full", 40, 300, 380), standShot("dark_lantern_low", 40, 300, 380), standShot("dark_lantern_out", 40, 300, 380));
                case "arm_empty" -> emptyShot(854, 480);
                case "arm_hand" -> row(handShot("light_lantern_full", 640, 360), handShot("dark_lantern_full", 640, 360), handShot("dawn_glaive", 640, 360), handShot("dark_blade", 640, 360));
                case "lantern_hand" -> row(handShot("light_lantern_full", 854, 480), handShot("dark_lantern_full", 854, 480));
                case "lantern_carry" -> row(carryShot("light_lantern_full", 25, 420, 560), carryShot("light_lantern_full", 90, 420, 560), carryShot("dark_lantern_full", 25, 420, 560), carryShot("dark_lantern_full", -60, 420, 560));
                case "shard_armor" -> row(knightShot(true, "hclf", null, 0, .25, 480, 640), knightShot(true, "hclf", null, 35, .25, 480, 640), knightShot(true, "hclf", null, 160, .25, 480, 640),
                        knightShot(false, "hclf", null, 0, .25, 480, 640), knightShot(false, "hclf", null, -35, .25, 480, 640), knightShot(false, "hclf", null, 160, .25, 480, 640));
                case "garb_light", "garb_shadow", "garb_keeper", "garb_binder" -> {
                    int k = List.of(PathGarb.TEXTURES).indexOf(s);
                    yield row(garbShot(k, null, 0, 0, 200, 480, 640), garbShot(k, null, 35, .5F, 230, 480, 640), garbShot(k, null, 155, .5F, 260, 480, 640), garbShot(k, null, 180, 0, 300, 480, 640), garbShot(k, "Lclf", 20, .3F, 320, 480, 640), garbShot(k, "Lclf", 160, .3F, 320, 480, 640), garbShot(k, "Dclf", 160, .3F, 340, 480, 640));
                }
                case "pack" -> row(packShot(null, 180, 0, 3.4, 640, 800), packShot(null, 142, .4F, 3.4, 640, 800), packShot(null, 218, .5F, 3.4, 640, 800), packShot(null, 28, .2F, 3.4, 640, 800));
                case "pack_armour" -> row(packShot("Lclf", 150, .3F, 3.4, 480, 640), packShot("Lclf", 90, 0, 3.4, 480, 640), packShot("Dclf", 150, .3F, 3.4, 480, 640), packShot("Lclf", 20, .2F, 3.4, 480, 640));
                case "pack_close" -> row(packShot(null, 150, 0, 1.9, 1000, 1000), packShot(null, 212, .2F, 1.9, 1000, 1000));
                case "classes" -> row(classShot(0, 0), classShot(1, 0), classShot(2, 0), classShot(3, 0));
                case "classes_back" -> row(classShot(0, 1), classShot(1, 1), classShot(2, 1), classShot(3, 1));
                case "classes_front" -> row(classShot(0, 2), classShot(1, 2), classShot(2, 2), classShot(3, 2));
                case "little" -> { begin(1800, 1000, new double[]{0, 1.1, 8}, new double[]{0, .15, 0}, 15, 0x3A3658); ambient = 1; float[][] st = {{0, 0, 0, 0, 20}, {0, 0, 0, 1, 30}, {1.43F, 1, 0, 0, 40}, {0, 1, 0, 1, 50}, {0, 0, 1, 0, 60}};
                    for (int a1 = 0; a1 < 5; a1++) for (int a2 = 0; a2 < 2; a2++) { double up = a2 == 0 ? .3 : -.85; float[] q = st[a1]; LITTLE_Y = up; little(-1.56 + .78 * a1, 0, a2 == 0 ? 18 : 100, q[4], q[0], q[1], q[2], q[3], 0); } LITTLE_Y = 0; yield end(); }
                case "jobs" -> { begin(2000, 1700, new double[]{0, .9, 9}, new double[]{0, -.2, 0}, 33, 0x3A3658); ambient = 1;
                    float[][] when = {{0, 14, 32, 40}, {0, 6, 16.5F, 22}, {0, 30, 40, 70}, {0, 2, 8, 12}, {0, 10, 25, 40}, {0, 60, 60, 60}};
                    for (int j = 1; j < 7; j++) for (int a2 = 0; a2 < 5; a2++) { LITTLE_JOB = j; LITTLE_DYE = j % 3; LITTLE_Y = 1.0 - .87 * a2; little(-2.25 + .9 * (j - 1), 0, new double[]{20, 150, 75, 75, 20}[a2], a2 < 2 ? 20 : when[j - 1][a2 - 1], 0, 0, a2 < 2 ? 0 : 1, 0, 0); }
                    LITTLE_Y = 0; LITTLE_JOB = LITTLE_DYE = 0; yield end(); }
                case "idles" -> { begin(1500, 900, new double[]{0, .9, 9}, new double[]{0, .25, 0}, 15, 0x3A3658); ambient = 1;
                    for (int j = 0; j < 3; j++) for (int a2 = 0; a2 < 2; a2++) { LITTLE_IDLE = 1; LITTLE_REST = j; LITTLE_DYE = j; LITTLE_Y = .3 - .95 * a2; little(-.9 + .9 * j, 0, a2 == 0 ? 20 : 85, 32, 0, 0, 0, 0, 0); }
                    LITTLE_Y = LITTLE_IDLE = 0; LITTLE_REST = LITTLE_DYE = 0; yield end(); }
                case "loots" -> { begin(1920, 420, new double[]{0, 1.5, 7}, new double[]{0, .27, 0}, 10.5, 0x241A18); ambient = .95F; tint = new double[]{1.05, .98, .9}; for (int li = 0; li < 8; li++) dusk("loot_" + LOOT[li], -2.45 + .7 * li, 0, 0, 24, 1, 1, 10); yield end(); }
                case "dusk_arms" -> row(weaponShot("dusk_blade", 0, 4, 11, 420, 900), weaponShot("dusk_blade", 40, 4, 11, 330, 900), weaponShot("dusk_bow", 0, 8, 17, 420, 900), weaponShot("dusk_bow_0", 0, 8, 17, 740, 900), weaponShot("dusk_bow_2", 0, 8, 17, 740, 900));
                case "dusk_arms_held" -> row(handShot("dusk_blade", 640, 400), handShot("dusk_bow", 640, 400), handShot("dusk_bow_2", 640, 400), knightShot(false, "hclf", "dusk_blade", 30, .2, 930, 400));
                case "dusk_bow_view" -> row(weaponShot("dusk_bow", 0, 8, 17, 900, 1000), weaponShot("dusk_bow", 42, 8, 17, 620, 1000), knightShot(false, "hclf", "dusk_bow", 62, .2, 760, 1000));
                case "bow_lantern" -> row(weaponShot("core_bow", 0, 8, 14.5, 860, 1000), weaponShot("core_bow", 40, 8, 14.5, 620, 1000), standShot("light_lantern_full", 30, 700, 1000));
                case "bow_aim" -> {
                    armLift = 1.5;
                    BufferedImage r = row(knightShot(true, "", "core_bow", 60, .2, 700, 600), knightShot(true, "", "core_bow", -20, .2, 600, 600));
                    armLift = .32;
                    yield r;
                }
                case "bow_hand" -> row(handShot("core_bow", 960, 600), knightShot(true, "", "core_bow", 60, .2, 600, 600), knightShot(true, "", "core_bow", -20, .2, 600, 600));
                case "class_things" -> row(buildShot("core_ember_lit", 28), buildShot("core_ember_out", 28), grownShot(22, .3), grownShot(150, .5));
                case "garb_all" -> {
                    BufferedImage[] r = new BufferedImage[4];
                    for (int k = 0; k < 4; k++) {
                        begin(760, 760, new double[]{0, 1.35, 5.0}, new double[]{0, .98, 0}, 31, 0x14121C);
                        ambient = .95F; lamp = new double[]{1.4, 2.0, 2.2, .5};
                        ground("gloom_grass_top", 0, 0, 4);
                        garb(k, null, .62, .2, k == 0 ? 26 : 14, .22, .25F, 200 + k * 31, true);
                        garb(k, null, -.66, -.1, 158, .22, .4F, 330 + k * 31, true);
                        r[k] = end();
                    }
                    yield row(r);
                }
                case "shard_weapons" -> row(weaponShot("dawn_glaive", 0, 8, 19, 380, 900), weaponShot("dawn_glaive", 40, 8, 19, 300, 900), weaponShot("moth_glaive", 0, 8, 19, 400, 900),
                        weaponShot("dark_blade", 0, 10, 15, 380, 900), weaponShot("dark_blade", 40, 10, 15, 300, 900), weaponShot("bell_blade", 0, 9, 15, 380, 900));
                case "shard_teaser" -> {
                    begin(1500, 900, new double[]{-.1, 1.3, 5.6}, new double[]{-.3, 1.2, 0}, 32, 0x0D0C13);
                    ambient = .85F; lamp = new double[]{.2, 1.6, 1.9, .75};
                    ground("gloom_grass_top", 0, 0, 5);
                    knight(true, "hclf", "dawn_glaive", 1.15, -.1, 30, .22);
                    knight(false, "hclf", "dark_blade", -.85, .35, 38, -.22);
                    yield end();
                }
                case "shard_hand" -> row(handShot("dawn_glaive", 640, 400), handShot("dark_blade", 640, 400), handShot("moth_glaive", 640, 400), handShot("bell_blade", 640, 400));
                case "shard_held" -> row(knightShot(true, "hclf", "dawn_glaive", 30, .2, 700, 760), knightShot(false, "hclf", "dark_blade", 30, .2, 700, 760), knightShot(true, "clf", "moth_glaive", 80, .2, 700, 760), knightShot(false, "clf", "bell_blade", 80, .2, 700, 760));
                case "building" -> row(buildShot(System.getProperty("model"), 28), buildShot(System.getProperty("model"), 62));
                case "buildings" -> {
                    BufferedImage[] r = new BufferedImage[9];
                    String[] n = {"distiller", "hearth", "ember_forge", "cleansing_workshop", "greenhouse", "observatory", "watchtower", "shadow_trap", "light_warden"};
                    for (int k = 0; k < 9; k++) r[k] = buildShot(n[k], 28);
                    yield row(r);
                }
                case "beacons" -> row(standShot("light_beacon_1", 30, 420, 500), standShot("light_beacon_2", 30, 420, 500), standShot("light_beacon_3", 30, 420, 500));
                case "drill" -> machineShot(MachineModel.Kind.LIGHT, 900, 1000);
                case "wisp" -> {
                    // every step of growth, then the same with skills learned
                    BufferedImage[] r = new BufferedImage[6];
                    for (int k = 0; k < 6; k++) r[k] = wispShot(k + 1, 0, 300 + k * 23, 20 - k * 8, 0, 300, 420);
                    yield row(r);
                }
                case "wisp_wear" -> row(wearShot(WispWear.SCARF, 3, 0, 300, 14, 700, 800), wearShot(WispWear.CROWN, 3, 0, 346, 10, 700, 800),
                        wearShot(WispWear.GOGGLES, 3, 0, 380, 14, 700, 800), wearShot(WispWear.SNUFFER, 3, 0, 420, 12, 700, 800));
                case "wisp_skills" -> row(wispShot(3, WispShape.learned(4, 0, 0), 300, 15, 0, 400, 480), wispShot(3, WispShape.learned(0, 4, 0), 330, 15, 0, 400, 480),
                        wispShot(3, WispShape.learned(0, 0, 4), 360, 15, 0, 400, 480), wispShot(5, WispShape.learned(5, 4, 4), 390, 15, 0, 400, 480));
                case "wisp_feel" -> {
                    BufferedImage[] r = new BufferedImage[9];
                    // calm, curious, joy, proud, bored, asleep, fright, anger, dread
                    double[] yaw = {8, 26, 6, -8, 18, 14, 6, -20, 24}, eyes = {8, 70, 6, -8, 40, 14, 0, -50, -60}, down = {.06, -.25, .06, .1, -.1, 0, .1, 0, .1};
                    for (int k = 0; k < 9; k++) r[k] = feelShot(k, 322 + k * 113, yaw[k], eyes[k], down[k], 0, 420, 460);
                    yield row(r);
                }
                case "wisp_feel_wear" -> row(feelShot(1, 330, 20, 60, -.2, WispWear.GOGGLES, 420, 460), feelShot(2, 330, 6, 6, 0, WispWear.SCARF, 420, 460), feelShot(7, 330, -10, -40, 0, WispWear.CROWN, 420, 460), feelShot(6, 330, 6, 6, 0, WispWear.SNUFFER, 420, 460));
                case "wisp_big" -> row(wispShot(4, WispShape.learned(2, 1, 1), 310, 18, 0, 800, 900), wispShot(5, WispShape.learned(3, 4, 4), 346, -8, 0, 800, 900));
                default -> throw new IllegalArgumentException(s);
            };
            ImageIO.write(i, "png", new File(out, s + ".png"));
        }
    }
}
