package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Stillkin;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.QuietHudPacket;
import com.snowikss.fadedworld.network.QuietPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * SPOILERS. The other side has a place of its own. The Light burns; the Darkness keeps.
 * It grows by itself beyond the Wall, steps back when the light comes close, and asks for one thing: silence.
 * Lasting facts live in WorldState.quiet; noise and creatures are made anew.
 */
public final class Quiet {
    public static final int RADIUS = 11, MAX_LEVEL = 4;
    /** Seconds of growth needed for each level. */
    private static final double[] GROWTH = {0, 3600, 3 * 3600, 7 * 3600, 14 * 3600};
    private static final int RIPEN = 40 * 60, SHUT = 3 * 60, SHUT_ANGRY = 10 * 60, LEAVE = 40, MAX_LOST = 27, MAX_SPROUTS = 4;
    private static final String[] DIRS = {"севере", "северо-востоке", "востоке", "юго-востоке", "юге", "юго-западе", "западе", "северо-западе"};
    private static final Random RANDOM = new Random();

    private static double noise;
    private static int eyes = -1, seconds;
    private static final List<Stillkin> ALIVE = new ArrayList<>();
    /** The fruit a player is pulling at: place, number of pulls, tick of the last one. */
    private static final Map<UUID, long[]> PULLED = new HashMap<>();
    private static final int PULLS = 7;
    /** Who is inside, and when everyone was last seen here, by the clock of the place. */
    private static final Map<UUID, Long> SEEN = new HashMap<>();
    /** What gave the player away a moment ago: light 1, running 2, breaking or fighting 3. */
    private static final Map<UUID, Integer> WHY = new HashMap<>();
    private static final Set<UUID> WARNED = new HashSet<>();

    public static void clear() {
        noise = 0;
        eyes = -1;
        ALIVE.clear();
        PULLED.clear();
        SEEN.clear();
        WHY.clear();
        WARNED.clear();
    }

    // ------------------------------------------------------------------ facts

    private static CompoundTag q(WorldState s) {
        return s.quiet;
    }

    public static boolean exists(WorldState s) {
        return s.quiet.getBoolean("built");
    }

    /** The place above the ground where the trunk begins. */
    public static BlockPos center(WorldState s) {
        return exists(s) ? BlockPos.of(q(s).getLong("pos")) : null;
    }

    public static int level(WorldState s) {
        double g = q(s).getDouble("growth");
        int l = 0;
        while (l < MAX_LEVEL && g >= GROWTH[l + 1]) l++;
        return l;
    }

    private static long now(WorldState s) {
        return q(s).getLong("clock");
    }

    public static boolean shut(WorldState s) {
        return q(s).getLong("shutUntil") > now(s);
    }

    /** After the place has shut there is time to walk home. */
    static boolean open(WorldState s) {
        return !shut(s) || q(s).getLong("shutAt") + LEAVE > now(s);
    }

