package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.client.ClientState;
import com.snowikss.fadedworld.client.Gestures;
import com.snowikss.fadedworld.client.fx.ScreenFx;
import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.game.CoreBlock;
import com.snowikss.fadedworld.game.MachineBlock;
import com.snowikss.fadedworld.game.Village;
import com.snowikss.fadedworld.game.WarmNestBlock;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.GesturePacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The storyboard of the trailer. Nothing here tells the story or shows what the player should find alone. */
final class FilmScenes {
    /** The home of the Core, the village and the house. */
    static final FilmSet HOME = new FilmSet(Rotation.NONE, 0, 42, 26, List.of(Biomes.MEADOW, Biomes.FLOWER_FOREST));
    /** The forest where it is dark. */
    private static final FilmSet WOOD = new FilmSet(Rotation.NONE, 1, 7, 9, List.of(Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.DARK_FOREST));
    private static final Random RANDOM = new Random(3);
    private static final double SEAT = 5 / 16.0;

    // ------------------------------------------------------------------ helpers

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    static double ease(double t, double from, double to) {
        double k = Mth.clamp((t - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    static void light(FilmSet s, double x, double z, double radius, int stage, boolean igniting) {
        ClientState.hasCore = true;
        ClientState.core = s.block((int) x, 0, (int) z);
        ClientState.stage = stage;
        ClientState.radius = ClientState.shownRadius = (float) radius;
        ClientState.igniting = igniting;
        ClientState.label = List.of();
    }

    static void core(ServerLevel l, int glow) {
        HOME.set(l, 0, 0, 0, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, glow));
    }

    static void coreNow(int glow) {
        BlockPos p = HOME.block(0, 0, 0);
        mc().level.setBlock(p, ModBlocks.CORE.get().defaultBlockState().setValue(CoreBlock.GLOW, glow), 3);
    }

    private static void put(FilmSet s, int x, int y, int z, BlockState b) {
        mc().level.setBlock(s.block(x, y, z), b, 3);
    }

    static void lamp(ServerLevel l, FilmSet s, int x, int y, int z, int power) {
        s.set(l, x, y, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, power));
    }

    static void fx(FilmSet s, FxPacket.Kind kind, double x, double y, double z, double strength) {
        ScreenFx.onFx(new FxPacket(kind, BlockPos.containing(s.at(x, y, z)), (float) strength));
    }

    static void puff(FilmSet s, ParticleOptions what, int n, double x, double y, double z, double spread, double up) {
        Vec3 p = s.at(x, y, z);
        for (int i = 0; i < n; i++) mc().level.addParticle(what, p.x + (RANDOM.nextDouble() - 0.5) * spread, p.y + (RANDOM.nextDouble() - 0.5) * spread * 0.6, p.z + (RANDOM.nextDouble() - 0.5) * spread,
                (RANDOM.nextDouble() - 0.5) * 0.02, up * RANDOM.nextDouble(), (RANDOM.nextDouble() - 0.5) * 0.02);
    }

    /** Sparks that rise around the Core. */
    static void embers(int n, double around) {
        for (int i = 0; i < n; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, d = 0.6 + RANDOM.nextDouble() * around;
            puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, 0.5 + Math.cos(a) * d, 0.3 + RANDOM.nextDouble(), 0.5 + Math.sin(a) * d, 0.1, 0.05);
        }
    }

