package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.GluttonEntity;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Random;

/** A New Year sketch: the shadows dress a fir and find out what a garland does to them. The words are written in the cut (tools/fir_cut.py). */
final class FilmFir {
    private static final FilmSet HOME = FilmScenes.HOME;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final int BULBS = 170, TINSEL = 64;
    private static final int[][] LIGHTS = {{0, 3, 5}, {-4, 3, 2}, {5, 3, 2}, {0, 3, 9}, {-3, 6, 4}, {4, 6, 4}, {0, 8, 3}};
    private static final int LEVER_X = 2, LEVER_Z = 5;

    // ------------------------------------------------------------------ the set

    private static double wide(double y, double high) {
        return 0.2 + 2.6 * (1 - (y - 1) / (high - 0.8)) * high / 7;
    }

    private static boolean leaf(double x, int y, double z) {
        return y >= 1 && y <= 7 && Math.hypot(Math.floor(x), Math.floor(z)) <= wide(y, 7);
    }

    private static void fir(ServerLevel l, int x0, int z0, int high) {
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        HOME.set(l, x0, 0, z0, Blocks.SPRUCE_LOG.defaultBlockState());
        for (int y = 1; y <= high; y++) for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double d = Math.hypot(x, z);
            if (d > wide(y, high)) continue;
            HOME.set(l, x0 + x, y, z0 + z, leaves);
            if (d > wide(y + 1, high) || y == high) HOME.set(l, x0 + x, y + 1, z0 + z, Blocks.SNOW.defaultBlockState());
        }
    }

    private static void winter(ServerLevel l, int bright) {
        FilmScenes.green(l);
        if (HOME.need("winter")) {
            Random r = new Random(12);
            for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) {
                if (x * x + z * z > 900) continue;
                HOME.fill(l, x, 0, z, x, 3, z, AIR);
                HOME.set(l, x, -1, z, SNOW);
                boolean stage = Math.abs(x) < 6 && z > -5 && z < 14;
                if (!stage) HOME.set(l, x, 0, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + r.nextInt(3)));
            }
            for (int[] f : new int[][]{{-8, -6, 8}, {8, -7, 9}, {-5, -12, 10}, {4, -13, 8}, {-11, 2, 9}, {11, 1, 8}, {0, -18, 11}, {-5, 18, 9}, {6, 17, 8}, {1, 23, 11}, {-10, 14, 8}, {11, 13, 9}}) fir(l, f[0], f[1], f[2]);
            fir(l, 0, 0, 7);
            HOME.set(l, 0, 8, 0, AIR);
            HOME.set(l, LEVER_X, 0, LEVER_Z, Blocks.SPRUCE_LOG.defaultBlockState());
        }
        HOME.set(l, LEVER_X, 1, LEVER_Z, lever(bright > 10));
        for (int[] p : LIGHTS) FilmScenes.lamp(l, HOME, p[0], p[1], p[2], bright);
    }

    private static BlockState lever(boolean on) {
        return Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, on);
    }

    private static void night() {
        Film.day(18000);
        FilmScenes.light(HOME, 0, -20, 140, 3, false);
    }

    /** Never close to the camera: a flake there is as big as a head. */
    private static void snowfall(double z) {
        FilmScenes.puff(HOME, ParticleTypes.SNOWFLAKE, 3, 0.5, 6.5, z, 11, 0);
    }

    // ------------------------------------------------------------------ what hangs on it

    private static void put(Entity e, double x, double y, double z) {
        Vec3 p = HOME.at(x, y, z);
        e.setPos(p.x, p.y, p.z);
        e.setOldPosAndRot();
    }

    private static void gone(Entity e) {
        put(e, 0, -30, 0);
    }

    /** The spot on the needles at a height and an angle (0 looks to the front). */
    private static double[] on(double y, double angle, double out) {
        double sx = Math.sin(angle), sz = Math.cos(angle), r = 4;
        while (r > 0.3 && !leaf(0.5 + sx * r, (int) Math.floor(y), 0.5 + sz * r)) r -= 0.03;
        return new double[]{0.5 + sx * (r + out), y, 0.5 + sz * (r + out)};
    }

    /** A garland from the ground to the top, and big toys between its turns. */
    private static final class Dress {
        private static final String[] COLOURS = {"red_concrete", "yellow_concrete", "lime_concrete", "light_blue_concrete", "magenta_concrete", "orange_concrete"};
        final Entity[] off = new Entity[BULBS], lit = new Entity[BULBS];
        final double[][] spot = new double[BULBS][];

        Dress(boolean bright) {
            for (int i = 0; i < BULBS; i++) {
                double u = 1 - Math.sqrt(1 - 0.99 * i / BULBS);        // as many to a step below, where a turn is long, as near the top
                spot[i] = on(1.25 + 7 * u, 36 * u, 0.08);
                String what = "minecraft:" + COLOURS[i % COLOURS.length];
                off[i] = FilmActors.thing(what, 0.17, 4);
                lit[i] = FilmActors.thing(what, 0.23);
                put(off[i], spot[i][0], spot[i][1], spot[i][2]);
                gone(lit[i]);
            }
            double[][] toys = {{1.6, 0.35}, {1.7, -0.75}, {1.55, 1.3}, {2.6, -0.2}, {2.7, 0.85}, {3.6, 0.3}, {3.5, -0.8}, {4.6, -0.1}, {5.5, 0.6}, {4.5, 1.1}};
            String[] kinds = {"red_glazed_terracotta", "gold_block", "blue_concrete", "red_concrete", "diamond_block"};
            for (int i = 0; i < toys.length; i++) {
                double[] p = on(toys[i][0], toys[i][1], 0.16);
                put(FilmActors.thing("minecraft:" + kinds[i % kinds.length], 0.36, bright ? 13 : 5), p[0], p[1], p[2]);
            }
        }

        /** Lit up to this part of its length; then every third lamp winks. */
        void glow(double k, double t) {
            for (int i = 0; i < BULBS; i++) {
                boolean on = i < k * BULBS && (k < 1 || (i + (int) (t * 2.5)) % 3 != 0);
                put(on ? lit[i] : off[i], spot[i][0], spot[i][1], spot[i][2]);
                gone(on ? off[i] : lit[i]);
            }
        }
    }

    /** A string of tinsel: first in a bow on the fir, then on the head of the slowest one. */
    private static final class Tinsel {
        final Entity[] bits = new Entity[TINSEL];
        private final Random r = new Random(5);
        private final double[][] shake = new double[TINSEL][3];

        Tinsel(int bright) {
            for (int i = 0; i < TINSEL; i++) {
                bits[i] = FilmActors.thing(i % 4 == 3 ? "minecraft:red_concrete" : i % 2 == 0 ? "minecraft:gold_block" : "minecraft:yellow_concrete", 0.07 + 0.05 * r.nextDouble(), bright);
                bits[i].setYRot(r.nextFloat() * 360);
                bits[i].setXRot(r.nextFloat() * 90);
                for (int n = 0; n < 3; n++) shake[i][n] = (r.nextDouble() - 0.5) * 0.07;
            }
        }

        /** k = 0 on the fir, 1 on the head that is at (x, z) and looks along yaw. */
        void hang(double k, double x, double y, double z, double yaw) {
            double a = yaw * Mth.DEG_TO_RAD, fx = -Math.sin(a), fz = Math.cos(a);
            for (int i = 0; i < TINSEL; i++) {
                double u = i / (TINSEL - 1.0), v = Mth.clamp(k * 1.6 - u * 0.6, 0, 1);
                double[] from = on(3.0 - 0.75 * Math.sin(u * Math.PI), -0.9 + 1.8 * u, 0.2);
                double side, up, ahead;
                if (i < 44) {                    // a crooked wreath
                    double w = i / 44.0 * Math.PI * 2;
                    side = 0.35 * Math.sin(w);
                    ahead = 0.34 * Math.cos(w);
                    up = 0.02 + 0.3 * side;
                } else {                         // and its end hangs over one eye and the shoulder
                    double w = (i - 44) / 19.0;
                    side = 0.3 + 0.08 * Math.sin(w * 6);
                    ahead = 0.3 + 0.1 * w;
                    up = -0.05 - 0.75 * w;
                }
                double tx = x + fx * ahead + fz * side, tz = z + fz * ahead - fx * side, ty = y + up;
                put(bits[i], Mth.lerp(v, from[0], tx) + shake[i][0], Mth.lerp(v, from[1], ty) + 1.5 * Math.sin(v * Math.PI) + shake[i][1], Mth.lerp(v, from[2], tz) + shake[i][2]);
            }
        }

        /** On the head of the Glutton. */
        void hang(double k, Actor a, double yaw) {
            double r = yaw * Mth.DEG_TO_RAD;
            hang(k, a.x - Math.sin(r) * 0.36, 2.55, a.z + Math.cos(r) * 0.36, yaw);
        }
    }


    private static void smoke(Actor a, double high, double wide, int n) {
        FilmScenes.puff(HOME, ParticleTypes.SMOKE, n, a.x, high, a.z, wide, 0.07);
        if (n > 1) FilmScenes.puff(HOME, ParticleTypes.LARGE_SMOKE, n / 2, a.x, high, a.z, wide, 0.05);
        if (n > 2) FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, a.x, high, a.z, wide, 0.06);
    }

    private static void lunge(Actor weeper, boolean on) {
        FilmActors.flag(weeper, WeeperEntity.class, "LUNGING", on);
    }

    static void add(List<Film.Scene> s) {
        // 1. They dress it. Something is missing.
        s.add(new Film.Scene("fir1_dress", 5, new double[]{0, 0.6, 1.9, 14.4, 0.5, 3.6, 1, 60}, new double[]{5, 0.5, 1.7, 13.6, 0.5, 3.5, 1, 60}) {
            Actor w, k, g;
            Entity toy;
            double[] hand, right, left;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                winter(l, 8);
            }

            @Override
            void begin() {
                new Dress(false);
                new Tinsel(6).hang(0, 0, 0, 0, 0);
                w = FilmActors.mob(HOME, ModEntities.WEEPER.get(), -1.9, 0, 4.6, -125);
                k = FilmActors.mob(HOME, ModEntities.SKULKER.get(), 1.0, 0, 8.2, 180);
                g = FilmActors.mob(HOME, ModEntities.GLUTTON.get(), 2.9, 0, 3.5, 25);
                toy = FilmActors.thing("minecraft:red_concrete", 0.38, 9);
                hand = new double[]{-0.7, 1.2, 3.8};
                right = on(2.4, -0.35, 0.18);
                left = on(2.4, -0.7, 0.18);
            }

            @Override
            void tick(double t) {
                snowfall(1.5);
                if (FilmScenes.at(t, 0.05)) lunge(w, true);
                if (FilmScenes.at(t, 2.1)) lunge(w, false);
                w.face(-125, 0).look(-125 + 130 * FilmScenes.ease(t, 3.0, 3.3) * 0.5, 0);
                k.face(170, -12).look(170 + 45 * FilmScenes.ease(t, 3.1, 3.4), -12);
                // it has not seen anything: looks at the sky
                g.face(25, 0).look(25 - 50 * FilmScenes.ease(t, 3.3, 3.7) + 70 * FilmScenes.ease(t, 4.1, 4.5), -25 * FilmScenes.ease(t, 3.3, 3.7));
            }

            @Override
            void frame(double t) {
                night();
                if (toy == null) return;
                double a = FilmScenes.ease(t, 0.3, 0.8), b = FilmScenes.ease(t, 1.5, 1.9);
                double[] p = new double[3];
                for (int i = 0; i < 3; i++) p[i] = Mth.lerp(b, Mth.lerp(a, hand[i], right[i]), left[i]);
                put(toy, p[0], p[1], p[2] + 0.35 * Math.sin(b * Math.PI));
            }
        });

        // 2. The switch.
        s.add(new Film.Scene("fir2_switch", 3.4, new double[]{0, 1.3, 1.5, 12.8, 1.2, 2.4, 1, 58}, new double[]{0.9, 1.3, 1.5, 12.8, 1.1, 2.5, 1, 58}, new double[]{2.4, 0.7, 1.7, 14.2, 0.6, 4.1, 1, 60}, new double[]{3.4, 0.5, 1.7, 14.5, 0.5, 4.2, 1, 60}) {
            Actor k;
            Dress d;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                winter(l, 8);
            }

            @Override
            void begin() {
                mc().level.setBlock(HOME.block(LEVER_X, 1, LEVER_Z), lever(false), 3);
                lamps(8);
                d = new Dress(false);
                new Tinsel(11).hang(0, 0, 0, 0, 0);
                FilmActors.mob(HOME, ModEntities.WEEPER.get(), -1.5, 0, 4.9, -145);
                k = FilmActors.mob(HOME, ModEntities.SKULKER.get(), 2.2, 0, 7.5, 180);
                FilmActors.mob(HOME, ModEntities.GLUTTON.get(), 3.3, 0, 3.6, 130);
            }

            @Override
            void tick(double t) {
                snowfall(1);
                k.walk(t, 0, new double[]{0.2, 2.2, 7.5}, new double[]{0.7, 2.4, 6.9}).face(180, 0);
                if (FilmScenes.at(t, 0.75)) k.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 0.95)) mc().level.setBlock(HOME.block(LEVER_X, 1, LEVER_Z), lever(true), 3);
                if (FilmScenes.at(t, 1.1)) lamps(11);
                if (FilmScenes.at(t, 1.6)) lamps(12);
                if (FilmScenes.at(t, 2.2)) {
                    lamps(13);
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.3, 0.5, 6);
                    FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 60, 0.5, 4.5, 2.5, 5, 0.06);
                }
            }

            @Override
            void frame(double t) {
                night();
                if (d != null) d.glow(FilmScenes.ease(t, 1.0, 2.2), t);
            }
        });

        // 3. Seen from the fir: how beautiful. And what is it that smells?
        s.add(new Film.Scene("fir3_faces", 4.6, new double[]{0, 0.3, 1.7, 3.7, 0.3, 1.75, 10, 74}, new double[]{2.9, 0.3, 1.65, 3.9, 0.3, 1.75, 10, 72}, new double[]{4.6, 0.6, 1.7, 4.2, 1.2, 1.9, 10, 66}) {
            Actor w, k, g;
            Tinsel tinsel;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                winter(l, 13);
            }

            @Override
            void begin() {
                tinsel = new Tinsel(15);
                tinsel.hang(0, 0, 0, 0, 0);
                w = FilmActors.mob(HOME, ModEntities.WEEPER.get(), -1.25, 0, 9.3, 180);
                k = FilmActors.mob(HOME, ModEntities.SKULKER.get(), 0.1, 0, 8.3, 180);
                g = FilmActors.mob(HOME, ModEntities.GLUTTON.get(), 1.7, 0, 9.6, 180);
            }

            @Override
            void tick(double t) {
                snowfall(15);
                int n = t < 0.5 ? 0 : t < 1.6 ? 1 : t < 2.5 ? 3 : 5;
                if (n > 0) {
                    smoke(w, 2.6, 0.6, n);
                    smoke(k, 1.3, 0.8, n);
                    smoke(g, 2.6, 1.3, n);
                }
                if (t < 2.95) {
                    double at = FilmScenes.ease(t, 2.2, 2.45);
                    w.face(180, 0).look(180 + 55 * -at, -20 * (1 - at));
                    k.face(180, 0).look(180 + 50 * at, -20 * (1 - at));
                    g.face(180, 0).look(180 + 45 * at, -20 * (1 - at) + 15 * at);
                } else {
                    w.walk(t, 0, new double[]{2.95, -1.25, 9.3}, new double[]{4.4, -8.5, 13});
                    k.walk(t, 0, new double[]{3.0, 0.1, 8.3}, new double[]{3.5, -0.6, 11.5}, new double[]{4.6, 5.5, 19});
                    g.face(180, 0).look(180 + 45 * (1 - FilmScenes.ease(t, 3.1, 3.4)) - 40 * FilmScenes.ease(t, 3.4, 3.6) + 40 * FilmScenes.ease(t, 3.75, 3.9), 0);
                }
                if (FilmScenes.at(t, 2.9)) {
                    lunge(w, true);
                    for (Actor a : new Actor[]{w, k}) FilmScenes.puff(HOME, ParticleTypes.POOF, 14, a.x, 0.2, a.z, 0.9, 0.03);
                }
            }

            @Override
            void frame(double t) {
                night();
                if (tinsel != null) tinsel.hang(FilmScenes.ease(t, 3.35, 4.0), g, 180);
            }
        });

        // 4. The one who is too slow to run.
        s.add(new Film.Scene("fir4_left", 7.4, new double[]{0, 0.5, 1.7, 12.6, 0.5, 2.6, 5, 56}, new double[]{2.2, 0.5, 1.7, 11.4, 0.5, 2.1, 5, 54}, new double[]{4.0, 0.5, 1.7, 11.0, 0.5, 2.0, 5, 54}, new double[]{5.4, 0.5, 1.9, 13.6, 0.5, 4.3, 3, 62}, new double[]{7.4, 0.5, 1.9, 14.2, 0.5, 4.5, 3, 62}) {
            Actor g;
            Dress d;
            Tinsel tinsel;
            Entity star;
            double side;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                winter(l, 13);
            }

            @Override
            void begin() {
                d = new Dress(true);
                tinsel = new Tinsel(15);
                g = FilmActors.mob(HOME, ModEntities.GLUTTON.get(), 0.5, 0, 6.2, 0);
                star = FilmActors.thing("minecraft:nether_star", 0.8);
                gone(star);
            }

            @Override
            void tick(double t) {
                snowfall(0.5);
                if ((int) (t * 20) % 3 == 0) smoke(g, 2.6, 1.4, 1);
                side = -40 * FilmScenes.ease(t, 0.5, 0.8) + 80 * FilmScenes.ease(t, 1.2, 1.6) - 40 * FilmScenes.ease(t, 2.0, 2.3);
                g.face(0, 0).look(side, 28 * FilmScenes.ease(t, 2.7, 3.0) * (1 - FilmScenes.ease(t, 3.7, 4.0)));
                if (FilmScenes.at(t, 2.4)) FilmActors.flag(g, GluttonEntity.class, "PHASE", (byte) 2);
                if (FilmScenes.at(t, 2.6)) FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 30, g.x, 1.3, g.z + 0.8, 1.2, 0.08);
            }

            @Override
            void frame(double t) {
                night();
                if (d == null) return;
                d.glow(1, t);
                tinsel.hang(1, g, side * 0.55);
                double out = FilmScenes.ease(t, 2.5, 2.9);
                if (out > 0) {
                    put(star, g.x, 1.3 + 0.04 * Math.sin(t * 5), g.z + 0.3 + 0.55 * out);
                    star.setYRot((float) (18 * Math.sin(t * 3)));
                    star.setOldPosAndRot();
                }
            }
        });
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void lamps(int bright) {
        for (int[] p : LIGHTS) mc().level.setBlock(HOME.block(p[0], p[1], p[2]), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright), 3);
    }

    private FilmFir() {}
}
