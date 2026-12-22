import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Faded World skin for vanilla windows. Takes the vanilla GUI textures (only for their geometry: where the panel,
 * the slots and the sprites are) and repaints them: a dark wood frame with a gold inner line and rivets,
 * an ashen parchment inside, slots as dark sockets with a warm rim, sprites in ember and gold.
 * Run: java GuiSkin.java <client.jar or folder with assets/> <out dir>
 */
public class GuiSkin {
    static final int BG = 0xC6C6C6, HI = 0xFFFFFF, SH = 0x555555, OUT = 0x000000, SLOT = 0x8B8B8B, SLOT_DARK = 0x373737;

    public static void main(String[] args) throws Exception {
        File src = new File(args[0]), out = new File(args[1]);
        int n = 0;
        if (src.isDirectory()) {
            for (String name : list(src)) n += handle(name, new java.io.FileInputStream(new File(src, name)), out);
        } else {
            try (ZipFile zip = new ZipFile(src)) {
                for (var it = zip.entries(); it.hasMoreElements(); ) {
                    ZipEntry e = it.nextElement();
                    if (!e.isDirectory() && wanted(e.getName())) n += handle(e.getName(), zip.getInputStream(e), out);
                }
            }
        }
        System.out.println("GuiSkin: repainted " + n + " textures");
    }

    static java.util.List<String> list(File root) {
        java.util.List<String> r = new java.util.ArrayList<>();
        walk(root, root, r);
        return r;
    }

    static void walk(File root, File f, java.util.List<String> r) {
        if (f.isDirectory()) {
            File[] k = f.listFiles();
            if (k != null) for (File c : k) walk(root, c, r);
        } else {
            String rel = root.toPath().relativize(f.toPath()).toString().replace('\\', '/');
            if (wanted(rel)) r.add(rel);
        }
    }

    static boolean wanted(String n) {
        return (n.startsWith("assets/minecraft/textures/gui/container/") && n.endsWith(".png"))
                || n.equals("assets/minecraft/textures/gui/widgets.png")
                || n.equals("assets/minecraft/textures/gui/recipe_book.png")
                || n.equals("assets/minecraft/textures/gui/toasts.png")
                || n.equals("assets/minecraft/textures/gui/recipe_button.png")
                || n.equals("assets/minecraft/textures/gui/demo_background.png");
    }

    static int handle(String name, InputStream in, File out) throws Exception {
        BufferedImage img;
        try (in) {
            img = ImageIO.read(in);
        }
        if (img == null) return 0;
        BufferedImage dst = name.endsWith("recipe_button.png") ? recipeButton(img)
                : name.endsWith("widgets.png") || name.endsWith("toasts.png") ? widgets(img) : container(img);
        File f = new File(out, name);
        f.getParentFile().mkdirs();
        ImageIO.write(dst, "png", f);
        if (System.getenv("FW_SKIN_DUMP") != null && (name.contains("generic_54") || name.contains("furnace") || name.contains("crafting_table")
                || name.endsWith("container/inventory.png") || name.endsWith("widgets.png"))) {
            var bo = new java.io.ByteArrayOutputStream();
            ImageIO.write(img, "png", bo);
            System.out.println("VANILLA " + name + " " + Base64.getEncoder().encodeToString(bo.toByteArray()));
        }
        return 1;
    }

    // ------------------------------------------------------------------ noise

    static double hash(int x, int y, int seed) {
        long h = x * 374761393L + y * 668265263L + seed * 982451653L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return ((h & 0xFFFF) / 65535.0) * 2 - 1;
    }

    static double smooth(double x, double y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
    }

