package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.ShardArmorItem;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The second teaser for a phone: a walk in the Darkness seen with one's own eyes, and between its steps what the pack has. */
final class FilmTales {
    private static final FilmSet HOME = FilmScenes.HOME;
    /** The circle stands to the west, its Wall crosses the x axis here. Beyond it, to the east, are the dead wood and the rising moon. */
    private static final int CIRCLE = -45, WALL = -23;
    private static final double MOONRISE = 14800;

    private static void night() {
        Film.day(MOONRISE);
        FilmScenes.light(HOME, CIRCLE, 0, WALL - CIRCLE, 3, false);
    }

    /** Bare trunks and grey soil; not in one job with the machines, the house or the village, which stand on the same land. */
    private static void dead(ServerLevel l) {
        FilmScenes.bleak(l);
        if (!HOME.need("dead wood")) return;
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState(), side = Blocks.DARK_OAK_WOOD.defaultBlockState();
        int[][] trunks = {{-15, -4}, {-7, -5}, {-4, 4}, {0, -4}, {3, 5}, {6, -6}, {8, 4}, {11, -5}, {13, 6}, {17, -3}, {18, 5}, {21, -7}, {-9, 9}, {-2, -10}, {5, 10}, {12, -11}, {22, 2}, {16, 11}, {-18, -9}, {-11, -12}, {1, 13}};
        for (int[] t : trunks) {
            int h = 8 + Math.floorMod(t[0] * 5 + t[1] * 3, 6);
            for (int y = 0; y < h; y++) HOME.set(l, t[0], y, t[1], log);
            for (int b = 0; b < 4; b++) {
                int y = 4 + b, dx = b == 0 ? 1 : b == 2 ? -1 : 0, dz = b == 1 ? 1 : b == 3 ? -1 : 0;
                if (y >= h) break;
                for (int k = 1; k <= 2; k++) HOME.set(l, t[0] + dx * k, y + k - 1, t[1] + dz * k, side);
            }
        }
        HOME.set(l, CIRCLE, 0, 0, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, 3));
        for (int x = -16; x <= 16; x += 8) FilmScenes.lamp(l, HOME, x, 4, x % 16 == 0 ? 2 : -2, 7);
        FilmScenes.lamp(l, HOME, 13, 4, 1, 11);
    }

    /** A take in the dead wood, seen by the one who walks there with a lantern. */
    private abstract static class Walk extends Film.Scene {
        private Entity lantern;

        Walk(String name, double length, double steps, double jolt, double[]... camera) {
            super(name, length, camera);
            at = HOME;
            this.steps = steps;
            this.jolt = jolt;
        }

        @Override
        void build(ServerLevel l) {
            dead(l);
        }

        @Override
        void begin() {
            lantern = FilmActors.thing("fadedworld:light_lantern", 0.36);
        }

        @Override
        void frame(double t) {
            night();
        }

        /** Low on the right, swinging a little behind the steps. */
        @Override
        void carried(Vec3 eye, float yaw, float pitch, double t) {
            Vec3 on = Vec3.directionFromRotation(pitch * 0.7F, yaw), right = Vec3.directionFromRotation(0, yaw + 90);
            double a = t * Math.max(steps, 0.4) * Math.PI;
            Vec3 p = eye.add(on.scale(0.95)).add(right.scale(0.22 + 0.4 * jolt * Math.sin(a - 0.5))).add(0, -0.37 + 0.3 * jolt * Math.cos(2 * a), 0);
            lantern.setPos(p);
            lantern.xo = lantern.xOld = p.x;
            lantern.yo = lantern.yOld = p.y;
            lantern.zo = lantern.zOld = p.z;
            lantern.setYRot(yaw + 180 + (float) (jolt * 90 * Math.sin(a - 0.8)));
            lantern.yRotO = lantern.getYRot();
        }
    }

    private static void struck(Actor a) {
        FilmScenes.hit(a.body);
        FilmScenes.puff(HOME, ModParticles.DARK_WISP.get(), 14, a.x, 1.6, a.z, 1, 0.06);
        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 14, a.x, 1.6, a.z, 1, 0.12);
        FilmScenes.puff(HOME, ParticleTypes.CRIT, 8, a.x, 1.7, a.z, 0.8, 0.2);
    }

    static void add(List<Film.Scene> s) {
        // She sits with her back to us, under the moon. Then she is silent.
        s.add(new Walk("u01_cry", 6.4, 1.7, 0.035, new double[]{0, -1, 1.65, 0.6, 14, 4.2, 0.4, 70}, new double[]{3.2, 7.0, 1.65, 0.5, 14, 3.4, 0.4, 66}, new double[]{4.2, 7.7, 1.65, 0.5, 13, 2.6, 0.4, 60}, new double[]{6.4, 7.8, 1.6, 0.5, 13, 2.2, 0.4, 46}) {
            Actor w;

            @Override
            void begin() {
                super.begin();
                w = FilmActors.mob(HOME, ModEntities.WEEPER.get(), 13, 0, 0.4, -100);
            }

            @Override
            void frame(double t) {
                super.frame(t);
                steps = t < 3.6 ? 1.7 : 0;
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 4.4)) w.look(-30, 6);
                if (FilmScenes.at(t, 5.2)) w.look(30, 0);
                if (FilmScenes.at(t, 5.8)) w.face(90, 0);
            }
        });
        // The same place. Nobody is there.
        s.add(new Walk("u09_gone", 5, 0, 0.01, new double[]{0, 7.8, 1.6, 0.5, 13, 3.0, 0.4, 62}, new double[]{5, 7.6, 1.65, 0.5, 13, 3.6, 0.4, 68}) { });

        // Over the edge.
        s.add(new Walk("u05_over", 3.6, 1.9, 0.05, new double[]{0, -28.5, 1.65, 0.3, -10, 3.0, 0, 74}, new double[]{3.6, -13.0, 1.65, 0.3, 4, 3.6, 0, 74}) { });

        // What lives over the wood.
        s.add(new Film.Scene("u06_moth", 3.4, new double[]{0, -3, 1.5, 0.4, 12, 7.6, 0.2, 74}, new double[]{3.4, -2.2, 1.5, 0.4, 12, 6.8, 0.2, 70}) {
            Actor m;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                dead(l);
            }

            @Override
            void begin() {
                m = FilmActors.mob(HOME, ModEntities.MOTHER_MOTH.get(), 15, 8, -5, 90);
            }

            @Override
            void tick(double t) {
                double k = FilmScenes.ease(t, 0, 2.4);
                m.to(13 - 8 * k, 6.6 + 0.3 * Math.sin(t * 4) - 2.4 * FilmScenes.ease(t, 2.0, 3.4), -4 + 4.3 * k).face(90, 6);
            }

            @Override
            void frame(double t) {
                night();
            }
        });

        // Light and Darkness against those who came.
        s.add(new Film.Scene("u07_gear", 3.4, new double[]{0, -12.0, 1.0, 6.4, -11.9, 1.6, 0, 66}, new double[]{3.4, -11.4, 1.15, 5.7, -11.7, 1.6, 0, 66}) {
            Actor a, b, w, v;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                dead(l);
                FilmScenes.lamp(l, HOME, -12, 4, 3, 11);
            }

            @Override
            void begin() {
                a = FilmActors.keeper(HOME, 1, -16.5, 0, 0.4, -90);
                b = FilmActors.keeper(HOME, 3, -13.6, 0, -4.5, -90);
                FilmTall.dress(a, ShardArmorItem.Side.DAWN, ModItems.DAWN_GLAIVE.get());
                FilmTall.dress(b, ShardArmorItem.Side.DUSK, ModItems.DARK_BLADE.get());
                w = FilmActors.mob(HOME, ModEntities.WEEPER.get(), -5.5, 0, 0.2, 90);
                v = FilmActors.mob(HOME, ModEntities.WHISPERER.get(), -6, 0, -2.4, 90);
            }

            @Override
            void tick(double t) {
                a.walk(t, 0, new double[]{0, -16.5, 0.4}, new double[]{0.8, -12.7, 0.3}).face(-90, 0);
                b.walk(t, 0, new double[]{0.7, -13.6, -4.5}, new double[]{1.5, -11.9, -2.0}).face(-90, 0);
                double back = 1.6 * FilmScenes.ease(t, 0.95, 1.2) + 1.2 * FilmScenes.ease(t, 2.25, 2.5);
                w.to(-5.5 - 5.3 * FilmScenes.ease(t, 0, 0.9) + back - 1.6 * FilmScenes.ease(t, 1.5, 2.1), 0, 0.2).face(90, 0);
                v.to(-6 - 4.2 * FilmScenes.ease(t, 0.6, 1.6) + 1.4 * FilmScenes.ease(t, 1.85, 2.1), 0, -2.0).face(90, 0);
                if (FilmScenes.at(t, 0.8) || FilmScenes.at(t, 2.1)) a.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 1.7) || FilmScenes.at(t, 2.6)) b.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 0.95) || FilmScenes.at(t, 2.25)) struck(w);
                if (FilmScenes.at(t, 1.85)) struck(v);
            }

            @Override
            void frame(double t) {
                night();
            }
        });

        // Home, seen from the outside.
        s.add(new Film.Scene("u08_back", 4, new double[]{0, -5.2, 1.0, 0.7, -20, 3.4, 0, 66}, new double[]{4, -7.2, 1.2, 0.5, -20, 3.2, 0, 64}) {
            Actor a, b;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                dead(l);
            }

            @Override
            void begin() {
                a = FilmActors.keeper(HOME, 1, -9, 0, -0.5, 90);
                b = FilmActors.keeper(HOME, 3, -8.4, 0, 0.9, 90);
                FilmScenes.hold(a, ModItems.LIGHT_LANTERN.get());
                FilmScenes.hold(b, ModItems.LIGHT_LANTERN.get());
            }

            @Override
            void tick(double t) {
                a.walk(t, 0, new double[]{0, -9, -0.5}, new double[]{4, -14.4, -0.4}).face(90, 0);
                b.walk(t, 0, new double[]{0, -8.4, 0.9}, new double[]{4, -14.0, 0.8}).face(90, 0);
                if (FilmScenes.at(t, 1.6)) b.look(40, 0);
                if (FilmScenes.at(t, 2.6)) b.look(90, 0);
            }

            @Override
            void frame(double t) {
                night();
            }
        });

        // The Darkness comes: it takes the lanterns along the path one by one.
        s.add(new Film.Scene("u02_comes", 6, new double[]{0, 0.5, 1.7, -2.5, 0.5, 3.0, -20, 72}, new double[]{4.4, 0.5, 1.65, -2.0, 0.5, 3.2, -20, 70}, new double[]{6, 0.5, 1.6, 0.5, 0.5, 3.4, -20, 72}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                FilmScenes.core(l, 3);
                HOME.mow(l, -10, -34, 10, -1);
                for (int i = 0; i < 5; i++) {
                    int x = i % 2 == 0 ? -1 : 2, z = -9 - i * 5;
                    HOME.fill(l, x, 0, z, x, 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                    HOME.set(l, x, 2, z, Blocks.LANTERN.defaultBlockState());
                }
                HOME.fill(l, 0, -1, -34, 1, -1, 0, Blocks.DIRT_PATH.defaultBlockState());
            }

            @Override
            void frame(double t) {
                Film.day(12300 + 130 * t);
                FilmScenes.light(HOME, 0, 0, 36 - 27 * FilmScenes.ease(t, -1.5, 6.4), 3, false);
            }
        });

        // Feed it, and it grows: one take for every size, the camera goes round and back.
        for (int i = 0; i < 4; i++) {
            int size = i + 1;
            double a = 0.75 - 0.42 * i, far = 3.9 + 1.7 * i, high = 1.0 + 0.7 * i;
            double[] from = {0, 0.5 + far * Math.sin(a), 1.0, 0.5 + far * Math.cos(a), 0.5, high, 0.5, 60}, to = {1.6, 0.5 + far * 1.08 * Math.sin(a - 0.2), 1.05, 0.5 + far * 1.08 * Math.cos(a - 0.2), 0.5, high, 0.5, 60};
            s.add(new Film.Scene("u03" + "abcd".charAt(i) + "_core", 1.6, from, to) {
                { at = HOME; }

                @Override
                void build(ServerLevel l) {
                    FilmScenes.green(l);
                    FilmScenes.core(l, size);
                    HOME.mow(l, -9, -9, 9, 14);
                }

                @Override
                void begin() {
                    FilmScenes.coreNow(size);
                    Actor k = FilmActors.keeper(HOME, 1, -1.3 - 0.4 * size, 0, 1.6, 240);
                    k.face(240, 4);
                    FilmScenes.hold(k, Items.COAL);
                }

                @Override
                void tick(double t) {
                    if (FilmScenes.at(t, 0)) FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.3, 0.5, 8 + 6 * size);
                    if (FilmScenes.at(t, 0.7)) FilmActors.ALL.get(0).body.swing(InteractionHand.MAIN_HAND);
                    FilmScenes.embers(1 + size, 1 + size);
                }

                @Override
                void frame(double t) {
                    Film.day(18000);
                    FilmScenes.light(HOME, 0, 0, 14 * size, size, false);
                }
            });
        }

        s.add(new FilmTall.Again(s, "b3_drill", "u04a_drill", 2.6, new double[]{0, -24.8, 0.7, 1.4, -27.5, 1.7, -2.5, 62}, new double[]{2.6, -28.2, 1.2, 1.7, -27.5, 1.7, -2.5, 60}));
        s.add(new FilmTall.Again(s, "b5_star", "u04b_star", 2.6, new double[]{0, -15.4, 0.6, 1.0, -17.5, 2.0, -2.5, 66}, new double[]{2.6, -18.2, 0.9, 1.4, -17.5, 2.0, -2.5, 64}));

        // The neighbours, all at once.
        s.add(new Film.Scene("u04c_folk", 3, new double[]{0, 0.9, 0.75, 13.6, 0.5, 0.95, 10, 58}, new double[]{3, 0.3, 0.7, 13.0, 0.5, 0.95, 10, 56}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                FilmScenes.core(l, 4);
                HOME.fill(l, -3, 0, 8, 4, 0, 14, Blocks.AIR.defaultBlockState());
                FilmScenes.lamp(l, HOME, 1, 3, 12, 11);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                double[][] who = {{1, -0.55, 10.2, 10}, {3, 0.5, 10.7, 0}, {5, 1.5, 10.1, -12}, {6, 0.0, 9.1, 6}, {7, 1.1, 9.0, -6}};
                for (double[] w : who) FilmActors.folk(HOME, (int) w[0], w[1], 0, w[2], w[3], Warmling.CALM);
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < FilmActors.ALL.size(); i++) if (FilmScenes.at(t, 0.5 + 0.2 * i)) FilmActors.ALL.get(i).folk().setMood(Warmling.JOY, 100000);
                FilmScenes.embers(1, 6);
            }

            @Override
            void frame(double t) {
                Film.day(13200);
                FilmScenes.light(HOME, 0, 0, 120, 4, false);
            }
        });
    }

    private FilmTales() {}
}
