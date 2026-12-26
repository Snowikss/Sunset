import com.snowikss.fadedworld.client.menu.*;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Draws the main menu without the game, with the mod's own MenuScene and MenuPlate.
 * Usage: tools/preview/menu.sh <output folder> [gui width] [gui height] [gui scale]
 * Writes rest.png and press_<share of a story>.png with all five plates pressed at once.
 */
public class MenuPreview implements MenuPainter {
    final int w, h, scale;
    final int[] px;
    final BufferedImage img;
    static final Map<String, BufferedImage> PICTURES = new HashMap<>();

    MenuPreview(int w, int h, int scale) {
        this.w = w * scale;
        this.h = h * scale;
        this.scale = scale;
        img = new BufferedImage(this.w, this.h, BufferedImage.TYPE_INT_RGB);
        px = ((java.awt.image.DataBufferInt) img.getRaster().getDataBuffer()).getData();
    }

    static BufferedImage picture(String name) {
        return PICTURES.computeIfAbsent(name, n -> {
            try {
                BufferedImage a = ImageIO.read(new File("mod/src/main/resources/assets/fadedworld/textures/gui/" + n + ".png"));
                BufferedImage b = new BufferedImage(a.getWidth(), a.getHeight(), BufferedImage.TYPE_INT_ARGB);
                b.createGraphics().drawImage(a, 0, 0, null);
                return b;
            } catch (Exception e) {
                throw new RuntimeException(n, e);
            }
        });
    }

    @Override
    public void triangles(String name, float[] v, int n, int argb, boolean add) {
        BufferedImage t = picture("menu/" + name);
        int[] tex = ((java.awt.image.DataBufferInt) t.getRaster().getDataBuffer()).getData();
        int tw = t.getWidth(), th = t.getHeight();
        float a = (argb >>> 24) / 255F, r = (argb >> 16 & 255) / 255F, g = (argb >> 8 & 255) / 255F, b = (argb & 255) / 255F;
        float[] c = new float[4];
        for (int i = 0; i + 11 < n; i += 12) {
            float x0 = v[i] * scale, y0 = v[i + 1] * scale, x1 = v[i + 4] * scale, y1 = v[i + 5] * scale, x2 = v[i + 8] * scale, y2 = v[i + 9] * scale;
            float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
            if (Math.abs(area) < 1e-6) continue;
            int ax = (int) Math.max(0, Math.floor(Math.min(x0, Math.min(x1, x2)))), bx = (int) Math.min(w - 1, Math.ceil(Math.max(x0, Math.max(x1, x2))));
            int ay = (int) Math.max(0, Math.floor(Math.min(y0, Math.min(y1, y2)))), by = (int) Math.min(h - 1, Math.ceil(Math.max(y0, Math.max(y1, y2))));
            for (int y = ay; y <= by; y++) for (int x = ax; x <= bx; x++) {
                float qx = x + 0.5F, qy = y + 0.5F;
                float k1 = ((qx - x0) * (y2 - y0) - (x2 - x0) * (qy - y0)) / area, k2 = ((x1 - x0) * (qy - y0) - (qx - x0) * (y1 - y0)) / area, k0 = 1 - k1 - k2;
                if (k0 < 0 || k1 < 0 || k2 < 0 || k1 == 0 && area < 0) continue;
                sample(tex, tw, th, k0 * v[i + 2] + k1 * v[i + 6] + k2 * v[i + 10], k0 * v[i + 3] + k1 * v[i + 7] + k2 * v[i + 11], c);
                float al = c[3] * a;
                if (al <= 0) continue;
                int old = px[y * w + x];
                float keep = add ? 1 : 1 - al;
                px[y * w + x] = mix(old >> 16 & 255, keep, c[0] * r * al) << 16 | mix(old >> 8 & 255, keep, c[1] * g * al) << 8 | mix(old & 255, keep, c[2] * b * al);
            }
        }
    }

    static int mix(int old, float keep, float add) {
        return Math.min(255, Math.round(old * keep + add * 255));
    }

