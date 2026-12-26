package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModParticles;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * The land beyond the Wall is sick: ground, trees and plants, more of it the farther from the light. When the light grows over it,
 * everything turns back into exactly what it was, right behind the moving edge.
 * Each chunk remembers how far the light reached when it was last looked at, so worlds made before this work too, and chunks that were
 * asleep catch up when they load. Only wild blocks change; the work is spread over ticks.
 */
public final class Blight {
    private static final int COLUMNS_PER_TICK = 48, HEAL_COLUMNS = 240, FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final long PATCHES = 0xB119D7L, WORSE = 0x5EC0DL, GROWTHS = 0x7A11L, MIX = 0x31BEDL, ROCKS = 0x20C5L;

    private static final LongOpenHashSet LIVE = new LongOpenHashSet(), QUEUED = new LongOpenHashSet();
    private static final LongArrayFIFOQueue QUEUE = new LongArrayFIFOQueue();
    private static Job job;
    private static boolean pending = true;
    private static int ticks;

    /** One chunk being infected; the light is remembered from the start, whatever it covers meanwhile is healed by the next wave. */
    private static final class Job {
        final LevelChunk chunk;
        final double light;
        final List<int[]> clean;      // x, z, radius: circles that stay as they are
        final boolean remix;          // nothing new gets sick, only what already is gets its present look
        int column;

        Job(LevelChunk chunk, double light, List<int[]> clean, boolean remix) {
            this.remix = remix;
            this.chunk = chunk;
            this.light = light;
            this.clean = clean;
        }
    }

    public static final class Data extends SavedData {
        final Long2FloatOpenHashMap seen = new Long2FloatOpenHashMap();
        /** Chunks that got sick before the ground was mixed. */
        final LongOpenHashSet remix = new LongOpenHashSet();
        BlockPos core;
        double light;

        Data() {
            seen.defaultReturnValue(-1);
        }

