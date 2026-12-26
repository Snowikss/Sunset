package com.snowikss.fadedworld.client.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The valley of the main menu: pictures painted by tools/gui/MenuArt.java, moved apart after the mouse,
 * and everything that lives between them: the old sun, mist, glints on the water, the lantern, embers and ash.
 */
public final class MenuScene {
    private static final float W = 1408, H = 792;
    /** Places in the picture, printed by MenuArt. */
    private static final float SUN_X = 0.6274F, SUN_Y = 0.3258F, SUN_R = 0.1025F, LAMP_X = 0.8864F, LAMP_Y = 0.6603F;
    private static final int WARM = 0xFF7D2D;

    private record Speck(float x, float y, float vx, float vy, float born, float life, float size, boolean ash) {}

    private final List<Speck> specks = new ArrayList<>();
    private final Random random = new Random(3);
    private float last = -1, owed, mx, my;
    private float w, h, scale, left, top;

    /** 0 to 1: the sun answers a pressed button, or everything goes out. */
    public float flare, out;

    private float x(float share, float depth) {
        return left + share * W * scale - mx * depth * w;
    }

    private float y(float share, float depth) {
        return top + share * H * scale - my * depth * w;
    }

    private void layer(MenuPainter p, String name, float depth, int argb) {
        p.quad(name, x(0, depth), y(0, depth), x(1, depth), y(1, depth), 0, 0, 1, 1, argb, false);
    }

    private static final float SKY = 0.004F, FAR = 0.007F, MIDDLE = 0.012F, NEAR = 0.026F;

    private void size(float w, float h) {
        this.w = w;
        this.h = h;
        scale = Math.max(w / W, h / H) * 1.05F;
        // a narrow window keeps the right side of the valley, with the sun and the lantern
        left = (w - W * scale) * (w / h < 1.7F ? 0.72F : 0.5F);
        top = (h - H * scale) * 0.5F;
    }

    /** Sparks fly out of the sun. */
    public void kick() {
        flare = 1;
        float r = SUN_R * H * scale;
        for (int i = 0; i < 26 && specks.size() < 160; i++) {
            double a = random.nextDouble() * 6.283;
            float s = h * (0.03F + 0.12F * random.nextFloat());
            specks.add(new Speck(x(SUN_X, FAR) + (float) Math.cos(a) * r, y(SUN_Y, FAR) + (float) Math.sin(a) * r, (float) Math.cos(a) * s, (float) Math.sin(a) * s,
                    last, 1.2F + random.nextFloat() * 1.6F, 0.8F + random.nextFloat() * 1.4F, false));
        }
    }

    public boolean overSun(double px, double py) {
        return w > 0 && Math.hypot(px - x(SUN_X, FAR), py - y(SUN_Y, FAR)) < SUN_R * H * scale;
    }

    /** time in seconds; mouse from -1 to 1 on both sides; plain = only the picture, for the screens with text over it. */
    public void draw(MenuPainter p, float w, float h, float time, float mouseX, float mouseY, boolean plain) {
        float dt = last < 0 || time < last || time - last > 0.5F ? 0 : time - last;
        last = time;
        size(w, h);
        float follow = 1 - (float) Math.exp(-dt * 5);
        mx += (mouseX - mx) * follow;
        my += (mouseY * 0.6F - my) * follow;
        flare *= (float) Math.exp(-dt * 2.4);
        float breath = 1 + 0.10F * sin(time * 0.9F) + 0.04F * sin(time * 2.3F + 1), lit = 1 - out;
        int day = grey(1 - 0.72F * out);

        layer(p, "sky", SKY, day);
        mist(p, 0.02F, 0.30F, SKY, time * 0.0035F, 0x6A4A78, 0.20F * lit);
        mist(p, 0.14F, 0.24F, SKY, time * 0.006F + 0.4F, 0xC07060, 0.16F * lit);
        layer(p, "far", FAR, day);
        float sx = x(SUN_X, FAR), sy = y(SUN_Y, FAR), r = SUN_R * H * scale;
        p.quad("sun", sx - r * 128 / 124, sy - r * 128 / 124, sx + r * 128 / 124, sy + r * 128 / 124, 0, 0, 1, 1, tint(0xFFFFFF, 0x4A2018, out), false);
        if (flare > 0.01F) p.glow(sx, sy, r * 1.1F, 0xFFE0A0, 0.8F * flare);
        mist(p, 0.42F, 0.14F, FAR, time * 0.010F, 0xE08A50, 0.22F * lit);
        layer(p, "middle", MIDDLE, day);
        float hr = r * 5;
        p.quad("halo", sx - hr, sy - hr, sx + hr, sy + hr, 0, 0, 1, 1, MenuPainter.argb((0.33F * breath + 0.38F * flare) * lit, WARM), true);
        if (!plain) glints(p, time, lit);
        mist(p, 0.50F, 0.13F, MIDDLE, -time * 0.008F, 0xD89068, 0.17F * lit);
        layer(p, "near", NEAR, day);
        // the lantern of the Keeper breathes and sometimes trembles
        float shiver = 0.75F + 0.12F * sin(time * 7.1F) * sin(time * 3.3F) + 0.10F * sin(time * 1.7F) - (sin(time * 0.61F) > 0.965F ? 0.35F : 0);
        float lx = x(LAMP_X, NEAR), ly = y(LAMP_Y, NEAR);
        p.glow(lx, ly, h * 0.20F, 0xFFA040, 0.42F * shiver * lit);
        p.glow(lx, ly, h * 0.055F, 0xFFD890, 0.75F * shiver * lit);
        if (!plain) specks(p, time, dt, lit);
    }

