package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.client.model.PackRenderer;
import com.snowikss.fadedworld.client.model.PathGarbRenderer;
import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.UmbraEntity;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.game.WarmNestBlock;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.GarbPacket;
import com.snowikss.fadedworld.network.PackPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Alex's idea of act 1, staged: the same world seen by the Darkness. Nothing of it is in the game yet. Cut by tools/under_cut.py. */
final class FilmUnder {
    private static final FilmSet HOME = FilmScenes.HOME;
    private static final int HERO = 1;
    private static final double STAND = 8.75;

    private static Actor hero(double x, double z, double yaw) {
        Actor k = FilmActors.keeper(HOME, HERO, x, 0, z, yaw);
        PackRenderer.onPacket(new PackPacket(false, Map.of(k.body.getUUID(), 9)));
        return k;
    }

    /** She who is the Darkness; {@code there}: from the first frame on, otherwise she gathers out of smoke. */
    private static Actor she(double x, double z, double yaw, boolean there) {
        Actor a = FilmActors.mob(HOME, ModEntities.UMBRA.get(), x, 0, z, yaw);
        if (there) for (int i = 0; i < 40; i++) a.body.tick();
        return a;
    }

    /** The violet flame of a class turns into a shade: the same fire with hardly any light in it, only the heart stays pale. */
    private static void dusk() {
        try {
            var f = com.snowikss.fadedworld.client.model.WispHue.class.getDeclaredField("RAMP");
            f.setAccessible(true);
            System.arraycopy(new int[]{0x050208, 0x170D2E, 0x35235F, 0x6A54B0, 0xEDE6FF}, 0, ((int[][]) f.get(null))[2], 0, 5);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** One of those who work for her. */
    private static Actor shade(double x, double y, double z, double yaw) {
        Actor a = FilmActors.mob(HOME, ModEntities.EMBER_WISP.get(), x, y, z, yaw);
        EmberWisp w = (EmberWisp) a.body;
        dusk();
        w.setWispLevel(2);
        w.setHue(2);
        w.setGlow(4);
        return a;
    }

    private static void smoke(double x, double y, double z, int n, double spread) {
        FilmScenes.puff(HOME, ModParticles.DARK_WISP.get(), n, x, y, z, spread, 0.05);
    }

    private static void put(int x, int y, int z, BlockState s) {
        Minecraft.getInstance().level.setBlock(HOME.block(x, y, z), s, 3);
    }

    private static double toward(double x, double z, double tx, double tz) {
        return Mth.atan2(tz - z, tx - x) * Mth.RAD_TO_DEG - 90;
    }

    /** The green land before the Core with two homes, a tree and a stone. */
    private static void meadow(ServerLevel l) {
        FilmScenes.green(l);
        FilmScenes.core(l, 4);
        if (!HOME.need("under")) return;
        HOME.fill(l, -14, 0, 4, 10, 5, 22, Blocks.AIR.defaultBlockState());
        for (int[] h : new int[][]{{-3, 7}, {4, 8}}) HOME.set(l, h[0], 0, h[1], ModBlocks.WARM_NEST.get().defaultBlockState().setValue(WarmNestBlock.STEP, 2).setValue(WarmNestBlock.LIT, true)
                .setValue(WarmNestBlock.FACING, Direction.SOUTH));
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        HOME.fill(l, -10, 3, 9, -6, 4, 13, leaves);
        HOME.fill(l, -9, 5, 10, -7, 6, 12, leaves);
        HOME.fill(l, -8, 0, 11, -8, 5, 11, Blocks.OAK_LOG.defaultBlockState());
        for (int[] c : new int[][]{{-12, 0, 11}, {-13, 0, 11}, {-12, 0, 10}, {-12, 1, 10}, {-13, 0, 10}, {-13, 1, 10}, {-11, 0, 10}}) HOME.set(l, c[0], c[1], c[2], Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        int[][] flowers = {{-10, 13}, {-6, 12}, {-5, 10}, {-13, 13}, {-2, 11}};
        for (int[] f : flowers) HOME.set(l, f[0], 0, f[1], (f[0] % 2 == 0 ? Blocks.POPPY : Blocks.OXEYE_DAISY).defaultBlockState());
        FilmScenes.lamp(l, HOME, 0, 4, 13, 13);
        FilmScenes.lamp(l, HOME, 1, 4, 8, 13);
        FilmScenes.lamp(l, HOME, -5, 2, 15, 12);
        FilmScenes.lamp(l, HOME, -11, 2, 15, 12);
    }

    private static void evening() {
        Film.day(11900);
        FilmScenes.light(HOME, 0, 0, 120, 4, false);
    }

    /** What the land becomes when it is hers, nearest to her first. */
    private static final List<Map.Entry<BlockPos, BlockState>> HERS = new ArrayList<>();
    private static BlockPos from = BlockPos.ZERO;

    private static double far(BlockPos p) {
        return Math.hypot(p.getX() - from.getX(), p.getZ() - from.getZ());
    }

    private static void survey(ServerLevel l) {
        HERS.clear();
        from = HOME.block(0, 0, 16);
        BlockPos core = HOME.block(0, 0, 0);
        int r = 62;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= 14; z++) {
            BlockPos p = FilmSet.surface(l, from.getX() + x, from.getZ() + z);
            if (!l.getBlockState(p).is(Blocks.GRASS_BLOCK)) continue;
            BlockState over = l.getBlockState(p.above());
            if (Math.hypot(p.getX() - core.getX(), p.getZ() - core.getZ()) > 5 && !over.isAir() && !over.is(BlockTags.LOGS) && !over.is(ModBlocks.CORE.get()) && !over.is(Blocks.LIGHT)) HERS.add(Map.entry(p.above().immutable(), Blocks.AIR.defaultBlockState()));
            int n = Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 10);
            if (Math.hypot(p.getX() - core.getX(), p.getZ() - core.getZ()) < 4.6 + n * 0.12) continue;          // the last island
            HERS.add(Map.entry(p.immutable(), (n < 2 ? ModBlocks.ASH_SOIL : ModBlocks.GLOOM_GRASS).get().defaultBlockState()));
        }
        HERS.sort(Comparator.comparingDouble(e -> far(e.getKey())));
    }

    /** Two houses of the shades and what stands between them, from the ground up: x, y, z in the dead wood. */
    private static List<Map.Entry<int[], BlockState>> plan() {
        List<Map.Entry<int[], BlockState>> all = new ArrayList<>();
        BlockState post = ModBlocks.SILENT_WOOD.get().defaultBlockState(), wall = ModBlocks.SHADED_STONE.get().defaultBlockState(), roof = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState lamp = Blocks.SOUL_LANTERN.defaultBlockState();
        for (int side = -1; side <= 1; side += 2) {
            for (int y = 0; y < 2; y++) all.add(Map.entry(new int[]{7, y, side * 2}, post));
            all.add(Map.entry(new int[]{7, 2, side * 2}, lamp));
            all.add(Map.entry(new int[]{10, 0, side * 3}, lamp));
        }
        for (int y = 0; y < 3; y++) for (int side = -1; side <= 1; side += 2) for (int x = 9; x <= 12; x++) for (int d = 2; d <= 5; d++) {
            boolean ex = x == 9 || x == 12, ed = d == 2 || d == 5;
            if (!ex && !ed) continue;
            if (d == 2 && x == 10 && y < 2) continue;                   // the door looks at the way between
            if (x == 9 && d == 3 && y == 1) continue;                   // a window
            all.add(Map.entry(new int[]{x, y, side * d}, ex && ed ? post : wall));
        }
        for (int step = 0; step < 2; step++) for (int side = -1; side <= 1; side += 2) for (int x = 9 + step; x <= 12 - step; x++) for (int d = 2 + step; d <= 5 - step; d++)
            all.add(Map.entry(new int[]{x, 3 + step, side * d}, roof));
        for (int side = -1; side <= 1; side += 2) {
        }
        return all;
    }

    /** The ball of the Core gets smaller faster than the game lets it. */
    private static void coreFades(double glow) {
        var be = Minecraft.getInstance().level.getBlockEntity(HOME.block(0, 0, 0));
        if (be == null) return;
        try {
            var f = com.snowikss.fadedworld.game.CoreBlockEntity.class.getDeclaredField("glow");
            f.setAccessible(true);
            f.setFloat(be, (float) glow);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void ruin(ServerLevel l) {
        FilmScenes.bleak(l);
        FilmScenes.core(l, 4);
        FilmScenes.lamp(l, HOME, 0, 3, 9, 13);
    }

    static void add(List<Film.Scene> s) {
        // 1. All is done: the light is home, and so is the one who brought it.
        s.add(new Film.Scene("p01_done", 5.5, new double[]{0, 0.5, 1.25, 12.6, 0.5, 2.4, 0.5, 60}, new double[]{5.5, 0.5, 1.5, 14.4, 0.5, 2.6, 0.5, 60}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                hero(0.5, STAND, 180).lookAt(0.5, 3.6, 0.5);
            }

            @Override
            void tick(double t) {
                FilmScenes.embers(2, 7);
                if (t > 2.6) smoke(0.5, 0.15, 10.4, 1 + (int) (4 * FilmScenes.ease(t, 2.6, 5)), 1.6);
            }

            @Override
            void frame(double t) {
                evening();
            }
        });

        // 2. Somebody stands behind.
        s.add(new Film.Scene("p02_behind", 6, new double[]{0, 1.35, 1.45, 5.1, 0.35, 1.5, 9.6, 52}, new double[]{6, 0.95, 1.6, 5.9, 0.2, 1.65, 9.8, 48}) {
            Actor k, she;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                she = null;
                k = hero(1.0, STAND, 180);
                k.lookAt(0.5, 3.4, 0.5);
            }

            @Override
            void tick(double t) {
                if (t < 1.3) smoke(-0.35, 0.6, 10.3, 4, 1.2);
                if (FilmScenes.at(t, 0.9)) she = she(-0.35, 10.2, 180, false);
                if (she != null) she.lookAt(1.0, 1.5, STAND);
                if (t > 2.6) k.look(180 + 72 * FilmScenes.ease(t, 2.6, 3.3), -4);
                if (she != null && FilmScenes.at(t, 3.6)) ((UmbraEntity) she.body).act(UmbraEntity.GIVE, 200);
            }

            @Override
            void frame(double t) {
                evening();
            }
        });

        // 3. The Core does not want it to be told.
        s.add(new Film.Scene("p03_cry", 3, new double[]{0, 0.5, 1.1, 8.4, 0.5, 3.1, 0.5, 66}, new double[]{3, 0.5, 1.0, 6.4, 0.5, 3.4, 0.5, 74}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 0.3) || FilmScenes.at(t, 1.3)) FilmScenes.fx(HOME, FxPacket.Kind.HURT, 0.5, 1, 0.5, 1);
                if (FilmScenes.at(t, 0.6) || FilmScenes.at(t, 1.6)) FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 40);
                FilmScenes.fx(HOME, FxPacket.Kind.RUMBLE, 0.5, 0.3, 0.5, 0.12);
                FilmScenes.embers(8, 5);
            }

