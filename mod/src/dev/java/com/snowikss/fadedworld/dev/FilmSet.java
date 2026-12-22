package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** A place for filming: a level clearing in natural land, which melts into the hills around it. Local -z is the main view. */
final class FilmSet {
    private final List<ResourceKey<Biome>> biomes;
    private final int radius, blend;
    private final Rotation turn;
    private final int skip;
    private final Set<String> done = new HashSet<>();
    BlockPos origin;

    FilmSet(Rotation turn, int skip, int radius, int blend, List<ResourceKey<Biome>> biomes) {
        this.biomes = biomes;
        this.radius = radius;
        this.blend = blend;
        this.turn = turn;
        this.skip = skip;
    }

    Vec3 at(double x, double y, double z) {
        // the middle of the origin block is the centre of the turn
        double dx = x - 0.5, dz = z - 0.5, rx, rz;
        switch (turn) {
            case CLOCKWISE_90 -> { rx = -dz; rz = dx; }
            case CLOCKWISE_180 -> { rx = -dx; rz = -dz; }
            case COUNTERCLOCKWISE_90 -> { rx = dz; rz = -dx; }
            default -> { rx = dx; rz = dz; }
        }
        return new Vec3(origin.getX() + 0.5 + rx, origin.getY() + y, origin.getZ() + 0.5 + rz);
    }

    BlockPos block(int x, int y, int z) {
        return BlockPos.containing(at(x + 0.5, y + 0.5, z + 0.5));
    }

    /** Local yaw (0 looks to local +z) to the world's. */
    float yaw(double local) {
        return (float) Mth.wrapDegrees(local + switch (turn) {
            case CLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case COUNTERCLOCKWISE_90 -> -90;
            default -> 0;
        });
    }

    net.minecraft.core.Direction face(net.minecraft.core.Direction d) {
        return turn.rotate(d);
    }

    void set(ServerLevel l, int x, int y, int z, BlockState s) {
        l.setBlock(block(x, y, z), s.rotate(turn), 2 | 16);
    }

    /** Cuts the tall grass in a rectangle, flowers stay. */
    void mow(ServerLevel l, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (l.getBlockState(block(x, 0, z)).is(Blocks.GRASS)) set(l, x, 0, z, Blocks.AIR.defaultBlockState());
    }

    void fill(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(l, x, y, z, s);
    }

    /** True the first time a thing is asked for. */
    boolean need(String what) {
        return done.add(what);
    }

    private static int ground(ServerLevel l, int x, int z) {
        l.getChunk(x >> 4, z >> 4);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (p.getY() > l.getMinBuildHeight()) {
            BlockState s = l.getBlockState(p);
            if (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || !s.getFluidState().isEmpty()) break;
            p.move(0, -1, 0);
        }
        return p.getY();
    }

