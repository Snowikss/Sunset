package com.snowikss.fadedworld.client.scheme;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static com.snowikss.fadedworld.client.scheme.Stage.*;

/**
 * Short silent scenes that show what a skill does, one for each skill of the Rays ("ray:l1"), for the small bonuses ("stat:dmg")
 * and for the skills of the small light ("wisp:ore"). See them all without the game: tools/preview/scheme.sh.
 */
public final class SkillSchemes {
    private record Scene(int ticks, Consumer<Stage> play) {}

    private static final Map<String, Scene> ALL = new HashMap<>();

    public static boolean has(String id) {
        return ALL.containsKey(id);
    }

    public static Set<String> ids() {
        return ALL.keySet();
    }

    public static int ticks(String id) {
        return ALL.get(id).ticks;
    }

    /** One moment of a scene, 120 x 60. Time runs in ticks from the moment the skill was chosen; the scene goes round by itself. */
    public static void draw(SchemePen pen, String id, float time, int color) {
        Scene scene = ALL.get(id);
        if (scene == null) return;
        Stage s = new Stage(pen, time, time % scene.ticks / scene.ticks, color);
        s.backdrop();
        scene.play.accept(s);
        s.curtain();
    }

    private static void add(String ids, int ticks, Consumer<Stage> play) {
        for (String id : ids.split(" ")) ALL.put(id, new Scene(ticks, play));
    }

    // ------------------------------------------------------------------ pieces that several scenes share

    /** A foe comes from the right and strikes at {@code when}; returns how far its arm is out. */
    private static float comes(Stage s, float to, float when, float hurt, float gone) {
        float x = mix(s.in(0.02F, when - 0.08F), 116, to), r = s.in(when - 0.10F, when) * (1 - s.in(when + 0.04F, when + 0.16F));
        s.foe(x, G, -1, s.u < when - 0.08F ? s.t * 0.35F : 0, r, hurt, gone);
        return r;
    }

    /** The same thing twice, before and after: a bar for each. */
    private static void twice(Stage s, float before, float after, int color, Consumer<Float> thing) {
        s.box(60 - 0.25F, 8, 0.5F, 38, 0x40FFFFFF);
        for (int i = 0; i < 2; i++) {
            float x = 30 + i * 60, k = s.in(0.08F, 0.85F) * (i == 0 ? before : after);
            if (i == 1) s.glow(x, 28, 20, fade(s.c, 0.35F));
            s.put(x, 28, 1.5F, i == 0 ? 0.75F : 1, () -> thing.accept(k));
            s.bar(x - 14, 45, 28, k, color);
        }
        if (s.u > 0.5F) s.spark(105, 12, 3 * s.in(0.5F, 0.6F) * (1 + 0.2F * s.wave(0.3F, 0)), s.c);
    }

    private static void warped(Stage s, float k) {
        s.line(-6, 6, 6, -6, 2.2F, blend(PALE, 0xFF7A48C0, k));
        s.line(-5.6F, 1.6F, -1.6F, 5.6F, 1.3F, 0xFFB08A4A);
        s.line(-8, 8, -5, 5, 1.6F, WOOD);
        for (int i = 0; i < 5; i++) if (k > i * 0.18F) s.disc(-3 + i * 2.2F + s.wave(0.2F, i) * 0.5F, 3 - i * 2.2F, 1.1F, 0xFF7A48C0);
    }

    /** The foe walks past; somebody hides at {@code x}. */
    private static void patrol(Stage s, float far, float seen, float x) {
        float fx = mix(s.in(0.05F, 0.95F), 112, 8), away = Math.abs(fx - x);
        s.sight(fx, -1, far, fade(seen > 0 && away < far ? RED : 0xFFF4F4FF, 0.28F));
        s.foe(fx, G, -1, s.t * 0.3F, 0, 0, 0);
    }

    private static void smash(Stage s, float far, int foes) {
        float k = s.in(0.42F, 0.62F), boom = s.hit(0.42F, 0.25F), put = s.in(0.05F, 0.18F);
        s.mud(66, 40, 1 - s.in(0.46F, 0.7F));
        s.hero(38).arm(s.u < 0.2F ? 60 : s.u < 0.42F ? mix(s.in(0.24F, 0.36F), 40, 165) : mix(s.in(0.42F, 0.46F), 165, 60), -10).hold(s.u < 0.2F ? null : () -> s.sword(1, s.u < 0.42F ? 80 : 5, PALE)).draw();
        if (s.u < 0.42F) s.lantern(mix(put, 44, 52), mix(put, 36, G - 3.4F), 1, GOLD);
        else {
            s.burst(52, G - 4, 26, 16, s.in(0.42F, 0.8F), GOLD);
            s.glow(52, G - 4, far * (0.4F + k), fade(GOLD, boom));
            for (int i = 0; i < 2; i++) s.arc(52, G - 2, far * Math.max(0, k - i * 0.16F), far * 0.42F * Math.max(0, k - i * 0.16F), -0.25F, 0.25F, 1.6F, fade(WARM, (1 - k) * 1.6F));
        }
        for (int i = 0; i < foes; i++) {
            float x = 74 + i * 15, when = 0.45F + (x - 52) / far * 0.16F;
            if (x - 52 > far) when = 9;
            s.foe(x + 6 * s.in(when, when + 0.1F), G, -1, s.u < 0.42F ? s.t * 0.3F : 0, s.u < 0.42F ? 0.3F : 0, s.hit(when, 0.12F), s.in(when + 0.08F, when + 0.24F));
        }
    }

    private static void vanish(Stage s, float back) {
        float k = s.in(0.14F, 0.24F), out = s.in(back, back + 0.08F), hid = k * (1 - out);
        patrol(s, 34, 0, 44);
        s.hero(44).arm(mix(s.during(0.06F, 0.24F), 12, 150), -8).see(1 - hid * 0.86F).draw();
        if (hid > 0) for (int i = 0; i < 12; i++) s.arc(44, G - 10, 6.5F, 11, (i + s.t * 0.06F) / 12F, (i + 0.55F + s.t * 0.06F) / 12F, 0.7F, fade(RIM, hid));
        s.burst(44, G - 10, 14, 10, s.in(0.14F, 0.34F), RIM);
        s.dial(110, 10, 4, 1 - s.in(0.2F, back), RIM);
    }

    private static void bow(Stage s, int shots, float strong) {
        s.core(22, 5.5F);
        float up = 13 * s.in(0.04F, 0.2F) * (1 - s.in(0.92F, 0.99F)) + s.wave(0.12F, 0) * 0.6F;
        s.glow(44, G - 10 - up, 13, fade(COLD, 0.4F * s.in(0.04F, 0.2F)));
        for (int i = 0; i < 3; i++) s.arc(44, G - up + 1, 5 + i * 2, 1.4F, 0, 1, 0.5F, fade(COLD, 0.5F * s.in(0.04F, 0.2F) * (1 - i * 0.3F)));
        s.hero(44).up(up).arm(82, 70).hold(() -> {
            s.arc(-1.5F, 0, 4, 7, 0, 0.5F, 1.2F, COLD);
            s.line(-1.5F, -7, -3.6F, 0, 0.4F, PALE);
            s.line(-3.6F, 0, -1.5F, 7, 0.4F, PALE);
        }).draw();
        for (int i = 0; i < shots; i++) {
            float from = 0.26F + i * 0.6F / shots, fx = 80 + i * 36F / shots, f = Math.min(1, (s.u - from) / 0.1F);
            if (f >= 0 && f < 1) {
                float ax = mix(f, 50, fx), ay = mix(f, G - 14 - up, G - 11);
                s.line(ax - 9 * strong, ay - 2.4F * strong, ax, ay, 1.6F * strong, COLD);
                s.glow(ax, ay, 5 * strong, fade(COLD, 0.7F));
            }
            s.foe(fx, G, -1, s.u < from ? s.t * 0.2F : 0, 0, s.hit(from + 0.1F, 0.1F), s.in(from + 0.13F, from + 0.27F));
            s.burst(fx, G - 11, 12 * strong, 9, s.in(from + 0.1F, from + 0.28F), COLD);
        }
    }

