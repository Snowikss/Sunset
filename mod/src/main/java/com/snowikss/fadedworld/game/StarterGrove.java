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
    /** Raise to run the check again once in worlds that were already checked (only adds, never touches what players built). */
    private static final int GROVE_REV = 2;
    private static int cachedLogs = -1;
    private static long cachedAt;

    public static void tryRun(ServerLevel level, WorldState state) {
        if (state.prelude || state.corePos == null) return; // the circle is not open yet
        // Wait until the Wall has stopped moving: a check while the circle was still opening saw a tiny ring and gave nothing.
        if (state.radius < state.targetRadius - 0.01 || state.radius < CoreManager.radii().get(0) - 0.01) return;
        if (state.corePos.equals(state.groveFor) && state.groveRev >= GROVE_REV) return;
        int r = scanRadius(state);
        BlockPos c = state.corePos;
        for (int[] d : new int[][]{{-r, -r}, {r, r}, {-r, r}, {r, -r}, {0, r}, {0, -r}, {r, 0}, {-r, 0}}) {
            if (!level.hasChunkAt(c.offset(d[0], 0, d[1]))) return;
        }
        state.groveFor = c.immutable();
        state.groveRev = GROVE_REV;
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
                // in a tall forest the top of the leaves is far above the ground
                for (int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 12; y <= top; y++) {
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
        // Water goes first: it needs the flattest ground, and trees would take all of it.
        if (!water) {
            for (BlockPos g : spots) {
                if (!pond(level, g, false)) continue;
                used.add(g);
                ponds++;
                break;
            }
            // Hilly or broken land: any wild ground will do, with a bank of soil where the edge is missing.
            for (int d = 5; d < r && ponds == 0; d++) {
                for (int i = 0; i < 24 && ponds == 0; i++) {
                    double a = i * Math.PI / 12;
                    BlockPos g = soil(level, c.getX() + (int) Math.round(Math.cos(a) * d), c.getZ() + (int) Math.round(Math.sin(a) * d));
                    if (!pond(level, g, true)) continue;
                    used.add(g);
                    ponds++;
                }
            }
        }
        // a circle with one lonely tree is as bad as none: top it up to about five
        if (logs < 40) {
            var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(TreeFeatures.OAK);
            for (BlockPos g : spots) {
                if (trees >= Math.max(1, Math.min(6, (40 - logs + 5) / 6)) || feature.isEmpty()) break;
                if (!far(used, g, 5)) continue;
                // sand, stone or snow under a tree: put a patch of soil first (the tree needs it)
                if (!level.getBlockState(g).is(Blocks.GRASS_BLOCK) && !level.getBlockState(g).is(Blocks.PODZOL)) {
                    level.setBlock(g, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    level.setBlock(g.below(), Blocks.DIRT.defaultBlockState(), 3);
                }
                clearPlants(level, g);
                if (feature.get().value().place(level, level.getChunkSource().getGenerator(), rnd, g.above())) {
                    used.add(g);
                    trees++;
                }
            }
        }
        AABB box = new AABB(c).inflate(r, 24, r);
        int have = level.getEntitiesOfClass(Animal.class, box).size();
        if (have < 4) {
            EntityType<?>[] kinds = {EntityType.COW, EntityType.COW, EntityType.CHICKEN, EntityType.CHICKEN};
            for (BlockPos g : spots) {
                if (animals >= kinds.length - have) break;
                if (!far(used, g, 2)) continue;
                if (kinds[animals].spawn(level, g.above(), MobSpawnType.EVENT) != null) animals++;
                used.add(g);
            }
        }
        cachedLogs = -1;
        FadedWorld.LOGGER.info("Starter circle at {}: logs {}, water {}, free spots {} -> trees +{}, pond +{}, animals +{}", c, logs, water, spots.size(), trees, ponds, animals);
        int logsNow = 0;
        boolean waterNow = false;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 12; y <= top; y++) {
                    BlockState bs = level.getBlockState(new BlockPos(x, y, z));
                    if (bs.is(BlockTags.LOGS)) logsNow++;
                    if (bs.is(Blocks.WATER)) waterNow = true;
                }
            }
        }
        FadedWorld.LOGGER.info("Starter circle ready: radius {}, logs {}, water {}, animals {}", r, logsNow, waterNow,
                level.getEntitiesOfClass(Animal.class, box).size());
    }

    /** A tree does not grow through snow or a sick plant: takes away whatever small thing stands on its spot. */
    private static void clearPlants(ServerLevel level, BlockPos g) {
        for (BlockPos b : BlockPos.betweenClosed(g.offset(-1, 1, -1), g.offset(1, 7, 1))) {
            BlockState st = level.getBlockState(b);
            if (!st.isAir() && !st.is(BlockTags.LEAVES) && natural(Blight.healed(st)) && st.getFluidState().isEmpty()
                    && st.getCollisionShape(level, b).isEmpty()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 18);
        }
    }

    /** Digs a 2x2 pond at the ground level of g. A loose one may stand on a slope: missing parts of its edge are made of soil. */
    private static boolean pond(ServerLevel level, BlockPos g, boolean loose) {
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean inside = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                BlockPos q = g.offset(dx, 0, dz);
                if (!loose) {
                    if (inside && !untouched(level, q) || !level.getBlockState(q).isSolidRender(level, q)) return false;
                    continue;
                }
                for (int dy = -1; dy <= 3; dy++) {
                    BlockState st = Blight.healed(level.getBlockState(q.above(dy)));
                    if (!natural(st) || st.is(BlockTags.LOGS) || !st.getFluidState().isEmpty()) return false;
                    if (inside && dy >= 2 && !st.getCollisionShape(level, q.above(dy)).isEmpty() && !st.is(BlockTags.LEAVES)) return false; // deep in a hill
                }
            }
        }
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean inside = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                BlockPos q = g.offset(dx, 0, dz);
                BlockPos wall = inside ? q.below() : q;
                if (!level.getBlockState(wall).isSolidRender(level, wall)) level.setBlock(wall, Blocks.DIRT.defaultBlockState(), 3);
            }
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                level.setBlock(g.offset(dx, 1, dz), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(g.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), 3);
            }
        }
        return true;
    }

    private static boolean far(List<BlockPos> used, BlockPos p, int d) {
        for (BlockPos u : used) if (u.distManhattan(p) < d * 2 && Math.abs(u.getX() - p.getX()) < d && Math.abs(u.getZ() - p.getZ()) < d) return false;
        return true;
    }

    /** Grass or dirt on top, and nothing the players made or dug within 2 blocks around and 4 above. */
    private static boolean untouched(ServerLevel level, BlockPos ground) {
        BlockState g = level.getBlockState(ground);
        if (Blight.is(g)) g = Blight.healed(g); // land the light has only just reached may still be sick
        if (!g.is(BlockTags.DIRT) && !g.is(BlockTags.SAND) && !g.is(Blocks.GRAVEL) && !g.is(Blocks.SNOW_BLOCK)
                && !g.is(BlockTags.BASE_STONE_OVERWORLD)) return false;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos col = ground.offset(dx, 0, dz);
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ()) - 1;
                if (Math.abs(h - ground.getY()) > 1) return false; // a pit, a wall or a cliff
                for (int dy = -2; dy <= 4; dy++) {
                    BlockState st = level.getBlockState(col.above(dy));
                    if (Blight.is(st)) st = Blight.healed(st);
                    if (!natural(st)) return false;
                }
            }
        }
        return true;
    }

    private static boolean natural(BlockState s) {
        return s.isAir() || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)
                || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.REPLACEABLE)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.WATER) || s.is(Blocks.SNOW) || s.is(Blocks.CLAY)
                || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES)
                || s.is(Blocks.BAMBOO) || s.is(Blocks.MELON) || s.is(Blocks.PUMPKIN) || s.is(Blocks.COCOA) || s.is(Blocks.VINE)
                || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.CACTUS)
                || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MOSS_CARPET) || s.is(BlockTags.SAPLINGS)
                || s.is(Blocks.MUD) || s.is(Blocks.ICE) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.LILY_PAD) || s.is(Blocks.BIG_DRIPLEAF)
                || s.is(Blocks.BIG_DRIPLEAF_STEM) || s.is(Blocks.SMALL_DRIPLEAF) || s.is(Blocks.AZALEA) || s.is(Blocks.FLOWERING_AZALEA);
    }

    // ------------------------------------------------------------------ animals come back

    /** Cap of animals in the circle: no free farm. */
    private static int cap(WorldState s) {
        return 6 + s.stage * 2;
    }

    /** After an ignition a few animals wander into the newly lit ground. */
    public static void onIgnition(WorldState s) {
        s.herdPending = Math.min(6, s.herdPending + 2 + new java.util.Random().nextInt(2) * 2);
        s.veinPending = true;
        s.setDirty();
    }

    /**
     * Every 5 s (from DarknessWorldgen): brings the pending animals in pairs, and a pair now and then when the circle has
     * had none for 20 minutes. Only on untouched wild ground, away from what players built, out of a player's sight-line
     * (no one within 12 blocks), and the kind fits the biome.
     */
    public static void herds(ServerLevel level, WorldState s) {
        if (s.prelude) return;
        if (s.corePos == null || !s.corePos.equals(s.groveFor) || level.players().isEmpty()) return;
        if (s.veinPending && s.radius >= s.targetRadius - 0.5) placeVein(level, s);
        double r = s.radius;
        BlockPos c = s.corePos;
        int n = level.getEntitiesOfClass(Animal.class, new AABB(c).inflate(r, 32, r),
                a -> FOOD.contains(a.getType()) && Border.distToCenter(s, a.position()) < r).size();
        long now = level.getGameTime();
        if (n > 0) {
            s.herdEmptySince = 0;
        } else if (s.herdEmptySince == 0) {
            s.herdEmptySince = now;
        } else if (now - s.herdEmptySince > 20 * 60 * 20) {
            s.herdEmptySince = now;
            s.herdPending = Math.max(s.herdPending, 2);
            s.setDirty();
        }
        if (s.herdPending <= 0) return;
        if (n >= cap(s)) {
            if (now - lastWhy > 1200) {
                lastWhy = now;
                FadedWorld.LOGGER.info("Animals wait outside: {} in the circle are enough", n);
            }
            return;
        }
        RandomSource rnd = level.getRandom();
        double inner = Math.max(8, r * 0.55), outer = r - 2;
        if (outer <= inner) inner = Math.max(6, outer - 4);
        int[] why = new int[4]; // unloaded, ground, player near, spawn failed
        for (int tries = 0; tries < 24; tries++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = inner + rnd.nextDouble() * Math.max(1, outer - inner);
            int x = (int) Math.floor(c.getX() + 0.5 + Math.cos(a) * d), z = (int) Math.floor(c.getZ() + 0.5 + Math.sin(a) * d);
            BlockPos ground = new BlockPos(x, 0, z);
            if (!level.hasChunkAt(ground)) { why[0]++; continue; }
            ground = soil(level, x, z);
            // Strict 5x5 first; after a few misses a looser 3x3 patch (still nothing built by players).
            boolean ok = tries < 8 ? untouched(level, ground) : roughlyWild(level, ground);
            if (!ok) { why[1]++; continue; }
            if (level.getNearestPlayer(x + 0.5, ground.getY(), z + 0.5, 12, false) != null) { why[2]++; continue; }
            EntityType<?> kind = kindFor(level, ground, rnd);
            int made = 0;
            for (int i = 0; i < 2; i++) {
                if (kind.spawn(level, ground.above().offset(i, 0, 0), MobSpawnType.NATURAL) != null) made++;
            }
            if (made == 0) { why[3]++; continue; }
            s.herdPending = Math.max(0, s.herdPending - 2);
            s.setDirty();
            FadedWorld.LOGGER.info("Animals came into the light: 2 x {} at {}", EntityType.getKey(kind), ground);
            return;
        }
        if (now - lastWhy > 1200) {
            lastWhy = now;
            FadedWorld.LOGGER.info("Animals could not come yet ({} waiting, {} in circle): chunk not loaded {}, no wild ground {}, player near {}, spawn failed {}",
                    s.herdPending, n, why[0], why[1], why[2], why[3]);
        }
    }

    /** Wild ground in the light where nobody looks, for animals of our own; null if there is none just now. */
    static BlockPos meadow(ServerLevel level, WorldState s) {
        RandomSource rnd = level.getRandom();
        double outer = Math.max(7, CoreManager.safeRadius(s, s.radius) - 3), inner = Math.max(6, outer * 0.5);
        for (int tries = 0; tries < 24; tries++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = inner + rnd.nextDouble() * Math.max(1, outer - inner);
            int x = (int) Math.floor(s.corePos.getX() + 0.5 + Math.cos(a) * d), z = (int) Math.floor(s.corePos.getZ() + 0.5 + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos ground = soil(level, x, z);
            if ((tries < 8 ? untouched(level, ground) : roughlyWild(level, ground)) && level.getNearestPlayer(x + 0.5, ground.getY(), z + 0.5, 10, false) == null) return ground;
        }
        return null;
    }

    private static long lastWhy;

    /** The real ground under bamboo, cane, melons and the like (the height map stops on top of them). */
    private static BlockPos soil(ServerLevel level, int x, int z) {
        BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        for (int i = 0; i < 16; i++) {
            BlockState b = level.getBlockState(p);
            if (b.is(BlockTags.DIRT) || b.is(BlockTags.SAND) || b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(Blocks.SNOW_BLOCK)
                    || !natural(b) || b.is(BlockTags.LOGS)) return p;
            p = p.below();
        }
        return p;
    }
    private static final java.util.Set<EntityType<?>> FOOD = java.util.Set.of(EntityType.COW, EntityType.SHEEP, EntityType.PIG,
            EntityType.CHICKEN, EntityType.RABBIT, EntityType.GOAT, EntityType.MOOSHROOM);

    /** Looser ground for animals: solid natural top, 3x3 within 2 blocks of height, nothing made by players above. */
    private static boolean roughlyWild(ServerLevel level, BlockPos ground) {
        BlockState g = level.getBlockState(ground);
        if (!(g.is(BlockTags.DIRT) || g.is(BlockTags.SAND) || g.is(Blocks.SNOW_BLOCK) || g.is(BlockTags.BASE_STONE_OVERWORLD))) return false;
        if (!level.getFluidState(ground.above()).isEmpty()) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos col = ground.offset(dx, 0, dz);
                int h = soil(level, col.getX(), col.getZ()).getY();
                if (Math.abs(h - ground.getY()) > 2) return false;
                for (int dy = 0; dy <= 3; dy++) if (!natural(level.getBlockState(col.above(dy)))) return false;
            }
        }
        return true;
    }

    /**
     * A small vein of Darkness ore just inside the Wall, its top block showing: enough shards (4 blocks, 1-2 each) for
     * a first Dark lantern without luck with shadows. Laid at the start and after every ignition, on wild ground only.
     */
    private static void placeVein(ServerLevel level, WorldState s) {
        RandomSource rnd = level.getRandom();
        BlockPos c = s.corePos;
        double r = s.radius;
        for (int tries = 0; tries < 30; tries++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = Math.max(6, r - 2 - rnd.nextDouble() * 4);
            int x = (int) Math.floor(c.getX() + 0.5 + Math.cos(a) * d), z = (int) Math.floor(c.getZ() + 0.5 + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos g = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            BlockState top = level.getBlockState(g);
            if (!untouched(level, g) && !top.is(BlockTags.BASE_STONE_OVERWORLD)) continue;
            BlockState ore = com.snowikss.fadedworld.registry.ModBlocks.DARK_ORE.get().defaultBlockState();
            for (BlockPos q : new BlockPos[]{g, g.below(), g.below().east(), g.below(2)}) level.setBlock(q, ore, 3);
            s.veinPending = false;
            s.setDirty();
            FadedWorld.LOGGER.info("Darkness ore vein laid at {}", g);
            return;
        }
    }

    /** A creature of this biome, weighted like the world does it; farm animals if the biome has none. */
    private static EntityType<?> kindFor(ServerLevel level, BlockPos at, RandomSource rnd) {
        var list = level.getBiome(at).value().getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.CREATURE);
        List<net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData> ok = new ArrayList<>();
        for (var sd : list.unwrap()) {
            if (sd.type == EntityType.COW || sd.type == EntityType.SHEEP || sd.type == EntityType.PIG || sd.type == EntityType.CHICKEN
                    || sd.type == EntityType.RABBIT || sd.type == EntityType.GOAT) ok.add(sd);
        }
        if (!ok.isEmpty()) {
            int total = 0;
            for (var sd : ok) total += sd.getWeight().asInt();
            int pick = rnd.nextInt(Math.max(1, total));
            for (var sd : ok) {
                pick -= sd.getWeight().asInt();
                if (pick < 0) return sd.type;
            }
        }
        EntityType<?>[] farm = {EntityType.COW, EntityType.SHEEP, EntityType.PIG, EntityType.CHICKEN};
        return farm[rnd.nextInt(farm.length)];
    }

    /** Logs in the light circle (cached a minute): tasks that need trees are skipped while there are none. */
    public static int logsInCircle(ServerLevel level, WorldState state) {
        long now = System.currentTimeMillis();
        if (cachedLogs >= 0 && now - cachedAt < 60_000) return cachedLogs;
        int r = scanRadius(state), n = 0;
        BlockPos c = state.corePos;
        if (c == null) return 0;
        for (int dx = -r; dx <= r && n < 400; dx++) {
            for (int dz = -r; dz <= r && n < 400; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top - 10; y <= top && n < 400; y++) if (level.getBlockState(new BlockPos(x, y, z)).is(BlockTags.LOGS)) n++;
            }
        }
        cachedLogs = n;
        cachedAt = now;
        return n;
    }

    private StarterGrove() {}
}