    void ensure(ServerLevel l) {
        if (!need("land")) return;
        BlockPos from = new BlockPos(skip * 3000, 80, skip * 1700);
        var found = l.findClosestBiome3d(h -> biomes.stream().anyMatch(h::is), from, 6400, 32, 64);
        BlockPos c = found == null ? from : found.getFirst();
        // The flattest dry place nearby, a little above its surroundings.
        BlockPos best = null;
        double score = 1e9;
        for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) {
            int x = c.getX() + i * 28, z = c.getZ() + j * 28;
            double lo = 1e9, hi = -1e9, sum = 0;
            int wet = 0;
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                int px = x + a * radius / 2, pz = z + b * radius / 2, y = ground(l, px, pz);
                if (!l.getFluidState(new BlockPos(px, y, pz)).isEmpty()) wet++;
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
                sum += y;
            }
            double s = hi - lo + wet * 6;
            if (s < score) {
                score = s;
                best = new BlockPos(x, (int) Math.round(sum / 25) + 1, z);
            }
        }
        origin = best;
        FadedWorld.LOGGER.info("Film set at {} spread {} biome {}", origin, score, found == null ? "none" : found.getSecond().unwrapKey().orElse(null));
        level(l);
    }

    private void level(ServerLevel l) {
        int far = radius + blend;
        Random r = new Random(7);
        if (radius > 20) for (int dx = -far - 8; dx <= far + 8; dx += 2) for (int dz = -far - 8; dz <= far + 8; dz += 2) uproot(l, origin.getX() + dx, origin.getZ() + dz, false);
        for (int dx = -far; dx <= far; dx++) for (int dz = -far; dz <= far; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > far) continue;
            int x = origin.getX() + dx, z = origin.getZ() + dz, was = ground(l, x, z), base = origin.getY() - 1;
            double k = Mth.clamp((d - radius) / blend, 0, 1);
            k = k * k * (3 - 2 * k);
            int y = (int) Math.round(base + (was - base) * k);
            boolean water = !l.getFluidState(new BlockPos(x, was, z)).isEmpty();
            if (y == was && d > radius) continue;
            for (int q = Math.max(was, y) + 32; q > y; q--) {
                BlockPos p = new BlockPos(x, q, z);
                if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            for (int q = Math.min(was, y) - (water ? 6 : 2); q < y; q++) l.setBlock(new BlockPos(x, q, z), (q < y - 3 ? Blocks.STONE : Blocks.DIRT).defaultBlockState(), 2 | 16);
            BlockPos top = new BlockPos(x, y, z);
            l.setBlock(top, Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 16);
            int n = r.nextInt(100);
            Block plant = n < 24 ? Blocks.GRASS : n < 26 ? Blocks.OXEYE_DAISY : n < 28 ? Blocks.CORNFLOWER : n < 29 ? Blocks.POPPY : n < 31 ? Blocks.DANDELION : n < 32 ? Blocks.AZURE_BLUET : null;
            if (plant != null) l.setBlock(top.above(), plant.defaultBlockState(), 2 | 16);
        }
        // Crowns that have lost their trunks.
        for (int dx = -far - 12; dx <= far + 12; dx++) for (int dz = -far - 12; dz <= far + 12; dz++) {
            int x = origin.getX() + dx, z = origin.getZ() + dz, g = ground(l, x, z);
            for (int q = g + 1; q < g + 34; q++) {
                BlockPos p = new BlockPos(x, q, z);
                BlockState s = l.getBlockState(p);
                if (s.is(Blocks.VINE)) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                else if (s.is(BlockTags.LEAVES)) {
                    boolean held = false;
                    for (BlockPos n : BlockPos.betweenClosed(p.offset(-3, -3, -3), p.offset(3, 2, 3))) if (l.getBlockState(n).is(BlockTags.LOGS)) {
                        held = true;
                        break;
                    }
                    if (!held) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        }
        for (int dx = -far - 24; dx <= far + 24; dx++) for (int dz = -far - 24; dz <= far + 24; dz++) uproot(l, origin.getX() + dx, origin.getZ() + dz, true);
        // Trees on the slopes, where the levelling has taken them away.
        for (int i = 0; i < blend * 3; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = radius + 5 + r.nextDouble() * (blend - 3);
            tree(l, new BlockPos(origin.getX() + (int) (Math.cos(a) * d), 0, origin.getZ() + (int) (Math.sin(a) * d)), r.nextInt(3) == 0 ? TreeFeatures.FANCY_OAK : r.nextInt(3) == 0 ? TreeFeatures.BIRCH : TreeFeatures.OAK);
        }
    }

    /** Takes a whole tree away, with every branch, so that the levelling leaves no halves in the sky; or only what hangs in the air. A thick forest is left alone. */
    private static void uproot(ServerLevel l, int x, int z, boolean onlyFloating) {
        BlockPos top = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        if (!ofTree(l.getBlockState(top))) return;
        Set<BlockPos> all = new HashSet<>(Set.of(top));
        ArrayDeque<BlockPos> next = new ArrayDeque<>(all);
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            BlockState under = l.getBlockState(p.below());
            if (onlyFloating && l.getBlockState(p).is(BlockTags.LOGS) && !under.isAir() && !ofTree(under)) return;
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (all.contains(n) || !ofTree(l.getBlockState(n))) continue;
                BlockPos q = n.immutable();
                all.add(q);
                next.add(q);
            }
            if (all.size() > 6000) return;
        }
        for (BlockPos p : all) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
    }

    private static boolean ofTree(BlockState s) {
        return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(Blocks.VINE);
    }

    private static void tree(ServerLevel l, BlockPos at, ResourceKey<ConfiguredFeature<?, ?>> kind) {
        BlockPos p = at.atY(ground(l, at.getX(), at.getZ()) + 1);
        if (!l.getBlockState(p.below()).is(BlockTags.DIRT)) return;
        l.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        l.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(kind).place(l, l.getChunkSource().getGenerator(), l.random, p);
    }

    /** A tree at a local spot. */
    void tree(ServerLevel l, double x, double z, ResourceKey<ConfiguredFeature<?, ?>> kind) {
        tree(l, BlockPos.containing(at(x, 0, z)), kind);
    }

    /** The surface block of a column. */
    static BlockPos surface(ServerLevel l, int x, int z) {
        return new BlockPos(x, ground(l, x, z), z);
    }
}
