package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.client.model.PackRenderer;
import com.snowikss.fadedworld.client.model.PathGarbRenderer;
import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.GarbPacket;
import com.snowikss.fadedworld.network.PackPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The third teaser for a phone: a lantern goes out far from home, and then others come with their lights. */
final class FilmLights {
    private static final FilmSet HOME = FilmScenes.HOME;
    /** Who is lost, and one skin for every class in the order of Rays.Branch. */
    private static final int LOST = 1;
    private static final int[] SKINS = {3, 5, 6, 8};

    /** The dead wood without the lamps of the film: beyond the Wall only what is carried gives light. */
    private static void murk(ServerLevel l) {
        FilmTales.dead(l);
        BlockPos o = HOME.block(0, 0, 0);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-24, 0, -8), o.offset(26, 6, 8))) if (l.getBlockState(p).is(Blocks.LIGHT)) l.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3);
    }

    /** A Keeper of a class in its clothes, with its small flame. */
    private static final class Friend {
        final Actor body, flame;
        private final int path;

        Friend(int path, double x, double z, double yaw) {
            this.path = path;
            body = FilmActors.keeper(HOME, SKINS[path], x, 0, z, yaw);
            PathGarbRenderer.onPacket(new GarbPacket(false, Map.of(body.body.getUUID(), path | 12)));
            FilmScenes.hold(body, weapon());
            flame = FilmActors.mob(HOME, ModEntities.EMBER_WISP.get(), x, 1.7, z, yaw);
            EmberWisp w = (EmberWisp) flame.body;
            w.setWispLevel(4);
            w.setHue(path + 1);
            w.setGlow(3);
        }

        Item weapon() {
            return switch (path) {
                case 0 -> ModItems.DAWN_GLAIVE.get();
                case 1 -> ModItems.DARK_BLADE.get();
                case 2 -> ModItems.CORE_BOW.get();
                default -> ModItems.LIGHT_LANTERN.get();
            };
        }

        /** The flame hangs beside the head, a little ahead. */
        void follow(double t, double dx, double dz) {
            flame.to(body.x + dx, 1.75 + 0.12 * Math.sin(t * 2.4 + path * 1.7), body.z + dz);
        }
    }

    private static Actor lost(double x, double z, double yaw) {
        Actor k = FilmActors.keeper(HOME, LOST, x, 0, z, yaw);
        PackRenderer.onPacket(new PackPacket(false, Map.of(k.body.getUUID(), 9)));
        return k;
    }

    private static Actor shadow(int kind, double x, double z, double yaw) {
        EntityType<? extends Mob> type = switch (kind) {
            case 1 -> ModEntities.WHISPERER.get();
            case 2 -> ModEntities.SKULKER.get();
            case 3 -> ModEntities.SOOTER.get();
            default -> ModEntities.WEEPER.get();
        };
        return FilmActors.mob(HOME, type, x, 0, z, yaw);
    }

    /** kind, x, z, the second in which it is there */
    private static final double[][] AROUND = {
            {0, 13.7, 0.7, 6.3}, {1, 14.6, -1.7, 7.2}, {0, 15.4, 2.3, 7.2}, {2, 13.2, -2.6, 7.7}, {3, 16.6, 0.2, 7.7}, {0, 12.6, 2.9, 7.7},
            {1, 17.4, 3.4, 8.1}, {0, 17.0, -3.0, 8.1}, {2, 11.0, 2.4, 8.1}, {0, 18.6, 1.4, 8.1}, {1, 10.6, -2.5, 8.1}, {3, 18.8, -1.2, 8.1}};

    static void add(List<Film.Scene> s) {
        // 1. Far from home the lantern goes out, and it is seen who was near all the time.
        s.add(new Film.Scene("v1_out", 9.4, new double[]{0, 9.7, 1.55, 0.5, 12, 1.45, 0, 50}, new double[]{4.2, 7.4, 1.8, 0.7, 12, 1.35, 0, 54}, new double[]{9.4, 5.8, 2.0, 0.8, 12.6, 1.4, 0, 56}) {
            Actor k;
            final List<Actor> dark = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                murk(l);
            }

            @Override
            void begin() {
                k = lost(12, 0, 90);
                FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                dark.clear();
                for (double[] a : AROUND) dark.add(shadow((int) a[0], a[1] + 60, a[2], 90));
                Film.sight(0.15F);
            }

            @Override
            void tick(double t) {
                Film.sight((float) (0.15 + 0.85 * FilmScenes.ease(t, 4.8, 7.5)));
                k.look(90 + 38 * Math.sin(t * 1.1) * (1 - FilmScenes.ease(t, 5.6, 6.2)), t < 4.6 ? 4 : 0);
                boolean lit = t < 3.0 || t > 3.25 && t < 3.7 || t > 3.95 && t < 4.4;
                FilmScenes.hold(k, lit ? ModItems.LIGHT_LANTERN.get() : Items.AIR);
                for (int i = 0; i < AROUND.length; i++) {
                    double[] a = AROUND[i];
                    if (t >= a[3]) dark.get(i).to(a[1], 0, a[2]).face(Mth.atan2(-a[2], 12 - a[1]) * Mth.RAD_TO_DEG - 90, 0);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 2. Lights, one after another, down a way that the shadows leave free.
        s.add(new Film.Scene("v2_lights", 6, new double[]{0, 8.4, 2.3, 0.9, 26, 1.5, -0.2, 58}, new double[]{6, 9.2, 2.2, 0.8, 26, 1.5, -0.1, 52}) {
            final List<Friend> friends = new ArrayList<>();
            final List<Actor> dark = new ArrayList<>();
            final double[] when = {0.9, 2.2, 2.9, 3.4}, side = {0.4, 1.6, -0.75, 2.7};
            final double[][] by = {{0, 14.8, 2.0}, {1, 16.4, 2.9}, {0, 18.6, 3.3}, {1, 17.0, -2.0}, {0, 19.2, -2.7}, {2, 15.6, -2.6}};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                murk(l);
            }

            @Override
            void begin() {
                friends.clear();
                dark.clear();
                lost(12, 0, -90);
                for (double[] a : by) dark.add(shadow((int) a[0], a[1], a[2], 90));
                for (int i = 0; i < 4; i++) friends.add(new Friend(i, 90, side[i], 90));
                Film.sight(0.15F);
            }

            @Override
            void tick(double t) {
                Film.sight(0.6F);
                for (int i = 0; i < 4; i++) {
                    if (t < when[i]) continue;
                    Friend f = friends.get(i);
                    f.body.to(21.5 - 1.1 * (t - when[i]), 0, side[i]).face(90, 0);
                    f.follow(t, -0.5, 0.55);
                    ((EmberWisp) f.flame.body).setGlow(6);
                }
                for (int i = 0; i < dark.size(); i++) {
                    double[] a = by[i];
                    double from = 1.5 + 0.35 * i;
                    if (FilmScenes.at(t, from)) dark.get(i).look(-90, 0);
                    if (t > from + 0.9) dark.get(i).to(a[1], 0, a[2] + Math.signum(a[2]) * 2.2 * FilmScenes.ease(t, from + 0.9, from + 2.6)).face(-90, 0);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 3. Who they are: only a glimpse of each.
        for (int i = 0; i < 4; i++) {
            int path = i;
            double z = i % 2 == 0 ? 0.35 : -0.35;
            s.add(new Film.Scene("v3" + "abcd".charAt(i) + "_friend", 1.9, new double[]{0, 0.9, 0.75, -z, 4.4, 1.35, 0, 54}, new double[]{1.9, 0.7, 0.8, -z * 1.3, 3.8, 1.4, 0, 52}) {
                Friend f;

                { at = HOME; }

                @Override
                void build(ServerLevel l) {
                    murk(l);
                }

                @Override
                void begin() {
                    f = new Friend(path, 5.2, 0, 90);
                }

                @Override
                void tick(double t) {
                    Film.sight(0.2F);
                    f.body.to(5.2 - 1.05 * t, 0, 0).face(90, 0);
                    f.follow(t, -0.45, z > 0 ? 0.62 : -0.62);
                    if (path == 0 && FilmScenes.at(t, 0.9)) f.body.body.swing(InteractionHand.MAIN_HAND);
                }

                @Override
                void frame(double t) {
                    FilmTales.night();
                }
            });
        }

        // 4. Together the light is wider than all the dark around.
        s.add(new Film.Scene("v4_circle", 5, new double[]{0, 7.6, 2.4, 0.4, 12, 1.0, 0, 62}, new double[]{1.4, 6.8, 5.2, 0.4, 12, 0.6, 0, 62}, new double[]{5, 5.6, 14.5, 0.4, 12.2, 0, 0, 62}) {
            final List<Friend> friends = new ArrayList<>();
            final List<Actor> dark = new ArrayList<>();
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                murk(l);
            }

            @Override
            void begin() {
                friends.clear();
                dark.clear();
                k = lost(12, 0, 90);
                for (int i = 0; i < 4; i++) {
                    double a = Math.PI / 4 + i * Math.PI / 2, x = 12 + 1.7 * Math.cos(a), z = 1.7 * Math.sin(a);
                    friends.add(new Friend(i, x, z, a * Mth.RAD_TO_DEG - 90));
                }
                for (int i = 0; i < 14; i++) {
                    double a = i * Math.PI / 7 + 0.2;
                    dark.add(shadow(i % 4, 12 + 5.4 * Math.cos(a), 5.4 * Math.sin(a), a * Mth.RAD_TO_DEG + 90));
                }
            }

            @Override
            void tick(double t) {
                Film.sight(0.2F);
                for (Friend f : friends) f.follow(t, 0.35 * (f.body.x - 12), 0.35 * f.body.z);
                if (FilmScenes.at(t, 1.5)) {
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 12, 0.3, 0, 16);
                    FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                    for (Friend f : friends) f.body.body.setItemInHand(InteractionHand.OFF_HAND, ModItems.LIGHT_LANTERN.get().getDefaultInstance());
                }
                for (int i = 0; i < dark.size(); i++) {
                    Actor d = dark.get(i);
                    double a = i * Math.PI / 7 + 0.2, r = 5.4 - 0.5 * FilmScenes.ease(t, 0, 1.4) + 2.6 * FilmScenes.ease(t, 1.55, 2.5);
                    d.to(12 + r * Math.cos(a), 0, r * Math.sin(a));
                    if (FilmScenes.at(t, 2.0 + 0.09 * (i * 5 % 14))) {
                        FilmScenes.puff(HOME, ParticleTypes.ASH, 30, d.x, 1.4, d.z, 1.4, 0.05);
                        FilmScenes.puff(HOME, ModParticles.DARK_WISP.get(), 20, d.x, 1.4, d.z, 1.3, 0.08);
                        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 14, d.x, 1.2, d.z, 1.3, 0.1);
                        Minecraft.getInstance().level.removeEntity(d.body.getId(), Entity.RemovalReason.DISCARDED);
                    }
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 5. Home.
        s.add(new Film.Scene("v5_home", 4, new double[]{0, -3.4, 0.9, 0.3, -20, 3.6, 0, 70}, new double[]{4, -5.6, 1.3, 0.2, -20, 3.4, 0, 66}) {
            final List<Friend> friends = new ArrayList<>();
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                murk(l);
            }

            @Override
            void begin() {
                friends.clear();
                k = lost(-8.0, 0, 90);
                double[][] by = {{-8.7, -1.15}, {-9.4, 2.0}, {-8.6, 1.05}, {-9.5, -2.1}};
                for (int i = 0; i < 4; i++) friends.add(new Friend(i, by[i][0], by[i][1], 90));
            }

            @Override
            void tick(double t) {
                Film.sight(0.6F);
                k.to(-8.0 - 1.35 * t, 0, 0).face(90, 0);
                double[] from = {-8.7, -9.4, -8.6, -9.5};
                for (int i = 0; i < 4; i++) {
                    Friend f = friends.get(i);
                    f.body.to(from[i] - 1.35 * t, 0, f.body.z).face(90, 0);
                    f.follow(t, 0.1, f.body.z > 0 ? 0.55 : -0.55);
                }
                if (FilmScenes.at(t, 1.2)) friends.get(0).body.look(35, 0);
                if (FilmScenes.at(t, 1.5)) k.look(150, 0);
                if (FilmScenes.at(t, 2.7)) k.look(90, 0);
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 6. The morning they bring. Not in one job with the others: it has land of its own.
        s.add(new Film.Scene("v6_morning", 8, new double[]{0, 0.5, 1.0, 13.2, 0.5, 3.0, 0.5, 66}, new double[]{2.0, 0.5, 1.2, 14.0, 0.5, 3.4, 0.5, 68}, new double[]{4.6, 0.5, 3.4, 17.6, 0.5, 5.0, 0.5, 72}, new double[]{8, 0.5, 5.2, 19.6, 0.5, 9.4, 0.5, 72}) {
            final List<Friend> friends = new ArrayList<>();
            final List<Map.Entry<BlockPos, BlockState>> left = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.bleak(l);
                FilmScenes.core(l, 3);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(3);
                friends.clear();
                lost(0.5, 8.3, 180).lookAt(0.5, 4, 0.5);
                double[] x = {-0.85, 1.85, -2.2, 3.2}, z = {8.7, 8.7, 9.3, 9.3};
                for (int i = 0; i < 4; i++) {
                    Friend f = new Friend(i, x[i], z[i], 180);
                    f.body.lookAt(0.5, 4, 0.5);
                    friends.add(f);
                }
                left.clear();
                left.addAll(FilmScenes.GREEN.entrySet());
            }

            @Override
            void tick(double t) {
                for (Friend f : friends) f.follow(t, f.body.x > 0.5 ? 0.5 : -0.5, 0);
                if (FilmScenes.at(t, 1.0)) {
                    FilmScenes.coreNow(4);
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 80);
                }
                double r = t < 1 ? 0 : 60 * FilmScenes.ease(t, 0.9, 4.2);
                Vec3 c = HOME.at(0.5, 0, 0.5);
                left.removeIf(e -> {
                    BlockPos p = e.getKey();
                    if (Math.hypot(p.getX() + 0.5 - c.x, p.getZ() + 0.5 - c.z) > r) return false;
                    Minecraft.getInstance().level.setBlock(p, e.getValue(), 2 | 16);
                    return true;
                });
                FilmScenes.embers(t < 1 ? 6 : 3, 7);
            }

            @Override
            void frame(double t) {
                Film.day(22000 + 2900 * FilmScenes.ease(t, 1.0, 7.0));
                FilmScenes.light(HOME, 0, 0, 24 + 220 * FilmScenes.ease(t, 1.0, 4.0), t < 1 ? 3 : 4, t < 1);
            }
        });
    }

    private FilmLights() {}
}
