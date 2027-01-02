import com.snowikss.fadedworld.client.act1.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/** Draws the circle menu without the game. Look OUT TEXTURES scale "what,from,to,fps" ...: what = open | rest:over | in:sector:over */
public final class Look implements Drawing.Pen {
    int[][] tex = new int[Drawing.TEXTURES.length][]; int[] tw = new int[tex.length], th = new int[tex.length];
    record Q(int t, float[] p, float[] u, int c, boolean add) {}
    List<Q> list = new ArrayList<>();
    public void quad(int t, float[] p, float[] u, int c, boolean add) { list.add(new Q(t, p.clone(), u.clone(), c, add)); }

    public static void main(String[] a) throws Exception {
        Look l = new Look();
        for (int i = 0; i < l.tex.length; i++) { BufferedImage im = ImageIO.read(new File(a[1], Drawing.TEXTURES[i] + ".png")); l.tw[i] = im.getWidth(); l.th[i] = im.getHeight(); l.tex[i] = im.getRGB(0, 0, l.tw[i], l.th[i], null, 0, l.tw[i]); }
        float s = Float.parseFloat(a[2]); int H = Math.round(619 * s), W = Math.round(1100 * s);
        for (int j = 3; j < a.length; j++) {
            String[] w = a[j].split(","), what = w[0].split(":"); float from = Float.parseFloat(w[1]), to = Float.parseFloat(w[2]), fps = Float.parseFloat(w[3]);
            if (what[0].equals("hud")) { l.hud(a[0], Integer.parseInt(what[1]), W, H, s); continue; }
            if (what[0].equals("acts")) { ActsPicture q = new ActsPicture(l); q.half = W / 2F / s; q.over = Integer.parseInt(what[1]); int n = 0; for (float t = 0; t <= to; t += 1 / 60F) { if (t > 3) q.into = q.over; q.step(1 / 60F); if (t >= from && t >= from + n / fps) { l.list.clear(); q.draw(); l.save(W, H, s, new File(a[0], String.format("acts_%03d.png", n++))); } } continue; }
            CirclePicture c = new CirclePicture(l); c.shut[5] = c.shut[3] = what[0].equals("lock"); int n = 0;
            for (float t = 0; t <= to + 0.001F; t += 1 / 60F) {
                if (what[0].equals("rest") || what[0].equals("lock")) { c.over = Integer.parseInt(what[1]); c.mouseX = (float) Math.cos(CirclePicture.way(c.over)) * 150; c.mouseY = (float) Math.sin(CirclePicture.way(c.over)) * 150; }
                if (what[0].equals("in") && t > 3 && c.chosen < 0) { c.tokens = 6; Arrays.fill(c.part, -1); c.part[1] = 0.6F; c.barred[4] = true; c.press[0] = true; c.open(Integer.parseInt(what[1])); c.over = Integer.parseInt(what[2]); }
                c.words = c.over >= 0 ? 95 : 0; c.step(1 / 60F, 1);
                if (t >= from && t >= from + n / fps) { l.list.clear(); c.draw(); c.over(); l.save(W, H, s, new File(a[0], w[0].replace(':', '_') + String.format("_%03d.png", n++))); }
            }
        }
    }

    void hud(String out, int k, int W, int H, float s) throws Exception {
        HudPicture h = new HudPicture(this); h.half = W / 2F / s; h.cardX = h.half - 274; h.cardY = HudPicture.FLOOR - 14 - 92; h.way = 2; h.part = 0.4F; h.full = 0.33F;
        h.rest = new float[]{0, 0.4F, k == 2 ? 0.8F : 0};
        if (k >= 1) { h.inside = true; h.eats = true; h.notice = 0.5F; h.mood = 1; h.toward = 0.8F; h.budget = 0.62F; h.noteX = h.half - 290; h.noteY = HudPicture.TOP + 14; h.noteBottom = h.noteY + 52; h.noteSeen = 1; }
        if (k == 2) { h.mood = 2; h.budget = 0.2F; h.toward = -1.5F; h.packed = true; h.full = 1; }
        for (int i = 0; i < 130; i++) { h.step(1 / 60F); if (k == 1 && i == 118) h.fill(); }
        list.clear(); h.draw(); save(W, H, s, new File(out, "hud_" + k + ".png"));
    }

