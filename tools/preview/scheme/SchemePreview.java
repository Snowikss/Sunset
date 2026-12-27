import com.snowikss.fadedworld.client.scheme.SkillSchemes;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/** Schemes of the skills without the game: "sheet" puts four moments of each in a row, "film" writes raw rgb24 frames of a grid to the output. */
public final class SchemePreview {
    static final int SS = 2;

    /** A soft-edged picture by drawing twice as large. */
    static final class Pen implements com.snowikss.fadedworld.client.scheme.SchemePen {
        final int w, h;
        final float k;
        final float[] px;

        Pen(int width) {
            w = width * SS;
            h = w / 2;
            k = w / 120F;
            px = new float[w * h * 3];
        }

        @Override
        public void tri(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2) {
            x0 *= k; y0 *= k; x1 *= k; y1 *= k; x2 *= k; y2 *= k;
            float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
            if (Math.abs(area) < 1e-6F) return;
            int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), maxX = Math.min(w - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
            int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), maxY = Math.min(h - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
            for (int y = minY; y <= maxY; y++) for (int x = minX; x <= maxX; x++) {
                float px0 = x + 0.5F, py0 = y + 0.5F;
                float b = ((px0 - x0) * (y2 - y0) - (x2 - x0) * (py0 - y0)) / area, c = ((x1 - x0) * (py0 - y0) - (px0 - x0) * (y1 - y0)) / area, a = 1 - b - c;
                if (a < 0 || b < 0 || c <= 0) continue;
                float al = (a * (c0 >>> 24) + b * (c1 >>> 24) + c * (c2 >>> 24)) / 255;
                int i = (y * w + x) * 3;
                for (int q = 0; q < 3; q++) {
                    int sh = 16 - q * 8;
                    px[i + q] = px[i + q] * (1 - al) + al * (a * (c0 >> sh & 255) + b * (c1 >> sh & 255) + c * (c2 >> sh & 255));
                }
            }
        }

        void into(byte[] out, int stride, int ox, int oy) {
            for (int y = 0; y < h / SS; y++) for (int x = 0; x < w / SS; x++) for (int q = 0; q < 3; q++) {
                float v = 0;
                for (int j = 0; j < SS; j++) for (int i = 0; i < SS; i++) v += px[((y * SS + j) * w + x * SS + i) * 3 + q];
                out[((oy + y) * stride + ox + x) * 3 + q] = (byte) Math.max(0, Math.min(255, Math.round(v / (SS * SS))));
            }
        }
    }

    static int color(String id) {
        if (id.startsWith("wisp:")) {
            String s = id.substring(5);
            if (List.of("k_light", "mail", "saver", "dome", "shield").contains(s)) return 0xE8B04A;
            if (List.of("k_shadow", "glow", "stash", "finish", "mark", "wick").contains(s)) return 0x9A6BD8;
            if (List.of("k_keeper", "aura", "bless").contains(s)) return 0x5FC8D8;
            if (List.of("k_binder", "thorn", "prick", "petal", "grow", "rich", "trees", "feast").contains(s)) return 0x72D46A;
            return 0xF0A040;
        }
        return switch (id.charAt(id.indexOf(':') + 1)) { case 'l' -> 0xE8B04A; case 's' -> 0x9A6BD8; case 'k' -> 0x5FC8D8; default -> 0x72D46A; };
    }

    public static void main(String[] a) throws Exception {
        List<String> ids = a[1].equals("all") ? new java.util.ArrayList<>(new TreeSet<>(SkillSchemes.ids())) : Arrays.asList(a[1].split(","));
        if (a[0].equals("sheet")) {
            int w = 236, h = 118, cols = 5, perRow = 2, rows = (ids.size() + perRow - 1) / perRow, W = perRow * (cols * (w + 4) + 12), H = rows * (h + 16);
            byte[] out = new byte[W * H * 3];
            for (int n = 0; n < ids.size(); n++) for (int f = 0; f < cols; f++) {
                Pen p = new Pen(w);
                SkillSchemes.draw(p, ids.get(n), SkillSchemes.ticks(ids.get(n)) * (0.12F + 0.19F * f), color(ids.get(n)));
                p.into(out, W, n % perRow * (cols * (w + 4) + 12) + f * (w + 4), n / perRow * (h + 16) + 14);
            }
            BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i < W * H; i++) img.setRGB(i % W, i / W, (out[i * 3] & 255) << 16 | (out[i * 3 + 1] & 255) << 8 | out[i * 3 + 2] & 255);
            var g = img.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            for (int n = 0; n < ids.size(); n++) g.drawString(ids.get(n), n % perRow * (cols * (w + 4) + 12) + 2, n / perRow * (h + 16) + 11);
            ImageIO.write(img, "png", new File(a[2]));
            return;
        }
        // film: ids, columns, width of one, gap below for a caption, frames at 25 a second; every scene is stretched to the same loop
        int cols = Integer.parseInt(a[2]), w = Integer.parseInt(a[3]), gap = Integer.parseInt(a[4]), frames = Integer.parseInt(a[5]), pad = 16;
        int W = cols * (w + pad) + pad, H = (ids.size() + cols - 1) / cols * (w / 2 + gap) + pad;
        OutputStream o = new java.io.BufferedOutputStream(System.out, 1 << 20);
        for (int f = 0; f < frames; f++) {
            byte[] out = new byte[W * H * 3];
            for (int i = 0; i < W * H; i++) { out[i * 3] = 10; out[i * 3 + 1] = 8; out[i * 3 + 2] = 15; }
            final int frame = f;
            java.util.stream.IntStream.range(0, ids.size()).parallel().forEach(n -> {
                Pen p = new Pen(w);
                SkillSchemes.draw(p, ids.get(n), SkillSchemes.ticks(ids.get(n)) * (frame + 0.5F) / frames, color(ids.get(n)));
                p.into(out, W, pad + n % cols * (w + pad), pad + n / cols * (w / 2 + gap));
            });
            o.write(out);
        }
        o.flush();
    }
}
