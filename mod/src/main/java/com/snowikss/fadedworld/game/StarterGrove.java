package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * The starting circle always has what a normal start needs: a few trees, a little water, some animals.
 * Checked once per Core spot (again after /core move). Never builds on or next to anything the players made.
 */
public final class StarterGrove {
    private static final int SCAN = 30;
    private static int cachedLogs = -1;
    private static long cachedAt;

    public static void tryRun(ServerLevel level, WorldState state) {
        if (state.corePos == null || state.corePos.equals(state.groveFor)) return;
        int r = scanRadius(state);
        BlockPos c = state.corePos;
        for (int[] d : new int[][]{{-r, -r}, {r, r}, {-r, r}, {r, -r}, {0, r}, {0, -r}, {r, 0}, {-r, 0}}) {
            if (!level.hasChunkAt(c.offset(d[0], 0, d[1]))) return;
        }
        state.groveFor = c.immutable();
        state.setDirty();
        try {
            run(level, state, r);
        } catch (Exception e) {
            FadedWorld.LOGGER.error("Starter grove check failed", e);
        }
    }

    private static int scanRadius(WorldState state) {
        return (int) Math.max(8, Math.min(SCAN, state.radius - 2));
    }

    private static void run(ServerLevel level, WorldState state, int r) {
        BlockPos c = state.corePos;
        int logs = 0;
        boolean water = false;
        List<BlockPos> spots = new ArrayList<>();
        double safe = CoreManager.safeRadius(state, state.radius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top - 12; y <= top; y++) {
                    BlockState bs = level.getBlockState(new BlockPos(x, y, z));
                    if (bs.is(BlockTags.LOGS)) logs++;
                    if (bs.is(Blocks.WATER)) water = true;
                }
                if (d >= 6 && d <= Math.min(r - 2, Math.max(9, safe + 4)) && (dx % 2 == 0) && (dz % 2 == 0)) {
                    BlockPos ground = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
                    if (untouched(level, ground)) spots.add(ground);
                }
            }
        }
        RandomSource rnd = level.getRandom();
        java.util.Collections.shuffle(spots, new java.util.Random(level.getSeed() ^ c.asLong()));
        int trees = 0, ponds = 0, animals = 0;
        List<BlockPos> used = new ArrayList<>();
        if (logs < 12) {
            var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(TreeFeatures.OAK);
            for (BlockPos g : spots) {
                if (trees >= 3 || feature.isEmpty()) break;
                if (far(used, g, 5) && feature.get().value().place(level, level.getChunkSource().getGenerator(), rnd, g.above())) {
                    used.add(g);
                    trees++;
                }
            }
        }
        if (!water) {
            for (BlockPos g : spots) {
                if (!far(used, g, 4)) continue;
                boolean ok = true;
                for (int dx = 0; dx <= 1 && ok; dx++) for (int dz = 0; dz <= 1 && ok; dz++) ok = untouched(level, g.offset(dx, 0, dz))
                        && level.getBlockState(g.offset(dx, 0, dz)).isSolidRender(level, g.offset(dx, 0, dz));
                if (!ok) continue;
                for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                    level.setBlock(g.offset(dx, 1, dz), Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(g.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), 3);
                }
                used.add(g);
                ponds++;
                break;
            }
        }
        AABB box = new AABB(c).inflate(r, 24, r);
        if (level.getEntitiesOfClass(Animal.class, box).isEmpty()) {
            EntityType<?>[] kinds = {EntityType.COW, EntityType.COW, EntityType.CHICKEN, EntityType.CHICKEN};
            for (BlockPos g : spots) {
                if (animals >= kinds.length) break;
                if (!far(used, g, 2)) continue;
                if (kinds[animals].spawn(level, g.above(), MobSpawnType.EVENT) != null) animals++;
                used.add(g);
            }
        }
        cachedLogs = -1;
        FadedWorld.LOGGER.info("Starter circle at {}: logs {}, water {} -> trees +{}, pond +{}, animals +{}", c, logs, water, trees, ponds, animals);
    }

    private static boolean far(List<BlockPos> used, BlockPos p, int d) {
        for (BlockPos u : used) if (u.distManhattan(p) < d * 2 && Math.abs(u.getX() - p.getX()) < d && Math.abs(u.getZ() - p.getZ()) < d) return false;
        return true;
    }

    /** Grass or dirt on top, and nothing the players made or dug within 2 blocks around and 4 above. */
    private static boolean untouched(ServerLevel level, BlockPos ground) {
        BlockState g = level.getBlockState(ground);
        if (!g.is(Blocks.GRASS_BLOCK) && !g.is(Blocks.DIRT) && !g.is(Blocks.PODZOL)) return false;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos col = ground.offset(dx, 0, dz);
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ()) - 1;
                if (Math.abs(h - ground.getY()) > 1) return false; // a pit, a wall or a cliff
                for (int dy = -2; dy <= 4; dy++) {
                    if (!natural(level.getBlockState(col.above(dy)))) return false;
                }
            }
        }
        return true;
    }

    private static boolean natural(BlockState s) {
        return s.isAir() || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)
                || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.REPLACEABLE)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.WATER) || s.is(Blocks.SNOW) || s.is(Blocks.CLAY)
                || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES);
    }

    /** Logs in the light circle (cached a minute): tasks that need trees are skipped while there are none. */
    public static int logsInCircle(ServerLevel level, WorldState state) {
        long now = System.currentTimeMillis();
        if (cachedLogs >= 0 && now - cachedAt < 60_000) return cachedLogs;
        int r = scanRadius(state), n = 0;
        BlockPos c = state.corePos;
        if (c == null) return 0;
        for (int dx = -r; dx <= r && n < 4; dx++) {
            for (int dz = -r; dz <= r && n < 4; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top - 10; y <= top && n < 4; y++) if (level.getBlockState(new BlockPos(x, y, z)).is(BlockTags.LOGS)) n++;
            }
        }
        cachedLogs = n;
        cachedAt = now;
        return n;
    }

    private StarterGrove() {}
}