    private static void overgrow(Stage s, float hurt) {
        float k = s.in(0.1F, 0.26F) * (1 - s.in(0.9F, 0.98F));
        for (int i = 0; i < 7; i++) s.plant(10 + i * 7 + i % 2 * 2, 0.25F + 0.75F * s.in(0.2F + i * 0.04F, 0.6F + i * 0.04F));
        s.hero(66).arm(mix(s.during(0.05F, 0.24F), 14, 120), mix(s.during(0.05F, 0.24F), -8, -120)).draw();
        for (int i = 0; i < 14; i++) {
            float x = 66 + (rnd(i) - 0.5F) * 8, y = G - 2 - rnd(i + 20) * 16;
            if (k > i / 16F) s.put(x, y, k, 1, () -> s.poly(blend(GREEN, 0xFF2E6A34, rnd((int) (x * 7))), -2, 0, 0, -1.5F, 2, 0, 0, 1.5F));
        }
        if (k > 0.5F) for (int i = 0; i < 6; i++) {
            float side = i % 2 == 0 ? -1 : 1, y = G - 4 - i * 2.4F;
            s.poly(PALE, 66 + side * 3.6F, y - 0.7F, 66 + side * (6 + 1.5F * hurt), y, 66 + side * 3.6F, y + 0.7F);
        }
        comes(s, 78, 0.5F, s.hit(0.52F, 0.2F), hurt > 1 ? s.in(0.62F, 0.8F) : 0);
        s.burst(74, G - 12, 9 * hurt, 8, s.in(0.52F, 0.72F), GREEN);
        s.shield(66, G - 26, 0.9F, s.during(0.4F, 0.86F), GREEN);
    }

    private static void feed(Stage s, float step, int times) {
        s.core(84, 7 + s.hit(0.3F, 0.15F));
        float full = 0;
        for (int i = 0; i < times; i++) {
            float from = 0.08F + i * 0.26F, f = s.in(from, from + 0.14F);
            if (f > 0 && f < 1) s.put(mix(f, 36, 84), G - 14 - 14 * (float) Math.sin(f * Math.PI), 1, 1, () -> s.log(0, 0));
            s.burst(84, G - 11, 13, 8, s.in(from + 0.13F, from + 0.3F), GOLD);
            full += step * s.in(from + 0.12F, from + 0.2F);
        }
        s.hero(30).arm(40 + 60 * Math.max(0, s.wave(0.36F, -0.6F)), -8).draw();
        s.bar(66, 8, 36, full, GOLD);
    }

    private static void rescue(Stage s, float done) {
        float k = s.in(0.12F, done), up = s.in(done, done + 0.1F);
        if (up < 0.5F) s.hero(66).coat(COLD).lie(1).draw();
        else s.hero(66).coat(COLD).arm(mix(s.during(done + 0.05F, 0.97F), 12, 160), -8).face(-1).draw();
        s.hero(52).bend(1 - up).arm(mix(up, 70, 20), -6).draw();
        if (up < 1) s.dial(64, 26, 5, k, s.c);
        s.burst(66, G - 10, 16, 12, s.in(done, done + 0.25F), GOLD);
        if (up > 0) s.heart(66, 24 - 4 * up, 1.4F * up, RED);
    }

    private static void helpBeam(Stage s, boolean two) {
        s.wall(46);
        s.core(12, 4.5F);
        s.hero(25).face(-1).arm(80, -8).draw();
        float k = s.during(0.3F, 0.72F);
        for (int i = 0; i < (two ? 2 : 1); i++) {
            float x = 80 + i * 20;
            s.beam(x, 7 * k, k * 0.8F, COLD);
            s.hero(x).coat(i == 0 ? GOLD : GREEN).walk(0).face(i == 0 ? 1 : -1).draw();
            s.burst(x, G - 10, 13, 10, s.in(0.34F, 0.7F), COLD);
            s.hearts(x, 22, 3, 1 + 2 * s.in(0.36F, 0.66F), 0);
        }
        for (int i = 0; i < 6; i++) if (s.u > 0.12F && s.u < 0.34F) s.spark(12 + i * 13 * s.in(0.12F, 0.32F), G - 9 - 30 * s.in(0.12F, 0.32F) * (float) Math.sin(i / 6F * 3), 1.3F, COLD);
    }

    private static void harvest(Stage s, int more) {
        float x = mix(s.in(0.04F, 0.5F), 8, 68);
        for (int i = 0; i < 6; i++) if (x < 18 + i * 9) s.plant(18 + i * 9, 1);
        s.hero(x).walk(s.u < 0.5F ? 0.5F : 0).arm(50 + 30 * s.wave(0.7F, 0), -8).draw();
        for (int i = 0; i < 2 + more; i++) {
            float f = s.in(0.5F + i * 0.05F, 0.64F + i * 0.05F);
            if (f > 0) s.sheaf(86 + i % 3 * 9 - i / 3 * -4, mix(f, 14, G - 3 - i / 3 * 6), i < 2 ? 1.1F : 1.3F * f);
            if (f > 0 && i >= 2) s.glow(86 + i % 3 * 9 + i / 3 * 4, G - 4 - i / 3 * 6, 7, fade(GOLD, 0.6F * (1 - s.in(0.8F, 0.95F))));
        }
    }

    private static void wick(Stage s, float slow) {
        for (int i = 0; i < 2; i++) {
            float k = clamp(1 - s.in(0.06F, 0.9F) * (i == 0 ? 1.7F : slow)), x = 32 + i * 56;
            s.lantern(x, 26, k <= 0 ? 0 : 0.5F + 0.7F * k, RIM);
            s.bar(x - 13, 40, 26, k, RIM);
        }
        s.box(60 - 0.25F, 8, 0.5F, 38, 0x40FFFFFF);
        s.spark(106, 12, 3 + 0.5F * s.wave(0.3F, 0), s.c);
    }

    private static void friends(Stage s, int guests, boolean gifts) {
        s.house(18);
        s.hero(48).arm(gifts ? 60 : mix(s.during(0.2F, 0.8F), 12, 150), -8).draw();
        for (int i = 0; i < guests; i++) {
            float in = s.in(0.05F + i * 0.1F, 0.4F + i * 0.1F), x = mix(in, 124, 64 + i * 13);
            s.folk(x, in < 1 ? Math.abs(s.wave(0.6F, i)) * 2.4F : s.u > 0.6F ? Math.abs(s.wave(0.4F, i)) * 1.6F : 0);
            float h = s.in(0.55F + i * 0.06F, 0.68F + i * 0.06F);
            s.heart(64 + i * 13, G - 14 - 5 * h, 1.1F * h, RED);
        }
    }

    /** The small light flies from its Keeper to a foe and back. */
    private static float dart(Stage s, float from, float x0, float y0, float x1, float y1, float size) {
        float go = s.in(from, from + 0.12F), home = s.in(from + 0.2F, from + 0.42F), k = go * (1 - home);
        float x = mix(k, x0, x1), y = mix(k, y0 + s.wave(0.12F, 0), y1);
        if (go > 0 && go < 1) for (int i = 1; i < 6; i++) s.disc(mix(Math.max(0, go - i * 0.12F), x0, x1), mix(Math.max(0, go - i * 0.12F), y0, y1), 2.6F - i * 0.4F, fade(s.c, 0.5F - i * 0.08F));
        s.wisp(x, y, size, home > 0 && home < 1 ? -1 : 1, false);
        return s.hit(from + 0.12F, 0.14F);
    }

