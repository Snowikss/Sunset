package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The film for Shorts that tells a stranger what the pack is: a sun that eats sticks, and everything that comes of it. Bright and quick. */
final class FilmFeed {
    private static final FilmSet HOME = FilmScenes.HOME;
    private static final int HERO = 1;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void lit(double radius) {
        FilmScenes.light(HOME, 0, 0, radius, 4, false);
    }

    private static void move(Entity e, double x, double y, double z) {
        Vec3 p = HOME.at(x, y, z);
        e.setPos(p.x, p.y, p.z);
    }

    /** Things that fly in a bow and are gone when they arrive. */
    private static final class Throw {
        final Entity thing;
        final double from, length;
        final double[] a, b;

        Throw(String item, double scale, double from, double length, double[] a, double[] b) {
            thing = FilmActors.thing(item, scale);
            this.from = from;
            this.length = length;
            this.a = a;
            this.b = b;
            move(thing, 0, -30, 0);
            thing.setOldPosAndRot();
        }

        /** @return true in the tick it arrives */
        boolean fly(double t) {
            double k = (t - from) / length;
            if (k < 0) return false;
            if (k >= 1) {
                move(thing, 0, -30, 0);
                thing.setOldPosAndRot();
                return FilmScenes.at(t, from + length);
            }
            move(thing, Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]) + 1.1 * Math.sin(k * Math.PI), Mth.lerp(k, a[2], b[2]));
            if (k < 0.06 / length) thing.setOldPosAndRot();
            thing.setYRot((float) (t * 500));
            return false;
        }
    }

    /** The green land with the Core, mown before it. */
    private static void meadow(ServerLevel l) {
        FilmScenes.green(l);
        FilmScenes.core(l, 4);
        if (!HOME.need("feed meadow")) return;
        HOME.fill(l, -9, 0, 3, 10, 2, 26, AIR);
        for (int z = 6; z <= 26; z += 5) for (int x = -6; x <= 7; x += 6) FilmScenes.lamp(l, HOME, x, 5, z, 13);
    }

    /** All that stood on the land, by the distance from the Core; it comes back in rings. */
    private static final TreeMap<Integer, List<Map.Entry<BlockPos, BlockState>>> RINGS = new TreeMap<>();

    private static void hide(ServerLevel l, int r) {
        if (!RINGS.isEmpty()) return;
        for (int y = -1; y <= 13; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > r || Math.abs(x) <= 1 && Math.abs(z) <= 1) continue;
            BlockPos p = HOME.block(x, y, z);
            BlockState was = l.getBlockState(p);
            if (was.isAir() || was.is(Blocks.LIGHT)) continue;
            int n = Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 10);
            BlockState to = y >= 0 ? AIR : (n < 2 ? com.snowikss.fadedworld.registry.ModBlocks.ASH_SOIL : com.snowikss.fadedworld.registry.ModBlocks.GLOOM_GRASS).get().defaultBlockState();
            RINGS.computeIfAbsent((int) d, k -> new ArrayList<>()).add(Map.entry(p.immutable(), was));
            l.setBlock(p, to, 2 | 16);
        }
        RINGS.values().forEach(v -> v.sort(Comparator.comparingInt(e -> e.getKey().getY())));
    }

    static void add(List<Film.Scene> s) {
        // 1. A sun that eats sticks.
        s.add(new Film.Scene("o1_stick", 4.4, new double[]{0, 2.9, 1.35, 10.6, 0.2, 3.1, 1.5, 66}, new double[]{4.4, 2.2, 1.2, 9.7, 0.3, 3.3, 1.5, 64}) {
            Actor k;
            final List<Throw> all = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                all.clear();
                k = FilmActors.keeper(HOME, HERO, 1.5, 0, 6.6, 172);
                k.lookAt(0.5, 4, 0.5);
                FilmScenes.hold(k, Items.STICK);
                String[] what = {"stick", "stick", "apple", "rotten_flesh", "bone"};
                double[] when = {0.35, 1.45, 2.15, 2.65, 3.1};
                for (int i = 0; i < what.length; i++) all.add(new Throw("minecraft:" + what[i], 1.25, when[i], 0.55, new double[]{1.2, 1.7, 6.0}, new double[]{0.5, 4.2, 2.2}));
            }

            @Override
            void tick(double t) {
                for (Throw f : all) {
                    if (FilmScenes.at(t, f.from - 0.1)) k.body.swing(InteractionHand.MAIN_HAND);
                    if (f.fly(t)) {
                        FilmScenes.puff(HOME, ParticleTypes.FLAME, 22, 0.5, 4.2, 2.6, 1.2, 0.12);
                        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 26, 0.5, 4.2, 2.8, 2.2, 0.12);
                        FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.2, 0.5, 7);
                    }
                }
                FilmScenes.embers(2, 5);
            }

            @Override
            void frame(double t) {
                Film.day(2200);
                lit(120);
            }
        });

        // 2. The whole world from above: nine blocks, and then a home.
        s.add(new Film.Scene("o2_grow", 9, new double[]{0, 1.6, 5.2, 5.6, 0.5, 0.3, 0.5, 60}, new double[]{1.4, 1.7, 5.8, 6.2, 0.5, 0.3, 0.5, 60}, new double[]{3.0, 1.5, 11, 13.5, 0.5, 0.5, 0.5, 66}, new double[]{4.6, 0, 17, 25, 1, 0, 4, 68}, new double[]{6.2, -2, 22, 38, 2, 0, 9, 68}, new double[]{9, -4, 25, 50, 3, 0, 14, 66}) {
            final TreeMap<Integer, List<Map.Entry<BlockPos, BlockState>>> left = new TreeMap<>();
            double r;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.village(l);
                FilmScenes.house(l);
                hide(l, 44);
                FilmScenes.lamp(l, HOME, 1, 3, 1, 15);
                FilmScenes.lamp(l, HOME, -1, 4, 3, 14);
                FilmScenes.core(l, 1);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(1);
                left.clear();
                left.putAll(RINGS);
                r = 9;
                FilmActors.keeper(HOME, HERO, 0.5, 0, 1.7, 180);
            }

            @Override
            void tick(double t) {
                double[] when = {1.3, 3.0, 4.6, 6.2};
                int[] size = {18, 32, 48, 80};
                for (int i = 0; i < 4; i++) if (FilmScenes.at(t, when[i])) {
                    FilmScenes.coreNow(Math.min(4, i + 2));
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, size[i]);
                }
                while (!left.isEmpty() && (t >= 1.3 && left.firstKey() < (r - 9) * 18 / 9 - 1 || left.firstKey() < r - 10 && r > 18)) for (var e : left.pollFirstEntry().getValue()) mc().level.setBlock(e.getKey(), e.getValue(), 2 | 16);
                FilmScenes.embers(3, 4);
            }

            @Override
            void frame(double t) {
                r = 9 + 9 * FilmScenes.ease(t, 1.3, 2.3) + 14 * FilmScenes.ease(t, 3.0, 3.8) + 16 * FilmScenes.ease(t, 4.6, 5.4) + 32 * FilmScenes.ease(t, 6.2, 7.2);
                Film.day(1200 + 1200 * FilmScenes.ease(t, 1.3, 6.5));
                FilmScenes.light(HOME, 0, 0, r, t < 1.3 ? 0 : t < 6.2 ? 3 : 4, false);
            }
        });

        // 3. They follow like ducklings.
        s.add(new Film.Scene("o3_ducks", 4.2, new double[]{0, 4.4, 1.15, 31.6, -1.6, 1.0, 28.1, 58}, new double[]{4.2, 6.3, 1.05, 31.0, 0.6, 1.0, 28.2, 56}) {
            Actor k;
            final List<Actor> folk = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.village(l);
                FilmScenes.core(l, 4);
                HOME.fill(l, -3, 0, 28, 8, 0, 33, AIR);
                HOME.fill(l, -9, 0, 28, 8, 0, 29, AIR);
                for (int x = -8; x <= 6; x += 4) FilmScenes.lamp(l, HOME, x, 4, 30, 13);
            }

            @Override
            void begin() {
                folk.clear();
                k = FilmActors.keeper(HOME, HERO, -1.2, 0, 28.4, -90);
                int[] kinds = {0, 3, 5, 2, 7, 4};
                for (int i = 0; i < kinds.length; i++) folk.add(FilmActors.folk(HOME, kinds[i], -2.5 - 0.95 * i, 0, 28.4, -90, Warmling.CALM));
            }

            @Override
            void tick(double t) {
                k.walk(t, 0, new double[]{0, -1.2, 28.4}, new double[]{2.0, 3.0, 28.6});
                for (int i = 0; i < folk.size(); i++) folk.get(i).walk(t, 0, new double[]{0.05 * i, -2.5 - 0.95 * i, 28.4}, new double[]{2.05 + 0.05 * i, 1.8 - 0.95 * i, 28.55});
                if (t > 2.1) k.face(-90 + 175 * FilmScenes.ease(t, 2.1, 2.6), 22 * FilmScenes.ease(t, 2.3, 2.7));
                for (int i = 0; i < folk.size(); i++) if (FilmScenes.at(t, 2.8 + 0.08 * i)) folk.get(i).folk().setMood(Warmling.JOY, 100000);
            }

            @Override
            void frame(double t) {
                Film.day(2600);
                lit(260);
            }
        });

        // 4. The night goes by, the machine does not sleep.
        s.add(new Film.Scene("o4_sleep", 3.6, new double[]{0, -26.9, 2.3, 5.6, -26.0, 1.0, -1.0, 58}, new double[]{3.6, -26.9, 2.0, 5.0, -26.05, 1.0, -1.0, 58}) {
            final List<Entity> heap = new ArrayList<>();
            final double[][] spot = {{-26.9, 0.15, -0.9}, {-26.5, 0.15, -1.1}, {-27.2, 0.15, -0.5}, {-26.7, 0.4, -0.9}, {-26.4, 0.15, -0.6}, {-27.0, 0.4, -0.6}, {-26.7, 0.65, -0.8}, {-27.4, 0.15, -0.9}};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.machines(l);
                FilmScenes.core(l, 4);
                HOME.set(l, -25, 0, 0, AIR);
                HOME.set(l, -25, 0, -1, AIR);
                HOME.mow(l, -36, -12, -16, -4);
                HOME.set(l, -26, 0, 0, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
                HOME.set(l, -26, 0, 1, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
                FilmScenes.lamp(l, HOME, -25, 4, 2, 13);
            }

            @Override
            void begin() {
                heap.clear();
                Actor k = FilmActors.keeper(HOME, HERO, -25.5, 0.6875, 0.5, 0);
                k.body.setSleepingPos(HOME.block(-26, 0, 0));
                k.body.setPose(Pose.SLEEPING);
                for (int i = 0; i < spot.length; i++) {
                    Entity e = FilmActors.thing(i % 3 == 0 ? "minecraft:raw_copper" : i % 3 == 1 ? "minecraft:raw_iron" : "minecraft:coal", 0.5);
                    move(e, 0, -30, 0);
                    e.setOldPosAndRot();
                    heap.add(e);
                }
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < spot.length; i++) {
                    double from = 0.3 + 0.36 * i, k = Mth.clamp((t - from) / 0.3, 0, 1);
                    if (t < from) continue;
                    move(heap.get(i), Mth.lerp(k, -27.5, spot[i][0]), Mth.lerp(k, 1.2, spot[i][1]) + 0.7 * Math.sin(k * Math.PI), Mth.lerp(k, -2.2, spot[i][2]));
                    if (FilmScenes.at(t, from)) {
                        heap.get(i).setOldPosAndRot();
                        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 8, -27.5, 1.2, -2.1, 0.6, 0.06);
                    }
                }
            }

            @Override
            void frame(double t) {
                Film.day(18500 + 7900 * FilmScenes.ease(t, 0.2, 3.4));
                lit(260);
            }
        });

        // 5. And then the Wall lets them through.
        s.add(new Film.Scene("o5_night", 4, new double[]{0, 1.0, 1.9, -3.8, 0.3, 1.7, -22, 62}, new double[]{4, 0.7, 1.7, -5.4, 0.3, 1.8, -22, 60}) {
            final List<Actor> dark = new ArrayList<>(), folk = new ArrayList<>();
            final double[][] from = {{-3.4, -27, 0}, {2.9, -28, 0}, {-0.6, -30, 1}, {5.2, -30.5, 1}, {-6.0, -31, 0}, {1.6, -33, 0}, {-3.0, -34, 2}, {4.0, -35, 0}, {-7.5, -36, 1}, {7.4, -35, 0}};
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                FilmScenes.core(l, 3);
                HOME.mow(l, -14, -34, 14, -4);
                HOME.fill(l, -5, 0, -18, 6, 0, -2, AIR);
                for (int z = -26; z <= -8; z += 5) for (int x = -10; x <= 10; x += 5) FilmScenes.lamp(l, HOME, x, 4, z, 13);
            }

            @Override
            void begin() {
                dark.clear();
                folk.clear();
                k = FilmActors.keeper(HOME, HERO, 0.3, 0, -10.2, 180);
                FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                for (double[] p : new double[][]{{0, -0.75, -10.3}, {4, 1.45, -10.2}, {2, -1.55, -9.7}, {7, 2.25, -9.6}}) {
                    Actor f = FilmActors.folk(HOME, (int) p[0], p[1], 0, p[2], 180, Warmling.CALM);
                    f.folk().setGear(Warmling.FORGED);
                    for (int n = 0; n < 70; n++) f.folk().tick();
                    folk.add(f);
                }
                for (double[] f : from) dark.add(FilmActors.mob(HOME, f[2] == 0 ? ModEntities.WEEPER.get() : f[2] == 1 ? ModEntities.WHISPERER.get() : ModEntities.GLUTTON.get(), f[0], 0, f[1], 0));
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < from.length; i++) dark.get(i).to(from[i][0] * (1 - 0.06 * t), 0, from[i][1] + 3.6 * t + 0.4 * Math.sin(t * 5 + i * 2)).face(0, 0);
                if (FilmScenes.at(t, 1.6)) folk.get(0).look(-110, -20);
                if (FilmScenes.at(t, 2.2)) k.look(150, 30);
                if (FilmScenes.at(t, 2.8)) {
                    k.look(180, 0);
                    folk.get(0).look(180, 0);
                }
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, 0, 1, -12, 8, 0.05);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                FilmScenes.light(HOME, 0, 0, 25, 3, false);
            }
        });

        // 6. Four ways to fight, one after another at the same spot.
        for (int i = 0; i < 4; i++) {
            int path = i;
            s.add(new Film.Scene("o6" + "abcd".charAt(i) + "_class", 1.8, new double[]{0, 1.5, 1.25, 17.3, 0.95, 1.6, 11, 58}, new double[]{1.8, 1.25, 1.15, 16.7, 0.95, 1.6, 11, 56}) {
                FilmLights.Friend f;
                Actor d;

                { at = HOME; }

                @Override
                void build(ServerLevel l) {
                    meadow(l);
                    HOME.fill(l, -3, 0, 9, 4, 0, 13, AIR);
                }

                @Override
                void begin() {
                    FilmScenes.coreNow(4);
                    f = new FilmLights.Friend(path, -0.25, 11.4, -75);
                    d = FilmActors.mob(HOME, path == 1 ? ModEntities.WHISPERER.get() : ModEntities.WEEPER.get(), 3.6, 0, 10.9, 90);
                }

                private void struck() {
                    FilmScenes.hit(d.body);
                    FilmScenes.puff(HOME, ParticleTypes.CRIT, 16, d.x, 1.6, d.z, 1.1, 0.25);
                    FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 16, d.x, 1.6, d.z, 1.2, 0.1);
                }

                @Override
                void tick(double t) {
                    double x = 3.6 - 2.1 * FilmScenes.ease(t, 0, 0.6) + 0.9 * FilmScenes.ease(t, 0.7, 0.95);
                    if (path == 1) x -= 0.5;
                    if (path == 2) x = 3.4 - 1.2 * FilmScenes.ease(t, 0, 0.6) + 0.5 * FilmScenes.ease(t, 0.75, 1.0);
                    d.to(x, path == 3 ? 0.7 * FilmScenes.ease(t, 0.75, 1.1) : 0, 10.9).face(90, 0);
                    ((EmberWisp) f.flame.body).setGlow(6);
                    if (FilmScenes.at(t, 0.55)) f.body.body.swing(InteractionHand.MAIN_HAND);
                    switch (path) {
                        case 0 -> {
                            if (FilmScenes.at(t, 0.7)) {
                                struck();
                                FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 1.4, 0.3, 11, 6);
                            }
                        }
                        case 1 -> {
                            if (FilmScenes.at(t, 0.35) || FilmScenes.at(t, 0.45)) FilmScenes.puff(HOME, ModParticles.DARK_WISP.get(), 30, f.body.x, 1.2, 11.4, 1.0, 0.05);
                            if (FilmScenes.at(t, 0.4)) {      // gone here, there again
                                f.body.to(2.6, 0, 11.7).face(105, 0);
                                f.body.body.moveTo(HOME.at(2.6, 0, 11.7));
                                f.body.body.setOldPosAndRot();
                            }
                            if (FilmScenes.at(t, 0.7)) struck();
                        }
                        case 2 -> {
                            for (double shot : new double[]{0.6, 1.15}) if (t >= shot && t < shot + 0.15) for (int n = 0; n < 40; n++)
                                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, Mth.lerp(n / 40.0, 0.0, d.x), 1.45, Mth.lerp(n / 40.0, 11.2, 10.9), 0.07, 0);
                            if (FilmScenes.at(t, 0.75) || FilmScenes.at(t, 1.3)) struck();
                        }
                        default -> {
                            if (FilmScenes.at(t, 0.7)) struck();
                            Block[] grown = {Blocks.OXEYE_DAISY, Blocks.POPPY, Blocks.FERN, Blocks.CORNFLOWER, Blocks.AZURE_BLUET};
                            for (int n = 0; n < 15; n++) if (FilmScenes.at(t, 0.4 + 0.05 * (n / 3))) {
                                int bx = -1 + n / 3, bz = 9 + n % 3 + (n % 2);
                                mc().level.setBlock(HOME.block(bx, 0, bz), grown[(n * 7) % 5].defaultBlockState(), 2 | 16);
                                FilmScenes.puff(HOME, ParticleTypes.HAPPY_VILLAGER, 3, bx + 0.5, 0.5, bz + 0.5, 0.8, 0.02);
                            }
                        }
                    }
                    f.follow(t, -0.5, -0.3);
                }

                @Override
                void frame(double t) {
                    Film.day(12500);
                    lit(120);
                }
            });
        }

        // 7. Run. And then there are five of you.
        s.add(new Film.Scene("o7_run", 7.6, new double[]{0, 1.7, 1.3, 15.4, 0.4, 1.5, 8, 64}, new double[]{2.4, 1.6, 1.2, 25.2, 0.4, 1.6, 17, 64}, new double[]{3.4, 1.2, 1.6, 28.0, 0.4, 1.7, 18, 66}, new double[]{7.6, 0.9, 2.1, 29.0, 0.4, 1.8, 16, 62}) {
            Actor k, big;
            final List<FilmLights.Friend> friends = new ArrayList<>();
            final double[] side = {-1.0, 1.9, -2.3, 3.1};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
                HOME.fill(l, -9, 0, 3, 10, 2, 31, AIR);
                HOME.fill(l, -9, -1, 27, 10, -1, 31, Blocks.GRASS_BLOCK.defaultBlockState());
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                friends.clear();
                k = FilmActors.keeper(HOME, HERO, 0.5, 0, 11.4, 0);
                big = FilmActors.mob(HOME, ModEntities.GLUTTON.get(), 0.2, 0, 6.6, 0);
                for (int i = 0; i < 4; i++) friends.add(new FilmLights.Friend(i, side[i] + (side[i] > 0.5 ? 9 : -9), 24.2, 180));
            }

            @Override
            void tick(double t) {
                k.walk(t, 0, new double[]{0, 0.5, 11.4}, new double[]{2.6, 0.5, 23.6});
                if (t < 2.6) k.face(0, 0).look(FilmScenes.at(t, 1.0) || t > 1.0 && t < 1.5 ? 130 : 0, 0);
                else k.face(180 * FilmScenes.ease(t, 3.1, 3.5), 0);
                if (t < 2.9) big.walk(t, 0, new double[]{0, 0.2, 6.6}, new double[]{2.9, 0.4, 18.6}).face(0, 0);
                else if (t > 4.9) big.walk(t, 0, new double[]{4.9, 0.4, 18.6}, new double[]{7.6, 3.6, 5.0});
                else big.face(0, 0).look(22 * Math.sin((t - 3.4) * 5) * FilmScenes.ease(t, 3.5, 3.8), -4);
                for (int i = 0; i < 4; i++) {
                    FilmLights.Friend f = friends.get(i);
                    double out = side[i] + (side[i] > 0.5 ? 6 : -6), in = 2.7 + 0.13 * i;
                    if (t < 5.3) f.body.walk(t, 0, new double[]{in - 0.6, out, 24.4}, new double[]{in + 0.7, side[i], 23.4});
                    else f.body.walk(t, 0, new double[]{5.3, side[i], 23.4}, new double[]{7.6, side[i] * 1.1 + 1, 14.4});
                    if (t > in + 0.7 && t < 5.3) f.body.face(180, 0);
                    f.follow(t, side[i] > 0.5 ? 0.5 : -0.5, 0.1);
                    ((EmberWisp) f.flame.body).setGlow(6);
                }
                if (t > 5.5) k.walk(t, 0, new double[]{5.5, 0.5, 23.6}, new double[]{7.6, 1.2, 15.4});
                if (FilmScenes.at(t, 4.3)) {
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.3, 23, 8);
                    for (FilmLights.Friend f : friends) f.body.body.swing(InteractionHand.MAIN_HAND);
                }
                if ((int) (t * 20) % 5 == 0 && (t < 2.9 || t > 4.9)) FilmScenes.puff(HOME, ParticleTypes.POOF, 4, big.x, 0.2, big.z, 1.4, 0.02);
            }

            @Override
            void frame(double t) {
                Film.day(12500);
                lit(120);
            }
        });

        // 8. A picture of everybody, and one more stick.
        s.add(new Film.Scene("o8_all", 6.4, new double[]{0, 0.5, 1.5, 15.6, 0.5, 2.7, 5, 70}, new double[]{6.4, 0.5, 1.7, 17.0, 0.5, 3.0, 5, 70}) {
            Actor k;
            Throw stick;
            final List<FilmLights.Friend> friends = new ArrayList<>();
            final List<Actor> folk = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                friends.clear();
                folk.clear();
                k = FilmActors.keeper(HOME, HERO, 0.5, 0, 9.8, 0);
                FilmScenes.hold(k, Items.STICK);
                double[] x = {-0.75, 1.75, -1.95, 2.95}, z = {8.9, 8.9, 8.3, 8.3};
                for (int i = 0; i < 4; i++) friends.add(new FilmLights.Friend(i, x[i], z[i], (0.5 - x[i]) * -6));
                double[][] small = {{0, -0.6, 10.9}, {3, 1.6, 11.0}, {5, -1.8, 10.5}, {2, 2.8, 10.6}, {7, -2.9, 9.8}, {4, 3.9, 9.9}};
                for (double[] f : small) folk.add(FilmActors.folk(HOME, (int) f[0], f[1], 0, f[2], 0, Warmling.CALM));
                stick = new Throw("minecraft:stick", 1.3, 4.6, 0.75, new double[]{0.8, 1.9, 9.4}, new double[]{0.5, 4.3, 2.3});
            }

            @Override
            void tick(double t) {
                for (FilmLights.Friend f : friends) f.follow(t, f.body.x > 0.5 ? 0.45 : -0.45, 0);
                for (int i = 0; i < folk.size(); i++) if (FilmScenes.at(t, 0.5 + 0.12 * i)) folk.get(i).folk().setMood(Warmling.JOY, 100000);
                if (FilmScenes.at(t, 0.9)) friends.get(0).body.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 1.3)) friends.get(3).body.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 4.45)) k.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 4.6)) FilmScenes.hold(k, Items.AIR);
                if (t > 4.6) k.look(0, -12);
                if (stick.fly(t)) {
                    FilmScenes.puff(HOME, ParticleTypes.FLAME, 30, 0.5, 4.3, 2.8, 1.4, 0.12);
                    FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 40, 0.5, 4.3, 3, 3, 0.12);
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 40);
                }
                FilmScenes.embers(3, 7);
            }

            @Override
            void frame(double t) {
                Film.day(2200);
                lit(160);
            }
        });
    }

    private FilmFeed() {}
}