    /** A band of mist that goes on for ever. */
    private void mist(MenuPainter p, float at, float high, float depth, float shift, int rgb, float a) {
        float y0 = y(at, depth), y1 = y(at + high, depth), wide = H * scale * high * 5, start = -(shift - (float) Math.floor(shift)) * wide;
        for (float x = start - mx * depth * w - 0.03F * w; x < w; x += wide) p.quad("mist", x, y0, x + wide, y1, 0, 0.01F, 1, 0.99F, MenuPainter.argb(a, rgb), false);
    }

    /** Small flashes on the water, thicker on the way of the light. */
    private void glints(MenuPainter p, float time, float lit) {
        Random r = new Random(11);
        for (int i = 0; i < 46; i++) {
            float deep = r.nextFloat(), gx = 0.545F - 0.13F * deep + (float) r.nextGaussian() * (0.025F + 0.06F * deep), gy = 0.575F + 0.36F * deep * deep;
            float beat = sin(time * (0.7F + 1.1F * r.nextFloat()) + r.nextFloat() * 6.28F), size = H * scale * (0.008F + 0.022F * deep);
            if (beat < 0.35F) continue;
            float a = (beat - 0.35F) / 0.65F;
            p.spot(128, 128, 128, x(gx, MIDDLE), y(gy, MIDDLE), size * 2.2F, size * 0.34F, MenuPainter.argb(a * a * (0.5F + 0.4F * flare) * lit, 0xFFB070), true);
        }
    }

    private void specks(MenuPainter p, float time, float dt, float lit) {
        owed += dt * 11;
        while (owed >= 1) {
            owed--;
            if (specks.size() > 130) continue;
            boolean ash = random.nextInt(3) == 0;
            specks.add(ash
                    ? new Speck(random.nextFloat() * w * 1.1F, -4, -h * 0.012F, h * (0.035F + 0.03F * random.nextFloat()), time, 14, 0.5F + 0.5F * random.nextFloat(), true)
                    : new Speck(random.nextFloat() * w, h * (0.55F + 0.5F * random.nextFloat()), h * 0.01F, -h * (0.03F + 0.06F * random.nextFloat()), time, 4 + 4 * random.nextFloat(), 0.6F + random.nextFloat(), false));
        }
        specks.removeIf(s -> time - s.born > s.life || time < s.born);
        for (Speck s : specks) {
            float age = time - s.born, part = age / s.life, fade = Math.min(1, age * 3) * (1 - part);
            float px = s.x + s.vx * age + sin(age * 1.4F + s.born * 9) * h * 0.012F, py = s.y + s.vy * age;
            if (s.ash) p.fill(px, py, px + s.size, py + s.size, MenuPainter.argb(0.45F * Math.min(1, age), 0x8A7C86));
            else {
                p.glow(px, py, s.size * 4.5F, 0xFF7A28, 0.30F * fade * lit);
                p.fill(px - s.size / 2, py - s.size / 2, px + s.size / 2, py + s.size / 2, MenuPainter.argb(fade * lit, part < 0.4F ? 0xFFD890 : 0xFF8A3C));
            }
        }
    }

    static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static int grey(float v) {
        int c = (int) (255 * v);
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    static int tint(int from, int to, float t) {
        int o = 0xFF000000;
        for (int s = 0; s < 24; s += 8) o |= (int) ((from >> s & 255) * (1 - t) + (to >> s & 255) * t) << s;
        return o;
    }
}