    private static void errand(Stage s, Consumer<Float> source, Consumer<Float> carry, int times) {
        s.hero(20).arm(s.u > 0.8F ? 80 : 14, -8).draw();
        float part = (s.u * times) % 1, go = part < 0.45F ? part / 0.45F : part < 0.6F ? 1 : 1 - (part - 0.6F) / 0.4F;
        source.accept(s.u * times);
        float x = mix(go, 30, 88), y = 28 - 5 * (float) Math.sin(go * Math.PI) + s.wave(0.2F, 0);
        if (part > 0.58F) s.put(x, y + 7, 1, 1, () -> carry.accept(part));
        s.wisp(x, y, 1, part < 0.6F ? 1 : -1, false);
    }

    private static void thorns(Stage s, float x, float k) {
        for (int i = 0; i < 10; i++) {
            float side = i % 2 == 0 ? -1 : 1, y = G - 3 - i * 1.7F;
            s.poly(GREEN, x + side * 3, y - 0.9F, x + side * (3 + 4 * k), y - 1, x + side * 3, y + 0.9F);
        }
    }

    private static void give(Stage s, boolean ground) {
        float x = mix(s.in(0, 0.42F), 6, 52);
        if (ground) {
            s.mud(14, 46, 1);
            s.box(8, G - 2.6F, Math.max(0, x - 6), 2.6F, 0xFF15101E);
            s.box(8, G, Math.max(0, x - 6), 1.8F, 0xFF8A6A34);
        }
        s.core(94, 6.5F);
        s.glow(x, G, 9, fade(s.c, 0.5F));
        s.hero(x).walk(s.u < 0.42F ? 0.45F : 0).arm(mix(s.during(0.44F, 0.6F), 20, 100), -8).draw();
        float f = s.in(0.5F, 0.64F);
        if (f > 0 && f < 1) s.gem(mix(f, 58, 94), G - 14 - 12 * (float) Math.sin(f * Math.PI), 1.4F, PALE);
        s.burst(94, G - 11, 20, 18, s.in(0.64F, 0.96F), GOLD);
        float up = s.in(0.66F, 0.76F);
        s.put(94, 14, up, up, () -> s.plus(0, 0, 3.4F, GOLD));
    }

    private static void strike(Stage s, boolean lantern) {
        if (lantern) s.core(16, 5);
        float swing = s.u % 0.5F / 0.5F, k = clamp(1 - Math.abs(swing - 0.45F) / 0.25F);
        s.hero(52).arm(swing < 0.4F ? 150 : 65, -10).hold(() -> {
            s.sword(1, swing < 0.4F ? 75 : 0, 0xFFFFD28A);
            s.glow(5, 0, 6, fade(WARM, 0.6F));
        }).draw();
        s.slash(56, G - 11, 1, swing > 0.38F ? k : 0, WARM);
        s.foe(74, G, -1, 0, 0, swing > 0.42F ? 1 - swing : 0, s.in(0.74F, 0.92F));
        s.burst(72, G - 12, 14, 9, swing > 0.42F ? (swing - 0.42F) / 0.5F : 0, WARM);
        if (!lantern) return;
        s.lantern(30, G - 3.6F, 0.4F + 0.6F * s.in(0, 0.8F), GOLD);
        s.bar(22, G - 14, 16, 0.2F + 0.8F * s.in(0, 0.8F), GOLD);
    }

    private static void endure(Stage s, boolean ground) {
        if (ground) s.mud(20, 60, 1 - s.in(0.1F, 0.4F));
        if (ground) s.burst(44, G - 2, 24, 14, s.in(0.1F, 0.45F), WARM);
        float hit = s.hit(0.5F, 0.2F);
        s.hero(44).arm(70, -8).draw();
        s.shield(53, G - 11, 1.2F + 0.3F * hit, 0.75F + 0.25F * hit, s.c);
        comes(s, 68, 0.5F, 0, 0);
        s.burst(57, G - 12, 12, 9, s.in(0.5F, 0.74F), s.c);
        s.hearts(44, 20, 4, 4 - 0.5F * s.in(0.5F, 0.56F), 0);
    }