    static void hold(Actor a, Item item) {
        a.body.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    static boolean at(double t, double moment) {
        return t >= moment && t < moment + 0.0499;
    }

    static void hit(LivingEntity e) {
        e.hurtTime = e.hurtDuration = 10;
    }

    // ------------------------------------------------------------------ sets

    static final Map<BlockPos, BlockState> GREEN = new HashMap<>();

    /** The land around the Core before the light: grey and bare. What was there is remembered. */
    static void bleak(ServerLevel l) {
        if (!GREEN.isEmpty()) return;
        int r = 48;
        BlockPos o = HOME.origin;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > r * r) continue;
            BlockPos p = FilmSet.surface(l, o.getX() + x, o.getZ() + z);
            if (!l.getBlockState(p).is(Blocks.GRASS_BLOCK)) continue;
            BlockState over = l.getBlockState(p.above());
            if (!over.isAir() && !over.is(BlockTags.LOGS)) {
                GREEN.put(p.above().immutable(), over);
                l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            GREEN.put(p.immutable(), l.getBlockState(p));
            int n = Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 10);
            l.setBlock(p, (n < 2 ? ModBlocks.ASH_SOIL : ModBlocks.GLOOM_GRASS).get().defaultBlockState(), 2 | 16);
        }
    }

    static void green(ServerLevel l) {
        GREEN.forEach((p, s) -> l.setBlock(p, s, 2 | 16));
        GREEN.clear();
    }

    static void village(ServerLevel l) {
        green(l);
        if (!HOME.need("village")) return;
        BlockPos g = HOME.block(0, 0, 22);
        int[][] at = {{0, -1, 3}, {2, -6, 1}, {4, -6, -4}, {3, 5, -1}, {1, -14, 3}, {5, 9, -7}, {6, -12, -2}, {7, 13, -9}, {8, -13, -9}};
        for (int[] a : at) HOME.fill(l, a[1] - 3, 0, 22 + a[2] - 3, a[1] + 3, 1, 22 + a[2] + 3, Blocks.AIR.defaultBlockState());
        for (int[] a : at) Village.raise(l, a[0], HOME.block(a[1], 0, 22 + a[2]), HOME.face(Direction.SOUTH), "minecraft:cobblestone", "minecraft:spruce_planks", "minecraft:spruce_log");
        HOME.mow(l, -8, 23, 9, 35);
        HOME.mow(l, -5, 12, 6, 21);
        int[][] homes = {{3, 5}, {-3, -7}, {3, -5}, {8, 2}, {-9, 5}, {11, -2}};
        for (int[] h : homes) HOME.set(l, h[0], 0, 22 + h[1], ModBlocks.WARM_NEST.get().defaultBlockState().setValue(WarmNestBlock.STEP, 2).setValue(WarmNestBlock.LIT, true)
                .setValue(WarmNestBlock.FACING, Direction.SOUTH));
    }

    /** A Keeper's house: x 18..28, z -10..-4, the door looks south. */
    static void house(ServerLevel l) {
        green(l);
        if (!HOME.need("house")) return;
        BlockState air = Blocks.AIR.defaultBlockState(), log = Blocks.SPRUCE_LOG.defaultBlockState(), wall = Blocks.WHITE_TERRACOTTA.defaultBlockState();
        int x0 = 18, x1 = 28, z0 = -11, z1 = -4;
        HOME.fill(l, x0 - 2, 0, z0 - 2, x1 + 2, 10, z1 + 6, air);
        HOME.fill(l, x0, -1, z0, x1, -1, z1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int y = 0; y < 4; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1;
            if (!ex && !ez) continue;
            boolean post = ex && ez || ez && (x == 21 || x == 25);
            HOME.set(l, x, y, z, post ? log : y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : wall);
        }
        for (int[] w : new int[][]{{19, z1}, {20, z1}, {26, z1}, {27, z1}, {23, z0}, {22, z0}, {24, z0}}) for (int y = 1; y < 3; y++) HOME.set(l, w[0], y, w[1],
                Blocks.GLASS_PANE.defaultBlockState().setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true));
        for (int z = -9; z <= -6; z += 3) for (int y = 1; y < 3; y++) for (int x : new int[]{x0, x1}) HOME.set(l, x, y, z,
                Blocks.GLASS_PANE.defaultBlockState().setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true));
        // an open double doorway in the middle
        HOME.fill(l, 22, 0, z1, 24, 2, z1, air);
        for (int s = 0; s < 2; s++) for (int y = 0; y < 2; y++) HOME.set(l, s == 0 ? 22 : 24, y, z1, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HINGE, s == 0 ? net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT : net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT)
                .setValue(DoorBlock.HALF, y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
        HOME.fill(l, 22, 2, z1, 24, 2, z1, Blocks.SPRUCE_PLANKS.defaultBlockState());
        // the roof, a gable along x
        for (int i = 0; i <= 5; i++) for (int x = x0 - 1; x <= x1 + 1; x++) {
            BlockState st = Blocks.DARK_OAK_STAIRS.defaultBlockState();
            int a = z0 - 1 + i, b = z1 + 1 - i;
            if (a > b) break;
            HOME.set(l, x, 3 + i, a, st.setValue(StairBlock.FACING, Direction.SOUTH));
            HOME.set(l, x, 3 + i, b, st.setValue(StairBlock.FACING, Direction.NORTH));
            if ((x == x0 || x == x1) && i > 0) HOME.fill(l, x, 3 + i, a + 1, x, 3 + i, b - 1, wall);
        }
        HOME.fill(l, x0 + 1, 3, z0 + 1, x1 - 1, 3, z1 - 1, air);
        // inside
        HOME.set(l, 20, 0, -10, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        HOME.set(l, 22, 0, -10, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.LIT, true));
        HOME.set(l, 23, 0, -10, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.LIT, true));
        HOME.set(l, 25, 0, -10, Blocks.CRAFTING_TABLE.defaultBlockState());
        HOME.set(l, 26, 0, -10, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        HOME.set(l, 26, 1, -10, Blocks.LANTERN.defaultBlockState());
        HOME.set(l, 19, 0, -10, Blocks.BOOKSHELF.defaultBlockState());
        HOME.set(l, 19, 1, -10, Blocks.POTTED_CORNFLOWER.defaultBlockState());
        HOME.set(l, 27, 0, -8, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        HOME.set(l, 27, 0, -7, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        HOME.set(l, 23, 3, -7, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        HOME.set(l, 23, 4, -7, Blocks.SPRUCE_PLANKS.defaultBlockState());
        HOME.fill(l, 21, 0, -8, 24, 0, -6, Blocks.ORANGE_CARPET.defaultBlockState());
        // before the door
        HOME.fill(l, 22, -1, -3, 24, -1, 2, Blocks.DIRT_PATH.defaultBlockState());
        for (int x : new int[]{21, 25}) {
            HOME.set(l, x, 0, -2, Blocks.SPRUCE_FENCE.defaultBlockState());
            HOME.set(l, x, 1, -2, Blocks.LANTERN.defaultBlockState());
        }
        // the field, x 14..22, z 6..10, water in the middle row
        HOME.fill(l, 12, 0, 4, 24, 2, 12, air);
        for (int x = 14; x <= 22; x++) for (int z = 6; z <= 10; z++) {
            if (z == 8) {
                HOME.set(l, x, -1, z, Blocks.WATER.defaultBlockState());
                continue;
            }
            HOME.set(l, x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
            HOME.set(l, x, 0, z, ((CropBlock) Blocks.CARROTS).getStateForAge(7));
        }
        for (int x = 13; x <= 23; x++) HOME.set(l, x, 0, 5, Blocks.SPRUCE_FENCE.defaultBlockState().setValue(BlockStateProperties.EAST, x < 23).setValue(BlockStateProperties.WEST, x > 13));
    }

    private static final int[] MACHINES = {-28, -23, -18};

    static void machines(ServerLevel l) {
        green(l);
        if (!HOME.need("machines")) return;
        Block[] all = {ModBlocks.LIGHT_DRILL.get(), ModBlocks.SHADOW_MILL.get(), ModBlocks.STAR_COLLECTOR.get()};
        for (int i = 0; i < 3; i++) {
            HOME.fill(l, MACHINES[i] - 1, 0, -5, MACHINES[i] + 1, 4, 0, Blocks.AIR.defaultBlockState());
            HOME.mow(l, MACHINES[i] - 4, -4, MACHINES[i] + 5, 4);
            HOME.set(l, MACHINES[i], 0, -3, all[i].defaultBlockState().setValue(MachineBlock.WORKING, true).setValue(MachineBlock.LEVEL, 3));
        }
    }

    private static void wood(ServerLevel l) {
        if (!WOOD.need("dark")) return;
        BlockPos o = WOOD.origin;
        for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) {
            BlockPos p = FilmSet.surface(l, o.getX() + x, o.getZ() + z);
            if (!l.getBlockState(p).is(BlockTags.DIRT)) continue;
            BlockState over = l.getBlockState(p.above());
            if (!over.isAir() && !over.is(BlockTags.LOGS)) l.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2 | 16);
            int n = Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 10);
            l.setBlock(p, (n < 3 ? ModBlocks.ASH_SOIL : ModBlocks.GLOOM_GRASS).get().defaultBlockState(), 2 | 16);
        }
        // bare trunks on both sides of the path
        int[][] trunks = {{-4, -3}, {4, -5}, {-5, -9}, {5, 1}, {3, -11}, {-3, -14}, {-6, 3}, {6, -14}};
        for (int[] t : trunks) {
            int h = 9 + Math.floorMod(t[0] * 5 + t[1], 6);
            for (int y = -1; y < h; y++) WOOD.set(l, t[0], y, t[1], Blocks.DARK_OAK_LOG.defaultBlockState());
        }
        lamp(l, WOOD, 2, 4, -8, 13);
        lamp(l, WOOD, -2, 4, -2, 8);
    }

    private static List<Actor> neighbours() {
        List<Actor> all = new ArrayList<>();
        all.add(FilmActors.folk(HOME, 0, 1.9, 0, 27.8, 20, Warmling.CALM));
        all.add(FilmActors.folk(HOME, 3, -3, SEAT, 24.5, -90, Warmling.SIT));
        all.add(FilmActors.folk(HOME, 2, -0.5, 0, 26.8, 180, Warmling.COOK));
        all.add(FilmActors.folk(HOME, 6, 1.5, SEAT, 24.5, 70, Warmling.EAT));
        all.add(FilmActors.folk(HOME, 1, -5.5, 0, 19.5, 160, Warmling.BUILD));
        all.add(FilmActors.folk(HOME, 4, 3.5, 0, 24, 0, Warmling.JOY));
        all.add(FilmActors.folk(HOME, 7, 4.5, 0, 21.5, -60, Warmling.CALM));
        all.add(FilmActors.folk(HOME, 5, -6.5, SEAT, 22.5, 0, Warmling.SIT));
        return all;
    }

    // ------------------------------------------------------------------ the storyboard

    static List<Film.Scene> all() {
        List<Film.Scene> s = new ArrayList<>();
        if (Boolean.getBoolean("fadedworld.film.scout")) scout(s);

        // 1. A stone in the dark.
        s.add(new Film.Scene("a1_stone", 6, new double[]{0, 4.6, 0.7, 9.5, 0.5, 1.0, 0.5, 48}, new double[]{6, 1.9, 0.8, 4.6, 0.5, 0.65, 0.5, 40}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                bleak(l);
                core(l, 0);
                lamp(l, HOME, 2, 2, 2, 5);
            }

            @Override
            void tick(double t) {
                if (RANDOM.nextInt(4) == 0) embers(1, 0.6);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 13, 0, false);
            }
        });

        // 2. The first hand on it.
        s.add(new Film.Scene("a2_touch", 5, new double[]{0, 5.0, 1.2, 3.8, 0.4, 1.1, 1.6, 50}, new double[]{5, 3.4, 1.3, 3.6, 0.5, 0.9, 0.8, 44}) {
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                bleak(l);
                core(l, 0);
                lamp(l, HOME, 2, 2, 2, 6);
            }

            @Override
            void begin() {
                coreNow(0);
                k = FilmActors.keeper(HOME, 1, 0.5, 0, 6, 180);
            }

            @Override
            void tick(double t) {
                k.walk(t, 0, new double[]{0, 0.5, 5.6}, new double[]{2.0, 0.5, 2.15}).face(180, 28 * ease(t, 1.2, 2));
                if (at(t, 2.3)) k.body.swing(InteractionHand.MAIN_HAND);
                if (at(t, 2.6)) {
                    coreNow(1);
                    fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.2, 0.5, 9);
                }
                if (t > 2.6) embers(2, 1);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 13, 0, false);
            }
        });

        // 3. The ignition.
        s.add(new Film.Scene("a3_ignite", 4, new double[]{0, 2.6, 0.5, 15, 0.5, 5.4, 0.5, 72}, new double[]{4, 1.0, 0.5, 11.5, 0.5, 6.4, 0.5, 70}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                bleak(l);
                HOME.set(l, 2, 2, 2, Blocks.AIR.defaultBlockState());
                core(l, 3);
            }

            @Override
            void begin() {
                FilmActors.keeper(HOME, 1, -2.6, 0, 6.5, 200).lookAt(0.5, 4, 0.5);
                FilmActors.keeper(HOME, 3, 3.6, 0, 6.2, 160).lookAt(0.5, 4, 0.5);
            }

            @Override
            void tick(double t) {
                embers(5, 5);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 26, 3, true);
            }
        });

        // 4. A small island of light in the Darkness; every ignition pushes the Wall further, as in the game: 18, 32, 48, 80.
        s.add(new Film.Scene("a4_wave", 8, new double[]{0, 0.5, 1.5, 11.5, 0.5, 4.6, 0.5, 68}, new double[]{1.6, 0.6, 3.4, 13, 0.5, 5.0, -3, 70}, new double[]{3.6, 0.5, 11, 16.3, 0.5, 3.0, -3, 76}, new double[]{5, 0.5, 14, 18, 0.5, 4, -10, 75}, new double[]{8, 0.5, 17.5, 23, 0.5, 5, -24, 72}) {
            final List<Map.Entry<BlockPos, BlockState>> left = new ArrayList<>();
            double r;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                bleak(l);
                core(l, 3);
            }

            @Override
            void begin() {
                coreNow(3);
                FilmActors.keeper(HOME, 1, -2.6, 0, 7.5, 190).lookAt(0.5, 4, 0.5);
                FilmActors.keeper(HOME, 3, 3.6, 0, 7.2, 170).lookAt(0.5, 4, 0.5);
                left.clear();
                left.addAll(GREEN.entrySet());
                r = 14;
            }

            @Override
            void tick(double t) {
                if (at(t, 1.0)) fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 18);
                if (at(t, 4.0)) fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.3, 0.5, 32);
                if (at(t, 5.0)) fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.3, 0.5, 48);
                if (at(t, 6.0)) {
                    coreNow(4);
                    fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 80);
                }
                if (t < 1.0) embers(6, 5);
                Vec3 c = HOME.at(0.5, 0, 0.5);
                left.removeIf(e -> {
                    BlockPos p = e.getKey();
                    if (Math.hypot(p.getX() + 0.5 - c.x, p.getZ() + 0.5 - c.z) > r - 14 * (1 - ease(t, 1.0, 1.4))) return false;
                    mc().level.setBlock(p, e.getValue(), 2 | 16);
                    return true;
                });
            }

            @Override
            void frame(double t) {
                r = 14 + 4 * ease(t, 1.0, 1.6) + 14 * ease(t, 4.0, 4.6) + 16 * ease(t, 5.0, 5.6) + 32 * ease(t, 6.0, 6.8);
                Film.day(22300 + 4300 * ease(t, 3.8, 7.2));
                light(HOME, 0, 0, r + 160 * ease(t, 7.0, 8.0), t < 6 ? 3 : 4, t < 1.0);
            }
        });

        // 5. The village.
        s.add(new Film.Scene("b1_village", 6, new double[]{0, -5.4, 0.8, 30.2, 0, 0.9, 20, 60}, new double[]{6, 3.4, 1.15, 29.9, -0.2, 2.2, 10, 58}) {
            List<Actor> all;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                village(l);
                core(l, 4);
            }

            @Override
            void begin() {
                all = neighbours();
            }

            @Override
            void tick(double t) {
                all.get(0).walk(t, 0, new double[]{0, 6.5, 28.2}, new double[]{5.2, 0.4, 28.4});
                all.get(6).walk(t, 0, new double[]{0.5, 4.5, 20}, new double[]{5, 7, 25.5});
                if (RANDOM.nextInt(3) == 0) puff(HOME, ParticleTypes.CLOUD, 1, -0.5, 1.1, 25.5, 0.2, 0.05);
            }

            @Override
            void frame(double t) {
                Film.day(2600);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 6. One of them has noticed you.
        s.add(new Film.Scene("b2_hello", 3, new double[]{0, 2.7, 0.62, 30.2, 1.9, 0.55, 27.8, 46}, new double[]{3, 2.3, 0.6, 29.6, 1.9, 0.6, 27.8, 42}) {
            Actor w;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                village(l);
                core(l, 4);
            }

            @Override
            void begin() {
                w = neighbours().get(0);
                w.face(150, 0);
            }

            @Override
            void tick(double t) {
                if (at(t, 0.7)) w.look(80, 0);
                if (at(t, 1.0)) w.face(-15, -8);
                if (at(t, 1.5)) w.folk().setMood(Warmling.JOY, 100000);
            }

            @Override
            void frame(double t) {
                Film.day(3400);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 7. Machines.
        String[] names = {"b3_drill", "b4_mill", "b5_star"};
        for (int i = 0; i < 3; i++) {
            int m = MACHINES[i];
            boolean night = i == 2;
            s.add(new Film.Scene(names[i], 2.6, new double[]{0, m + 2.9, 0.5, 0.2, m + 0.5, 1.1, -2.5, 54}, new double[]{2.6, m - 1.4, 1.0, 0.6, m + 0.5, 1.2, -2.5, 52}) {
                { at = HOME; }

                @Override
                void build(ServerLevel l) {
                    machines(l);
                    core(l, 4);
                }

                @Override
                void frame(double t) {
                    Film.day(night ? 18000 : 9500);
                    light(HOME, 0, 0, 260, 4, false);
                }
            });
        }

        // 8. Guests at the door, as the owner of the house sees them.
        s.add(new Film.Scene("b6_guests", 4, new double[]{0, 24.0, 1.5, -7.6, 23.3, 0.75, -2.2, 52}, new double[]{2.1, 23.7, 1.5, -6.7, 23.6, 1.35, -2.2, 47}, new double[]{4, 23.6, 1.5, -6.5, 23.6, 1.25, -2.2, 46}) {
            final List<Actor> g = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                house(l);
                core(l, 4);
                Film.player(l).setGameMode(net.minecraft.world.level.GameType.CREATIVE);        // the plates are hidden from spectators
            }

            @Override
            void begin() {
                g.clear();
                double[][] who = {{0, 23.5, -2.2}, {4, 22.7, -1.4}, {5, 24.4, -1.5}, {2, 23.2, -0.5}, {7, 24.0, -0.4}};
                for (double[] w : who) g.add(FilmActors.folk(HOME, (int) w[0], w[1], -1 / 16.0, w[2], 180, Warmling.WAIT).lookAt(23.8, 1.5, -6.8));
                g.get(0).folk().setChoice(Warmling.MAY_WE_IN);
            }

            @Override
            void tick(double t) {
                if (at(t, 2.8)) {
                    g.get(0).folk().setChoice(Warmling.NOTHING);
                    for (Actor a : g) a.folk().setMood(Warmling.JOY, 100000);
                }
            }

            @Override
            void frame(double t) {
                Film.day(4000);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 9. They look at everything.
        s.add(new Film.Scene("b7_inside", 5, new double[]{0, 26.2, 1.5, -5.0, 21.6, 0.5, -9.6, 66}, new double[]{5, 24.6, 1.2, -5.3, 21.8, 0.5, -9.8, 60}) {
            Actor a, b, c, d, e;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                house(l);
                core(l, 4);
            }

            @Override
            void begin() {
                a = FilmActors.folk(HOME, 0, 20.5, 0, -7.4, 180, Warmling.CALM);
                b = FilmActors.folk(HOME, 2, 22.6, 1 / 16.0, -8.6, 180, Warmling.WONDER);
                c = FilmActors.folk(HOME, 5, 25.5, 1, -9.5, 0, Warmling.WONDER);
                d = FilmActors.folk(HOME, 4, 27.5, 9 / 16.0, -7.2, 90, Warmling.JOY);
                e = FilmActors.folk(HOME, 7, 23.6, 1 / 16.0, -6.6, 90, Warmling.WONDER);
            }

            @Override
            void tick(double t) {
                a.walk(t, 0, new double[]{0, 20.5, -7.2}, new double[]{0.9, 20.5, -8.75}).face(180, 25);
                BlockPos chest = HOME.block(20, 0, -10);
                if (at(t, 1.2)) mc().level.blockEvent(chest, Blocks.CHEST, 1, 1);
                if (at(t, 1.7)) a.folk().setMood(Warmling.TEND, 100000);
                b.face(180, 15).look(180 + 25 * Math.sin(t * 1.4), 10);
                c.look(35 * Math.sin(t * 1.1), 30);
                e.walk(t, 1 / 16.0, new double[]{0.6, 23.9, -6.6}, new double[]{3.4, 21.8, -6.9}).look(90 + 38 * Math.sin(t * 1.5), -14);
            }

            @Override
            void frame(double t) {
                Film.day(4400);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 10. The thief.
        s.add(new Film.Scene("b8_thief", 5, new double[]{0, 14.6, 0.75, 13.4, 18.4, 0.4, 9.4, 50}, new double[]{2.4, 15.2, 0.7, 13.0, 18.2, 0.45, 9.4, 46}, new double[]{3.4, 15.0, 0.75, 13.8, 17.0, 0.7, 10.8, 54}, new double[]{5, 14.4, 0.9, 14.6, 16.0, 0.9, 11.4, 60}) {
            Actor w, k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                house(l);
                core(l, 4);
                HOME.mow(l, 9, 10, 26, 17);
                HOME.set(l, 18, 0, 10, ((CropBlock) Blocks.CARROTS).getStateForAge(7));
            }

            @Override
            void begin() {
                put(HOME, 18, 0, 10, ((CropBlock) Blocks.CARROTS).getStateForAge(7));
                w = FilmActors.folk(HOME, 4, 21, 0, 11.6, 90, Warmling.CALM);
                k = FilmActors.keeper(HOME, 1, 27, 0, 9, 90);
            }

            @Override
            void tick(double t) {
                if (t < 1.5) w.walk(t, 0, new double[]{0, 20.6, 11.7}, new double[]{0.5, 19.7, 11.7}, new double[]{0.8, 19.7, 11.7}, new double[]{1.4, 18.6, 11.5});
                else if (t < 2.5) w.face(180, 25);
                else w.walk(t, 0, new double[]{2.5, 18.6, 11.5}, new double[]{4.4, 11.4, 11.9});
                if (at(t, 1.7)) w.folk().setMood(Warmling.TEND, 100000);
                if (at(t, 2.1)) {
                    put(HOME, 18, 0, 10, ((CropBlock) Blocks.CARROTS).getStateForAge(0));
                    puff(HOME, ParticleTypes.POOF, 7, 18.5, 0.3, 10.5, 0.5, 0.03);
                    w.folk().setMood(Warmling.CALM, 100000);
                    w.folk().setIcon(new ItemStack(Items.CARROT));
                }
                if (t > 2.3) k.walk(t, 0, new double[]{2.3, 23.5, 12.0}, new double[]{4.8, 13.4, 11.9});
            }

            @Override
            void frame(double t) {
                Film.day(5000);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 11. And is very sorry.
        s.add(new Film.Scene("b9_sorry", 4, new double[]{0, 13.4, 1.0, 16.6, 13.3, 0.85, 12.6, 46}, new double[]{4, 13.3, 0.9, 15.9, 13.2, 0.8, 12.6, 44}) {
            Actor w, k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                house(l);
                core(l, 4);
                HOME.fill(l, 10, 0, 11, 17, 1, 17, Blocks.AIR.defaultBlockState());
            }

            @Override
            void begin() {
                w = FilmActors.folk(HOME, 4, 12.5, 0, 12.6, -60, Warmling.SORRY);
                k = FilmActors.keeper(HOME, 1, 14.3, 0, 12.5, 90);
                k.face(80, 34);
                Gestures.start(k.body.getId(), GesturePacket.SCOLD);
            }

            @Override
            void tick(double t) {
                if (at(t, 1.2)) w.folk().setSpeech("Я только подержать...", 100000);
                if (RANDOM.nextInt(5) == 0) puff(HOME, ParticleTypes.FALLING_WATER, 1, 12.65, 0.6, 12.8, 0.15, 0);
            }

            @Override
            void frame(double t) {
                Film.day(5000);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 12. High above all of it.
        s.add(new Film.Scene("b0_above", 5, new double[]{0, -36, 15, 34, 0, 3, 4, 62}, new double[]{5, -20, 12, 42, 1, 3, 2, 60}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                village(l);
                house(l);
                machines(l);
                core(l, 4);
            }

            @Override
            void begin() {
                neighbours();
            }

            @Override
            void frame(double t) {
                Film.day(1500);
                light(HOME, 0, 0, 260, 4, false);
            }
        });

        // 13. The evening. The Darkness comes back to the edge.
        s.add(new Film.Scene("c1_dusk", 5, new double[]{0, 0.4, 1.0, 13.0, 0.4, 1.8, 40, 58}, new double[]{5, 0.4, 0.9, 15.6, 0.4, 2.4, 40, 52}) {
            final List<Actor> g = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                village(l);
                core(l, 4);
            }

            @Override
            void begin() {
                g.clear();
                double[][] who = {{0, -1.9}, {2, -0.8}, {4, 0.4}, {7, 1.5}, {5, 2.6}};
                for (double[] w : who) g.add(FilmActors.folk(HOME, (int) w[0], w[1], 0, 19.2 + 0.3 * Math.abs(w[1] - 0.4), 0, Warmling.CALM).look(0, -12));
            }

            @Override
            void tick(double t) {
                if (at(t, 3.0)) g.get(1).look(-70, 0);
                if (at(t, 3.4)) g.get(2).look(80, 0);
            }

            @Override
            void frame(double t) {
                Film.day(12000 + 2300 * ease(t, 0, 4));
                light(HOME, 0, 0, 62 - 24 * ease(t, 0, 5), 4, false);
            }
        });

        // 14. Somebody cries in the forest.
        s.add(new Film.Scene("c2_weeper", 6, new double[]{0, 0.6, 1.5, 8.0, 0.4, 1.7, -7, 44}, new double[]{6, 0.5, 1.5, 6.0, 0.4, 1.8, -7, 34}) {
            Actor w;

            { at = WOOD; }

            @Override
            void build(ServerLevel l) {
                wood(l);
            }

            @Override
            void begin() {
                w = FilmActors.mob(WOOD, ModEntities.WEEPER.get(), 0.5, 0, -7, 150);
            }

            @Override
            void tick(double t) {
                if (at(t, 4.4)) w.look(75, 0);
                if (at(t, 5.0)) w.face(0, 0);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(WOOD, 0, 60, 45, 1, false);      // the Wall must stay behind the camera
            }
        });

        // 15. It has heard you.
        s.add(new Film.Scene("c3_rush", 2, new double[]{0, 0.5, 1.6, 6.0, 0.5, 1.8, -7, 50}, new double[]{2, 0.5, 1.7, 6.6, 0.5, 2.0, -7, 60}) {
            Actor w;

            { at = WOOD; }

            @Override
            void build(ServerLevel l) {
                wood(l);
            }

            @Override
            void begin() {
                w = FilmActors.mob(WOOD, ModEntities.WEEPER.get(), 0.5, 0, -7, 0);
            }

            @Override
            void tick(double t) {
                w.walk(t, 0, new double[]{0.35, 0.5, -7}, new double[]{0.75, 0.2, -3.6}, new double[]{0.95, 0.2, -3.6}, new double[]{1.7, 0.5, 5.2});
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(WOOD, 0, 60, 48.5, 1, false);
            }
        });

        // 16. Do not turn round.
        s.add(new Film.Scene("c4_behind", 5, new double[]{0, 0.9, 1.65, 5.6, 0.5, 1.75, 0, 46}, new double[]{5, 0.7, 1.7, 4.7, 0.5, 1.85, 0, 42}) {
            Actor k, w;

            { at = WOOD; }

            @Override
            void build(ServerLevel l) {
                wood(l);
            }

            @Override
            void begin() {
                k = FilmActors.keeper(WOOD, 1, -0.4, 0, 2.4, 0);
                hold(k, ModItems.LIGHT_LANTERN.get());
                k.look(12, 4);
                put(WOOD, 0, 1, 4, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9));
                w = FilmActors.mob(WOOD, ModEntities.WHISPERER.get(), 4.4, 0, -6.4, 0);
            }

            @Override
            void tick(double t) {
                w.walk(t, 0, new double[]{0.8, 4.4, -6.4}, new double[]{4.4, 1.5, -1.0}).face(10, 0);
                k.look(12 + 30 * Math.sin(t * 0.9) * ease(t, 0, 1) - 95 * ease(t, 3.9, 4.8), 4);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(WOOD, 0, 60, 48.5, 1, false);
            }
        });

        // 17. To arms.
        s.add(new Film.Scene("d1_arms", 4, new double[]{0, 0.9, 0.7, 31.2, 0.6, 0.65, 28, 50}, new double[]{4, 0.2, 0.55, 30.4, 0.6, 0.7, 28, 48}) {
            final List<Actor> g = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                village(l);
                core(l, 3);
                lamp(l, HOME, 0, 3, 30, 9);
            }

            @Override
            void begin() {
                g.clear();
                double[][] who = {{0, 0.6, 28.4, 0}, {2, -0.8, 27.8, 12}, {4, 2.0, 27.9, -14}, {7, 3.1, 27.2, -20}};
                for (double[] w : who) g.add(FilmActors.folk(HOME, (int) w[0], w[1], 0, w[2], w[3], Warmling.CALM));
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < g.size(); i++) if (at(t, 0.3 + i * 0.15)) g.get(i).folk().setGear(Warmling.FORGED);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 44, 3, false);
            }
        });

        // 18. They come.
        s.add(new Film.Scene("d2_horde", 4, new double[]{0, 4.5, 0.9, -15, -1, 1.8, -30, 56}, new double[]{4, 2.5, 0.8, -11.5, -1, 2.0, -24, 62}) {
            final List<Actor> g = new ArrayList<>();
            double[][] from;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                green(l);
                core(l, 3);
                for (int z = -28; z <= -16; z += 6) for (int x = -12; x <= 12; x += 6) lamp(l, HOME, x, 4, z, 10);
                HOME.mow(l, -14, -34, 14, -6);
            }

            @Override
            void begin() {
                g.clear();
                from = new double[14][];
                Random r = new Random(5);
                for (int i = 0; i < from.length; i++) {
                    from[i] = new double[]{-13 + i * 1.9 + r.nextDouble(), -39 - r.nextDouble() * 9, r.nextDouble()};
                    g.add(FilmActors.mob(HOME, i % 3 == 1 ? ModEntities.WHISPERER.get() : ModEntities.WEEPER.get(), from[i][0], 0, from[i][1], 0));
                }
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < from.length; i++) {
                    double[] f = from[i];
                    // jerks: a run, a halt, a run
                    double w = t * 6.4 + 0.9 * Math.sin(t * 5 + f[2] * 7) + f[2] * 2;
                    g.get(i).to(f[0] * (1 - 0.12 * t), 0, f[1] + w).face(f[0] * 1.2, 0);
                }
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 33 - 5 * ease(t, 0, 4), 3, false);
            }
        });

        // 19. Side by side.
        s.add(new Film.Scene("d3_fight", 5, new double[]{0, 5.6, 1.1, 9.4, -0.4, 1.5, 5.2, 56}, new double[]{5, 2.4, 0.9, 10.6, 0.1, 1.7, 5.0, 58}) {
            Actor a, b;
            final List<Actor> folk = new ArrayList<>(), dark = new ArrayList<>();
            final double[][] spot = {{-3.3, 4.2}, {2.9, 3.4}, {0.2, 1.8}, {-5.2, 6.4}, {5.4, 5.2}};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                green(l);
                core(l, 3);
                HOME.mow(l, -9, 2, 9, 14);
            }

            @Override
            void begin() {
                folk.clear();
                dark.clear();
                a = FilmActors.keeper(HOME, 1, -1.2, 0, 6.2, 140);
                b = FilmActors.keeper(HOME, 3, 1.4, 0, 6.0, 220);
                hold(a, ModItems.DARK_BLADE.get());
                hold(b, ModItems.DARK_BLADE.get());
                int i = 0;
                for (double[] p : spot) dark.add(FilmActors.mob(HOME, i++ == 2 ? ModEntities.WHISPERER.get() : ModEntities.WEEPER.get(), p[0] * 2.1, 0, p[1] - 6, 0));
                for (double[] p : new double[][]{{0, -2.8, 7.4}, {2, 2.9, 7.2}, {4, 0.2, 7.6}}) {
                    Actor f = FilmActors.folk(HOME, (int) p[0], p[1], 0, p[2], 180, Warmling.CALM);
                    f.folk().setGear(Warmling.FORGED);
                    for (int n = 0; n < 70; n++) f.folk().tick();       // already in armour
                    folk.add(f);
                }
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < spot.length; i++) {
                    double[] p = spot[i];
                    double push = 0.7 * Math.max(0, Math.sin(t * 4.2 + i * 1.9)) * ease(t, 1, 1.5);
                    if (t < 1.1) dark.get(i).walk(t, 0, new double[]{0, p[0] * 2.1, p[1] - 6}, new double[]{1.0, p[0], p[1]});
                    else dark.get(i).to(p[0] * (1 + push * 0.15), 0, p[1] - push);
                    dark.get(i).face(Mth.atan2(6.4 - p[1], -p[0]) * Mth.RAD_TO_DEG - 90, 0);
                }
                double[] cuts = {1.0, 1.6, 2.2, 2.8, 3.4, 4.0, 4.6};
                for (int i = 0; i < cuts.length; i++) {
                    Actor who = i % 2 == 0 ? a : b;
                    int target = i % 2 == 0 ? (i % 4 == 0 ? 0 : 3) : (i % 4 == 1 ? 1 : 4);
                    double[] p = spot[target];
                    if (at(t, cuts[i])) {
                        who.lookAt(p[0], 1.6, p[1]).face(Mth.atan2(p[1] - 6.1, p[0]) * Mth.RAD_TO_DEG - 90, 0);
                        who.body.swing(InteractionHand.MAIN_HAND);
                    }
                    if (at(t, cuts[i] + 0.15)) {
                        hit(dark.get(target).body);
                        puff(HOME, ModParticles.DARK_WISP.get(), 9, p[0], 1.6, p[1], 0.9, 0.05);
                        puff(HOME, ParticleTypes.CRIT, 6, p[0], 1.7, p[1], 0.8, 0.2);
                    }
                }
                for (int i = 0; i < folk.size(); i++) if (at(t, 1.2 + i * 0.35) || at(t, 2.4 + i * 0.3) || at(t, 3.7 + i * 0.25)) folk.get(i).body.swing(InteractionHand.MAIN_HAND);
                embers(2, 4);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 24, 3, false);
            }
        });

        // 20. The light answers.
        s.add(new Film.Scene("d4_answer", 4, new double[]{0, 1.4, 0.6, 15.5, 0.5, 3.2, 0.5, 64}, new double[]{4, 0.9, 0.7, 17.0, 0.5, 3.6, 0.5, 68}) {
            final List<Actor> dark = new ArrayList<>();
            final double[][] spot = {{-3.6, 7.5}, {3.7, 7.0}, {-6.6, 5.0}, {6.8, 4.4}, {-1.9, 4.2}, {2.4, 3.8}};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                green(l);
                core(l, 3);
            }

            @Override
            void begin() {
                coreNow(3);
                dark.clear();
                for (double[] p : spot) dark.add(FilmActors.mob(HOME, ModEntities.WEEPER.get(), p[0] * 1.25, 0, p[1] + 3.4, 180));
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < spot.length; i++) if (t < 1.25) dark.get(i).walk(t, 0, new double[]{0, spot[i][0] * 1.25, spot[i][1] + 3.4}, new double[]{1.3, spot[i][0], spot[i][1]});
                if (at(t, 1.3)) {
                    coreNow(4);
                    fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 60);
                    for (Actor a : dark) FilmActors.freeze(a, true);
                }
                for (int i = 0; i < spot.length; i++) if (at(t, 2.0 + i * 0.12)) {
                    puff(HOME, ParticleTypes.ASH, 40, spot[i][0], 1.4, spot[i][1], 1.4, 0.05);
                    puff(HOME, ModParticles.DARK_WISP.get(), 26, spot[i][0], 1.4, spot[i][1], 1.3, 0.08);
                    puff(HOME, ModParticles.LIGHT_MOTE.get(), 14, spot[i][0], 1.2, spot[i][1], 1.3, 0.08);
                    dark.get(i).body.setInvisible(true);
                    mc().level.removeEntity(dark.get(i).body.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                }
                embers(t < 1.3 ? 8 : 3, 5);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, t < 1.3 ? 20 : 20 + 70 * ease(t, 1.3, 3.2), 4, t < 1.3);
            }
        });

        // 21. Together.
        s.add(new Film.Scene("e1_together", 8, new double[]{0, 0.7, 0.9, 13.5, 0.5, 3.6, 0.5, 58}, new double[]{8, 0.5, 1.9, 17.8, 0.5, 5.2, 0.5, 58}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                green(l);
                core(l, 4);
                HOME.mow(l, -8, 4, 8, 18);
            }

            @Override
            void begin() {
                coreNow(4);
                FilmActors.keeper(HOME, 1, -0.5, 0, 9.6, 180).lookAt(0.5, 4.4, 0.5);
                FilmActors.keeper(HOME, 3, 1.4, 0, 9.5, 180).lookAt(0.5, 4.4, 0.5);
                double[][] who = {{0, -1.8, 9.9}, {4, -2.8, 9.3}, {2, 2.7, 10.0}, {5, 3.7, 9.4}, {7, 0.5, 10.4}};
                for (double[] w : who) FilmActors.folk(HOME, (int) w[0], w[1], 0, w[2], 180, w[0] == 5 ? Warmling.SIT : Warmling.CALM).lookAt(0.5, 3.6, 0.5);
            }

            @Override
            void tick(double t) {
                embers(2, 6);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                light(HOME, 0, 0, 120, 4, false);
            }
        });
        FilmTall.add(s);
        FilmTales.add(s);
        FilmLights.add(s);
        FilmFarewell.add(s);
        FilmAwake.add(s);
        FilmUnder.add(s);
        FilmFeed.add(s);
        FilmFir.add(s);
        return s;
    }

    /** Looks around both places, to choose which way the camera should look. */
    private static void scout(List<Film.Scene> s) {
        for (FilmSet f : new FilmSet[]{HOME, WOOD}) for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2, x = Math.sin(a) * 60, z = -Math.cos(a) * 60, y = f == HOME ? 9 : 2;
            s.add(new Film.Scene("s" + (f == HOME ? "home" : "wood") + i, 0.5, new double[]{0, 0.5 - x / 6, y, 0.5 - z / 6, 0.5 + x, y, 0.5 + z, 80}) {
                { at = f; }

                @Override
                void frame(double t) {
                    Film.day(f == HOME ? 2000 : 6000);
                }
            });
        }
    }

    private FilmScenes() {}
}