    void save(int W, int H, float s, File f) throws Exception {
        float[] px = new float[W * H * 3];
        for (int i = 0; i < W * H; i++) { float sky = i < W * H / 2 ? 1 : 0.6F; px[i * 3] = 74 * sky; px[i * 3 + 1] = 66 * sky; px[i * 3 + 2] = 70 * sky; }
        int bands = 8;
        IntStream.range(0, bands).parallel().forEach(b -> { for (Q q : list) { tri(px, W, H, s, q, 0, 1, 2, H * b / bands, H * (b + 1) / bands); tri(px, W, H, s, q, 0, 2, 3, H * b / bands, H * (b + 1) / bands); } });
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < W * H; i++) im.setRGB(i % W, i / W, Math.min(255, (int) px[i * 3]) << 16 | Math.min(255, (int) px[i * 3 + 1]) << 8 | Math.min(255, (int) px[i * 3 + 2]));
        ImageIO.write(im, "png", f);
    }

    void tri(float[] px, int W, int H, float s, Q q, int i, int j, int k, int top, int bottom) {
        float x0 = q.p[i * 2] * s + W / 2F, y0 = (q.p[i * 2 + 1] + 292) * s, x1 = q.p[j * 2] * s + W / 2F, y1 = (q.p[j * 2 + 1] + 292) * s, x2 = q.p[k * 2] * s + W / 2F, y2 = (q.p[k * 2 + 1] + 292) * s;
        float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(area) < 1e-4) return;
        int ya = Math.max(top, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), yb = Math.min(bottom - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        int xa = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), xb = Math.min(W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        float ca = (q.c >>> 24) / 255F, cr = (q.c >> 16 & 255) / 255F, cg = (q.c >> 8 & 255) / 255F, cb = (q.c & 255) / 255F;
        int[] t = tex[q.t]; int w = tw[q.t], h = th[q.t];
        for (int y = ya; y <= yb; y++) for (int x = xa; x <= xb; x++) {
            float fx = x + 0.5F, fy = y + 0.5F, b1 = ((fx - x0) * (y2 - y0) - (x2 - x0) * (fy - y0)) / area, b2 = ((x1 - x0) * (fy - y0) - (fx - x0) * (y1 - y0)) / area, b0 = 1 - b1 - b2;
            if (b0 < 0 || b1 < 0 || b2 < 0 || (k == 3 ? b1 == 0 : false)) continue;
            float u = (b0 * q.u[i * 2] + b1 * q.u[j * 2] + b2 * q.u[k * 2]) * w - 0.5F, v = (b0 * q.u[i * 2 + 1] + b1 * q.u[j * 2 + 1] + b2 * q.u[k * 2 + 1]) * h - 0.5F;
            int iu = (int) Math.floor(u), iv = (int) Math.floor(v); float fu = u - iu, fv = v - iv, A = 0, R = 0, G = 0, B = 0;
            for (int n = 0; n < 4; n++) { int c = t[Math.floorMod(iv + n / 2, h) * w + Math.floorMod(iu + n % 2, w)]; float z = (n % 2 == 0 ? 1 - fu : fu) * (n / 2 == 0 ? 1 - fv : fv); A += z * (c >>> 24); R += z * (c >> 16 & 255); G += z * (c >> 8 & 255); B += z * (c & 255); }
            A *= ca / 255; int o = (y * W + x) * 3; float keep = q.add ? 1 : 1 - A;
            px[o] = Math.min(255, px[o] * keep + R * cr * A); px[o + 1] = Math.min(255, px[o + 1] * keep + G * cg * A); px[o + 2] = Math.min(255, px[o + 2] * keep + B * cb * A);
        }
    }
}
