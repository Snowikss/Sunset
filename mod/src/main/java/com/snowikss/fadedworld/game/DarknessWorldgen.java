package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns freshly loaded overworld chunks into the dimmed world: Darkness blocks on the surface with density by distance
 * from the Core, Dark ore inside Darkness, rare Light ore in plain stone (more of it near the Core).
 * Works on any seed and spreads the work over ticks (a few chunks per tick).
 */
public final class DarknessWorldgen {
    private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
    private static final LongOpenHashSet QUEUED = new LongOpenHashSet();
    private static int ruinCheck;

    public static void onChunkLoad(long chunkPos) {
        if (QUEUED.add(chunkPos)) QUEUE.enqueue(chunkPos);
    }

    public static void clear() {
        QUEUE.clear();
        QUEUED.clear();
    }

    private static boolean readyLogged;

    public static void tick(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.corePos == null) return;
        ServerLevel level = server.overworld();
        int budget = Config.DARKNESS_CHUNKS_PER_TICK.get();
        int guard = QUEUE.size();
        while (budget > 0 && !QUEUE.isEmpty() && guard-- > 0) {
            long l = QUEUE.dequeueLong();
            QUEUED.remove(l);
            if (state.darkenedChunks.contains(l)) continue;
            ChunkPos cp = new ChunkPos(l);
            if (!level.getChunkSource().hasChunk(cp.x, cp.z)) continue;
            convert(level, state, cp);
            state.darkenedChunks.add(l);
            state.setDirty();
            budget--;
        }
        if (++ruinCheck >= 100) {
            ruinCheck = 0;
            Ruins.tryBuild(level, state);
            Citadels.tryBuild(level, state);
            StarterGrove.tryRun(level, state);
            StarterGrove.herds(level, state);
            if (!readyLogged && server.isDedicatedServer()) {
                // The ruin and Citadel lines come after "Done" and look like a hang; say plainly that we're ready.
                readyLogged = true;
                String ip = server.getLocalIp() == null || server.getLocalIp().isEmpty() ? "localhost" : server.getLocalIp();
                com.snowikss.fadedworld.FadedWorld.LOGGER.info("Сервер готов и ждёт игроков. Заходи: Сетевая игра -> адрес {}:{} (с этого же компьютера: localhost)",
                        ip, server.getPort());
            }
        }
    }

    public static double density(double dist) {
        List<double[]> pts = new ArrayList<>();
        for (String s : Config.DARKNESS_DENSITY.get()) {
            String[] p = s.split(":");
            try {
                pts.add(new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1])});
            } catch (NumberFormatException ignored) {
            }
        }
        if (pts.isEmpty()) return 0;
        if (dist <= pts.get(0)[0]) return pts.get(0)[1];
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1), b = pts.get(i);
            if (dist <= b[0]) return Mth.lerp((dist - a[0]) / (b[0] - a[0]), a[1], b[1]);
        }
        return pts.get(pts.size() - 1)[1];
    }

    private static void convert(ServerLevel level, WorldState state, ChunkPos cp) {
        BlockPos c = state.corePos;
        long seed = level.getSeed();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = cp.getMinBlockX() + lx, z = cp.getMinBlockZ() + lz;
                double dx = x - c.getX(), dz = z - c.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                double dens = density(dist);
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                double n = noise(seed, x, z);
                boolean dark = dens > 0 && n < dens;
                if (dark) {
                    for (int d = 0; d < 5; d++) {
                        m.set(x, top - d, z);
                        BlockState s = level.getBlockState(m);
                        Block b = DarknessGrowth.darkFor(s);
                        if (b != null) {
                            boolean ore = b == ModBlocks.SHADED_STONE.get() && d >= 1 && hash(seed ^ 0x5EEDL, x, top - d, z) < 0.035 + dens * 0.04;
                            level.setBlock(m, ore ? ModBlocks.DARK_ORE.get().defaultBlockState() : b.defaultBlockState(), 2);
                        }
                    }
                }
                // Light ore: small pockets in plain stone, 4..24 blocks under the surface, rarer far from the Core.
                double lightChance = 0.0035 * Math.max(0.15, 1.0 - dist / 600.0);
                if (hash(seed ^ 0x116A7L, x, 0, z) < lightChance) {
                    int depth = 4 + (int) (hash(seed ^ 0xD3L, x, 1, z) * 20);
                    for (int i = 0; i < 3; i++) {
                        m.set(x + (i == 1 ? 1 : 0), top - depth - (i == 2 ? 1 : 0), z);
                        BlockState s = level.getBlockState(m);
                        if (s.is(Blocks.STONE) || s.is(Blocks.DEEPSLATE) || s.is(Blocks.ANDESITE) || s.is(Blocks.DIORITE) || s.is(Blocks.GRANITE)) {
                            level.setBlock(m, ModBlocks.LIGHT_ORE.get().defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }

    /** Smooth value noise in [0,1), cell size 7 blocks, so Darkness comes in patches. */
    static double noise(long seed, int x, int z) {
        double fx = x / 7.0, fz = z / 7.0;
        int x0 = Mth.floor(fx), z0 = Mth.floor(fz);
        double tx = fx - x0, tz = fz - z0;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        double a = hash(seed, x0, 0, z0), b = hash(seed, x0 + 1, 0, z0);
        double cc = hash(seed, x0, 0, z0 + 1), d = hash(seed, x0 + 1, 0, z0 + 1);
        return Mth.lerp(tz, Mth.lerp(tx, a, b), Mth.lerp(tx, cc, d));
    }

    static double hash(long seed, int x, int y, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    private DarknessWorldgen() {}
}