        static Data load(CompoundTag t) {
            Data d = new Data();
            if (t.contains("core")) d.core = NbtUtils.readBlockPos(t.getCompound("core"));
            d.light = t.getDouble("light");
            long[] at = t.getLongArray("chunks");
            int[] r = t.getIntArray("reach");
            for (int i = 0; i < Math.min(at.length, r.length); i++) d.seen.put(at[i], Float.intBitsToFloat(r[i]));
            if (t.getInt("version") < 2) d.remix.addAll(d.seen.keySet());
            else for (long l : t.getLongArray("remix")) d.remix.add(l);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            if (core != null) t.put("core", NbtUtils.writeBlockPos(core));
            t.putDouble("light", light);
            long[] at = new long[seen.size()];
            int[] r = new int[at.length];
            int i = 0;
            for (Long2FloatMap.Entry e : seen.long2FloatEntrySet()) {
                at[i] = e.getLongKey();
                r[i++] = Float.floatToIntBits(e.getFloatValue());
            }
            t.putLongArray("chunks", at);
            t.putIntArray("reach", r);
            t.putInt("version", 2);
            t.putLongArray("remix", remix.toLongArray());
            return t;
        }
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "fadedworld_blight");
    }

    // ------------------------------------------------------------------ what turns into what

    private static final Map<Block, BiFunction<BlockState, Boolean, BlockState>> SICK = new HashMap<>();

    private static void fill() {
        for (var k : BlightBlocks.Soil.values()) SICK.put(k.block(), (s, h) -> ModBlocks.SICK_SOIL.get().defaultBlockState().setValue(BlightBlocks.SOIL, k).setValue(BlightBlocks.HEAVY, h));
        for (var k : BlightBlocks.Loose.values()) SICK.put(k.block(), (s, h) -> ModBlocks.SICK_SAND.get().defaultBlockState().setValue(BlightBlocks.LOOSE, k).setValue(BlightBlocks.HEAVY, h));
        for (var k : BlightBlocks.Rock.values()) SICK.put(k.block(), (s, h) -> ModBlocks.SICK_STONE.get().defaultBlockState().setValue(BlightBlocks.ROCK, k).setValue(BlightBlocks.HEAVY, h));
        for (var k : BlightBlocks.Trunk.values()) SICK.put(k.block(), (s, h) -> ModBlocks.SICK_LOG.get().defaultBlockState().setValue(BlightBlocks.TRUNK, k).setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS)));
        for (var k : BlightBlocks.Leaf.values()) SICK.put(k.block(), (s, h) -> BlightBlocks.SickLeaves.leaves(ModBlocks.SICK_LEAVES.get().defaultBlockState().setValue(BlightBlocks.LEAF, k), s));
        SICK.put(Blocks.VINE, (s, h) -> BlightBlocks.SickVine.vine(ModBlocks.SICK_VINE.get().defaultBlockState(), s));
        for (var k : BlightBlocks.Herb.values()) if (k.block() != Blocks.AIR) SICK.put(k.block(), (s, h) -> ModBlocks.SICK_HERB.get().defaultBlockState().setValue(BlightBlocks.HERB, k));
        for (var k : BlightBlocks.TallHerb.values()) SICK.put(k.block(), (s, h) -> ModBlocks.SICK_TALL_HERB.get().defaultBlockState().setValue(BlightBlocks.TALL_HERB, k)
                .setValue(BlightBlocks.SickTallHerb.HALF, s.getValue(DoublePlantBlock.HALF)));
    }

    /** The sick look of a block, or null when it never gets sick. */
    private static BlockState sick(BlockState s, boolean heavy) {
        if (SICK.isEmpty()) fill();
        var f = SICK.get(s.getBlock());
        return f == null ? null : f.apply(s, heavy);
    }

    public static boolean is(BlockState s) {
        return s.getBlock() instanceof BlightBlocks.Infected;
    }

    /** What the block is under the sickness; a healthy one is returned as it is. */
    public static BlockState healed(BlockState s) {
        return s.getBlock() instanceof BlightBlocks.Infected i ? i.healed(s) : s;
    }

    /** Heals one block for good. */
    static void heal(ServerLevel level, BlockPos pos, BlockState s) {
        BlockState to = healed(s);
        if (to.hasProperty(BlockStateProperties.SNOWY)) to = to.setValue(BlockStateProperties.SNOWY, level.getBlockState(pos.above()).is(BlockTags.SNOW));
        level.setBlock(pos, to, FLAGS);
    }

    // ------------------------------------------------------------------ time

    public static void onChunkLoad(long chunk) {
        LIVE.add(chunk);
        if (QUEUED.add(chunk)) QUEUE.enqueue(chunk);
        pending = true;
    }

    public static void onChunkUnload(long chunk) {
        LIVE.remove(chunk);
    }

    public static void clear() {
        LIVE.clear();
        QUEUED.clear();
        QUEUE.clear();
        job = null;
        pending = true;
    }

    /** A light dimmed for one night does not make the land sick again. While it returns or grows, only the real edge heals. */
    private static double light(WorldState s, Data d) {
        return Math.max(Math.max(s.radius, s.nightShrink), Math.min(s.targetRadius, d.light));
    }

    public static void tick(MinecraftServer server) {
        if (!Config.BLIGHT.get()) return;
        WorldState state = WorldState.get(server);
        if (state.corePos == null || state.radius <= 0) return;
        ServerLevel level = server.overworld();
        Data d = data(level);
        double light = light(state, d);
        if (!state.corePos.equals(d.core) || light < d.light - 0.5) {
            // The Core stands somewhere else (or began anew): look at everything again.
            d.core = state.corePos;
            d.light = light;
            d.seen.clear();
            d.remix.clear();
            d.setDirty();
            job = null;
            for (long l : LIVE.toLongArray()) if (QUEUED.add(l)) QUEUE.enqueue(l);
        } else if (light > d.light) {
            d.light = light;
            d.setDirty();
            pending = true;
        }
        if (pending && ++ticks % 2 == 0) wave(level, d);
        infectSome(level, state, d);
    }

    /** Rounded down: a float a hair above the real distance would skip the columns that lie exactly on it. */
    private static float reach(double light) {
        return Math.nextDown((float) light);
    }

    /** Chunks which the light has newly reached turn back. */
    private static void wave(ServerLevel level, Data d) {
        pending = false;
        int budget = HEAL_COLUMNS;
        for (long l : LIVE.toLongArray()) {
            float from = d.seen.get(l);
            if (from < 0 || from >= d.light) continue;
            int x0 = ChunkPos.getX(l) << 4, z0 = ChunkPos.getZ(l) << 4;
            double cx = d.core.getX(), cz = d.core.getZ();
            double nx = Mth.clamp(cx, x0, x0 + 15) - cx, nz = Mth.clamp(cz, z0, z0 + 15) - cz;
            double fx = Math.max(Math.abs(x0 - cx), Math.abs(x0 + 15 - cx)), fz = Math.max(Math.abs(z0 - cz), Math.abs(z0 + 15 - cz));
            if (nx * nx + nz * nz > d.light * d.light || fx * fx + fz * fz <= from * from) continue;
            LevelChunk chunk = level.getChunkSource().getChunkNow(x0 >> 4, z0 >> 4);
            if (chunk == null) continue;
            if (budget <= 0) {
                pending = true;
                return;
            }
            budget -= healChunk(level, chunk, d.core, from, d.light, true);
            d.seen.put(l, reach(d.light));
            d.setDirty();
        }
    }

    /** Heals the columns between two distances from the Core. Returns how many columns had something to heal. */
    private static int healChunk(ServerLevel level, LevelChunk chunk, BlockPos core, double from, double to, boolean show) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ(), n = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        boolean[] columns = null;
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection sec = chunk.getSection(i);
            if (sec.hasOnlyAir() || !sec.maybeHas(Blight::is)) continue;
            int y0 = chunk.getSectionYFromSectionIndex(i) << 4;
            if (columns == null) {
                columns = new boolean[256];
                for (int c = 0; c < 256; c++) {
                    double dx = x0 + (c & 15) - core.getX(), dz = z0 + (c >> 4) - core.getZ(), q = dx * dx + dz * dz;
                    columns[c] = q <= to * to && (from <= 0 || q > from * from);
                }
            }
            for (int c = 0; c < 256; c++) {
                if (!columns[c]) continue;
                boolean any = false;
                for (int y = 0; y < 16; y++) {
                    BlockState s = sec.getBlockState(c & 15, y, c >> 4);
                    if (!is(s)) continue;
                    heal(level, m.set(x0 + (c & 15), y0 + y, z0 + (c >> 4)), s);
                    any = true;
                }
                if (!any) continue;
                n++;
                if (show && level.random.nextInt(9) == 0) {
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX(), m.getZ());
                    level.sendParticles(ModParticles.LIGHT_MOTE.get(), m.getX() + 0.5, top + 0.4, m.getZ() + 0.5, 2, 0.4, 0.3, 0.4, 0.01);
                }
            }
        }
        return n;
    }

    private static void infectSome(ServerLevel level, WorldState state, Data d) {
        for (int tries = 8; job == null && tries > 0 && !QUEUE.isEmpty(); tries--) {
            long l = QUEUE.dequeueLong();
            QUEUED.remove(l);
            boolean remix = d.remix.contains(l);
            if (d.seen.get(l) >= 0 && !remix) continue;
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(l), ChunkPos.getZ(l));
            if (chunk == null) continue;       // comes again when it loads
            if (!state.darkenedChunks.contains(l) || !neighbours(level, chunk.getPos())) {
                if (QUEUED.add(l)) QUEUE.enqueue(l);
                continue;
            }
            if (!remix) healChunk(level, chunk, d.core, -1, d.light, false);
            job = new Job(chunk, d.light, clean(level, state, chunk.getPos()), remix);
        }
        if (job == null) return;
        ChunkPos cp = job.chunk.getPos();
        if (level.getChunkSource().getChunkNow(cp.x, cp.z) != job.chunk || !neighbours(level, cp)) {
            job = null;
            if (LIVE.contains(cp.toLong()) && QUEUED.add(cp.toLong())) QUEUE.enqueue(cp.toLong());
            return;
        }
        for (int i = 0; i < COLUMNS_PER_TICK && job.column < 256; i++, job.column++) infectColumn(level, job, d.core, job.column);
        if (job.column < 256) return;
        if (job.remix) d.remix.remove(cp.toLong());
        else d.seen.put(cp.toLong(), reach(job.light));
        d.setDirty();
        pending = true;
        job = null;
    }

    /** Trees are looked at two blocks around, so the chunks next to this one must be there. */
    private static boolean neighbours(ServerLevel level, ChunkPos c) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (level.getChunkSource().getChunkNow(c.x + x, c.z + z) == null) return false;
        return true;
    }

    // ------------------------------------------------------------------ the sickness

    /** Places that keep their own ground: outposts of light, the place beyond the Wall, and wherever a Keeper has put a chest or a furnace. */
    private static List<int[]> clean(ServerLevel level, WorldState s, ChunkPos cp) {
        List<int[]> sites = new ArrayList<>(), out = new ArrayList<>();
        for (Ruins.Site r : Ruins.sites()) add(sites, Ruins.position(level, s, r), 7);
        for (int i = 0; i < Citadels.count(); i++) {
            BlockPos p = Citadels.position(level, s, i);
            add(sites, p, 14);
            if (Citadels.taken(s, i)) add(out, p, 20);
        }
        if (s.keySite != null) add(sites, s.keySite, 7);
        for (int[] h : Holds.circles(level)) {
            sites.add(h);
            out.add(h);
        }
        BlockPos quiet = Quiet.center(s);
        if (quiet != null) add(out, quiet, Quiet.RADIUS + 1);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            LevelChunk c = level.getChunkSource().getChunkNow(cp.x + x, cp.z + z);
            if (c == null) continue;
            for (BlockPos b : c.getBlockEntities().keySet()) {
                if (buried(c, b) || inside(sites, b.getX(), b.getZ())
                        || c.getBlockState(b).is(Blocks.BEE_NEST) || c.getBlockState(b).is(Blocks.SPAWNER)) continue;      // the world put these here itself
                add(out, b, 5);
            }
        }
        return out;
    }

    /** Under natural ground, like a dungeon. A chest in a tall house or under a big tree is not: only roofs, trunks and air are above it. */
    private static boolean buried(LevelChunk c, BlockPos b) {
        BlockPos.MutableBlockPos m = b.mutable();
        for (int top = c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() & 15, b.getZ() & 15); m.getY() < top; ) {
            BlockState s = healed(c.getBlockState(m.move(0, 1, 0)));
            if (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL)) return true;
        }
        return false;
    }

    private static void add(List<int[]> list, BlockPos p, int r) {
        list.add(new int[]{p.getX(), p.getZ(), r});
    }

    private static boolean inside(List<int[]> circles, int x, int z) {
        for (int[] c : circles) if ((x - c[0]) * (x - c[0]) + (z - c[1]) * (z - c[1]) <= c[2] * c[2]) return true;
        return false;
    }

    private static void infectColumn(ServerLevel level, Job j, BlockPos core, int column) {
        int x = j.chunk.getPos().getMinBlockX() + (column & 15), z = j.chunk.getPos().getMinBlockZ() + (column >> 4);
        double dx = x - core.getX(), dz = z - core.getZ(), beyond = Math.sqrt(dx * dx + dz * dz) - j.light;
        if (beyond <= 0.5) return;
        long seed = level.getSeed();
        if (!j.remix && DarknessWorldgen.noise(seed ^ PATCHES, x, z) >= 0.66 + 0.34 * Math.min(1, beyond / 32) || inside(j.clean, x, z)) return;
        boolean heavy = DarknessWorldgen.noise(seed ^ WORSE, x, z) < Mth.clamp(0.25 + beyond / 90, 0, 0.8);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z);
        boolean tree = false, shade = false;
        for (int steps = 0; steps < 60 && m.getY() > level.getMinBuildHeight() + 4; steps++, m.move(0, -1, 0)) {
            BlockState s = j.chunk.getBlockState(m);
            if (s.isAir()) {
                tree = false;
                continue;
            }
            if (s.getBlock() instanceof DarknessBlock) return;
            shade |= s.is(BlockTags.LEAVES);
            if (s.getBlock() instanceof BlightBlocks.Ground<?>) {
                dress(level, j.chunk, m, s, shade, seed);
                return;
            }
            if (is(s)) continue;
            if (j.remix) {
                if (s.blocksMotion() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) return;
                continue;
            }
            BlockState to = sick(s, heavy);
            if (s.is(BlockTags.LEAVES)) {
                if (s.hasProperty(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.PERSISTENT)) return;      // put here by hand
                if (to != null) level.setBlock(m, to, FLAGS);
            } else if (s.is(BlockTags.LOGS)) {
                if (to == null || !tree && !Settlers.isWild(level, m)) return;
                tree = true;
                level.setBlock(m, to, FLAGS);
            } else if (!s.getFluidState().isEmpty()) {
                return;
            } else if (to != null && to.getBlock() instanceof BlightBlocks.Ground<?>) {
                if (!Settlers.looksBuilt(level, m)) ground(level, j.chunk, m, to, heavy, shade, seed);
                return;
            } else if (to != null) {
                level.setBlock(m, to, FLAGS);
            } else if (s.blocksMotion() && !s.is(Blocks.BEE_NEST) && !s.is(Blocks.MUSHROOM_STEM) && !s.is(Blocks.RED_MUSHROOM_BLOCK) && !s.is(Blocks.BROWN_MUSHROOM_BLOCK)) {
                return;
            }
        }
    }

    /** Four blocks of ground. */
    private static void ground(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos top, BlockState first, boolean heavy, boolean shade, long seed) {
        int x = top.getX(), y = top.getY(), z = top.getZ();
        for (int k = 1; k < 4; k++) {
            BlockState to = sick(chunk.getBlockState(top.set(x, y - k, z)), heavy);
            if (to != null && to.getBlock() instanceof BlightBlocks.Ground<?>) level.setBlock(top, to, FLAGS);
        }
        dress(level, chunk, top.set(x, y, z), first, shade, seed);
    }

    /** The top of the ground: stone in patches, rubble around it, dead leaves under the trees, and now and then something standing on it. */
    private static void dress(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos top, BlockState s, boolean shade, long seed) {
        int x = top.getX(), y = top.getY(), z = top.getZ();
        double h = DarknessWorldgen.hash(seed ^ MIX, x, 0, z), rock = DarknessWorldgen.noise(seed ^ ROCKS, x, z) + (h - 0.5) * 0.16;
        BlightBlocks.Look look = BlightBlocks.Look.PLAIN;
        if (s.hasProperty(BlightBlocks.LOOK)) {
            double q = DarknessWorldgen.hash(seed ^ MIX, x, 1, z);
            look = rock > 0.70 ? BlightBlocks.Look.STONE : rock > 0.64 ? BlightBlocks.Look.RUBBLE : shade && q < 0.55 ? BlightBlocks.Look.LITTER
                    : q > 0.93 ? BlightBlocks.Look.RUBBLE : q > 0.78 ? BlightBlocks.Look.BARE : BlightBlocks.Look.PLAIN;
            s = s.setValue(BlightBlocks.LOOK, look);
        }
        if (chunk.getBlockState(top) != s) level.setBlock(top, s, FLAGS);
        if (!chunk.getBlockState(top.set(x, y + 1, z)).isAir()) return;
        double g = DarknessWorldgen.hash(seed ^ GROWTHS, x, 0, z), thorns = s.getValue(BlightBlocks.HEAVY) ? 0.03 : 0.01;
        boolean hard = look == BlightBlocks.Look.STONE || look == BlightBlocks.Look.RUBBLE || !s.hasProperty(BlightBlocks.LOOK);
        BlightBlocks.Herb herb = g < thorns ? BlightBlocks.Herb.NOTHING : hard ? g < thorns + 0.07 ? BlightBlocks.Herb.PEBBLES : null
                : g < thorns + 0.09 ? BlightBlocks.Herb.TUFT : g < thorns + 0.115 ? BlightBlocks.Herb.BUSH : g < thorns + 0.13 ? BlightBlocks.Herb.PEBBLES : null;
        if (herb != null) level.setBlock(top, ModBlocks.SICK_HERB.get().defaultBlockState().setValue(BlightBlocks.HERB, herb), FLAGS);
    }

    // ------------------------------------------------------------------ checks

    /** For the admin command and the server test: how the land lies right now. */
    public static String report(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Data d = data(level);
        if (d.core == null) return "Blight: no Core";
        int in = 0, out = 0;
        for (long l : LIVE.toLongArray()) {
            LevelChunk c = level.getChunkSource().getChunkNow(ChunkPos.getX(l), ChunkPos.getZ(l));
            if (c == null || d.seen.get(l) < 0) continue;
            for (int i = 0; i < c.getSectionsCount(); i++) {
                LevelChunkSection sec = c.getSection(i);
                if (sec.hasOnlyAir() || !sec.maybeHas(Blight::is)) continue;
                for (int k = 0; k < 4096; k++) {
                    if (!is(sec.getBlockState(k & 15, k >> 8, k >> 4 & 15))) continue;
                    double dx = c.getPos().getMinBlockX() + (k & 15) - d.core.getX(), dz = c.getPos().getMinBlockZ() + (k >> 4 & 15) - d.core.getZ();
                    if (dx * dx + dz * dz <= (d.light - 1) * (d.light - 1)) in++;
                    else out++;
                }
            }
        }
        return "Blight: light " + Math.round(d.light) + ", chunks " + d.seen.size() + ", waiting " + QUEUE.size() + ", sick inside " + in + ", outside " + out + ", to mix " + d.remix.size();
    }

    /** Makes the chunks around a place sick at once, as if the light ended at the given distance from the Core. Returns the time in ms. */
    public static double force(ServerLevel level, BlockPos at, int chunks, double light) {
        return force(level, at, chunks, light, false);
    }

    private static double force(ServerLevel level, BlockPos at, int chunks, double light, boolean remix) {
        WorldState s = WorldState.get(level.getServer());
        ChunkPos c = new ChunkPos(at);
        for (int x = -chunks - 1; x <= chunks + 1; x++) for (int z = -chunks - 1; z <= chunks + 1; z++) level.getChunk(c.x + x, c.z + z);
        long t = System.nanoTime();
        for (int x = -chunks; x <= chunks; x++) for (int z = -chunks; z <= chunks; z++) {
            LevelChunk chunk = level.getChunk(c.x + x, c.z + z);
            Job j = new Job(chunk, light, clean(level, s, chunk.getPos()), remix);
            for (int i = 0; i < 256; i++) infectColumn(level, j, s.corePos, i);
        }
        return (System.nanoTime() - t) / 1e6;
    }

    private static List<BlockState> copy(ServerLevel level, ChunkPos c, int y0, int y1) {
        List<BlockState> out = new ArrayList<>();
        for (BlockPos b : BlockPos.betweenClosed(c.getMinBlockX() - 16, y0, c.getMinBlockZ() - 16, c.getMaxBlockX() + 16, y1, c.getMaxBlockZ() + 16)) out.add(level.getBlockState(b));
        return out;
    }

    private static void healAround(ServerLevel level, ChunkPos c, BlockPos core) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) healChunk(level, level.getChunk(c.x + x, c.z + z), core, -1, 1.0E7, false);
    }

    /** Sick and back again: nothing may be lost, nothing made by hand may change, and the place beyond the Wall must still find its ground. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        ServerLevel level = server.overworld();
        for (int turn = 0; turn < 40; turn++) {
            double a = turn * 0.63, far = 280 + turn / 10 * 420;     // the wider circles are for a world of snow or sea
            BlockPos at = new BlockPos((int) (s.corePos.getX() + Math.cos(a) * far), 0, (int) (s.corePos.getZ() + Math.sin(a) * far));
            ChunkPos c = new ChunkPos(at);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk(c.x + x, c.z + z);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), y0 = y - 30, y1 = y + 50;
            healAround(level, c, s.corePos);
            List<BlockState> before = copy(level, c, y0, y1);
            boolean suited = Quiet.suits(level, s, at);
            double ms = force(level, at, 1, 100) / 9;
            List<BlockState> ill = copy(level, c, y0, y1);
            int ground = 0, trees = 0, herbs = 0;
            for (BlockState b : ill) {
                if (b.getBlock() instanceof BlightBlocks.Ground<?>) ground++;
                else if (b.is(BlockTags.LEAVES) && is(b) || b.is(BlockTags.LOGS) && is(b)) trees++;
                else if (is(b)) herbs++;
            }
            if (ground < 1500 || trees == 0) {      // sea or desert: look elsewhere
                healAround(level, c, s.corePos);
                continue;
            }
            boolean grove = Quiet.suits(level, s, at) == suited;
            // land that got sick before the ground was mixed must end up the same
            java.util.Set<BlightBlocks.Look> looks = java.util.EnumSet.noneOf(BlightBlocks.Look.class);
            for (BlockPos b : BlockPos.betweenClosed(c.getMinBlockX() - 16, y0, c.getMinBlockZ() - 16, c.getMaxBlockX() + 16, y1, c.getMaxBlockZ() + 16)) {
                BlockState st = level.getBlockState(b);
                if (st.hasProperty(BlightBlocks.LOOK)) {
                    looks.add(st.getValue(BlightBlocks.LOOK));
                    level.setBlock(b, st.setValue(BlightBlocks.LOOK, BlightBlocks.Look.PLAIN), FLAGS);
                } else if (is(st) && healed(st).isAir()) level.setBlock(b, Blocks.AIR.defaultBlockState(), FLAGS);
            }
            force(level, at, 1, 100, true);
            // Plants look at their neighbours, so one or two may stand differently after the second pass.
            List<BlockState> again = copy(level, c, y0, y1);
            int apart = 0;
            for (int i = 0; i < ill.size(); i++) if (ill.get(i) != again.get(i)) apart++;
            boolean remixed = apart <= ground / 100;
            if (apart > 0) com.snowikss.fadedworld.FadedWorld.LOGGER.info("Blight test: {} blocks differ after the second mix", apart);
            healAround(level, c, s.corePos);
            List<BlockState> after = copy(level, c, y0, y1);
            int changed = 0;
            for (int i = 0; i < before.size(); i++) if (before.get(i) != after.get(i)) changed++;
            // a small yard: a floor, a bed of carrots, a chest on the grass
            int high = 0;       // above everything around: on a slope the chest would end up inside the hill
            for (int x = -6; x <= 6; x++) for (int z = -2; z <= 2; z++) high = Math.max(high, level.getHeight(Heightmap.Types.MOTION_BLOCKING, c.getMiddleBlockX() + x, c.getMiddleBlockZ() + z));
            BlockPos yard = new BlockPos(c.getMiddleBlockX(), high, c.getMiddleBlockZ());
            Map<BlockPos, BlockState> hand = new HashMap<>();
            for (int x = -6; x <= 6; x++) for (int z = -2; z <= 2; z++) {
                BlockPos b = yard.offset(x, 0, z);
                hand.put(b, (x == 5 && z == 0 ? Blocks.CHEST : x < -3 ? Blocks.OAK_PLANKS : x < 0 ? Blocks.FARMLAND : Blocks.GRASS_BLOCK).defaultBlockState());
                if (x >= -3 && x < 0) hand.put(b.above(), Blocks.CARROTS.defaultBlockState());
            }
            hand.put(yard.offset(5, 12, 0), Blocks.OAK_PLANKS.defaultBlockState());      // a high roof over the chest
            Map<BlockPos, BlockState> old = new HashMap<>();
            hand.forEach((b, st) -> old.put(b, level.getBlockState(b)));
            hand.forEach((b, st) -> level.setBlock(b, st, FLAGS));
            force(level, at, 1, 100);
            boolean kept = true;
            for (var e : hand.entrySet()) {
                boolean lawn = e.getValue().is(Blocks.GRASS_BLOCK) && e.getKey().getX() < yard.getX() + 1;
                BlockState is = level.getBlockState(e.getKey());
                if (lawn || is == e.getValue()) continue;
                kept = false;
                com.snowikss.fadedworld.FadedWorld.LOGGER.warn("Blight test: {} at {} became {}", e.getValue(), e.getKey().subtract(yard), is);
            }
            healAround(level, c, s.corePos);
            old.forEach((b, st) -> level.setBlock(b, st, FLAGS));
            BlockState soil = sick(Blocks.DIRT.defaultBlockState(), true), log = sick(Blocks.OAK_LOG.defaultBlockState(), false);
            boolean drops = dropsSame(level, at, soil, Blocks.DIRT) && dropsSame(level, at, log, Blocks.OAK_LOG);
            return "Blight test: ground " + ground + ", trees " + trees + ", plants " + herbs + ", changed " + changed + ", hand kept " + kept
                    + ", grove " + grove + ", drops " + drops + ", looks " + looks.size() + ", remixed " + remixed + String.format(java.util.Locale.ROOT, ", %.1f ms per chunk", ms);
        }
        return "Blight test: no land with trees around";
    }

    private static boolean dropsSame(ServerLevel level, BlockPos at, BlockState s, Block what) {
        var drops = Block.getDrops(s, level, at, null);
        return drops.size() == 1 && drops.get(0).is(what.asItem());
    }

    private Blight() {}
}