    static int rgb(double r, double g, double b) {
        return (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    // ------------------------------------------------------------------ containers

    static boolean black(BufferedImage img, int x, int y) {
        int c = img.getRGB(x, y);
        return (c >>> 24) > 0 && (c & 0xFFFFFF) == OUT;
    }

    /** The main window sits at 0,0; its right and bottom edges are long black lines. Sprites lie outside it. */
    static int[] panelRect(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int pw = -1, ph = -1;
        for (int x = 100; x < w && pw < 0; x++) {
            int y0 = 1;
            while (y0 < 5 && !black(img, x, y0)) y0++;
            int run = 0;
            for (int y = y0; y < h && black(img, x, y); y++) run++;
            if (run >= 50) pw = x + 1;
        }
        if (pw < 0) return null;
        for (int y = 60; y < h && ph < 0; y++) {
            int x0 = 1;
            while (x0 < 5 && !black(img, x0, y)) x0++;
            int run = 0;
            for (int x = x0; x < pw && black(img, x, y); x++) run++;
            if (run >= pw * 0.6) ph = y + 1;
        }
        if (ph < 0) return null;
        return new int[]{0, 0, pw - 1, ph - 1};
    }

    static BufferedImage container(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] box = panelRect(img);
        int[] dist = new int[w * h];
        if (box != null) {
            // Distance (in steps) from every panel pixel to the outside of the panel.
            java.util.Arrays.fill(dist, Integer.MAX_VALUE);
            ArrayDeque<Integer> q = new ArrayDeque<>();
            for (int y = 0; y <= box[3]; y++) {
                for (int x = 0; x <= box[2]; x++) {
                    if (alpha(img, x, y) == 0) continue;
                    boolean edge = false;
                    for (int dy = -1; dy <= 1 && !edge; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            int nx = x + dx, ny = y + dy;
                            if (nx < 0 || ny < 0 || nx > box[2] || ny > box[3] || alpha(img, nx, ny) == 0) {
                                edge = true;
                                break;
                            }
                        }
                    }
                    if (edge) {
                        dist[y * w + x] = 1;
                        q.add(y * w + x);
                    }
                }
            }
            while (!q.isEmpty()) {
                int i = q.poll();
                int x = i % w, y = i / w;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx, ny = y + dy;
                        if (nx < 0 || ny < 0 || nx > box[2] || ny > box[3]) continue;
                        int j = ny * w + nx;
                        if (alpha(img, nx, ny) == 0 || dist[j] <= dist[i] + 1) continue;
                        dist[j] = dist[i] + 1;
                        q.add(j);
                    }
                }
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                if (a == 0) {
                    dst.setRGB(x, y, 0);
                    continue;
                }
                int c = argb & 0xFFFFFF;
                boolean panel = box != null && x <= box[2] && y <= box[3];
                int col = panel ? panelPixel(c, x, y, dist[y * w + x], box) : sprite(c);
                dst.setRGB(x, y, (a << 24) | col);
            }
        }
        if (box != null) {
            int[][] corners = {{box[0] + 1, box[1] + 1}, {box[2] - 4, box[1] + 1}, {box[0] + 1, box[3] - 4}, {box[2] - 4, box[3] - 4}};
            for (int[] p : corners) rivet(dst, p[0], p[1]);
        }
        return dst;
    }

    static int alpha(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) >>> 24;
    }

    static void rivet(BufferedImage dst, int x, int y) {
        int[][] px = {
                {0x3A2410, 0x8A6030, 0x8A6030, 0x3A2410},
                {0x8A6030, 0xFFE8B0, 0xD8A050, 0x6A4420},
                {0x8A6030, 0xD8A050, 0xB07838, 0x5A3818},
                {0x3A2410, 0x6A4420, 0x5A3818, 0x2A1A0C}};
        for (int dy = 0; dy < 4; dy++) {
            for (int dx = 0; dx < 4; dx++) {
                int xx = x + dx, yy = y + dy;
                if (xx < 0 || yy < 0 || xx >= dst.getWidth() || yy >= dst.getHeight()) continue;
                if ((dst.getRGB(xx, yy) >>> 24) == 0) continue;
                dst.setRGB(xx, yy, 0xFF000000 | px[dy][dx]);
            }
        }
    }

    static int panelPixel(int c, int x, int y, int d, int[] box) {
        boolean top = y - box[1] < 5, bottom = box[3] - y < 5;
        // Frame: outline, dark wood, gold line, a thin shadow into the parchment.
        if (d == 1) return 0x120C0A;
        if (d <= 3) {
            double grain = (top || bottom) ? smooth(x / 6.0, y * 1.7, 11) : smooth(x * 1.7, y / 6.0, 12);
            double n = hash(x, y, 13) * 5 + grain * 12;
            return d == 2 ? rgb(62 + n, 40 + n * 0.7, 30 + n * 0.5) : rgb(48 + n, 31 + n * 0.7, 24 + n * 0.5);
        }
        if (d == 4) {
            double s = 0.75 + 0.25 * Math.sin((x + y) * 0.9);
            return c == BG || c == HI || c == SH || c == OUT ? rgb(200 * s, 150 * s, 78 * s) : inner(c, x, y, d);
        }
        if (d == 5 && c == BG) return rgb(118, 100, 80);
        return inner(c, x, y, d);
    }

    static int inner(int c, int x, int y, int d) {
        switch (c) {
            case BG -> {
                double blot = smooth(x / 14.0, y / 14.0, 21) * 9 + smooth(x / 5.0, y / 5.0, 22) * 4;
                double n = hash(x, y, 23) * 3;
                double edge = Math.max(0, 9 - d) * 2.2; // darker towards the frame
                double v = blot + n - edge;
                return rgb(192 + v, 174 + v * 0.95, 142 + v * 0.85);
            }
            case SLOT -> {
                double n = hash(x, y, 31) * 3 + smooth(x / 3.0, y / 3.0, 32) * 3;
                return rgb(46 + n, 36 + n, 34 + n);
            }
            case SLOT_DARK -> {
                return 0x120C0A;
            }
            case HI -> {
                return rgb(150, 112, 66);
            }
            case SH -> {
                return rgb(112, 92, 72);
            }
            case OUT -> {
                return 0x140E0C;
            }
            default -> {
                return sprite(c);
            }
        }
    }

    /** Small pieces (arrows, bars, buttons) and any other grey: a ramp from soot to pale gold. Colours stay. */
    static int sprite(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        if (r != g || g != b) return c;
        if (c == BG) return rgb(190, 172, 140); // sprite backgrounds sit on the parchment
        double t = r / 255.0;
        return rgb(20 + t * (255 - 20), 14 + t * (196 - 14), 12 + t * (104 - 12));
    }

    /** Recipe book button: a small wooden plate with a gold edge and an open book of parchment. Normal and hover. */
    static BufferedImage recipeButton(BufferedImage img) {
        BufferedImage dst = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int state = 0; state < 2; state++) {
            int oy = state * 19;
            for (int y = 0; y < 18; y++) {
                for (int x = 0; x < 20; x++) {
                    boolean corner = (x == 0 || x == 19) && (y == 0 || y == 17);
                    if (corner) continue;
                    int col;
                    if (x == 0 || x == 19 || y == 0 || y == 17) col = 0x120C0A;
                    else if (x == 1 || x == 18 || y == 1 || y == 16) col = state == 1 ? 0xFFD890 : 0xB08040;
                    else {
                        double n = hash(x, y, 51) * 5;
                        col = state == 1 ? rgb(84 + n, 56 + n, 40 + n) : rgb(58 + n, 38 + n, 28 + n);
                    }
                    dst.setRGB(x, oy + y, 0xFF000000 | col);
                }
            }
            // open book: two pages with a spine and a few lines
            for (int y = 5; y <= 12; y++) {
                for (int x = 4; x <= 15; x++) {
                    int col;
                    if (x == 9 || x == 10) col = 0x6A4420;
                    else if (y == 5 || y == 12 || x == 4 || x == 15) col = 0x8A6A40;
                    else col = ((y == 7 || y == 9) && x != 5 && x != 14) ? 0x9A8462 : 0xE6D6B0;
                    dst.setRGB(x, oy + y + (x == 4 || x == 15 ? 0 : 0), 0xFF000000 | col);
                }
            }
            if (state == 1) dst.setRGB(10, oy + 3, 0xFFFFE8B0);
        }
        return dst;
    }

    // ------------------------------------------------------------------ buttons, hotbar, toasts

    static BufferedImage widgets(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                boolean selector = w == 256 && x < 24 && y >= 22 && y < 46;
                if (a > 0 && selector) {
                    double t = (r * 0.3 + g * 0.59 + b * 0.11) / 255.0;
                    dst.setRGB(x, y, (a << 24) | rgb(60 + t * 195, 36 + t * 180, 16 + t * 110));
                    continue;
                }
                boolean bar = w == 256 && ((y < 22 && x < 182) || (y >= 22 && y < 46 && x >= 24 && x < 76));
                if (a == 0 || (!bar && (r != g || g != b))) {
                    dst.setRGB(x, y, argb);
                    continue;
                }
                double t = Math.pow((r * 0.3 + g * 0.59 + b * 0.11) / 255.0, 1.15);
                double n = hash(x, y, 41) * 3;
                int col = bar ? rgb(16 + t * 150 + n, 10 + t * 120 + n, 18 + t * 120 + n)
                        : rgb(22 + t * 200 + n, 16 + t * 160 + n, 20 + t * 105 + n);
                dst.setRGB(x, y, (a << 24) | col);
            }
        }
        return dst;
    }
}