    static void sample(int[] t, int w, int h, float u, float v, float[] o) {
        float x = u * w - 0.5F, y = v * h - 0.5F;
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        o[0] = o[1] = o[2] = o[3] = 0;
        for (int k = 0; k < 4; k++) {
            int c = t[Math.max(0, Math.min(h - 1, iy + k / 2)) * w + Math.max(0, Math.min(w - 1, ix + k % 2))];
            float m = (k % 2 == 0 ? 1 - fx : fx) * (k / 2 == 0 ? 1 - fy : fy) / 255F;
            o[0] += m * (c >> 16 & 255);
            o[1] += m * (c >> 8 & 255);
            o[2] += m * (c & 255);
            o[3] += m * (c >>> 24);
        }
    }

    static final Font FONT = new Font("DejaVu Sans", Font.PLAIN, 8);

    static float wide(String s) {
        return (float) FONT.getStringBounds(s, new java.awt.font.FontRenderContext(null, true, true)).getWidth();
    }

    @Override
    public void text(String s, float x, float y, int argb) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(scale, scale);
        g.setFont(FONT);
        g.setColor(new Color(0, 0, 0, (argb >>> 24) * 3 / 4));
        g.drawString(s, x + 1, y + 8);
        g.setColor(new Color(argb, true));
        g.drawString(s, x, y + 7);
    }

    public static void main(String[] a) throws Exception {
        File dir = new File(a[0]);
        dir.mkdirs();
        int w = a.length > 1 ? Integer.parseInt(a[1]) : 480, h = a.length > 2 ? Integer.parseInt(a[2]) : 270, s = a.length > 3 ? Integer.parseInt(a[3]) : 3;
        float[] shares = {-1, 0.15F, 0.3F, 0.45F, 0.65F, 0.85F};
        for (float share : shares) {
            MenuPreview p = new MenuPreview(w, h, s);
            MenuScene scene = new MenuScene();
            MenuPlate[] plates = new MenuPlate[5];
            for (int i = 0; i < 5; i++) plates[i] = new MenuPlate(MenuPlate.Story.values()[i], i);
            // live a little first, so that embers and the mouse are where they would be
            float time = 20;
            for (int i = 0; i < 160; i++) scene.draw(NOTHING, w, h, time += 0.05F, 0, 0, false);
            for (int i = 0; i < 20; i++) for (int k = 0; k < 5; k++) plates[k].draw(NOTHING, 0, 0, 160, 22, "", 0, share >= 0 || k == 0, time + i * 0.05F);
            time += 0.95F;
            if (share >= 0) {
                for (int k = 0; k < 5; k++) plates[k].press(new float[]{70, 60, 60, 95, 40}[k]);
                scene.flare = 1 - share * 0.5F;
            }
            for (int i = 0; share >= 0 && i < 10; i++) for (MenuPlate q : plates) q.draw(NOTHING, 0, 0, 160, 22, "", 0, true, time + share * 0.052F * (i + 1));
            time += Math.max(0, share) * 0.52F;
            scene.draw(p, w, h, time, 0, 0, false);
            MenuLayout l = new MenuLayout(w, h);
            p.shade(0, 0, l.shade, h, 0xB0080510);
            p.quad("../logo", l.logoX, l.logoY, l.logoX + l.logoW, l.logoY + l.logoH, 0, 0, 1, 1, -1, false);
            String[] names = {"Одиночная игра", "Сетевая игра", "Моды", "Настройки", "Выход"};
            for (int k = 0; k < 5; k++) plates[k].draw(p, l.x, l.y(k), l.w, l.h, names[k], wide(names[k]), share >= 0 || k == 0, time);
            ImageIO.write(p.img, "png", new File(dir, share < 0 ? "rest.png" : "press_" + (int) (share * 100) + ".png"));
        }
    }

    static final MenuPainter NOTHING = new MenuPainter() {
        @Override
        public void triangles(String picture, float[] v, int n, int argb, boolean add) {}

        @Override
        public void text(String s, float x, float y, int argb) {}
    };
}