    static {
        // ============================================================== the Light bearer
        add("ray:l1", 64, s -> give(s, true));
        add("stat:sparks", 64, s -> give(s, false));
        add("ray:l2 ray:ls5 stat:distort", 64, s -> twice(s, 1, 0.6F, 0xFF9A5FE0, k -> warped(s, k)));
        add("ray:lb", 60, s -> {
            s.hero(44).arm(mix(s.in(0.3F, 0.36F), 150, 60) - (s.u < 0.12F ? 60 : 0), -10).hold(() -> s.sword(1, s.u < 0.33F ? 75 : 0, PALE)).draw();
            float blind = s.in(0.36F, 0.4F), x = 64 + 4 * blind;
            s.foe(x + (blind > 0 ? s.wave(0.5F, 0) * 1.4F : 0), G, -1, s.u < 0.3F ? s.t * 0.3F : 0, 0, s.hit(0.35F, 0.12F), 0, 1 - blind * 0.8F);
            s.glow(62, G - 14, 34, fade(0xFFFFF4D0, s.hit(0.35F, 0.22F)));
            s.burst(62, G - 14, 18, 12, s.in(0.35F, 0.6F), GOLD);
            if (blind > 0) for (int i = 0; i < 3; i++) s.spark(x + (float) Math.cos(s.t * 0.25F + i * 2.1F) * 6, G - 24 + (float) Math.sin(s.t * 0.25F + i * 2.1F) * 1.6F, 1.8F, GOLD);
            if (blind > 0) s.dial(104, 14, 5, 1 - s.in(0.4F, 0.95F), GOLD);
        });
        add("ray:lkey", 76, s -> smash(s, 58, 3));
        add("ray:l7", 76, s -> {
            smash(s, 74, 4);
            s.clock(10, 10, 5, s.t / 40F);
        });
        add("ray:l3", 60, s -> strike(s, true));
        add("stat:dmg", 60, s -> strike(s, false));
        add("ray:l4", 60, s -> endure(s, true));
        add("stat:armor", 60, s -> endure(s, false));
        // ============================================================== the Shadow
        add("ray:s1 stat:tension", 72, s -> {
            float x = mix(s.in(0.02F, 0.98F), 8, 60);
            s.sight(100, -1, 34, fade(0xFFF4F4FF, 0.28F));
            s.foe(100, G, -1, 0, 0, 0, 0);
            s.hero(x).walk(0.25F).bend(0.9F).draw();
            for (int i = 1; i < 4; i++) s.arc(x - i * 5, G, 1.6F, 0.5F, 0, 1, 0.5F, fade(RIM, 0.7F - i * 0.2F));
        });
        add("ray:s2 stat:lantern", 64, s -> wick(s, 0.75F));
        add("wisp:wick", 64, s -> wick(s, 0.8F));
        add("ray:sd stat:dark", 70, s -> {
            s.wall(34);
            float x = mix(s.in(0, 0.6F), 10, 76);
            s.hero(x).walk(s.u < 0.6F ? 0.5F : 0).draw();
            s.dial(x, 22, 5.5F, 1 - 0.55F * s.in(0.25F, 1), s.c);
            float k = s.in(0.6F, 0.72F);
            s.put(x + 11, 22, k, k, () -> s.plus(0, 0, 3, s.c));
        });
        add("ray:skey", 76, s -> vanish(s, 0.72F));
        add("ray:s7", 90, s -> {
            vanish(s, 0.86F);
            s.put(100, 10, 1, s.in(0.3F, 0.4F), () -> s.plus(0, 0, 2.4F, RIM));
        });
        add("ray:s3", 56, s -> {
            for (int i = 0; i < 2; i++) s.slash(50, G - 11, 1, s.hit(0.3F + i * 0.18F, 0.16F), i == 0 ? RIM : 0xFFE4D4FF);
            s.hero(46).arm(s.u < 0.3F ? 150 : s.u < 0.46F ? 40 : 100, -10).hold(() -> s.sword(1, s.u < 0.3F ? 75 : 5, RIM)).draw();
            s.foe(66, G, -1, 0, 0, Math.max(s.hit(0.32F, 0.1F), s.hit(0.5F, 0.1F)), s.in(0.52F, 0.76F));
            s.burst(66, G - 12, 16, 12, s.in(0.5F, 0.8F), RIM);
        });
        add("ray:s4", 80, s -> {
            float fx = mix(s.in(0.02F, 0.98F), 112, 10);
            s.sight(fx, -1, 7, fade(0xFFF4F4FF, 0.3F));
            s.hero(58).bend(1).see(0.55F).draw();
            s.foe(fx, G, -1, s.t * 0.3F, 0, 0, 0);
            if (Math.abs(fx - 58) < 24) s.mark(fx, G - 28, "?", 0xFFF4F4FF);
        });
        add("ray:sf1", 72, s -> {
            float x = mix(s.in(0, 1), 10, 104);
            s.hero(x).walk(0.28F).draw();
            for (int i = 0; i < 3; i++) s.arc(x - 6 - i * 3, G - 3, 1 + i, 2 + i, 0.6F, 0.9F, 0.5F, fade(RIM, 0.5F - i * 0.15F));
            for (int i = 0; i < 5; i++) s.plant(18 + i * 21, 0.5F);
        });
        add("ray:sf2", 60, s -> {
            float f = s.in(0.15F, 0.4F), b = s.in(0.5F, 0.75F);
            s.wall(82);
            s.hero(34).arm(80, -8).draw();
            for (int i = 0; i < 2; i++) s.box(98 + i * 5, 26, 1.6F, 2.4F, 0xFFF4F4FF);
            for (int i = 0; i < 3; i++) {
                int n = i;
                s.put(mix(i < 2 ? f : 0, 44, 94) + (i < 2 ? 0 : 0), G - 16 - i * 5, 1, i < 2 ? 1 - s.in(0.4F, 0.46F) : 1, () -> s.gem(0, 0, 1.4F, n < 2 ? RIM : s.c));
            }
            if (b > 0) s.put(mix(b, 94, 46), 20, 1.4F, b, () -> s.spark(0, 0, 3.4F, GOLD));
        });
        add("ray:sf3", 64, s -> {
            s.night();
            float k = s.in(0.1F, 0.5F);
            s.glow(60, G - 4, 16 + 30 * k, fade(COLD, 0.4F));
            s.reach(60, 14 + 28 * k, COLD);
            s.plant(60, 0.3F + 0.35F * k);
            s.line(60, G, 48 * 1F - 4 * k, G + 6 * k, 1, GREEN);
            s.line(60, G, 72 + 4 * k, G + 6 * k, 1, GREEN);
            s.hero(44).see(0.95F).draw();
            s.foe(108, G, -1, s.t * 0.1F, 0, 0, 0);
        });
        // ============================================================== the Keeper
        add("ray:k1 stat:hunger", 72, s -> feed(s, 0.31F, 3));
        add("ray:k2 stat:rescue", 60, s -> rescue(s, 0.42F));
        add("ray:kb stat:beam", 70, s -> helpBeam(s, false));
        add("ray:kkey", 84, s -> bow(s, 3, 1));
        add("ray:k7", 84, s -> bow(s, 4, 1.5F));
        add("ray:k3", 70, s -> {
            float k = s.in(0.1F, 0.7F);
            s.core(76, 3.5F + 5 * k);
            s.glow(76, G - 12, 30 + 26 * k, fade(WARM, 0.35F * k));
            s.hero(44).arm(80, 60).draw();
            for (int i = 0; i < 6; i++) {
                float f = (s.u * 3 + i / 6F) % 1;
                s.spark(mix(f, 52, 76), G - 12 - 7 * (float) Math.sin(f * 3.14F) + (i % 3 - 1) * 2, 1.4F * (1 - f * 0.5F), COLD);
            }
            s.dial(104, 12, 5, k, GOLD);
        });
        add("ray:k4", 70, s -> {
            s.night();
            float put = s.in(0.06F, 0.2F), k = s.in(0.22F, 0.55F);
            s.glow(64, G - 3, 10 + 42 * k, fade(WARM, 0.55F * put));
            s.reach(64, 6 + 40 * k, GOLD);
            s.hero(50).arm(mix(put, 20, 70) * (1 - s.in(0.25F, 0.35F)), -8).draw();
            s.fire(mix(put, 56, 64), mix(put, G - 10, G - 1), 0.8F + 0.5F * k);
            for (int i = 0; i < 2; i++) s.foe(100 + i * 11 + 8 * k, G, k > 0.4F ? 1 : -1, s.t * 0.3F, 0, 0, 0);
        });
        add("ray:kf1", 60, s -> friends(s, 1, true));
        add("ray:kf2", 64, s -> friends(s, 2, false));
        add("ray:kf3", 70, s -> friends(s, 4, false));
        add("ray:kf4", 72, s -> {
            s.house(20);
            s.wall(86);
            float go = s.in(0.05F, 0.3F) * (1 - s.in(0.6F, 0.85F));
            s.folk(38, s.u > 0.8F ? Math.abs(s.wave(0.5F, 0)) * 2 : 0);
            s.heart(38, G - 17 + s.wave(0.15F, 0), 1.3F, RED);
            s.hero(mix(go, 52, 106)).face(s.at(0.05F, 0.5F) ? 1 : -1).walk(s.at(0.05F, 0.3F) || s.at(0.6F, 0.85F) ? 0.5F : 0).draw();
            s.clock(62, 11, 5, s.in(0.3F, 0.6F) * 3);
        });
        // ============================================================== the Grower
        add("ray:b1 stat:bond", 60, s -> {
            s.hero(34).arm(90, -8).draw();
            float k = s.in(0.15F, 0.7F);
            s.wisp(58, G - 12 + s.wave(0.12F, 0), 0.7F + 1.3F * k, -1, false);
            s.burst(58, G - 12, 18, 12, s.in(0.45F, 0.85F), GOLD);
            s.bar(80, 26, 28, k, s.c);
            s.arrowUp(94, 18 - 2 * k, 3.4F * s.in(0.6F, 0.72F), s.c);
        });
        add("ray:bh stat:harvest", 72, s -> harvest(s, 2));
        add("wisp:rich", 72, s -> {
            harvest(s, 2);
            s.wisp(mix(s.in(0.04F, 0.5F), 0, 60), 24 + s.wave(0.15F, 0), 0.8F, 1, false);
        });
        add("ray:bg", 64, s -> {
            float k = s.in(0.1F, 0.4F);
            s.reach(60, 26 + 24 * k, s.c);
            s.hero(60).draw();
            for (int i = 0; i < 12; i++) {
                float x = 8 + i * 9.4F, far = Math.abs(x - 60);
                if (far > 7) s.plant(x, far < 28 ? 0.35F + 0.65F * s.in(0, 0.5F) : 0.15F + 0.85F * s.in(0.35F, 0.9F));
            }
        });
        add("ray:bkey", 76, s -> overgrow(s, 1));
        add("ray:bl", 64, s -> {
            s.core(80, 6.5F);
            s.hero(34).arm(mix(s.in(0.3F, 0.5F), 20, 95), -8).draw();
            for (int i = 0; i < 3; i++) {
                float f = s.in(0.16F + i * 0.16F, 0.4F + i * 0.16F);
                int n = i;
                if (f > 0 && f < 1) s.put(mix(f, 80, 41), G - 12 - 16 * (float) Math.sin(f * Math.PI), 1.3F, 1, () -> s.gem(0, 0, 1.5F, n == 1 ? s.c : GOLD));
            }
            float h = s.in(0.7F, 0.8F);
            s.heart(80, 20 - 3 * h, 1.8F * h, RED);
        });
        add("ray:bt", 70, s -> overgrow(s, 2));
        add("ray:b7", 70, s -> {
            float k = s.in(0.1F, 0.5F);
            s.hero(60).draw();
            for (int i = 0; i < 2; i++) {
                float x = 60 + (i == 0 ? -26 : 26), y = G - 16 + s.wave(0.12F, i * 2) * 1.6F;
                s.line(60, G - 11, x, y, 0.8F, fade(s.c, 0.4F + 0.3F * s.wave(0.2F, i)));
                s.wisp(x, y, 1 + 0.9F * k, i == 0 ? 1 : -1, false);
            }
            for (int i = 0; i < 9; i++) if (Math.abs(i * 13 + 8 - 60) > 6) s.plant(8 + i * 13, 0.3F + 0.3F * k);
        });
        add("ray:b2", 60, s -> {
            s.hero(28).arm(s.during(0.1F, 0.4F) * 80 + 10, -8).draw();
            float k = s.in(0.24F, 0.42F);
            s.ore(94, G - 4, 1, GOLD, k);
            s.wisp(mix(k, 44, 80), mix(k, 26, 32), 1.1F, 1, false);
            s.put(44, 14, 1, s.during(0.1F, 0.34F), () -> s.mark(0, 0, "!", s.c));
        });
        add("ray:b3", 60, s -> {
            float hit = s.hit(0.5F, 0.2F);
            s.hero(36).draw();
            s.wisp(mix(s.in(0.3F, 0.44F), 26, 52), mix(s.in(0.3F, 0.44F), 20, G - 11), 1.4F + 0.3F * hit, 1, false);
            s.shield(58, G - 12, 1.2F, s.during(0.42F, 0.8F), s.c);
            comes(s, 74, 0.5F, 0, 0);
            s.burst(61, G - 12, 12, 9, s.in(0.5F, 0.74F), s.c);
            s.hearts(44, 14, 3, 3, 0);
        });
        add("ray:b5", 60, s -> {
            s.hero(30).draw();
            float part = s.u * 3 % 1;
            s.wisp(50, 28, 1.1F + 0.5F * Math.max(0, 1 - part * 4), 1, false);
            s.arc(50, 28, 8 + 22 * part, 6 + 16 * part, 0, 1, 1.2F, fade(s.c, 1 - part));
            s.dial(98, 28, 9, part, s.c);
        });
        add("ray:b4", 70, s -> {
            s.hero(34).arm(80, -8).draw();
            float broke = s.in(0.1F, 0.22F), back = s.in(0.6F, 0.72F);
            if (broke < 1) s.put(66, 28, 1 - broke, 1 - broke, () -> s.wisp(0, 0, 1.1F, -1, false));
            s.burst(66, 28, 16, 12, s.in(0.1F, 0.34F), 0xFF8A8490);
            if (broke >= 1 && back < 1) s.dial(66, 28, 6, s.in(0.24F, 0.6F), RIM);
            if (back > 0) s.wisp(66, 28, 1.2F * back, -1, false);
            s.burst(66, 28, 18, 12, s.in(0.6F, 0.9F), s.c);
        });
        // ============================================================== between two paths
        add("ray:ls2", 60, s -> {
            s.box(42, G - 13, 16, 13, STONE);
            s.box(44, G - 11, 12, 6, blend(INK, RIM, 0.4F + 0.3F * s.wave(0.3F, 0)));
            float in = s.in(0.06F, 0.26F);
            if (in < 1) s.log(mix(in, 16, 50), mix(in, 30, G - 14));
            for (int i = 0; i < 3; i++) {
                float f = s.in(0.4F + i * 0.1F, 0.56F + i * 0.1F);
                if (f > 0) s.gem(mix(f, 50, 76 + i * 13), mix(f, G - 14, G - 4) - 14 * (float) Math.sin(f * Math.PI), i == 2 ? 2 : 1.6F, i == 2 ? GOLD : RIM);
            }
        });
        add("ray:ls3", 60, s -> {
            s.hero(42).arm(s.u < 0.24F ? 150 : 60, -10).hold(() -> s.sword(1, s.u < 0.24F ? 75 : 0, RIM)).draw();
            s.slash(46, G - 11, 1, s.hit(0.24F, 0.16F), RIM);
            s.foe(64, G, -1, 0, 0, s.hit(0.26F, 0.1F), s.in(0.32F, 0.5F));
            float f = s.in(0.42F, 0.6F);
            if (f > 0) s.fire(66 + 10 * f, G - 1 - 10 * (float) Math.sin(f * Math.PI), 0.9F);
        });
        add("ray:sk2", 60, s -> {
            s.hero(34).coat(COLD).draw();
            s.hero(50).arm(60, -8).draw();
            s.line(36, G - 11, 48, G - 11, 0.9F, fade(GOLD, 0.6F + 0.3F * s.wave(0.3F, 0)));
            float hit = s.hit(0.5F, 0.2F);
            s.arc(42, G - 9, 20, 17, -0.25F, 0.25F, 1.2F + hit, fade(s.c, 0.6F + 0.4F * hit));
            comes(s, 74, 0.5F, 0, 0);
            s.burst(62, G - 12, 11, 8, s.in(0.5F, 0.74F), s.c);
        });
        add("ray:sk3", 64, s -> {
            s.night();
            s.hero(26).draw();
            float k = s.in(0.2F, 0.4F);
            s.arc(26, G - 10, 74 * k, 40 * k, 0, 0.5F, 0.8F, fade(s.c, 0.8F * (1 - k)));
            s.box(58, 14, 8, G - 14, STONE);
            for (int i = 0; i < 2; i++) {
                float x = 80 + i * 18 + s.wave(0.05F, i) * 3;
                s.glow(x, G - 11, 15 * k, fade(s.c, 0.7F * k));
                s.foe(x, G, -1, s.t * 0.15F, 0, 0.25F * k, 0);
            }
        });
        add("ray:kb2 wisp:warmth", 64, s -> {
            s.hero(50).draw();
            s.wisp(66, G - 11 + s.wave(0.12F, 0), 1.2F, -1, false);
            s.glow(56, G - 9, 18, fade(s.c, 0.3F));
            for (int i = 0; i < 3; i++) {
                float f = (s.u * 2 + i / 3F) % 1;
                s.put(mix(f, 63, 52), G - 12 - 5 * f, 0.6F, 1 - f, () -> s.heart(0, 0, 1, RED));
            }
            s.hearts(50, 20, 4, 1 + 3 * s.in(0.1F, 0.85F), 0);
        });
        add("wisp:petal", 64, s -> {
            s.hero(46).arm(80, -8).hold(() -> {
                s.line(0, 2, 1, -5, 0.8F, GREEN);
                for (int i = 0; i < 5; i++) s.disc(1 + (float) Math.cos(i * 1.256F) * 1.7F, -6 + (float) Math.sin(i * 1.256F) * 1.7F, 1.2F, 0xFFF2A0C0);
                s.disc(1, -6, 1, GOLD);
            }).draw();
            s.wisp(68, G - 14 + s.wave(0.12F, 0), 1.2F, -1, false);
            s.hearts(46, 18, 4, 1 + 3 * s.in(0.05F, 0.6F), 0);
            s.burst(46, G - 10, 13, 9, s.u * 2 % 1, GREEN);
        });
        add("ray:kb3 stat:hp", 60, s -> {
            s.core(20, 5);
            s.hero(60).arm(mix(s.during(0.3F, 0.8F), 12, 150), -8).draw();
            for (int i = 0; i < 5; i++) {
                float k = i < 4 ? 1 : s.in(0.32F, 0.46F);
                s.heart(46 + i * 7, 18, (i < 4 ? 1.3F : 1.8F) * k, i < 4 ? RED : 0xFFFF8A9A);
            }
            s.burst(74, 18, 12, 9, s.in(0.36F, 0.66F), GOLD);
        });
        add("ray:bl2", 60, s -> {
            s.hero(24).draw();
            float k = s.in(0.15F, 0.36F);
            s.ore(90, G - 4, 1.1F, 0xFFFFE9A8, s.in(0.36F, 0.5F));
            s.wisp(mix(k, 36, 72), mix(k, 24, 30), 1.1F, 1, false);
            s.burst(90, G - 6, 16, 10, s.in(0.4F, 0.7F), GOLD);
        });
        add("ray:bl3", 60, s -> {
            s.core(60, 6);
            for (int i = 0; i < 12; i++) {
                double a = s.t * (0.06 + 0.02 * rnd(i)) + i * 0.52;
                float r = 18 + 10 * rnd(i + 5);
                s.spark(60 + (float) Math.cos(a) * r * 1.4F, G - 14 + (float) Math.sin(a) * r * 0.6F, 1.6F, i % 2 == 0 ? GOLD : s.c);
            }
            s.hero(22).arm(90, -8).draw();
            s.wisp(98, 28 + s.wave(0.12F, 0), 1.1F, -1, false);
        });
        // ============================================================== the small light: common
        add("wisp:ore", 64, s -> {
            s.hero(22).draw();
            float k = s.in(0.12F, 0.36F);
            for (int i = 0; i < 4; i++) s.ore(76 + i * 9.4F, G - 4, 1.1F, i == 2 ? COLD : 0xFF7E788A, i == 2 ? s.in(0.4F, 0.52F) : 0);
            s.wisp(mix(k, 32, 92), mix(k, 26, 26 + s.wave(0.2F, 0)), 1, 1, false);
            if (s.u > 0.44F) for (int i = 0; i < 6; i++) if ((i + (int) (s.t / 3)) % 3 != 0) s.disc(30 + i * 9, G - 4 - i * 0.6F, 0.8F, s.c);
            s.put(92, 13, 1, s.during(0.42F, 0.95F), () -> s.mark(0, 0, "!", s.c));
        });
        add("wisp:pull", 60, s -> {
            s.hero(60).draw();
            s.wisp(60, 20 + s.wave(0.12F, 0), 1.1F, 1, false);
            s.reach(60, 44, s.c);
            for (int i = 0; i < 6; i++) {
                float f = s.in(0.1F + i * 0.09F, 0.42F + i * 0.09F), x0 = i % 2 == 0 ? 18 + i * 5 : 106 - i * 5;
                int n = i;
                if (f < 1) s.put(mix(f * f, x0, 60), G - 3 - 6 * f, 1 - 0.4F * f, 1, () -> { if (n % 3 == 0) s.log(0, 0); else s.gem(0, 0, 1.5F, n % 3 == 1 ? COLD : GOLD); });
            }
        });
        add("wisp:zeal", 60, s -> {
            boolean fast = s.u > 0.4F;
            float swing = s.wave(fast ? 1.3F : 0.4F, 0);
            s.hero(50).arm(80 + 45 * swing, -8).hold(() -> {
                s.line(0, 0, 5, -5, 1.1F, WOOD);
                s.arc(4, -4, 4, 4, 0.0F, 0.25F, 1.3F, PALE);
            }).draw();
            s.ore(70, G - 4, 1, 0xFFE0A070, 0);
            s.ore(70, G - 12, 1, STONE, 0);
            if (swing > 0.4F) s.burst(64, G - 9, 8, 6, 0.4F, PALE);
            s.wisp(38, 20 + s.wave(0.12F, 0), 1.1F, 1, false);
            if (fast) for (int i = 0; i < 3; i++) s.arrowUp(90 + i * 7, 26 - (s.t * 0.5F + i * 3) % 8, 2.6F, s.c);
        });
        add("wisp:vein", 60, s -> {
            float broke = s.in(0.3F, 0.36F);
            s.hero(40).arm(80 + (s.u < 0.34F ? 45 * s.wave(0.7F, 0) : 0), -8).draw();
            if (broke < 1) s.ore(62, G - 4, 1, COLD, 0);
            s.burst(62, G - 5, 13, 10, s.in(0.3F, 0.55F), PALE);
            for (int i = 0; i < 2; i++) {
                float f = s.in(0.34F + i * 0.14F, 0.52F + i * 0.14F);
                if (f > 0) {
                    if (i == 1) s.glow(84 + i * 14, G - 4, 9, fade(GOLD, 0.6F * f));
                    s.gem(mix(f, 62, 80 + i * 16), G - 4 - 14 * (float) Math.sin(f * Math.PI), 2, COLD);
                }
            }
            s.wisp(26, 22 + s.wave(0.12F, 0), 1, 1, false);
            float k = s.in(0.66F, 0.76F);
            s.put(96, 26, k, k, () -> s.plus(0, 0, 3, GOLD));
        });
        add("wisp:fetch", 84, s -> errand(s, k -> {
            if (k < 0.5F) s.tree(96, 0);
            else s.tree(96, Math.min(1, (k - 0.5F) * 1.6F));
        }, k -> s.log(0, 0), 1));
        add("wisp:trees", 84, s -> errand(s, k -> {
            for (int i = 0; i < 2; i++) s.tree(94 + i * 13, clamp((k - 0.45F - i * 0.08F) * 3));
        }, k -> {
            for (int i = 0; i < 5; i++) s.log(i % 3 * 5 - 5 + i / 3 * 2.5F, i / 3 * -2.9F);
        }, 1));
        add("wisp:feast", 76, s -> {
            errand(s, k -> {
                for (int i = 0; i < 4; i++) if (k < 0.5F || i > 1) s.plant(84 + i * 8, 1);
            }, k -> s.sheaf(0, 0, 1), 1);
            for (int i = 0; i < 4; i++) {
                float k = i < 2 ? 1 : s.in(0.84F + i * 0.02F, 0.9F + i * 0.02F);
                s.put(11 + i * 6, 20, k, 1, () -> {
                    s.disc(0, 0, 1.9F, 0xFFC07A3C);
                    s.line(1, 1, 3, 3, 0.9F, PALE);
                });
            }
        });
        // ------------------------------------------------------------- how it fights
        add("wisp:balls", 60, s -> {
            s.hero(18).draw();
            s.wisp(32, 24 + s.wave(0.12F, 0), 1.1F, 1, false);
            float hurt = 0;
            for (int i = 0; i < 3; i++) {
                float from = 0.1F + i * 0.24F, f = (s.u - from) / 0.14F;
                if (f > 0 && f < 1) {
                    s.glow(mix(f, 36, 92), mix(f, 24, G - 11), 6, fade(WARM, 0.7F));
                    s.disc(mix(f, 36, 92), mix(f, 24, G - 11), 1.8F, 0xFFFFE08A);
                }
                hurt = Math.max(hurt, s.hit(from + 0.14F, 0.1F));
                s.burst(92, G - 11, 10, 8, s.in(from + 0.14F, from + 0.32F), WARM);
            }
            s.foe(94, G, -1, s.t * 0.12F, 0, hurt, s.in(0.76F, 0.92F));
        });
        add("wisp:ram", 60, s -> {
            s.hero(26).draw();
            float hit = dart(s, 0.28F, 38, 22, 66, G - 11, 1.2F), burn = s.in(0.42F, 0.48F);
            s.foe(72 + 5 * s.in(0.4F, 0.48F), G, -1, s.u < 0.38F ? s.t * 0.25F : 0, 0, hit, s.in(0.84F, 0.95F));
            s.burst(70, G - 11, 15, 12, s.in(0.4F, 0.64F), WARM);
            if (burn > 0 && s.u < 0.9F) for (int i = 0; i < 3; i++) s.fire(73 + i * 4, G - 2 - i % 2 * 8, burn * 0.9F);
        });
        add("wisp:heat", 60, s -> {
            s.hero(24).draw();
            float k = s.in(0.1F, 0.3F), hit = dart(s, 0.42F, 40, 24, 74, G - 11, 1 + 0.4F * k);
            if (s.u < 0.42F) s.glow(40, 24, 12, fade(0xFFFFFFFF, 0.6F * k));
            s.foe(82 + 8 * s.in(0.54F, 0.6F), G, -1, 0, 0, hit, s.in(0.62F, 0.8F));
            s.burst(78, G - 11, 22, 16, s.in(0.54F, 0.86F), 0xFFFFF0C8);
            s.arrowUp(108, 16, 4 * s.in(0.56F, 0.66F), s.c);
        });
        add("wisp:burn", 66, s -> {
            s.hero(24).draw();
            s.wisp(38, 24 + s.wave(0.12F, 0), 1, 1, false);
            s.foe(78 + s.wave(0.4F, 0) * 2, G, -1, s.t * 0.4F, 0, 0.12F + 0.12F * s.wave(0.8F, 0), s.in(0.86F, 0.96F));
            if (s.u < 0.92F) for (int i = 0; i < 3; i++) s.fire(75 + i * 4, G - 2 - i % 2 * 9, 1);
            s.dial(102, 14, 5.5F, 1 - s.in(0.05F, 0.92F), WARM);
        });
        add("wisp:dash", 60, s -> {
            float struck = s.hit(0.34F, 0.12F);
            s.hero(42 - 2 * struck).draw();
            comes(s, 58, 0.34F, dart(s, 0.38F, 30, 22, 55, G - 12, 1.1F), 0);
            s.glow(42, G - 11, 12, fade(RED, struck * 0.7F));
            s.burst(58, G - 12, 15, 11, s.in(0.5F, 0.76F), WARM);
        });
        add("wisp:mark", 60, s -> {
            s.night();
            s.hero(28).draw();
            s.wisp(40, 24 + s.wave(0.12F, 0), 1.1F, 1, false);
            float k = s.in(0.15F, 0.4F);
            s.arc(40, 26, 70 * k, 40 * k, 0, 0.5F, 0.9F, fade(s.c, 1 - k));
            for (int i = 0; i < 2; i++) {
                float x = 78 + i * 22, a = s.in(0.24F + i * 0.08F, 0.34F + i * 0.08F);
                s.put(0, 0, 1, 0.12F + 0.88F * a, () -> s.foe(x, G, -1, s.t * 0.12F, 0, 0.2F * a, 0));
                s.arc(x, G - 11, 8, 13, 0, a, 0.9F, s.c);
            }
        });
        add("wisp:sheaf", 60, s -> {
            s.hero(22).draw();
            float hit = dart(s, 0.28F, 34, 22, 66, G - 11, 1.2F);
            for (int i = 0; i < 3; i++) {
                float when = 0.4F + i * 0.06F, x = 72 + i * 15;
                if (i > 0 && s.at(when - 0.04F, when + 0.08F)) s.line(x - 13, G - 11 + (i % 2) * 3, x - 2, G - 11, 1.2F, GOLD);
                s.foe(x, G, -1, 0, 0, i == 0 ? hit : s.hit(when, 0.12F), 0);
                s.burst(x, G - 11, 10, 8, s.in(when, when + 0.24F), WARM);
            }
        });
        add("wisp:finish", 60, s -> {
            s.hero(26).draw();
            float hit = dart(s, 0.36F, 38, 22, 70, G - 11, 1.2F);
            s.foe(76, G, -1, 0, 0, hit, s.in(0.5F, 0.7F));
            if (s.u < 0.56F) s.bar(66, G - 28, 20, 0.28F * (1 - s.in(0.48F, 0.52F)), RED);
            s.burst(76, G - 11, 22, 16, s.in(0.48F, 0.8F), WARM);
        });
        // ------------------------------------------------------------- how it guards
        add("wisp:shield", 64, s -> {
            float struck = s.hit(0.32F, 0.12F), k = s.in(0.4F, 0.52F);
            s.hero(46).draw();
            comes(s, 62, 0.32F, 0, 0);
            s.glow(46, G - 11, 12, fade(RED, struck * 0.7F));
            s.wisp(mix(k, 32, 46), mix(k, 24, 28), 1.1F, 1, false);
            s.arc(46, G - 10, 11, 14, 0, k, 1.2F, fade(GOLD, 0.9F));
            for (int i = 0; i < 6; i++) {
                float a = i < 4 ? 1 : s.in(0.46F + i * 0.02F, 0.56F + i * 0.02F);
                s.heart(28 + i * 7, 10, 1.3F * a, i > 3 ? GOLD : i < 4 - 2 * s.in(0.32F, 0.36F) ? RED : INK);
            }
        });
        add("wisp:mail", 60, s -> {
            float hit = s.hit(0.46F, 0.24F);
            s.hero(44).draw();
            comes(s, 62, 0.46F, 0, 0);
            s.wisp(mix(s.in(0.36F, 0.46F) * (1 - s.in(0.62F, 0.8F)), 32, 51), mix(s.in(0.36F, 0.46F) * (1 - s.in(0.62F, 0.8F)), 22, G - 12), 1.1F, 1, false);
            s.burst(53, G - 12, 13, 10, s.in(0.46F, 0.72F), WARM);
            for (int i = 0; i < 4; i++) {
                if (hit > 0) s.glow(34 + i * 7, 11, 7 * hit, fade(WARM, 0.9F));
                s.heart(34 + i * 7, 10, 1.3F, i < 3 || s.u < 0.46F ? RED : blend(RED, INK, 0.5F));
            }
        });
        add("wisp:saver", 70, s -> {
            float low = s.in(0.24F, 0.28F), save = s.in(0.34F, 0.42F);
            s.hero(48).bend(low * (1 - s.in(0.5F, 0.6F))).draw();
            comes(s, 64, 0.26F, s.hit(0.4F, 0.14F), s.in(0.44F, 0.62F));
            s.wisp(mix(save, 34, 48), mix(save, 22, 24), 1.1F + 0.6F * s.hit(0.4F, 0.3F), 1, false);
            s.glow(48, G - 12, 44, fade(0xFFFFF0C8, s.hit(0.4F, 0.3F)));
            s.hearts(48, 9, 4, Math.max(4 - 3.8F * low, 2.4F * s.in(0.42F, 0.6F)), 0);
            s.dial(108, 12, 5, s.in(0.5F, 0.95F), s.c);
        });
        add("wisp:k_light", 70, s -> {
            float k = s.during(0.12F, 0.9F);
            s.hero(52).draw();
            s.glow(52, G - 10, 22 * k, fade(GOLD, 0.55F));
            s.arc(52, G - 10, 13, 15, 0, 1, 1 + 0.4F * s.wave(0.4F, 0), fade(0xFFFFF0C8, k));
            s.wisp(52, 20 + s.wave(0.12F, 0), 1.2F, 1, false);
            for (int i = 0; i < 2; i++) {
                float when = 0.4F + i * 0.24F, r = s.in(when - 0.08F, when) * (1 - s.in(when + 0.03F, when + 0.12F)), side = i == 0 ? 1 : -1;
                s.foe(52 + side * (21 + 6 * s.in(when, when + 0.08F)), G, -side, 0, r, 0, 0);
                s.burst(52 + side * 13, G - 12, 11, 8, s.in(when, when + 0.2F), GOLD);
            }
            s.hearts(52, 7, 4, 4, 0);
        });
        add("wisp:dome", 66, s -> {
            float k = s.in(0.1F, 0.36F);
            s.glow(60, G - 4, 48 * k, fade(GOLD, 0.35F));
            s.arc(60, G, 40 * k, 36 * k, -0.25F, 0.25F, 1.4F, fade(0xFFFFF0C8, 0.9F));
            s.hero(60).arm(150, -8).draw();
            s.hero(40).coat(COLD).draw();
            s.hero(80).coat(GREEN).face(-1).draw();
            s.wisp(60, 22 + s.wave(0.12F, 0), 1.2F, 1, false);
            s.foe(110, G, -1, 0, Math.max(0, s.wave(0.35F, 0)), 0, 0);
        });
        add("wisp:ward", 64, s -> {
            twice(s, 1, 0.55F, 0xFF9A5FE0, k -> warped(s, k));
            s.wisp(108, 28 + s.wave(0.12F, 0), 1, -1, false);
        });
        add("wisp:home", 70, s -> {
            s.night();
            s.core(12, 4);
            float x = mix(s.in(0.3F, 1), 102, 46);
            for (int i = 0; i < 9; i++) if (s.u > 0.06F + i * 0.025F && 94 - i * 8.6F < x) s.disc(94 - i * 8.6F, G - 5 - 2 * (float) Math.sin(i * 0.8F + s.t * 0.1F), 1, s.c);
            s.hero(x).face(-1).walk(s.u > 0.3F ? 0.45F : 0).draw();
            s.wisp(x - 12, 26 + s.wave(0.12F, 0), 1.1F, -1, false);
        });
        add("wisp:glow", 64, s -> {
            float k = s.in(0.15F, 0.6F);
            s.glow(60, G - 14, 24 + 34 * k, fade(s.c, 0.5F));
            s.hero(50).draw();
            s.wisp(62, 27 + s.wave(0.12F, 0), 1.1F + 0.3F * k, 1, false);
            float d = 26 + 26 * k;
            s.across(0, 0, 60 - d, H, 0xFF040308, 0xF0040308);
            s.across(60 - d, 0, 12, H, 0xF0040308, 0x00040308);
            s.across(48 + d, 0, 12, H, 0x00040308, 0xF0040308);
            s.across(60 + d, 0, 60 - d, H, 0xF0040308, 0xFF040308);
        });
        add("wisp:k_shadow", 70, s -> {
            s.night();
            float x = mix(s.in(0, 1), 34, 78);
            s.glow(x, G - 12, 46, fade(s.c, 0.5F));
            s.hero(x - 6).walk(0.35F).draw();
            s.wisp(x + 8, 26 + s.wave(0.12F, 0), 1.2F, 1, false);
            for (int side = -1; side < 2; side += 2) for (int i = 0; i < 6; i++) {
                float ex = x + side * (38 + 3 * s.wave(0.1F, i * 1.7F + side)), y = i * 10;
                if (side < 0) s.across(0, y, Math.max(0, ex), 10, 0xFF040308, 0xD0040308);
                else s.across(Math.min(W, ex), y, Math.max(0, W - ex), 10, 0xD0040308, 0xFF040308);
            }
        });
        add("wisp:stash", 64, s -> {
            s.night();
            s.hero(20).draw();
            float k = s.in(0.15F, 0.35F), open = s.in(0.4F, 0.55F);
            s.chest(96, 0, open);
            s.wisp(mix(k, 32, 82), mix(k, 24, 28 + s.wave(0.2F, 0)), 1.1F, 1, false);
            if (s.u > 0.4F) for (int i = 0; i < 7; i++) if ((i + (int) (s.t / 3)) % 3 != 0) s.disc(30 + i * 9, G - 3, 0.8F, s.c);
            s.burst(96, G - 6, 13, 9, s.in(0.42F, 0.7F), GOLD);
        });
        // ------------------------------------------------------------- the Keeper's
        add("wisp:aura", 66, s -> {
            s.core(60, 6.5F);
            s.reach(60, 48, GOLD);
            float k = s.in(0.1F, 0.8F);
            for (int i = 0; i < 2; i++) {
                float x = 28 + i * 64;
                s.hero(x).coat(i == 0 ? s.c : GREEN).face(i == 0 ? 1 : -1).draw();
                for (int j = 0; j < 4; j++) {
                    float f = clamp(k * 2 - j * 0.3F);
                    s.put(x + (j - 1.5F) * 3, G - 8 - j * 3 - 12 * f, 1, 1 - f, () -> s.disc(0, 0, 1.6F, 0xFF7A48C0));
                }
                s.bar(x - 10, 16, 20, 1 - k, 0xFF9A5FE0);
            }
            s.wisp(60, 17 + s.wave(0.12F, 0), 1, 1, false);
        });
        add("wisp:bless wisp:k_keeper", 84, s -> {
            s.core(16, 5);
            boolean gave = s.u > 0.3F;
            float give = s.in(0.16F, 0.3F), strike = s.in(0.6F, 0.64F);
            s.hero(50).arm(s.u < 0.6F ? mix(s.in(0.4F, 0.56F), 20, 155) : 65, -10).hold(() -> {
                s.sword(1, s.u < 0.6F ? 70 : 0, gave && s.u < 0.7F ? 0xFFFFFFFF : PALE);
                if (gave && s.u < 0.7F) s.glow(4, -3, 9, fade(0xFFFFFFFF, 0.7F));
            }).draw();
            s.wisp(34, 24 + s.wave(0.12F, 0), 1.1F, 1, gave);
            for (int i = 0; i < 5; i++) if (give > 0 && give < 1) s.spark(mix(clamp(give * 1.4F - i * 0.08F), 34, 50), mix(give, 24, G - 11), 1.8F, s.c);
            s.hearts(50, 9, 4, 1 + 3 * give, 0);
            s.slash(55, G - 11, 1, s.hit(0.6F, 0.14F), 0xFFFFFFFF);
            s.foe(75, G, -1, s.u < 0.55F ? s.t * 0.15F : 0, 0, s.hit(0.62F, 0.1F), strike * s.in(0.66F, 0.86F));
            s.glow(74, G - 12, 30, fade(0xFFFFFFFF, s.hit(0.62F, 0.14F)));
        });
        // ------------------------------------------------------------- the Grower's
        add("wisp:thorn wisp:prick", 64, s -> {
            float k = s.in(0.14F, 0.3F);
            s.hero(48).draw();
            thorns(s, 48, k);
            s.wisp(32, 22 + s.wave(0.12F, 0), 1.1F, 1, false);
            comes(s, 64, 0.5F, s.hit(0.52F, 0.2F), s.in(0.72F, 0.9F));
            s.burst(59, G - 12, 13, 10, s.in(0.52F, 0.78F), GREEN);
        });
        add("wisp:grow", 64, s -> {
            s.hero(44).draw();
            s.wisp(66, 24 + s.wave(0.12F, 0), 1.2F, 1, false);
            s.glow(66, G - 6, 34, fade(s.c, 0.35F));
            for (int i = 0; i < 8; i++) if (i != 2) s.plant(14 + i * 13, 0.15F + 0.85F * s.in(0.08F + Math.abs(i * 13 + 14 - 66) * 0.005F, 0.7F + Math.abs(i * 13 + 14 - 66) * 0.004F));
            for (int i = 0; i < 6; i++) {
                float f = (s.u * 2 + i / 6F) % 1;
                s.disc(66 + (i - 2.5F) * 9 * f, 28 + 18 * f, 0.9F * (1 - f), GOLD);
            }
        });
        add("wisp:k_binder", 90, s -> {
            s.hero(18).arm(80, -8).hold(() -> {
                s.line(0, 2, 1, -4, 0.8F, GREEN);
                s.disc(1, -5, 1.8F, 0xFFF2A0C0);
            }).draw();
            float a = s.in(0.05F, 0.2F), b = s.in(0.35F, 0.5F), h = s.in(0.72F, 0.9F);
            s.tree(104, clamp((s.u - 0.24F) * 5));
            for (int i = 0; i < 4; i++) if (s.u < 0.5F + i * 0.04F) s.plant(56 + i * 8, 1);
            if (s.u > 0.34F) s.log(92, G - 1.5F);
            if (s.u > 0.6F) s.sheaf(80, G - 3, 1);
            s.wisp(mix(h, mix(b, mix(a, 30, 94), 66), 32), 27 + s.wave(0.2F, 0), 1.2F, h > 0 ? -1 : 1, false);
            s.hearts(20, 14, 3, 1.4F + 1.6F * s.in(0.84F, 0.95F), 0);
        });
    }

    private SkillSchemes() {}
}