            @Override
            void frame(double t) {
                Film.day(13000);
                FilmScenes.light(HOME, 0, 0, 120, 4, true);
            }
        });

        // 4. She does not even blink.
        s.add(new Film.Scene("p04_stands", 4, new double[]{0, 0.9, 0.7, 6.2, 0.1, 1.55, 10, 50}, new double[]{4, 0.6, 1.1, 7.3, 0.0, 1.75, 10, 44}) {
            Actor k, she;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                she = she(0, 10, 180, true);
                k = hero(1.05, 12.0, 180);
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 0.3) || FilmScenes.at(t, 1.2)) FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 40);
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 6, 0.2, 1.5, 9, 3, 0.05);
                she.lookAt(0.6, 1.9 - 0.4 * FilmScenes.ease(t, 1.8, 2.6), 6);
                k.look(180 + 25 * FilmScenes.ease(t, 1.6, 2.2), 0);
                if (FilmScenes.at(t, 2.7)) FilmScenes.fx(HOME, FxPacket.Kind.DARK_WAVE, 0, 0.3, 10, 40);
                if (t > 2.5) smoke(0, 1.1, 9.6, 22, 3.6);
            }

            @Override
            void frame(double t) {
                Film.day(13000);
                FilmScenes.light(HOME, 0, 0, 120, 4, true);
            }
        });

        // 5. Under the stone, under the tree, under the beast.
        s.add(new Film.Scene("p05_under", 7.4, new double[]{0, -12.0, 1.0, 17.8, -12.0, 1.3, 10.8, 58}, new double[]{2.2, -11.2, 1.0, 17.8, -11.4, 1.3, 10.8, 58}, new double[]{4.4, -7.6, 1.0, 17.9, -7.5, 1.6, 11, 58}, new double[]{7.4, -3.7, 0.95, 16.6, -3.6, 1.1, 11, 54}) {
            Actor beast;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                beast = FilmActors.mob(HOME, ModEntities.FAUNA.get(0).get(), -3.7, 0, 11.6, -65);
            }

            @Override
            void tick(double t) {
                smoke(-12.0, 0.1, 12.1, 2, 2.4);
                if (t > 1.6) smoke(-7.5, 0.1, 12.3, 2, 2.2);
                if (t > 3.6) smoke(-3.7, 0.0, 10.9, 2, 2.2);
                // it knows her and is not afraid
                beast.look(-65 + 50 * FilmScenes.ease(t, 4.3, 5.0), 6 + 18 * FilmScenes.ease(t, 4.8, 5.5));
            }

            @Override
            void frame(double t) {
                evening();
            }
        });

        // 6. They stop before the light. The one between them may go on.
        s.add(new Film.Scene("p06_border", 5, new double[]{0, -3.0, 1.2, 0.5, -20, 3.4, 0, 66}, new double[]{5, -5.6, 1.35, 0.35, -20, 3.2, 0, 62}) {
            Actor k;
            final List<Actor> shades = new ArrayList<>();
            private final double[] side = {-0.95, 1.0, -1.65, 1.75};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
            }

            @Override
            void begin() {
                shades.clear();
                k = hero(-7.6, 0, 90);
                for (int i = 0; i < 4; i++) shades.add(shade(-7.2 + 0.5 * (i / 2), 1.2, side[i], 90));
            }

            @Override
            void tick(double t) {
                Film.sight(0.5F);
                k.to(-7.6 - 1.45 * t, 0, 0).face(90, 0);
                if (t > 2.6 && t < 3.6) k.look(90 + 75 * Math.sin((t - 2.6) * Math.PI), 0);
                for (int i = 0; i < 4; i++) {
                    double way = 1.45 * Math.min(t, 1.9 + 0.12 * i) - 0.7 * FilmScenes.ease(t, 2.3 + 0.12 * i, 3.1);
                    shades.get(i).to(-7.2 + 0.5 * (i / 2) - way, 1.2 + 0.12 * Math.sin(t * 2.6 + i * 1.7), side[i]).face(90, 0);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 7. Nobody is glad to see you here.
        s.add(new Film.Scene("p07_feared", 5, new double[]{0, 1.5, 1.75, 17.2, 0.4, 0.9, 9.5, 56}, new double[]{5, 1.35, 1.65, 16.0, 0.4, 0.95, 9.5, 54}) {
            private final double[][] who = {{3, -0.9, 10.4}, {0, 0.1, 9.6}, {7, 1.5, 10.2}, {4, -1.6, 9.2}, {5, 2.3, 9.4}, {2, 0.7, 11.2}};
            private final double[][] away = {{-7, 8}, {-3, 3}, {7, 9}, {-7, 5}, {7, 5}};
            private static final int BRAVE = 5;
            Actor k;
            final List<Actor> folk = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                folk.clear();
                for (double[] w : who) folk.add(FilmActors.folk(HOME, (int) w[0], w[1], 0, w[2], toward(w[1], w[2], 0.4, 9.9), w[0] == 3 ? Warmling.JOY : Warmling.CALM));
                k = hero(0.5, 15.3, 180);
            }

            @Override
            void tick(double t) {
                k.walk(t, 0, new double[]{0, 0.5, 15.3}, new double[]{1.3, 0.5, 13.9});
                if (t > 1.3) k.face(180, 0).look(180, 14 + 14 * FilmScenes.ease(t, 3.6, 4.4));
                for (int i = 0; i < folk.size(); i++) {
                    Actor a = folk.get(i);
                    double turn = 0.8 + 0.09 * (i * 2 % 5), run = 1.75 + 0.07 * (i * 3 % 5);
                    if (FilmScenes.at(t, turn)) {
                        a.folk().setMood(Warmling.WONDER, 100000);
                        a.face(toward(a.x, a.z, k.x, k.z), -22);
                    }
                    if (i == BRAVE) {
                        if (t > 2.0) a.walk(t, 0, new double[]{2.0, 0.7, 11.2}, new double[]{2.5, 0.75, 10.3}, new double[]{4.0, 0.75, 10.1}).face(toward(a.x, a.z, k.x, k.z), -20);
                        if (FilmScenes.at(t, 2.6)) a.folk().setMood(Warmling.SULK, 100000);
                        continue;
                    }
                    if (FilmScenes.at(t, run)) {
                        a.folk().setMood(Warmling.CALM, 100000);
                        FilmScenes.puff(HOME, ParticleTypes.POOF, 5, a.x, 0.1, a.z, 0.25, 0.02);
                    }
                    double[] w = who[i];
                    if (t > run) a.walk(t, 0, new double[]{run, w[1], w[2]}, new double[]{run + Math.hypot(away[i][0] - w[1], away[i][1] - w[2]) / 5.0, away[i][0], away[i][1]});
                }
            }

            @Override
            void frame(double t) {
                evening();
            }
        });

        // 8. So it has to be done quietly. Almost.
        s.add(new Film.Scene("p08_sneak", 7.4, new double[]{0, 0.6, 2.0, 19.0, 0.9, 0.9, 10, 48}, new double[]{4, 0.7, 1.9, 17.6, 1.0, 0.8, 10, 48}, new double[]{7.4, 0.8, 1.7, 18.4, 0.9, 0.9, 10, 52}) {
            Actor k, guard, other;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
                HOME.set(l, 0, 0, 13, Blocks.BARREL.defaultBlockState());
                HOME.set(l, -1, 0, 13, Blocks.HAY_BLOCK.defaultBlockState());
                HOME.set(l, 1, 0, 10, ModBlocks.LIGHT_ORE.get().defaultBlockState());
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                put(1, 0, 10, ModBlocks.LIGHT_ORE.get().defaultBlockState());
                k = hero(0.45, 14.75, 180);
                guard = FilmActors.folk(HOME, 4, 1.7, 0, 8.6, 90, Warmling.CALM);
                other = FilmActors.folk(HOME, 0, 80, 0, 8, 0, Warmling.CALM);
            }

            @Override
            void tick(double t) {
                boolean low = t < 4.5;
                k.body.setPose(low ? Pose.CROUCHING : Pose.STANDING);
                if (t < 1.7) k.look(180 + 20 * Math.sin(t * 2), 0);
                else if (t < 4.5) {
                    k.walk(t, 0, new double[]{1.7, 0.45, 14.75}, new double[]{2.2, 1.55, 14.3}, new double[]{3.0, 1.75, 12.8}, new double[]{3.7, 1.55, 11.8});
                    if (t > 3.7) k.face(180, 30);
                }
                if (FilmScenes.at(t, 3.85)) k.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 4.0)) {
                    put(1, 0, 10, Blocks.AIR.defaultBlockState());
                    FilmScenes.hold(k, ModBlocks.LIGHT_ORE.get().asItem());
                    FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 24, 1.5, 0.6, 10.5, 1, 0.08);
                }
                // there and back again before the thing it watches
                if (t < 4.1) guard.walk(t, 0, new double[]{0, 2.2, 8.6}, new double[]{1.8, -0.4, 8.6}, new double[]{2.6, -0.4, 8.6}, new double[]{4.1, 0.6, 8.7});
                if (FilmScenes.at(t, 4.25)) {
                    guard.folk().setMood(Warmling.WONDER, 100000);
                    guard.face(toward(guard.x, guard.z, 1.55, 11.8), -20);
                }
                if (t > 4.5) k.walk(t, 0, new double[]{4.7, 1.55, 11.8}, new double[]{5.05, 1.8, 13.0}, new double[]{6.7, 1.7, 20.5});
                if (t > 4.95) {
                    if (FilmScenes.at(t, 5.0)) guard.folk().setMood(Warmling.CALM, 100000);
                    guard.walk(t, 0, new double[]{5.0, 0.6, 8.7}, new double[]{5.6, 0.4, 10.4}, new double[]{6.7, 1.7, 14.2}, new double[]{7.4, 1.4, 15.4});
                    other.walk(t, 0, new double[]{5.0, 3.6, 8.4}, new double[]{6.3, 2.4, 11.6}, new double[]{7.4, 2.3, 13.6});
                }
            }

            @Override
            void frame(double t) {
                Film.day(13200);
                FilmScenes.light(HOME, 0, 0, 120, 4, false);
            }
        });

        // 9. What was brought becomes walls.
        s.add(new Film.Scene("p09_village", 7, new double[]{0, 0.4, 1.9, 0.5, 11, 2.0, 0.1, 66}, new double[]{7, 1.6, 2.6, 0.3, 11, 2.2, 0.1, 70}) {
            private final List<Map.Entry<int[], BlockState>> plan = plan();
            private final List<Actor> hands = new ArrayList<>();
            private int done;
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
                HOME.fill(l, -4, 0, -6, 13, 8, 6, Blocks.AIR.defaultBlockState());
                FilmScenes.lamp(l, HOME, 6, 4, 0, 14);
                FilmScenes.lamp(l, HOME, 13, 5, 0, 12);
                FilmScenes.lamp(l, HOME, 1, 4, 1, 10);
            }

            @Override
            void begin() {
                for (var e : plan) put(e.getKey()[0], e.getKey()[1], e.getKey()[2], Blocks.AIR.defaultBlockState());
                done = 0;
                hands.clear();
                k = hero(4.9, -1.15, -90);
                FilmScenes.hold(k, ModBlocks.LIGHT_ORE.get().asItem());
                for (int i = 0; i < 9; i++) hands.add(shade(9 + i % 3, 1.5, i % 2 == 0 ? 2.2 : -2.2, 0));
            }

            @Override
            void tick(double t) {
                Film.sight(1);
                if (FilmScenes.at(t, 0.7) || FilmScenes.at(t, 2.6)) k.body.swing(InteractionHand.MAIN_HAND);
                k.look(-90 + 34 * Math.sin(t * 1.2), -6 * FilmScenes.ease(t, 2, 5));
                int want = (int) (plan.size() * FilmScenes.ease(t, 0.5, 6.6));
                while (done < want) {
                    var e = plan.get(done++);
                    int[] p = e.getKey();
                    put(p[0], p[1], p[2], e.getValue());
                    smoke(p[0] + 0.5, p[1] + 0.5, p[2] + 0.5, 3, 1);
                }
                // each hurries between the heap in the middle and the wall that grows now
                for (int i = 0; i < hands.size(); i++) {
                    Actor h = hands.get(i);
                    int side = i % 2 == 0 ? 1 : -1;
                    double beat = t * 0.75 + i * 0.29, a = beat - Math.floor(beat), out = a < 0.5 ? FilmScenes.ease(a, 0.05, 0.42) : 1 - FilmScenes.ease(a, 0.55, 0.95);
                    double high = 0.9 + 3.2 * FilmScenes.ease(t, 0.5, 6.6);
                    double wx = 8.4 + Math.floorMod(i * 5 + (int) Math.floor(beat) * 3, 5) * 0.9;
                    h.to(Mth.lerp(out, 7.2 + 0.2 * i, wx), Mth.lerp(out, 0.9, high + 0.5), side * Mth.lerp(out, 0.5, 1.7));
                    ((EmberWisp) h.body).carry(a < 0.45 ? new ItemStack(done * 2 < plan.size() ? ModBlocks.SHADED_STONE.get() : ModBlocks.SILENT_WOOD.get()) : ItemStack.EMPTY);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 10. The land becomes hers. In a job of its own: the change stays on the client.
        s.add(new Film.Scene("p10_spread", 8, new double[]{0, 1.5, 2.1, 20.2, 0.4, 2.0, 8, 58}, new double[]{2.2, 1.4, 3.6, 21.8, 0.4, 2.0, 6, 62}, new double[]{5.2, 0.9, 9.0, 23.0, 0.4, 1.6, 3, 66}, new double[]{8, 0.5, 11.6, 20.0, 0.5, 1.0, 1, 62}) {
            private int done;
            Actor she;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                FilmScenes.core(l, 4);
                HOME.mow(l, -4, 9, 5, 22);
                survey(l);
                FilmScenes.lamp(l, HOME, 0, 4, 17, 11);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                done = 0;
                she = she(0.5, 16.5, 180, true);
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 0.8)) {
                    ((UmbraEntity) she.body).act(UmbraEntity.GIVE, 1000);
                    FilmScenes.fx(HOME, FxPacket.Kind.DARK_WAVE, 0.5, 0.3, 16.5, 60);
                }
                double r = t < 0.9 ? 0 : 1 + 60 * Math.pow(FilmScenes.ease(t, 0.9, 7.4), 1.15);
                int before = done;
                while (done < HERS.size() && far(HERS.get(done).getKey()) < r) {
                    var e = HERS.get(done++);
                    Minecraft.getInstance().level.setBlock(e.getKey(), e.getValue(), 2 | 16);
                }
                for (int i = before; i < done; i += Math.max(1, (done - before) / 14)) {
                    BlockPos p = HERS.get(i).getKey();
                    Minecraft.getInstance().level.addParticle(ModParticles.DARK_WISP.get(), p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 0, 0.05, 0);
                }
                if (FilmScenes.at(t, 4.2)) FilmScenes.coreNow(3);
                if (FilmScenes.at(t, 5.8)) FilmScenes.coreNow(2);
            }

            @Override
            void frame(double t) {
                Film.day(12000 + 3000 * FilmScenes.ease(t, 1.0, 6.5));
                FilmScenes.light(HOME, 0, 0, 120, t < 4.2 ? 4 : t < 5.8 ? 3 : 2, false);
            }
        });

        // 11. Nobody makes you do it.
        s.add(new Film.Scene("p11_choice", 5, new double[]{0, 0.1, 0.6, 6.9, 0.1, 1.2, 12, 54}, new double[]{5, 0.1, 0.65, 7.4, 0.1, 1.3, 12, 50}) {
            Actor k, small;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                ruin(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(2);
                k = hero(0.75, 12.0, 180);
                PathGarbRenderer.onPacket(new GarbPacket(false, Map.of(k.body.getUUID(), 1 | 12)));
                FilmScenes.hold(k, ModItems.DARK_BLADE.get());
                small = FilmActors.folk(HOME, 2, -0.5, 0, 10.0, 0, Warmling.SORRY);
                she(-0.6, 14.6, 180, true);
            }

            @Override
            void tick(double t) {
                k.lookAt(-0.5, 0.7, 10.0);
                double shiver = 0.015 * Math.sin(t * 40);
                small.to(-0.5 + shiver * 0.2, 0, 10.0).face(-30 + 3 * Math.sin(t * 17), -30);
                smoke(0.75, 0.2, 12.6, 1, 1.8);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                FilmScenes.light(HOME, 0, 0, 40, 2, false);
            }
        });

        // 12. The first take again, but there are two of them and the light goes out.
        s.add(new Film.Scene("p12_out", 9.5, new double[]{0, 0.5, 1.5, 14.4, 0.5, 2.4, 0.5, 60}, new double[]{9.5, 0.5, 1.4, 13.9, 0.5, 2.1, 0.5, 58}) {
            Actor k, she;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                ruin(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                k = hero(1.3, STAND, 180);
                k.lookAt(0.5, 3, 0.5);
                she = she(-0.2, STAND, 180, true);
            }

            private int glow(double t) {
                return t < 0.5 ? 4 : t < 1.1 ? 3 : t < 1.8 ? 2 : t < 2.6 ? 1 : 0;
            }

            @Override
            void tick(double t) {
                for (double m : new double[]{0.5, 1.1, 1.8, 2.6}) if (FilmScenes.at(t, m)) {
                    FilmScenes.coreNow(glow(t));
                    FilmScenes.puff(HOME, ParticleTypes.ASH, 40, 0.5, 2.4, 0.5, 4, 0.02);
                    FilmScenes.fx(HOME, FxPacket.Kind.RUMBLE, 0.5, 0.3, 0.5, 0.5);
                }
                if (t < 4) FilmScenes.embers(4 - (int) t, 5);
                // now she looks at us
                if (t > 6.6) she.face(180 + 150 * FilmScenes.ease(t, 6.6, 7.9), 0);
                if (t > 6.3) k.look(180 - 60 * FilmScenes.ease(t, 6.3, 7.0), 0);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                coreFades(4 * (1 - FilmScenes.ease(t, 0.5, 6.2)));
                FilmScenes.light(HOME, 0, 0, 40 - 22 * FilmScenes.ease(t, 0.8, 4), glow(t), false);
            }
        });
    }

    private FilmUnder() {}
}