    private static double flat(BlockPos c, Vec3 p) {
        double dx = p.x - c.getX() - 0.5, dz = p.z - c.getZ() - 0.5;
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static boolean inside(WorldState s, Vec3 p, double more) {
        BlockPos c = center(s);
        return c != null && flat(c, p) < RADIUS + more && Math.abs(p.y - c.getY()) < 24;
    }

    /** Whether the Wall lets a player stand here. After the place has shut there is a little time to leave. */
    public static boolean allows(WorldState s, Vec3 p) {
        if (inside(s, p, 2) && open(s)) return true;
        return nearSprout(s, p);
    }

    private static boolean nearSprout(WorldState s, Vec3 p) {
        CompoundTag t = q(s).getCompound("sprouts");
        for (String k : t.getAllKeys()) {
            BlockPos b = BlockPos.of(Long.parseLong(k));
            double r = t.getInt(k);
            if (b.distToCenterSqr(p.x, p.y, p.z) < r * r) return true;
        }
        return false;
    }

    /** Shadows do not touch whoever keeps quiet here. */
    public static boolean hides(ServerPlayer p, Vec3 seeker) {
        WorldState s = WorldState.get(p.server);
        if (p.level().dimension() != Level.OVERWORLD || s.quiet.isEmpty()) return false;
        if (q(s).getCompound("masks").getLong(p.getStringUUID()) > now(s) && p.position().distanceToSqr(seeker) > 4.5 * 4.5) return true;
        if (inside(s, p.position(), 2)) return !shut(s);
        if (Passage.quiet(p.position())) return true;
        return !LightItems.holdsLight(p) && nearSprout(s, p.position());
    }

    /** No sudden encounters in a quiet place. */
    public static boolean calm(WorldState s, ServerPlayer p) {
        return !s.quiet.isEmpty() && (allows(s, p.position()) || Passage.quiet(p.position()));
    }

    // ------------------------------------------------------------------ shape

    static boolean ours(BlockState b) {
        return b.is(ModBlocks.SILENT_WOOD.get()) || b.is(ModBlocks.SILENT_CROWN.get()) || b.is(ModBlocks.SILENT_VEIL.get())
                || b.is(ModBlocks.HUSH_BLOOM.get()) || b.is(ModBlocks.QUIET_FRUIT.get()) || b.is(ModBlocks.QUIET_HOLLOW.get());
    }

    private static int fruitHeight(int lvl) {
        return lvl == 0 ? 1 : 2;
    }

    static BlockPos fruitPos(BlockPos o, int lvl, int slot) {
        double a = Math.toRadians(slot * 120 + 30);
        return o.offset((int) Math.round(Math.cos(a) * 3), fruitHeight(lvl), (int) Math.round(Math.sin(a) * 3));
    }

    /** Everything that belongs to the tree at this level. */
    static Map<BlockPos, BlockState> plan(BlockPos o, int lvl, Direction front, long seed) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        BlockState wood = ModBlocks.SILENT_WOOD.get().defaultBlockState(), crown = ModBlocks.SILENT_CROWN.get().defaultBlockState(), veil = ModBlocks.SILENT_VEIL.get().defaultBlockState();
        int h = 4 + lvl * 2, bend = Math.max(3, h * 2 / 5);
        Direction lean = front.getClockWise();
        List<BlockPos> bark = new ArrayList<>();
        for (int y = 0; y < h; y++) {
            if (y <= bend) bark.add(o.above(y));
            if (y >= bend) bark.add(o.above(y).relative(lean));
        }
        // a thicker foot, then roots
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int up = lvl >= 3 ? 3 : lvl >= 2 ? 1 : 0;
            for (int y = 0; y < up + (d == lean ? 1 : 0); y++) bark.add(o.above(y).relative(d));
        }
        if (lvl >= 3) for (int[] r : new int[][]{{2, 0}, {-2, 1}, {0, -2}, {-1, 2}, {1, 1}, {-1, -1}}) bark.add(o.offset(r[0], 0, r[1]));
        // three low branches for what ripens
        int low = lvl == 0 ? 3 : lvl < 3 ? 4 : 5;
        for (int i = 0; i < 3; i++) {
            BlockPos end = fruitPos(o, lvl, i).atY(o.getY() + low);
            for (int k = 1; k <= 3; k++) {
                bark.add(new BlockPos((int) Math.round(o.getX() + (end.getX() - o.getX()) * k / 3.0), end.getY(), (int) Math.round(o.getZ() + (end.getZ() - o.getZ()) * k / 3.0)));
            }
        }
        BlockPos top = o.above(h - 1).relative(lean);
        int wide = 1 + lvl;
        if (lvl > 0) for (Direction d : Direction.Plane.HORIZONTAL) for (int k = 1; k < wide; k++) bark.add(top.below().relative(d, k).above(k > 2 ? 1 : 0));
        for (BlockPos b : bark) {
            boolean eye = b.getY() > o.getY() && DarknessWorldgen.hash(seed, b.getX(), b.getY(), b.getZ()) < 0.4;
            out.put(b, wood.setValue(QuietBlocks.Wood.EYE, eye ? 1 : 0));
        }
        out.put(o.above().relative(front, lvl >= 3 ? 1 : 0), ModBlocks.QUIET_HOLLOW.get().defaultBlockState().setValue(QuietBlocks.Hollow.FACING, front));
        // crown: a flat, uneven cloud, thinner toward the rim
        for (int y = 0; y <= (lvl > 1 ? 2 : 1); y++) {
            double r = wide + 0.6 - y * 1.1;
            for (int x = -wide - 1; x <= wide + 1; x++) for (int z = -wide - 1; z <= wide + 1; z++) {
                double d = Math.sqrt(x * x + z * z);
                BlockPos b = top.offset(x, y, z);
                if (d > r || d > r - 1 && DarknessWorldgen.hash(seed ^ 7, b.getX(), b.getY(), b.getZ()) < 0.35) continue;
                out.putIfAbsent(b, crown);
            }
        }
        for (int i = 0; i < 3; i++) {
            BlockPos f = fruitPos(o, lvl, i), end = f.atY(o.getY() + low);
            for (Direction d : Direction.Plane.HORIZONTAL) if (DarknessWorldgen.hash(seed ^ 9, end.getX() + d.getStepX(), i, end.getZ() + d.getStepZ()) < 0.7) out.putIfAbsent(end.relative(d), crown);
            out.putIfAbsent(end.above(), crown);
            for (int y = f.getY() + 1; y < end.getY(); y++) out.put(f.atY(y), veil.setValue(QuietBlocks.Veil.PART, 2));
        }
        // threads under the crown, never lower than a head
        Map<BlockPos, BlockState> threads = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockState> e : out.entrySet()) {
            BlockPos b = e.getKey();
            if (!e.getValue().is(ModBlocks.SILENT_CROWN.get())) continue;
            double r = DarknessWorldgen.hash(seed ^ 11, b.getX(), b.getY(), b.getZ());
            if (r > 0.34) continue;
            int len = 1 + (int) (r / 0.34 * (1 + lvl));
            for (int k = 1; k <= len; k++) {
                BlockPos t = b.below(k);
                if (out.containsKey(t) || t.getY() < o.getY() + 3) break;
                threads.put(t, veil);
            }
        }
        threads.forEach((b, st) -> {
            BlockState under = threads.get(b.below());
            out.putIfAbsent(b, st.setValue(QuietBlocks.Veil.PART, under != null ? 0 : 1));
        });
        for (int i = 0; i < 3; i++) out.remove(fruitPos(o, lvl, i));
        return out;
    }

    private static Direction front(WorldState s, BlockPos o) {
        return Direction.getNearest(s.corePos.getX() - o.getX(), 0, s.corePos.getZ() - o.getZ());
    }

    private static long[] longs(WorldState s, String key) {
        return q(s).getLongArray(key);
    }

    private static void put(ServerLevel level, List<Long> mine, BlockPos b, BlockState st) {
        BlockState at = level.getBlockState(b);
        if (!ours(at) && !at.isAir() && !Settlers.isWild(level, b)) return;
        if (!ours(at) && at.isFaceSturdy(level, b, Direction.UP) && !at.is(BlockTags.LEAVES) && !at.is(BlockTags.LOGS)) return;
        if (at != st) level.setBlock(b, st, 2 | 16);
        mine.add(b.asLong());
    }

    /** Draws the tree and the blooms anew for the present level. */
    private static void raise(ServerLevel level, WorldState s) {
        BlockPos o = center(s);
        int lvl = level(s);
        long seed = level.getSeed() ^ o.asLong();
        Map<BlockPos, BlockState> plan = plan(o, lvl, front(s, o), seed);
        for (long l : longs(s, "tree")) {
            BlockPos b = BlockPos.of(l);
            if (!plan.containsKey(b) && ours(level.getBlockState(b))) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        List<Long> tree = new ArrayList<>(), blooms = new ArrayList<>();
        plan.forEach((b, st) -> put(level, tree, b, st));
        q(s).putLongArray("tree", tree);
        // blooms keep their places from level to level
        for (long l : longs(s, "blooms")) blooms.add(l);
        double golden = Math.PI * (3 - Math.sqrt(5));
        int wanted = 6 + 4 * lvl;
        for (int i = 0; i < 60 && blooms.size() < wanted; i++) {
            double a = i * golden, r = 4.6 + (RADIUS - 5.6) * Math.sqrt((i % 23) / 23.0);
            BlockPos b = ground(level, o, (int) Math.round(o.getX() + Math.cos(a) * r), (int) Math.round(o.getZ() + Math.sin(a) * r));
            if (b == null || blooms.contains(b.asLong()) || plan.containsKey(b) || Settlers.looksBuilt(level, b.below())) continue;
            BlockState at = level.getBlockState(b);
            if (!at.isAir() && !(at.canBeReplaced() && at.getFluidState().isEmpty()) && !at.is(BlockTags.FLOWERS)) continue;
            level.setBlock(b, ModBlocks.HUSH_BLOOM.get().defaultBlockState(), 2);
            blooms.add(b.asLong());
        }
        q(s).putLongArray("blooms", blooms);
        hangFruits(level, s, lvl);
        q(s).putInt("shown", lvl);
        eyes = -1;
        s.setDirty();
    }

    /** The first free block above solid ground near the height of the place. */
    private static BlockPos ground(ServerLevel level, BlockPos o, int x, int z) {
        for (int y = o.getY() + 5; y >= o.getY() - 5; y--) {
            BlockPos b = new BlockPos(x, y, z);
            BlockState under = level.getBlockState(b.below());
            if (ours(under) || under.is(BlockTags.LEAVES) || under.is(BlockTags.LOGS)) continue;
            if (under.isFaceSturdy(level, b.below(), Direction.UP) && level.getFluidState(b).isEmpty()) return b;
        }
        return null;
    }

    // ------------------------------------------------------------------ finding a place

    /** Why places were turned down, for the log and the self test. */
    private static final Map<String, Integer> REFUSED = new java.util.TreeMap<>();

    private static boolean no(String why) {
        REFUSED.merge(why, 1, Integer::sum);
        return false;
    }

    static boolean suits(ServerLevel level, WorldState s, BlockPos at) {
        if (s.keySite != null && s.keySite.atY(0).distSqr(at.atY(0)) < 26 * 26) return no("key");
        for (int i = 0; i < Citadels.count(); i++) if (Citadels.position(level, s, i).distSqr(at.atY(0)) < 34 * 34) return no("citadel");
        for (Ruins.Site r : Ruins.sites()) if (Ruins.position(level, s, r).distSqr(at.atY(0)) < 20 * 20) return no("ruin");
        if (Holds.near(level, at, RADIUS + 6)) return no("hold");
        int lo = 999, hi = -999;
        for (int x = -RADIUS; x <= RADIUS; x += 2) for (int z = -RADIUS; z <= RADIUS; z += 2) {
            if (x * x + z * z > RADIUS * RADIUS) continue;
            boolean near = x * x + z * z <= 36;
            int gx = at.getX() + x, gz = at.getZ() + z;
            BlockPos b = new BlockPos(gx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz) - 1, gz);
            BlockState st = level.getBlockState(b);
            while (st.is(BlockTags.LOGS) && Settlers.isWild(level, b)) {
                b = b.below();
                st = level.getBlockState(b);
            }
            if (near && !st.getFluidState().isEmpty()) return no("water");
            if (st.getFluidState().isEmpty() && (!Settlers.isWild(level, b) || near && Settlers.looksBuilt(level, b))) return no("made");
            // nothing made by hand may hide under a natural looking top
            for (int y = b.getY() + 1, top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, gx, gz); y < top; y++) {
                BlockPos up = new BlockPos(gx, y, gz);
                BlockState u = level.getBlockState(up);
                if (!u.isAir() && !Settlers.isWild(level, up) || u.hasProperty(LeavesBlock.PERSISTENT) && u.getValue(LeavesBlock.PERSISTENT)) return no("made above");
            }
            if (near) {
                lo = Math.min(lo, b.getY());
                hi = Math.max(hi, b.getY());
            }
        }
        for (int cx = at.getX() - RADIUS >> 4; cx <= at.getX() + RADIUS >> 4; cx++) for (int cz = at.getZ() - RADIUS >> 4; cz <= at.getZ() + RADIUS >> 4; cz++) {
            for (BlockPos be : level.getChunk(cx, cz).getBlockEntitiesPos()) {
                if (be.getY() > lo - 6 && be.atY(0).distSqr(at.atY(0)) < (RADIUS + 3) * (RADIUS + 3)) return no("chest");
            }
        }
        // after many failures a steeper slope will do
        return hi - lo <= (q(s).getInt("tries") >= 4 ? 8 : 5) || no("steep");
    }

    private static double light(WorldState s) {
        return Math.max(Math.max(s.radius, s.targetRadius), s.nightShrink);
    }

    private static boolean settle(MinecraftServer server, WorldState s, ServerLevel level, boolean force) {
        int tries = q(s).getInt("tries");      // no room nearby: look a little farther each time
        double out = light(s) + RADIUS + 6 + Math.min(60, tries * (force ? 8 : 2));
        double a = q(s).contains("angle") ? q(s).getDouble("angle") + 0.5 + RANDOM.nextDouble() * 0.8 : RANDOM.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 12; i++, a += 0.55) {
            double r = out + RANDOM.nextInt(6);
            BlockPos at = new BlockPos((int) Math.floor(s.corePos.getX() + 0.5 + Math.cos(a) * r), 0, (int) Math.floor(s.corePos.getZ() + 0.5 + Math.sin(a) * r));
            if (!loaded(level, at, force) || !suits(level, s, at)) continue;
            q(s).remove("tries");
            build(level, s, at, a);
            return true;
        }
        q(s).putInt("tries", tries + 1);
        return false;
    }

    private static boolean loaded(ServerLevel level, BlockPos at, boolean force) {
        int r = RADIUS + 3;
        for (int cx = at.getX() - r >> 4; cx <= at.getX() + r >> 4; cx++) for (int cz = at.getZ() - r >> 4; cz <= at.getZ() + r >> 4; cz++) {
            if (force) level.getChunk(cx, cz);
            else if (!level.getChunkSource().hasChunk(cx, cz)) return false;
        }
        return true;
    }

    private static void build(ServerLevel level, WorldState s, BlockPos at, double angle) {
        int y = 999;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) y = Math.min(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX() + x, at.getZ() + z));
        BlockPos o = new BlockPos(at.getX(), y, at.getZ());
        clearing(level, o);
        BlockState grass = ModBlocks.GLOOM_GRASS.get().defaultBlockState(), soil = ModBlocks.ASH_SOIL.get().defaultBlockState();
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > RADIUS) continue;
            if (d <= 5) {
                for (int k = 16; k >= 0; k--) {
                    BlockPos b = o.offset(x, k, z);
                    if (!level.getBlockState(b).isAir() && Settlers.isWild(level, b)) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
                level.setBlock(o.offset(x, -1, z), grass, 2);
                for (int k = 2; k <= 6; k++) {
                    BlockPos b = o.offset(x, -k, z);
                    if (level.getBlockState(b).isAir() || !level.getFluidState(b).isEmpty()) level.setBlock(b, soil, 2);
                }
            } else {
                BlockPos b = ground(level, o, o.getX() + x, o.getZ() + z);
                if (b == null || RANDOM.nextDouble() > 1.5 - d / RADIUS || Settlers.looksBuilt(level, b.below())) continue;
                var dark = DarknessGrowth.darkFor(level.getBlockState(b.below()));
                if (dark != null) level.setBlock(b.below(), dark.defaultBlockState(), 2);
            }
        }
        CompoundTag t = q(s);
        t.putBoolean("built", true);
        t.putLong("pos", o.asLong());
        t.putDouble("angle", angle);
        t.putLongArray("tree", new long[0]);
        t.putLongArray("blooms", new long[0]);
        t.putLong("shutUntil", 0);
        if (!t.contains("nextFruit")) t.putInt("nextFruit", 60);
        noise = 0;
        raise(level, s);
        FadedWorld.LOGGER.info("The quiet place stands at {}", o);
    }

    /** Wild trees make room; what is left of their crowns falls by itself. Anything placed by hand stays. */
    private static void clearing(ServerLevel level, BlockPos o) {
        int r = RADIUS + 2;
        List<BlockPos> wild = new ArrayList<>();       // first look, then cut: a trunk is known by its leaves
        for (int y = o.getY() + 26; y >= o.getY() - 5; y--) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > r) continue;
            BlockPos b = new BlockPos(o.getX() + x, y, o.getZ() + z);
            BlockState st = level.getBlockState(b);
            boolean leaf = st.hasProperty(LeavesBlock.PERSISTENT) && !st.getValue(LeavesBlock.PERSISTENT);
            if (leaf && !ours(st) || st.is(BlockTags.LOGS) && Settlers.isWild(level, b)) wild.add(b);
        }
        for (BlockPos b : wild) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
    }

    /** The light came too close: everything is folded up, only a cutting stays behind. */
    private static void leave(ServerLevel level, WorldState s) {
        BlockPos o = center(s);
        for (String key : new String[]{"tree", "blooms"}) for (long l : longs(s, key)) {
            BlockPos b = BlockPos.of(l);
            if (ours(level.getBlockState(b))) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        dropFruits(level, s);
        Scars.heal(level, o, RADIUS, List.of());      // it takes its dark ground along
        for (Stillkin k : ALIVE) k.fade();
        ALIVE.clear();
        ItemEntity e = new ItemEntity(level, o.getX() + 0.5, o.getY() + 0.3, o.getZ() + 0.5, new ItemStack(ModItems.QUIET_SPROUT.get()));
        e.setUnlimitedLifetime();
        level.addFreshEntity(e);
        q(s).putBoolean("built", false);
        q(s).putBoolean("moved", true);
        s.setDirty();
    }

    private static String where(WorldState s) {
        BlockPos o = center(s);
        double deg = Math.toDegrees(Math.atan2(o.getX() - s.corePos.getX(), s.corePos.getZ() - o.getZ()));
        return DIRS[Math.floorMod((int) Math.round(deg / 45.0), 8)];
    }

    // ------------------------------------------------------------------ time

    public static void everySecond(MinecraftServer server, WorldState s) {
        if (!Config.QUIET.get() || s.corePos == null || s.stage < 1) return;
        ServerLevel level = server.overworld();
        CompoundTag t = q(s);
        t.putLong("clock", now(s) + 1);
        boolean anyone = !level.players().isEmpty();
        t.putDouble("growth", Math.min(GROWTH[MAX_LEVEL], t.getDouble("growth") + (anyone ? 1 : 0.5)));
        if (++seconds % 5 == 0) wither(level, s);
        if (!exists(s)) {
            if (s.phase == Phase.IGNITING || seconds % 10 != 0 || !settle(server, s, level, false)) return;
            CoreManager.sayAll(server, t.getBoolean("moved") ? "quiet.moved" : "quiet.call", Map.of("side", where(s)));
            return;
        }
        BlockPos o = center(s);
        if (Border.distToCenter(s, Vec3.atCenterOf(o)) < light(s) + 9) {
            if (loaded(level, o, false)) leave(level, s);
            return;
        }
        if (!t.contains("fruits") && t.getInt("nextFruit") > 0) t.putInt("nextFruit", t.getInt("nextFruit") - 1);
        if (!loaded(level, o, false)) return;
        int lvl = level(s);
        int shown = t.getInt("shown");
        if (lvl != shown) {
            raise(level, s);
            if (lvl > shown && anyone) {
                ServerPlayer p = level.players().get(RANDOM.nextInt(level.players().size()));
                Voices.say(server, Lines.INSTANCE.pick("quiet.grown"), List.of(p), Map.of("name", p.getGameProfile().getName()));
            }
        }
        if (t.contains("fruits") && wantsKey(s) && !t.getList("fruits", Tag.TAG_COMPOUND).toString().contains("\"key\"")) {
            dropFruits(level, s);
            t.putInt("nextFruit", 0);
        }
        if (!t.contains("fruits") && t.getInt("nextFruit") <= 0 && !shut(s)) {
            ripen(server, level, s);
            tellRipe(level, s);
        }
        if (!anyone) return;
        listen(server, level, s, o);
        blooms(level, s, o);
        folk(level, s, o);
        guide(level, s, o);
    }

    /** Looks at every player inside and adds up the noise. */
    private static void listen(MinecraftServer server, ServerLevel level, WorldState s, BlockPos o) {
        if (shut(s)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !inside(s, p.position(), 0)) {
                WARNED.remove(p.getUUID());
                continue;
            }
            FearDirector.calm(p.getUUID());
            boolean lit = LightItems.holdsLight(p);
            if (lit) noise(p, 13);
            else if (p.isSprinting()) noise(p, 9);
            if (lit) WHY.put(p.getUUID(), 1);
            else if (p.isSprinting()) WHY.put(p.getUUID(), 2);
            else if (noise < 20) WHY.remove(p.getUUID());
            arrive(p, s);
            CompoundTag met = q(s).getCompound("met");
            if (!met.getBoolean(p.getStringUUID())) {
                met.putBoolean(p.getStringUUID(), true);
                q(s).put("met", met);
                s.setDirty();
                Voices.say(server, Lines.INSTANCE.pick("quiet.first"), List.of(p), Map.of("name", p.getGameProfile().getName()));
            } else if (noise > 45 && WARNED.add(p.getUUID())) {
                p.displayClientMessage(Component.literal(lit ? "Свет режет чьи-то глаза." : "Кто-то прислушивается.").withStyle(ChatFormatting.DARK_AQUA), true);
            }
        }
        noise = Math.max(0, noise - 3);
        if (noise >= 100) {
            shut(level, s, SHUT);
            for (ServerPlayer p : level.players()) {
                if (inside(s, p.position(), 2)) Voices.say(server, Lines.INSTANCE.pick("quiet.shut"), List.of(p), Map.of("name", p.getGameProfile().getName()));
            }
            return;
        }
        showEyes(level, s);
    }

    private static void noise(ServerPlayer p, double by) {
        noise += Rays.has(p, "sf1") ? by * 0.5 : by;
    }

    /** The louder it gets, the more eyes open on the trunk. */
    private static void showEyes(ServerLevel level, WorldState s) {
        int want = shut(s) ? 0 : (int) Math.min(4, noise / 20);
        if (want == eyes) return;
        if (want > eyes && eyes >= 0) sound(level, center(s), SoundEvents.SCULK_CLICKING, 0.9F, 0.6F);
        eyes = want;
        for (long l : longs(s, "tree")) {
            BlockPos b = BlockPos.of(l);
            BlockState st = level.getBlockState(b);
            if (!st.is(ModBlocks.SILENT_WOOD.get()) || st.getValue(QuietBlocks.Wood.EYE) == 0) continue;
            int e = DarknessWorldgen.hash(77, b.getX(), b.getY(), b.getZ()) * 4 < want ? 2 : 1;
            if (st.getValue(QuietBlocks.Wood.EYE) != e) level.setBlock(b, st.setValue(QuietBlocks.Wood.EYE, e), 2);
        }
    }

    private static void shut(ServerLevel level, WorldState s, int time) {
        q(s).putLong("shutAt", now(s));
        q(s).putLong("shutUntil", now(s) + time);
        noise = 0;
        PULLED.clear();
        showEyes(level, s);
        for (Stillkin k : ALIVE) k.fade();
        ALIVE.clear();
        sound(level, center(s), SoundEvents.SCULK_SHRIEKER_BREAK, 1.2F, 0.5F);
        s.setDirty();
    }

    private static void blooms(ServerLevel level, WorldState s, BlockPos o) {
        boolean seen = false;
        for (ServerPlayer p : level.players()) seen |= flat(o, p.position()) < 64;
        if (!seen) return;
        for (long l : longs(s, "blooms")) {
            BlockPos b = BlockPos.of(l);
            BlockState st = level.getBlockState(b);
            if (st.isAir() && RANDOM.nextInt(900) == 0 && level.getBlockState(b.below()).isFaceSturdy(level, b.below(), Direction.UP)) level.setBlock(b, ModBlocks.HUSH_BLOOM.get().defaultBlockState().setValue(QuietBlocks.Bloom.STAGE, 0), 2);
            if (!st.is(ModBlocks.HUSH_BLOOM.get())) continue;
            boolean lit = shut(s);
            for (ServerPlayer p : level.players()) lit |= !p.isSpectator() && LightItems.holdsLight(p) && p.distanceToSqr(Vec3.atCenterOf(b)) < 7 * 7;
            int stage = st.getValue(QuietBlocks.Bloom.STAGE), next = stage;
            if (stage == 2 && lit) next = 1;
            else if (stage == 1 && !lit && RANDOM.nextInt(4) == 0) next = 2;
            else if (stage == 0 && RANDOM.nextInt(600) == 0) next = 1;
            if (next != stage) level.setBlock(b, st.setValue(QuietBlocks.Bloom.STAGE, next), 2);
        }
    }

    /** Whoever walks near the Wall in the dark sees pale specks drifting toward the place. */
    private static void guide(ServerLevel level, WorldState s, BlockPos o) {
        if (shut(s)) return;
        boolean night = NightEvents.isNight(level);
        for (ServerPlayer p : level.players()) {
            double d = flat(o, p.position());
            if (d > 90 || d < RADIUS || Border.distToCenter(s, p.position()) < s.radius - 14) continue;
            if (!night && !LightItems.holdingDarkLantern(p)) continue;
            Vec3 mouth = Border.distToCenter(s, p.position()) < s.radius ? Passage.quietMouth() : null;
            double a = mouth != null ? Math.atan2(mouth.z - p.getZ(), mouth.x - p.getX()) : Math.atan2(o.getZ() + 0.5 - p.getZ(), o.getX() + 0.5 - p.getX());
            for (int i = 0; i < 3; i++) {
                double r = 3 + RANDOM.nextDouble() * 6, b = a + (RANDOM.nextDouble() - 0.5) * 0.3;
                level.sendParticles(p, QuietBlocks.PALE, true, p.getX() + Math.cos(b) * r, p.getY() + 0.6 + RANDOM.nextDouble() * 1.4, p.getZ() + Math.sin(b) * r, 1, 0.05, 0.05, 0.05, 0);
            }
        }
    }

    /** Four times a second: tells what a fruit is while somebody looks at it, and keeps the clients informed. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) return;
        WorldState s = WorldState.get(server);
        if (s.quiet.isEmpty()) return;
        BlockPos o = center(s);
        for (ServerPlayer p : server.overworld().players()) {
            if (server.getTickCount() % 20 == 0) Net.to(p, new QuietPacket(o != null && !shut(s) && flat(o, p.position()) < 96, o == null ? BlockPos.ZERO : o));
            if (server.getTickCount() % 20 == 0) state(p, s);
            if (o == null || flat(o, p.position()) > RADIUS + 4) continue;
            HitResult hit = p.pick(5, 1, false);
            if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK) look(p, s, bh.getBlockPos());
        }
    }

    /** A card about the thing in front of the player. */
    private static void look(ServerPlayer p, WorldState s, BlockPos b) {
        CompoundTag f = fruitAt(s, b);
        if (f != null) {
            boolean had = took(s, p);
            long[] pull = PULLED.get(p.getUUID());
            boolean pulling = pull != null && pull[0] == b.asLong() && p.server.getTickCount() - pull[2] <= 8;
            QuietCards.look(p, "", QuietCards.deal(f.getString("gift"), f.getString("price"), level(s), Rays.has(p, "sf2"), false),
                    shut(s) || had ? -1 : pulling ? pull[1] / (float) PULLS : 0,
                    shut(s) ? "Роща закрылась. Подожди в тишине" : had ? "Один ты уже сорвал. Этот не для тебя" : "Держи правую кнопку, чтобы сорвать. Только один");
            return;
        }
        BlockState st = p.level().getBlockState(b);
        boolean mouth = st.is(ModBlocks.QUIET_HOLLOW.get());
        if (!mouth && !st.is(ModBlocks.SILENT_WOOD.get())) return;
        int lvl = level(s);
        List<QuietHudPacket.Row> rows = new ArrayList<>();
        rows.add(new QuietHudPacket.Row(QuietCards.UP, "", QuietCards.next(lvl)));
        if (mouth) {
            int mine = countLost(s, p.getUUID());
            if (mine > 0) rows.add(new QuietHudPacket.Row(QuietCards.LOST, "", "Здесь лежит твоё потерянное: " + mine + ". Возьми пустой рукой"));
            if (lvl < MAX_LEVEL) rows.add(new QuietHudPacket.Row(QuietCards.OFFER, "", "Положи осколок Тьмы, лепесток или кость, и роща вырастет быстрее"));
        } else rows.add(new QuietHudPacket.Row(QuietCards.CLOCK, "", fruitNews(s)));
        double g = q(s).getDouble("growth");
        QuietCards.look(p, "Тихая роща, ступень " + (lvl + 1) + " из " + (MAX_LEVEL + 1), rows,
                lvl >= MAX_LEVEL ? -1 : (float) ((g - GROWTH[lvl]) / (GROWTH[lvl + 1] - GROWTH[lvl])), "");
    }

    private static String fruitNews(WorldState s) {
        return q(s).contains("fruits") ? "Плоды созрели" : "Новые плоды через " + QuietCards.minutes(q(s).getInt("nextFruit"));
    }

    private static boolean took(WorldState s, ServerPlayer p) {
        return q(s).getList("takers", Tag.TAG_STRING).contains(net.minecraft.nbt.StringTag.valueOf(p.getStringUUID()));
    }

    private static void state(ServerPlayer p, WorldState s) {
        int mask = (int) Math.max(0, q(s).getCompound("masks").getLong(p.getStringUUID()) - now(s));
        boolean in = !p.isSpectator() && inside(s, p.position(), 0);
        if (!in && mask == 0) return;
        String word = shut(s) ? "Роща закрылась" : noise < 20 ? "Тихо" : switch (WHY.getOrDefault(p.getUUID(), 0)) {
            case 1 -> "Убери свет из рук";
            case 2 -> "Не беги";
            case 3 -> "Не ломай и не бей";
            default -> "Кто-то шумит";
        };
        QuietCards.state(p, !in ? -1 : shut(s) ? 1 : (float) Math.min(1, noise / 100), word, mask);
    }

    /** The title at the entrance: the rule for the first time, later what has changed since. */
    private static void arrive(ServerPlayer p, WorldState s) {
        Long last = SEEN.put(p.getUUID(), now(s));
        if (last != null && now(s) - last < 45) return;
        CompoundTag known = q(s).getCompound("known");
        String id = p.getStringUUID();
        int lvl = level(s), old = known.contains(id) ? known.getInt(id) : -1;
        String hint = old < 0 ? "Здесь меняются. Говори тише, свет убери" : lvl > old ? "Она выросла без тебя. Ступень " + (lvl + 1) + " из " + (MAX_LEVEL + 1) : fruitNews(s);
        known.putInt(id, lvl);
        q(s).put("known", known);
        s.setDirty();
        QuietCards.enter(p, "Тихая роща", hint);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 0.8F, 0.5F);
    }

    /** Those who have been here learn that there is something to come back for. */
    private static void tellRipe(ServerLevel level, WorldState s) {
        CompoundTag known = q(s).getCompound("known");
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !known.contains(p.getStringUUID()) || inside(s, p.position(), 4)) continue;
            QuietCards.news(p, "В Тихой роще созрели плоды", List.of(new QuietHudPacket.Row(QuietCards.TREE, "", "Она на " + where(s) + ", за Стеной")), "", 120);
        }
    }

    // ------------------------------------------------------------------ those who live here

    private static void folk(ServerLevel level, WorldState s, BlockPos o) {
        ALIVE.removeIf(k -> k.isRemoved() || !k.isAlive());
        boolean near = false;
        for (ServerPlayer p : level.players()) near |= flat(o, p.position()) < 40;
        if (!near || shut(s)) return;
        if (ALIVE.size() >= 1 + level(s) / 2 || RANDOM.nextInt(6) != 0) return;
        double a = RANDOM.nextDouble() * Math.PI * 2;
        BlockPos b = ground(level, o, (int) Math.round(o.getX() + Math.cos(a) * 7), (int) Math.round(o.getZ() + Math.sin(a) * 7));
        if (b == null) return;
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(Vec3.atCenterOf(b)) < 5 * 5) return;
        Stillkin k = ModEntities.STILLKIN.get().create(level);
        if (k == null) return;
        k.home = o;
        k.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, RANDOM.nextFloat() * 360, 0);
        level.addFreshEntity(k);
        ALIVE.add(k);
    }

    /** A bloom that needs care, for one of them. */
    public static BlockPos bloomToTend(ServerLevel level) {
        WorldState s = WorldState.get(level.getServer());
        long[] all = longs(s, "blooms");
        if (all.length == 0) return null;
        BlockPos any = null;
        for (int i = 0; i < 6; i++) {
            any = BlockPos.of(all[RANDOM.nextInt(all.length)]);
            BlockState st = level.getBlockState(any);
            if (st.is(ModBlocks.HUSH_BLOOM.get()) && st.getValue(QuietBlocks.Bloom.STAGE) == 0) break;
        }
        return any;
    }

    public static void tended(ServerLevel level, BlockPos b) {
        BlockState st = level.getBlockState(b);
        if (!st.is(ModBlocks.HUSH_BLOOM.get())) return;
        if (st.getValue(QuietBlocks.Bloom.STAGE) == 0) level.setBlock(b, st.setValue(QuietBlocks.Bloom.STAGE, 1), 2);
        level.sendParticles(QuietBlocks.PALE, b.getX() + 0.5, b.getY() + 0.7, b.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0);
        sound(level, b, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4F, 0.6F);
    }

    /** Somebody bowed to it. Once a day it gives something back: a thing the player had lost, or a petal. */
    public static void bowed(ServerPlayer p, Stillkin k) {
        WorldState s = WorldState.get(p.server);
        CompoundTag days = q(s).getCompound("gifts");
        long day = p.serverLevel().getDayTime() / 24000 + 1;
        if (days.getLong(p.getStringUUID()) == day) return;
        days.putLong(p.getStringUUID(), day);
        q(s).put("gifts", days);
        s.setDirty();
        ItemStack back = takeLost(s, p.getUUID());
        boolean lost = !back.isEmpty();
        ItemEntity e = new ItemEntity(p.serverLevel(), k.getX(), k.getY() + 1.2, k.getZ(), lost ? back : new ItemStack(ModItems.HUSH_PETAL.get()));
        Vec3 v = p.position().subtract(k.position()).normalize().scale(0.12);
        e.setDeltaMovement(v.x, 0.1, v.z);
        p.serverLevel().addFreshEntity(e);
        if (lost) Voices.say(p.server, Lines.INSTANCE.pick("quiet.lost"), List.of(p), Map.of("name", p.getGameProfile().getName()));
    }

    /** A blow. Nobody here fights back; there is simply nobody here any more. */
    public static void onHit(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        if (!exists(s) || shut(s)) return;
        shut(p.serverLevel(), s, SHUT_ANGRY);
        Voices.say(p.server, Lines.INSTANCE.pick("quiet.hit"), List.of(p), Map.of("name", p.getGameProfile().getName()));
    }

    // ------------------------------------------------------------------ what players do

    /** Fighting and breaking are heard. */
    public static void loud(ServerPlayer p, double by) {
        WorldState s = WorldState.get(p.server);
        if (s.quiet.isEmpty() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD || !inside(s, p.position(), 0)) return;
        noise(p, by);
        WHY.put(p.getUUID(), 3);
    }

    static void pickBloom(ServerPlayer p, BlockPos pos, BlockState st) {
        ServerLevel level = p.serverLevel();
        level.setBlock(pos, st.setValue(QuietBlocks.Bloom.STAGE, 0), 3);
        give(p, new ItemStack(ModItems.HUSH_PETAL.get()));
        sound(level, pos, SoundEvents.CHERRY_LEAVES_BREAK, 0.8F, 0.7F);
    }

    /** Breathing in a petal. */
    static void breathe(ServerPlayer p) {
        WorldState s = WorldState.get(p.server);
        PlayerRecord r = s.player(p.getUUID());
        r.concern = Math.max(0, r.concern - 8);
        s.setDirty();
        FearDirector.quiet(p.getUUID());
        p.removeEffect(MobEffects.DARKNESS);
        p.serverLevel().sendParticles(QuietBlocks.PALE, p.getX(), p.getEyeY(), p.getZ(), 12, 0.3, 0.2, 0.3, 0);
        sound(p.serverLevel(), p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5F, 0.7F);
    }

    /** The hollow takes what belongs to the dark and gives back what was lost. */
    static void touchHollow(ServerPlayer p, BlockPos pos, ItemStack held) {
        WorldState s = WorldState.get(p.server);
        ServerLevel level = p.serverLevel();
        if (!exists(s) || shut(s)) {
            hint(p, "Закрыто. Тихо, как под водой.");
            return;
        }
        if (held.isEmpty()) {
            ItemStack back = takeLost(s, p.getUUID());
            if (back.isEmpty()) {
                hint(p, "Рука нащупывает только прохладу.");
                return;
            }
            give(p, back);
            sound(level, pos, SoundEvents.SCULK_CATALYST_BLOOM, 0.7F, 1.2F);
            hint(p, "Это ведь твоё. Кто-то его сберёг.");
            return;
        }
        int food = held.is(ModItems.DARK_SHARD.get()) ? 600 : held.is(ModItems.HUSH_PETAL.get()) ? 240
                : held.is(Items.ROTTEN_FLESH) || held.is(Items.BONE) || held.is(Items.SPIDER_EYE) || held.is(Items.WITHER_ROSE) ? 60 : 0;
        if (food == 0) {
            if (LightItems.isHandLight(held) || held.is(ModItems.LIGHT_SHARD.get()) || held.is(ModItems.LIGHT_BLOCK.get()) || held.is(ModItems.SMOLDERING_EMBER.get())) {
                noise(p, 20);
                hint(p, "Дупло отшатывается от тепла.");
            } else hint(p, "Этого здесь не берут.");
            return;
        }
        int n = p.isShiftKeyDown() ? held.getCount() : 1;
        if (!p.isCreative()) held.shrink(n);
        q(s).putDouble("growth", Math.min(GROWTH[MAX_LEVEL], q(s).getDouble("growth") + food * n));
        q(s).putInt("nextFruit", Math.max(0, q(s).getInt("nextFruit") - food * n / 4));
        s.setDirty();
        level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
        sound(level, pos, SoundEvents.SCULK_BLOCK_CHARGE, 0.8F, 0.7F);
        hint(p, "Корни под ногами вздрагивают.");
    }

    private static void hint(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.DARK_AQUA), true);
    }

    private static void give(ServerPlayer p, ItemStack st) {
        if (!p.getInventory().add(st)) p.drop(st, false);
    }

    private static void sound(ServerLevel level, BlockPos b, SoundEvent e, float vol, float pitch) {
        level.playSound(null, b, e, SoundSource.AMBIENT, vol, pitch);
    }

    // ------------------------------------------------------------------ lost things

    /** Something that a player dropped was about to vanish for good. */
    public static void onLost(ItemEntity e) {
        if (!Config.QUIET.get() || !(e.level() instanceof ServerLevel level) || !(e.getOwner() instanceof Player p) || e.getItem().isEmpty()) return;
        WorldState s = WorldState.get(level.getServer());
        if (s.phase.ordinal() < Phase.GATHERING.ordinal()) return;
        keep(s, p.getUUID(), e.getItem());
    }

    private static void keep(WorldState s, UUID who, ItemStack st) {
        ListTag lost = q(s).getList("lost", Tag.TAG_COMPOUND);
        CompoundTag t = new CompoundTag();
        t.putUUID("who", who);
        t.put("item", st.save(new CompoundTag()));
        lost.add(t);
        while (lost.size() > MAX_LOST) lost.remove(0);
        q(s).put("lost", lost);
        s.setDirty();
    }

    private static int countLost(WorldState s, UUID who) {
        ListTag lost = q(s).getList("lost", Tag.TAG_COMPOUND);
        int n = 0;
        for (int i = 0; i < lost.size(); i++) if (lost.getCompound(i).getUUID("who").equals(who)) n++;
        return n;
    }

    private static ItemStack takeLost(WorldState s, UUID who) {
        ListTag lost = q(s).getList("lost", Tag.TAG_COMPOUND);
        for (int i = 0; i < lost.size(); i++) {
            CompoundTag t = lost.getCompound(i);
            if (!t.getUUID("who").equals(who)) continue;
            lost.remove(i);
            s.setDirty();
            return ItemStack.of(t.getCompound("item"));
        }
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ cuttings

    static void sproutPlaced(ServerLevel level, BlockPos pos, ServerPlayer by) {
        if (level.dimension() != Level.OVERWORLD) return;
        WorldState s = WorldState.get(level.getServer());
        CompoundTag t = q(s).getCompound("sprouts");
        if (t.size() >= MAX_SPROUTS || s.corePos == null || Border.distToCenter(s, Vec3.atCenterOf(pos)) < CoreManager.safeRadius(s, s.radius)) {
            if (by != null) hint(by, t.size() >= MAX_SPROUTS ? "Ростков уже " + MAX_SPROUTS + ". Больше корням не удержать." : "Здесь слишком светло, он не приживётся.");
            level.destroyBlock(pos, true);
            return;
        }
        t.putInt(Long.toString(pos.asLong()), by != null && Rays.has(by, "sf3") ? 9 : 6);
        q(s).put("sprouts", t);
        s.setDirty();
        sound(level, pos, SoundEvents.SCULK_CATALYST_BLOOM, 0.7F, 0.8F);
    }

    static void sproutGone(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return;
        WorldState s = WorldState.get(level.getServer());
        CompoundTag t = q(s).getCompound("sprouts");
        if (!t.contains(Long.toString(pos.asLong()))) return;
        t.remove(Long.toString(pos.asLong()));
        s.setDirty();
    }

    /** A cutting that the safe light has reached comes loose. */
    private static void wither(ServerLevel level, WorldState s) {
        CompoundTag t = q(s).getCompound("sprouts");
        for (String k : new ArrayList<>(t.getAllKeys())) {
            BlockPos b = BlockPos.of(Long.parseLong(k));
            if (!level.isLoaded(b)) continue;
            if (!level.getBlockState(b).is(ModBlocks.QUIET_SPROUT.get())) t.remove(k);
            else if (Border.distToCenter(s, Vec3.atCenterOf(b)) < CoreManager.safeRadius(s, s.radius)) level.destroyBlock(b, true);
        }
    }

    // ------------------------------------------------------------------ fruits

    private static final List<String> GIFTS = List.of("shards", "mask", "mend", "forget", "calm", "ray", "way");

    static int shards(int lvl) {
        return 8 + 2 * lvl;
    }

    private static List<String> gifts(MinecraftServer server, WorldState s) {
        List<String> out = new ArrayList<>(GIFTS);
        if (s.adapted.isEmpty()) out.remove("forget");
        // nothing is offered that nobody would notice
        if (server.overworld().players().stream().noneMatch(Quiet::worn)) out.remove("mend");
        if (s.phase != Phase.GATHERING || !Config.NIGHT_EVENTS.get() || s.lastNightDay == server.overworld().getDayTime() / 24000) out.remove("calm");
        if (q(s).getInt("rayStage") == s.stage) out.remove("ray");
        if (nearestCitadel(server.overworld(), s) == null) out.remove("way");
        return out;
    }

    private static boolean worn(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (Distortion.get(p.getInventory().getItem(i)) >= 5) return true;
        return false;
    }

    private static List<String> prices(MinecraftServer server, WorldState s) {
        List<String> out = new ArrayList<>(List.of("fear", "growth", "tired"));
        if (s.phase == Phase.GATHERING && s.stagePoints >= CoreManager.stageCost(server, s) * 0.15) out.add("sparks");
        if (NightEvents.isNight(server.overworld())) out.add("dim");
        if (s.stage >= 2 && Config.CORE_LIFE.get()) out.add("shy");
        return out;
    }

    /** One key grows for each lock, not more. */
    private static boolean wantsKey(WorldState s) {
        return level(s) >= 1 && CoreKeys.keyNeeded(s) && q(s).getInt("keyFor") != s.keysInserted + 1;
    }

    private static void ripen(MinecraftServer server, ServerLevel level, WorldState s) {
        List<String> g = gifts(server, s), p = prices(server, s);
        Collections.shuffle(g, RANDOM);
        Collections.shuffle(p, RANDOM);
        if (wantsKey(s)) g.add(0, "key");
        ListTag fruits = new ListTag();
        for (int i = 0; i < 3; i++) {
            CompoundTag f = new CompoundTag();
            f.putInt("slot", i);
            f.putString("gift", g.get(i));
            f.putString("price", g.get(i).equals("key") ? "deep" : p.get(i % p.size()));
            fruits.add(f);
        }
        q(s).put("fruits", fruits);
        q(s).put("takers", new ListTag());
        hangFruits(level, s, level(s));
        sound(level, center(s), SoundEvents.AMETHYST_CLUSTER_PLACE, 1.2F, 0.5F);
        s.setDirty();
    }

    /** Puts the fruits where the branches of this level hold them. */
    private static void hangFruits(ServerLevel level, WorldState s, int lvl) {
        ListTag fruits = q(s).getList("fruits", Tag.TAG_COMPOUND);
        for (int i = 0; i < fruits.size(); i++) {
            CompoundTag f = fruits.getCompound(i);
            if (f.contains("pos")) {
                BlockPos old = BlockPos.of(f.getLong("pos"));
                if (level.getBlockState(old).is(ModBlocks.QUIET_FRUIT.get())) level.setBlock(old, Blocks.AIR.defaultBlockState(), 2);
            }
            BlockPos at = fruitPos(center(s), lvl, f.getInt("slot"));
            f.putLong("pos", at.asLong());
            BlockState there = level.getBlockState(at);
            if (!there.isAir() && !ours(there)) continue;       // somebody has put a block here: it stays
            level.setBlock(at, ModBlocks.QUIET_FRUIT.get().defaultBlockState().setValue(QuietBlocks.Fruit.KIND, f.getInt("slot")), 3);
        }
    }

    private static void dropFruits(ServerLevel level, WorldState s) {
        ListTag fruits = q(s).getList("fruits", Tag.TAG_COMPOUND);
        for (int i = 0; i < fruits.size(); i++) {
            BlockPos b = BlockPos.of(fruits.getCompound(i).getLong("pos"));
            if (!level.getBlockState(b).is(ModBlocks.QUIET_FRUIT.get())) continue;
            level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
            level.sendParticles(ParticleTypes.ASH, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 25, 0.2, 0.3, 0.2, 0);
        }
        q(s).remove("fruits");
        q(s).putInt("nextFruit", RIPEN - 240 * level(s));
        s.setDirty();
    }

    private static CompoundTag fruitAt(WorldState s, BlockPos b) {
        ListTag fruits = q(s).getList("fruits", Tag.TAG_COMPOUND);
        for (int i = 0; i < fruits.size(); i++) if (fruits.getCompound(i).getLong("pos") == b.asLong()) return fruits.getCompound(i);
        return null;
    }

    static void touchFruit(ServerPlayer p, BlockPos pos) {
        WorldState s = WorldState.get(p.server);
        CompoundTag f = fruitAt(s, pos);
        if (f == null) {
            p.serverLevel().removeBlock(pos, false);
            return;
        }
        if (shut(s)) {
            hint(p, "Плод не отпускает ветку.");
            return;
        }
        if (took(s, p)) {
            hint(p, "Один ты уже сорвал. Остальные не для тебя.");
            return;
        }
        ListTag takers = q(s).getList("takers", Tag.TAG_STRING);
        // The button is held: a click repeats every 4 ticks, a pause starts it over. So nobody takes a deal by accident.
        long tick = p.server.getTickCount();
        long[] pull = PULLED.get(p.getUUID());
        if (pull == null || pull[0] != pos.asLong() || tick - pull[2] > 8) pull = new long[]{pos.asLong(), 0, tick};
        pull[1]++;
        pull[2] = tick;
        PULLED.put(p.getUUID(), pull);
        look(p, s, pos);
        if (pull[1] < PULLS) {
            sound(p.serverLevel(), pos, SoundEvents.CHERRY_LEAVES_STEP, 0.5F, 0.6F + pull[1] * 0.08F);
            return;
        }
        // The price is asked first, and only if there still is something to pay with.
        if (f.getString("price").equals("sparks") && s.stagePoints < CoreManager.stageCost(p.server, s) * 0.1
                || f.getString("price").equals("dim") && !NightEvents.isNight(p.serverLevel())
                || !f.getString("gift").equals("key") && !gifts(p.server, s).contains(f.getString("gift"))
                || f.getString("gift").equals("key") && !wantsKey(s)) {
            hint(p, "Этот плод уже остыл. Остальные ещё ждут.");
            return;
        }
        PULLED.remove(p.getUUID());
        int lvl = level(s);
        PlayerRecord r = s.player(p.getUUID());
        boolean core = pay(p.server, s, r, p, f.getString("price"));
        grant(p.server, s, r, p, f.getString("gift"));
        takers.add(net.minecraft.nbt.StringTag.valueOf(p.getStringUUID()));
        q(s).put("takers", takers);
        CompoundTag deals = q(s).getCompound("deals");
        deals.putInt(p.getStringUUID(), deals.getInt(p.getStringUUID()) + 1);
        q(s).put("deals", deals);
        ServerLevel level = p.serverLevel();
        sound(level, pos, SoundEvents.SCULK_CATALYST_BLOOM, 1F, 0.6F);
        level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.2, 0.3, 0.2, 0.02);
        ListTag fruits = q(s).getList("fruits", Tag.TAG_COMPOUND);
        fruits.remove(f);
        level.removeBlock(pos, false);
        int may = Math.min(2, Math.max(1, CoreManager.activePlayers(p.server, s).size()));
        boolean more = takers.size() < may;
        if (!more) dropFruits(level, s);
        // The whole place takes a breath: the blooms close and slowly open again.
        for (long l : longs(s, "blooms")) {
            BlockPos b = BlockPos.of(l);
            BlockState st = level.getBlockState(b);
            if (st.is(ModBlocks.HUSH_BLOOM.get()) && st.getValue(QuietBlocks.Bloom.STAGE) == 2) level.setBlock(b, st.setValue(QuietBlocks.Bloom.STAGE, 1), 2);
        }
        QuietCards.news(p, "Сделка состоялась", QuietCards.deal(f.getString("gift"), f.getString("price"), lvl, Rays.has(p, "sf2"), true),
                more ? "Остальные плоды ждут твоего друга" : fruitNews(s) + ". Осколок Тьмы в дупло ускорит", 200);
        s.setDirty();
        MinecraftServer server = p.server;
        UUID id = p.getUUID();
        if (core) Scheduler.later(100, () -> CoreManager.sayAll(server, "quiet.core.paid", Map.of()));
        else Scheduler.later(60, () -> {
            ServerPlayer pp = server.getPlayerList().getPlayer(id);
            if (pp != null) Voices.say(server, Lines.INSTANCE.pick("quiet.deal"), List.of(pp), Map.of("name", pp.getGameProfile().getName()));
        });
    }

    /** Returns true if it was the light that paid. The player may be absent only in the self test. */
    private static boolean pay(MinecraftServer server, WorldState s, PlayerRecord r, ServerPlayer p, String price) {
        double k = Rays.has(r, "sf2") ? 0.6 : 1;
        switch (price) {
            case "fear" -> r.concern = Math.min(100, r.concern + 25 * k);
            case "growth" -> s.darkSeconds += (long) (30 * 60 * k);
            case "tired" -> {
                if (p != null) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) (10 * 60 * 20 * k), 0, false, false, true));
            }
            case "sparks" -> s.stagePoints = Math.max(0, s.stagePoints - CoreManager.stageCost(server, s) * 0.1 * k);
            case "dim" -> NightEvents.dim(s, 1 - 0.15 * k);
            case "shy" -> Friends.cool(s, r.id, 15 * k);
            case "deep" -> {
                s.darkSeconds += (long) (60 * 60 * k);
                r.concern = Math.min(100, r.concern + 30 * k);
            }
            default -> { }
        }
        s.setDirty();
        return price.equals("sparks") || price.equals("dim") || price.equals("growth") || price.equals("deep");
    }

    private static void grant(MinecraftServer server, WorldState s, PlayerRecord r, ServerPlayer p, String gift) {
        int lvl = level(s);
        switch (gift) {
            case "shards" -> {
                if (p == null) break;
                give(p, new ItemStack(ModItems.DARK_SHARD.get(), shards(lvl)));
                give(p, lvl >= 3 ? new ItemStack(ModItems.STAR_GLASS.get()) : new ItemStack(ModItems.ASH_THREAD.get(), 2 + lvl));
            }
            case "mask" -> {
                CompoundTag m = q(s).getCompound("masks");
                m.putLong(r.id.toString(), now(s) + 20 * 60);
                q(s).put("masks", m);
            }
            case "mend" -> {
                if (p != null) Distortion.cleanAll(p, 100);
            }
            case "forget" -> {
                List<String> known = new ArrayList<>(s.adapted);
                if (known.isEmpty()) break;
                String h = known.get(RANDOM.nextInt(known.size()));
                s.adapted.remove(h);
                s.habits.put(h, 0.0);
            }
            case "calm" -> s.lastNightDay = server.overworld().getDayTime() / 24000;
            case "ray" -> {
                Rays.give(server, r, 2, "тихий плод");
                q(s).putInt("rayStage", s.stage);
            }
            case "way" -> {
                BlockPos c = nearestCitadel(server.overworld(), s);
                if (c != null && p != null) p.sendSystemMessage(Component.literal("Ты знаешь, где она, будто жил там: " + c.getX() + ", " + c.getZ()).withStyle(ChatFormatting.AQUA));
            }
            case "key" -> {
                q(s).putInt("keyFor", s.keysInserted + 1);
                if (p != null) give(p, new ItemStack(ModItems.CORE_KEY.get()));
            }
            default -> { }
        }
        s.setDirty();
    }

    private static BlockPos nearestCitadel(ServerLevel level, WorldState s) {
        if (!Config.CITADELS.get()) return null;
        for (int i = 0; i < Citadels.count(); i++) if (!Citadels.taken(s, i)) return Citadels.position(level, s, i);
        return null;
    }

    // ------------------------------------------------------------------ admin

    /** Admin: shows the place at once, at any level. */
    public static String force(MinecraftServer server, int lvl) {
        WorldState s = WorldState.get(server);
        ServerLevel level = server.overworld();
        if (s.corePos == null) return "no Core";
        q(s).putDouble("growth", GROWTH[Math.max(0, Math.min(MAX_LEVEL, lvl))]);
        q(s).putLong("shutUntil", 0);
        REFUSED.clear();
        for (int i = 0; i < 10 && !exists(s); i++) settle(server, s, level, true);
        if (!exists(s)) return "no room " + REFUSED;
        raise(level, s);
        if (!q(s).contains("fruits")) ripen(server, level, s);
        BlockPos o = center(s);
        return "Quiet place: " + o.getX() + " " + o.getY() + " " + o.getZ() + ", level " + level(s);
    }

    public static void reset(ServerLevel level, WorldState s) {
        if (exists(s)) leave(level, s);
        s.quiet = new CompoundTag();
        clear();
    }

    /** For the server test: everything that works without a player. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        ServerLevel level = server.overworld();
        CompoundTag kept = s.quiet;
        double points = s.stagePoints, target = s.targetRadius, shrink = s.nightShrink;
        long dark = s.darkSeconds, night = s.lastNightDay;
        s.quiet = new CompoundTag();
        StringBuilder out = new StringBuilder("Quiet: ");
        for (int l = 0; l <= MAX_LEVEL; l++) {
            String r = force(server, l);
            if (!exists(s)) return out + r;
            BlockPos o = center(s);
            int fruits = 0, wood = 0, blooms = 0;
            for (int i = 0; i < 3; i++) if (level.getBlockState(fruitPos(o, l, i)).is(ModBlocks.QUIET_FRUIT.get())) fruits++;
            for (long b : longs(s, "tree")) if (level.getBlockState(BlockPos.of(b)).is(ModBlocks.SILENT_WOOD.get())) wood++;
            for (long b : longs(s, "blooms")) if (level.getBlockState(BlockPos.of(b)).is(ModBlocks.HUSH_BLOOM.get())) blooms++;
            boolean mouth = false;
            for (long b : longs(s, "tree")) mouth |= level.getBlockState(BlockPos.of(b)).is(ModBlocks.QUIET_HOLLOW.get());
            out.append(l).append(fruits == 3 && mouth && wood >= 8 + l * 4 && blooms >= 4 + l * 2 ? " ok, " : " bad(" + fruits + " " + wood + " " + blooms + " " + mouth + "), ");
        }
        BlockPos o = center(s);
        Vec3 in = Vec3.atCenterOf(o);
        out.append("allows ").append(allows(s, in)).append(" ").append(allows(s, in.add(RADIUS + 5, 0, 0)));
        noise = 90;
        showEyes(level, s);
        int open = 0;
        for (long b : longs(s, "tree")) {
            BlockState st = level.getBlockState(BlockPos.of(b));
            if (st.is(ModBlocks.SILENT_WOOD.get()) && st.getValue(QuietBlocks.Wood.EYE) == 2) open++;
        }
        shut(level, s, SHUT);
        out.append(", eyes ").append(open > 0).append(", shut ").append(shut(s));
        q(s).putLong("clock", now(s) + SHUT + 1);
        out.append(" ").append(shut(s));
        PlayerRecord r = new PlayerRecord(new UUID(7, 7));
        for (String price : List.of("fear", "growth", "tired", "sparks", "dim", "shy", "deep")) pay(server, s, r, null, price);
        for (String gift : GIFTS) grant(server, s, r, null, gift);
        out.append(", deals ").append(r.concern >= 55 && r.rays == 2 && s.darkSeconds > dark);
        keep(s, r.id, new ItemStack(Items.DIAMOND));
        out.append(", kept ").append(takeLost(s, new UUID(1, 1)).isEmpty() && takeLost(s, r.id).is(Items.DIAMOND) && takeLost(s, r.id).isEmpty());
        long[] all = longs(s, "tree");
        leave(level, s);
        int rest = 0;
        for (long b : all) if (ours(level.getBlockState(BlockPos.of(b)))) rest++;
        int stain = dark(level, o);
        // the same ground as older versions left it, and a few lone spots that are not a floor
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            if (x * x + z * z > 25) continue;
            level.setBlock(o.offset(x, -2, z), Blocks.DIRT.defaultBlockState(), 2);
            if (x % 4 == 0 && z % 4 == 0) level.setBlock(o.offset(x, -1, z), ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        }
        int few = dark(level, o);
        Scars.sweep(level, new ChunkPos(o), List.of());
        boolean lone = few > 0 && dark(level, o) == few;
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (x * x + z * z <= 25) level.setBlock(o.offset(x, -1, z), ModBlocks.GLOOM_GRASS.get().defaultBlockState(), 2);
        Scars.sweep(level, new ChunkPos(o), List.of());
        out.append(", ground ").append(stain).append(" ").append(lone).append(" ").append(dark(level, o));
        boolean words = true;
        for (int l = 0; l <= MAX_LEVEL; l++) {
            for (String g : QuietCards.GIFTS) words &= QuietCards.gift(g, l).length() > 1;
            words &= !QuietCards.next(l).isEmpty();
        }
        for (String g : QuietCards.PRICES) words &= QuietCards.price(g, true).length() > 1 && !QuietCards.price(g, false).equals("?");
        out.append(", words ").append(words && QuietCards.GIFTS.containsAll(GIFTS));
        out.append(", left ").append(rest).append(" ").append(exists(s));
        s.quiet = kept;
        s.stagePoints = points;
        s.targetRadius = target;
        s.nightShrink = shrink;
        s.darkSeconds = dark;
        s.lastNightDay = night;
        s.settlers.getCompound("bonds").remove(r.id.toString());
        clear();
        s.setDirty();
        return out.toString();
    }

    private static int dark(ServerLevel level, BlockPos o) {
        int n = 0;
        for (BlockPos b : BlockPos.betweenClosed(o.offset(-5, -6, -5), o.offset(5, 2, 5))) if (level.getBlockState(b).getBlock() instanceof DarknessBlock) n++;
        return n;
    }

    private Quiet() {}
}
