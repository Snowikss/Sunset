package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Places beyond the Wall that have to be held, each by its own rule: a bell that hurts the shadows and calls more of them,
 * a house with four openings to board up, three lamps to keep burning around a tower, a light to walk round a ring.
 * They appear one by one on wild ground, also in worlds that are already going on, and never over anything built by players.
 * A Keeper may stand there without a lantern. The reward is a chest with loot of its own for everyone.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID)
public final class Holds {
    private static final Random RANDOM = new Random();
    /** After so many searches without a dry place the next one may stand in a lake or in the sea, on ground of its own. */
    static final int SEA = 24;
    /** Lamps around the tower, from its middle. */
    static final int[][] PLINTHS = {{0, 8}, {-7, -4}, {7, -4}};
    /** Openings of the house, the lower block of two: x, y, z and the way out. The door is the first. */
    private static final int[][] OPENINGS = {{0, 0, 4, 0, 1}, {0, 1, -4, 0, -1}, {4, 1, 0, 1, 0}, {-4, 1, 0, -1, 0}};
    private static final String[] DIRS = {"севере", "северо-востоке", "востоке", "юго-востоке", "юге", "юго-западе", "западе", "северо-западе"};

    public enum Kind {
        TOLLS("Колокольня", 10, 3, "Каждый удар бьёт по теням и зовёт новых. После третьего можно остановиться и забрать своё, после седьмого награда лучшая. Уйдёте раньше, останетесь ни с чем.",
                "колокол ваш: его можно будить снова и снова, каждый раз за новый сундук."),
        HOUSE("Дом у дороги", 9, 6, "Скоро они придут к лампаде. Заколотите дверь и окна любыми блоками (доски в бочке) и чините, что сломают. Уголь или тлеющий уголёк в лампаду возвращает ей силу.",
                "постойте у лампады: раны затягиваются, тревога уходит, и с собой на десять минут четыре лишних сердца."),
        LAMPS("Погасший маяк", 11, 6, "Маяк берёт огонь у трёх лампад вокруг. Тени будут их гасить, вы зажигайте снова: чем больше горит, тем быстрее он проснётся.",
                "от Ядра до маяка легла светлая дорога, по ней можно ходить без фонаря Тьмы."),
        RING("Каменный круг", 12, 6, "Ведите огонь по кругу, от лампады к лампаде. Он идёт, пока кто-то рядом, и пятится, когда до него дотянулась тень.",
                "коснитесь огня в середине круга: раз в день он наполняет фонари.");

        final String title;
        final int radius, restDays;
        final String rule;
        /** What the place gives for good once it has been held. */
        final String gift;

        Kind(String title, int radius, int restDays, String rule, String gift) {
            this.title = title;
            this.radius = radius;
            this.restDays = restDays;
            this.rule = rule;
            this.gift = gift;
        }
    }

    /** A lamp of the ring, from its middle. */
    static int[] stand(int k) {
        double a = k * Math.PI / 4;
        return new int[]{(int) Math.round(Math.cos(a) * 9.4), (int) Math.round(Math.sin(a) * 9.4)};
    }

    // ------------------------------------------------------------------ what is kept

    public static final class Data extends SavedData {
        CompoundTag sites = new CompoundTag();
        /** The two big buildings, kept by {@link Lairs}. */
        CompoundTag lairs = new CompoundTag();
        long lastDay = -1;
        int tries;
        /** The big buildings count their own searches, so that neither side uses up the luck of the other. */
        int lairTries;
        /** Ruins whose chest is known to give everyone their own loot. */
        final java.util.Set<Integer> mended = new java.util.HashSet<>();

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.sites = t.getCompound("sites");
            d.lairs = t.getCompound("lairs");
            d.lastDay = t.contains("lastDay") ? t.getLong("lastDay") : -1;
            d.tries = t.getInt("tries");
            d.lairTries = t.getInt("lairTries");
            for (int i : t.getIntArray("mended")) d.mended.add(i);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.put("sites", sites);
            t.put("lairs", lairs);
            t.putLong("lastDay", lastDay);
            t.putInt("tries", tries);
            t.putInt("lairTries", lairTries);
            t.putIntArray("mended", mended.stream().mapToInt(i -> i).toArray());
            return t;
        }

        CompoundTag site(Kind k) {
            return sites.contains(k.name()) ? sites.getCompound(k.name()) : null;
        }

        BlockPos pos(Kind k) {
            CompoundTag t = site(k);
            return t == null ? null : BlockPos.of(t.getLong("pos"));
        }
    }

    static Data data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "fadedworld_holds");
    }

    /** Is there one of the places within this many blocks of its edge? For everything else that looks for room. */
    public static boolean near(ServerLevel level, BlockPos at, int room) {
        for (int[] c : circles(level)) if (Math.hypot(at.getX() - c[0], at.getZ() - c[1]) < c[2] + room) return true;
        return false;
    }

    /** Circles that keep their own ground: x, z, radius. */
    static List<int[]> circles(ServerLevel level) {
        Data d = data(level);
        List<int[]> out = new ArrayList<>();
        for (Kind k : Kind.values()) {
            BlockPos o = d.pos(k);
            if (o != null) out.add(new int[]{o.getX(), o.getZ(), k.radius});
        }
        for (Lairs.Kind k : Lairs.Kind.values()) {
            BlockPos o = Lairs.pos(d, k);
            if (o != null) out.add(new int[]{o.getX(), o.getZ(), k.radius});
        }
        return out;
    }

    /** A place to which the Wall may open: its middle, how far around it the Darkness stays open, and whether a road from the Core leads there already. */
    record Way(int x, int z, double radius, boolean road) {}

    static List<Way> ways(ServerLevel level) {
        Data d = data(level);
        List<Way> out = new ArrayList<>();
        for (Kind k : Kind.values()) {
            BlockPos o = d.pos(k);
            if (o != null) out.add(new Way(o.getX(), o.getZ(), k.radius + 6, k == Kind.LAMPS && won(d, k)));
        }
        return out;
    }

    static double flat(BlockPos o, double x, double z) {
        return Math.hypot(x - o.getX() - 0.5, z - o.getZ() - 0.5);
    }

    /** The Darkness does not close over these places; a lit lighthouse also keeps a way open from the Core. */
    public static boolean open(ServerLevel level, WorldState s, Vec3 at) {
        Data d = data(level);
        for (int[] c : circles(level)) if (Math.hypot(at.x - c[0] - 0.5, at.z - c[1] - 0.5) < c[2] + 6) return true;
        return road(d, s, at) < 4;
    }

    private static boolean won(Data d, Kind k) {
        CompoundTag t = d.site(k);
        return t != null && t.getBoolean("won");
    }

    private static double road(Data d, WorldState s, Vec3 at) {
        BlockPos o = d.pos(Kind.LAMPS);
        if (o == null || s.corePos == null || !won(d, Kind.LAMPS)) return 1e9;
        double ax = s.corePos.getX() + 0.5, az = s.corePos.getZ() + 0.5, vx = o.getX() + 0.5 - ax, vz = o.getZ() + 0.5 - az;
        double t = Mth.clamp(((at.x - ax) * vx + (at.z - az) * vz) / Math.max(1, vx * vx + vz * vz), 0, 1);
        return Math.hypot(at.x - ax - vx * t, at.z - az - vz * t);
    }

    // ------------------------------------------------------------------ finding a place

    static double light(WorldState s) {
        return Math.max(Math.max(s.radius, s.targetRadius), s.nightShrink);
    }

    static int surface(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (level.getBlockState(b).is(BlockTags.LOGS) && natural(level, b)) b.move(Direction.DOWN);
        return b.getY();
    }

    /** What kept the new places away since the last one was found, for the log. */
    static final Map<String, Integer> WHY = new java.util.TreeMap<>();

    /** Ground nobody has touched; the mossy boulders of old taigas are a part of it, and so is what grows by itself. */
    private static boolean natural(ServerLevel level, BlockPos p) {
        if (Settlers.isWild(level, p)) return true;
        BlockState b = level.getBlockState(p);
        return b.is(Blocks.BROWN_MUSHROOM) || b.is(Blocks.RED_MUSHROOM) || b.is(Blocks.SWEET_BERRY_BUSH) || b.is(Blocks.MOSSY_COBBLESTONE) && level.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_TAIGA);
    }

    private static int no(String why) {
        WHY.merge(why, 1, Integer::sum);
        return Integer.MIN_VALUE;
    }

    private static String name(ServerLevel level, BlockPos p) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getPath();
    }

    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> SCOUT =
            net.minecraft.server.level.TicketType.create("fadedworld_scout", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 600);
    /** Spots out of sight that are being loaded: for whom, where, and how many searches ago. */
    private static final Map<String, BlockPos> AIMS = new java.util.HashMap<>();
    private static final Map<String, Integer> AGE = new java.util.HashMap<>();

    static BlockPos scouted(String what) {
        return AIMS.get(what);
    }

    /** Has the land at a spot out of sight loaded in the background, to be looked at by a later search. Null: only go on with the spot chosen before. */
    static void scout(ServerLevel level, String what, BlockPos at, int radius) {
        if (AIMS.containsKey(what) && AGE.merge(what, 1, Integer::sum) < 40) at = AIMS.get(what);       // the same spot again: new land takes its time
        else if (at == null) {
            AIMS.remove(what);
            return;
        } else {
            AIMS.put(what, at);
            AGE.put(what, 0);
        }
        net.minecraft.world.level.ChunkPos c = new net.minecraft.world.level.ChunkPos(at);
        level.getChunkSource().addRegionTicket(SCOUT, c, (radius >> 4) + 2, c);
    }

    /** Of two spots the one nearer to somebody: more of its land is there already. */
    static BlockPos closer(ServerLevel level, BlockPos a, BlockPos b) {
        return a == null || way(level, b) < way(level, a) ? b : a;
    }

    private static double way(ServerLevel level, BlockPos at) {
        double best = 1e9;
        for (ServerPlayer p : level.players()) best = Math.min(best, flat(at, p.getX(), p.getZ()));
        return best;
    }

    private static int searches;

    /** Admin: how the search for new places is going. */
    public static String search(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Data d = data(level);
        StringBuilder out = new StringBuilder("Search: up " + seconds + " s, searches " + searches + ", tries " + d.tries + " and " + d.lairTries + ", day " + level.getDayTime() / 24000 + " last " + d.lastDay
                + ", time " + level.getDayTime() % 24000 + ", tick " + (int) server.getAverageTickTime() + " ms, why " + WHY);
        AIMS.forEach((what, at) -> {
            int there = 0, all = 0;
            for (int cx = at.getX() - 34 >> 4; cx <= at.getX() + 34 >> 4; cx++) for (int cz = at.getZ() - 34 >> 4; cz <= at.getZ() + 34 >> 4; cz++) {
                all++;
                if (level.getChunkSource().hasChunk(cx, cz)) there++;
            }
            out.append("; ").append(what).append(" waits for ").append(at.toShortString()).append(", ").append(there).append(" of ").append(all).append(" chunks, asked ").append(AGE.get(what)).append(" times");
        });
        return out.toString();
    }

    static void looked(String what) {
        AIMS.remove(what);
    }

    /** Another search came to nothing. */
    static void nothing(Data d, String what, boolean lair) {
        int tries = lair ? ++d.lairTries : ++d.tries;
        d.setDirty();
        if (tries % 4 == 0) FadedWorld.LOGGER.info("{}: no room after {} tries: {}", what, tries, WHY);
    }

    /** Is a spot out of sight worth loading? Told from the shape of the land as it was made, without a single block of it. */
    static boolean promising(ServerLevel level, WorldState s, BlockPos at, int radius, int slope, boolean water) {
        if (taken(level, s, at, radius + 3)) return false;
        var chunks = level.getChunkSource();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, wet = 0;
        for (int i = 0; i < 13; i++) {
            double a = i * Math.PI / 3, r = i == 0 ? 0 : i < 7 ? radius * 0.55 : radius + 1;
            int y = chunks.getGenerator().getBaseHeight(at.getX() + Mth.floor(Math.cos(a) * r), at.getZ() + Mth.floor(Math.sin(a) * r), Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState());
            if (y < level.getSeaLevel()) {
                if (++wet > 1 && !water) return no("water") > 0;
                y = level.getSeaLevel();
            }
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        return high - low <= slope * 2 && high < 250 || no("slope") > 0;
    }

    /** Does something of the mod's own stand here or belong here? */
    private static boolean taken(ServerLevel level, WorldState s, BlockPos at, int r) {
        if (s.keySite != null && s.keySite.atY(0).distSqr(at.atY(0)) < (r + 10) * (r + 10)) return no("key") < 0;
        for (int i = 0; i < Citadels.count(); i++) if (Citadels.position(level, s, i).distSqr(at.atY(0)) < (r + 14) * (r + 14)) return no("citadel") < 0;
        for (Ruins.Site u : Ruins.sites()) if (Ruins.position(level, s, u).distSqr(at.atY(0)) < (r + 8) * (r + 8)) return no("ruin") < 0;
        BlockPos quiet = Quiet.center(s);
        if (quiet != null && quiet.atY(0).distSqr(at.atY(0)) < (r + Quiet.RADIUS + 6) * (r + Quiet.RADIUS + 6)) return no("grove") < 0;
        if (near(level, at, r + 14)) return no("neighbour") < 0;
        return false;
    }

    /** The height of the floor for this place, or MIN_VALUE when it does not fit here. */
    static int suits(ServerLevel level, WorldState s, BlockPos at, int radius, int slope) {
        return suits(level, s, at, radius, slope, false);
    }

    /** With water true a lake or a sea will do. */
    static int suits(ServerLevel level, WorldState s, BlockPos at, int radius, int slope, boolean water) {
        int r = radius + 3;
        if (taken(level, s, at, r)) return Integer.MIN_VALUE;
        List<Integer> heights = new ArrayList<>();
        int wet = 0;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > r * r) continue;
            int gx = at.getX() + x, gz = at.getZ() + z;
            BlockPos b = new BlockPos(gx, surface(level, gx, gz), gz);
            if (!level.getFluidState(b).isEmpty()) wet++;
            else if (!natural(level, b)) return no(name(level, b));
            else if ((x + z) % 3 == 0 && Settlers.looksBuilt(level, b) && level.getBlockState(b.above()).isFaceSturdy(level, b.above(), Direction.UP)) return no("hollow");
            for (int y = b.getY() + 1, top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, gx, gz); y < top; y++) {
                BlockPos up = new BlockPos(gx, y, gz);
                BlockState u = level.getBlockState(up);
                if (!u.isAir() && !natural(level, up) || u.hasProperty(LeavesBlock.PERSISTENT) && u.getValue(LeavesBlock.PERSISTENT)) return no(name(level, up));
            }
            heights.add(b.getY());
        }
        heights.sort(null);
        int low = heights.get(0), high = heights.get(heights.size() - 1), mid = heights.get(heights.size() / 2);
        if (!water && wet > heights.size() / 8) return no("water");
        if (high - mid > slope || mid - low > slope || high > 255) return no("slope");
        // chests, furnaces and beds under the ground are somebody's cellar
        for (int cx = at.getX() - r >> 4; cx <= at.getX() + r >> 4; cx++) for (int cz = at.getZ() - r >> 4; cz <= at.getZ() + r >> 4; cz++) {
            for (BlockPos be : level.getChunk(cx, cz).getBlockEntitiesPos()) if (be.getY() > low - 14 && be.atY(0).distSqr(at.atY(0)) < (r + 3) * (r + 3)) return no("cellar");
        }
        return mid + 1;
    }

    private static boolean settle(MinecraftServer server, WorldState s, Kind kind, boolean force) {
        ServerLevel level = server.overworld();
        Data d = data(level);
        String what = "Hold " + kind;
        double out = light(s) + kind.radius + 12, more = Math.min(force ? 400 : 60, d.tries * (force ? 7 : 3));
        BlockPos seen = force ? null : scouted(what), last = null;
        boolean looked = false;
        int asked = 0;          // the shape of unseen land takes a while to work out: a few spots at a time
        double a = RANDOM.nextDouble() * Math.PI * 2;
        int looks = force ? 4 : 16;
        boolean any = force && d.tries > 5, sea = any || d.tries > SEA, waiting = seen != null;
        int slope = any ? 24 : 4 + Math.min(5, d.tries / 2);
        for (int i = 0; i < looks; i++, a += Math.PI * 2 / looks) {
            double r = out + (force ? more : RANDOM.nextDouble() * more) + RANDOM.nextInt(8);
            BlockPos at = i == 0 && seen != null ? seen : new BlockPos(Mth.floor(s.corePos.getX() + 0.5 + Math.cos(a) * r), 0, Mth.floor(s.corePos.getZ() + 0.5 + Math.sin(a) * r));
            if (!loaded(level, at, kind.radius + 8, force)) {
                if (!waiting && asked++ < 3 && promising(level, s, at, kind.radius, slope, sea)) last = closer(level, last, at);
                continue;
            }
            looked = true;
            if (at == seen) looked(what);
            int y = suits(level, s, at, kind.radius, slope, sea);
            if (y == Integer.MIN_VALUE) continue;
            d.tries = 0;
            looked(what);
            WHY.clear();
            BlockPos o = at.atY(y);
            clearing(level, o, kind.radius, 6, 22);
            HoldBuilds.build(level, o, kind, level.getSeed() ^ o.asLong());
            CompoundTag t = new CompoundTag();
            t.putLong("pos", o.asLong());
            d.sites.put(kind.name(), t);
            d.setDirty();
            FadedWorld.LOGGER.info("Hold {} stands at {}", kind, o);
            return true;
        }
        if (looked || !waiting && last == null) nothing(d, what, false);
        if (!force) scout(level, what, last, kind.radius + 8);
        return false;
    }

    static boolean loaded(ServerLevel level, BlockPos at, int r, boolean force) {
        for (int cx = at.getX() - r >> 4; cx <= at.getX() + r >> 4; cx++) for (int cz = at.getZ() - r >> 4; cz <= at.getZ() + r >> 4; cz++) {
            if (force) level.getChunk(cx, cz);
            else if (!level.getChunkSource().hasChunk(cx, cz)) return false;
        }
        return true;
    }

    /** Level ground for the building; around it the land comes up or goes down in steps, not in a wall. Only wild blocks are touched. */
    static void clearing(ServerLevel level, BlockPos o, int radius, int ledge, int height) {
        int apron = radius + ledge;
        for (int x = -apron; x <= apron; x++) for (int z = -apron; z <= apron; z++) {
            double d = Math.hypot(x, z);
            if (d > apron) continue;
            int gx = o.getX() + x, gz = o.getZ() + z, top = surface(level, gx, gz), floor = o.getY() - 1;
            int ease = (int) Math.max(0, Math.round((d - radius) * 1.1));
            BlockPos g = new BlockPos(gx, top, gz);
            if (d > radius && (Settlers.looksBuilt(level, g) || !natural(level, g))) continue;
            BlockState skin = level.getBlockState(g), body = skin.is(BlockTags.SAND) ? Blocks.SANDSTONE.defaultBlockState() : ModBlocks.ASH_SOIL.get().defaultBlockState();
            if (!skin.getFluidState().isEmpty() || skin.isAir()) skin = body;
            int want = Mth.clamp(top, floor - ease, floor + ease);
            if (d <= radius || top > want) for (int y = Math.max(top, o.getY() + (d <= radius ? height : 0)); y > want; y--) {
                BlockPos b = new BlockPos(gx, y, gz);
                BlockState st = level.getBlockState(b);
                if (!st.isAir() && (natural(level, b) || !st.getFluidState().isEmpty())) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            if (top != want) level.setBlock(new BlockPos(gx, want, gz), skin, 2 | 16);
            for (int y = want - 1; y > want - 14; y--) {
                BlockPos b = new BlockPos(gx, y, gz);
                if (y <= top && level.getBlockState(b).isFaceSturdy(level, b, Direction.UP)) break;
                level.setBlock(b, body, 2 | 16);
            }
        }
    }

    // ------------------------------------------------------------------ a running defence

    private static final class Run {
        final Kind kind;
        final BlockPos o;
        /** How many hold it now: the strength of the shadows. How long it takes is set by those who began. */
        int keepers;
        final int began;
        /** Early in the Epoch fewer come. */
        int age = 1;
        final boolean test;
        final ServerBossEvent bar;
        final List<DarkMonster> mobs = new ArrayList<>();
        final Map<DarkMonster, int[]> work = new java.util.HashMap<>();   // opening (or lamp), seconds of gnawing, inside, stuck for, last distance
        final Map<Foe, Integer> came = new java.util.HashMap<>();
        int seconds, away, next = 8;
        // the bell
        int tolls, rest, coming, quiet;
        // the house
        int life = 100;
        // the lamps
        double fed;
        int dark;
        // the ring
        double angle;
        int lit;
        boolean held;
        Display flame;

        Run(Kind kind, BlockPos o, int keepers, boolean test) {
            this.kind = kind;
            this.o = o;
            this.keepers = began = keepers;
            this.test = test;
            bar = new ServerBossEvent(Component.literal(kind.title), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        }

        int cap() {
            return Crowd.mobs(age, keepers, 3, 7, 9, 11);
        }
    }

    private static Run run;
    /** Who has been told since the start of the server what a place gives. */
    private static final java.util.Set<String> GREETED = new java.util.HashSet<>();
    private static int seconds;

    /** Is this player holding one of the places now (for music)? */
    static boolean holding(ServerPlayer p) {
        return run != null && run.bar.getPlayers().contains(p);
    }

    public static void clear() {
        run = null;
        seconds = 0;
        GREETED.clear();
        AIMS.clear();
        AGE.clear();
        WHY.clear();
        Lairs.clear();
    }

    public static void reset(ServerLevel level) {
        if (run != null) stop(level);
        Data d = data(level);
        d.sites = new CompoundTag();
        d.lairs = new CompoundTag();
        Lairs.reset(level);
        d.lastDay = -1;
        d.tries = 0;
        d.lairTries = 0;
        d.mended.clear();
        d.setDirty();
        clear();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        clear();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !Config.HOLDS.get()) return;
        MinecraftServer server = e.getServer();
        WorldState s = WorldState.get(server);
        if (s.corePos == null || s.phase.ordinal() < Phase.GATHERING.ordinal()) return;
        if (run != null && run.kind == Kind.RING) flame(server.overworld(), run);
        if (server.getTickCount() % 20 != 7) return;
        seconds++;
        if (run != null) second(server, s, run);
        if (!server.getPlayerList().getPlayers().isEmpty()) idle(server, s);
    }

    /** One new place a day, and whatever goes on around those that stand. */
    private static void idle(MinecraftServer server, WorldState s) {
        ServerLevel level = server.overworld();
        Data d = data(level);
        long day = level.getDayTime() / 24000, time = level.getDayTime() % 24000;
        if (seconds % 5 == 0) Ruins.mend(level, s, d);
        if (seconds % 5 == 0 && s.stage >= 1 && run == null && day != d.lastDay && time < 11000) {
            searches++;
            // a big building needs the most room, so the morning is its own; a smaller place would take the day from it
            boolean due = Lairs.settle(server, s, d);
            if (day != d.lastDay && !(due && time < 6000)) for (Kind k : Kind.values()) {
                if (d.site(k) != null) continue;
                int before = d.tries;
                if (settle(server, s, k, false)) {
                    d.lastDay = day;
                    d.setDirty();
                    BlockPos o = d.pos(k);
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        Voices.sayTo(p, "narrator", hint(k), 120);
                        p.sendSystemMessage(where(s, o, "Во Тьме что-то показалось: ").append(Quests.way("hold" + k.ordinal())));
                    }
                    break;
                }
                if (d.tries == before || d.tries % 3 != 0) break;        // no room for this one now: the next may be luckier
            }
        }
        Lairs.second(level, s, d);
        for (Kind k : Kind.values()) {
            BlockPos o = d.pos(k);
            if (o == null) continue;
            CompoundTag t = d.site(k);
            boolean won = t.getBoolean("won");
            pillar(level, d, k, o, t);
            for (ServerPlayer p : level.players()) {
                double far = flat(o, p.getX(), p.getZ());
                // a spark over the roof shows the way until the place is won
                if (!won && far < 170 && seconds % 2 == 0) level.sendParticles(p, ParticleTypes.END_ROD, true, o.getX() + 0.5, o.getY() + 24, o.getZ() + 0.5, 4, 0.2, 3, 0.2, 0);
                if (p.isSpectator() || far > k.radius + 5 || run != null && run.kind == k) continue;
                if (won && k == Kind.HOUSE && far < 5 && seconds % 4 == 0) {
                    p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 110, 0, true, false));
                    PlayerRecord r = s.player(p.getUUID());
                    r.concern = Math.max(0, r.concern - 2);
                    MobEffectInstance warm = p.getEffect(MobEffects.ABSORPTION);
                    if (warm == null || warm.getDuration() < 20 * 60 * 9) {
                        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 60 * 10, 1, true, false, true));
                        if (warm == null) say(p, "Тепло дома: четыре лишних сердца на десять минут.");
                    }
                }
                if (won && GREETED.add(k.name() + p.getUUID())) p.sendSystemMessage(Component.literal(k.title + ". ").withStyle(ChatFormatting.GOLD).append(Component.literal(k.gift + (rested(level, t, k)
                        ? " Место можно защитить снова, за новый сундук." : "")).withStyle(ChatFormatting.GRAY)));
                boolean lost = LightItems.burningDarkLantern(p).isEmpty() && Border.distToCenter(s, p.position()) > s.radius && road(d, s, p.position()) > 4;
                if (seconds % 12 == 0 && (lost || rested(level, t, k))) p.displayClientMessage(Component.literal(rested(level, t, k)
                        ? (k == Kind.TOLLS ? "Ударь в колокол, если готов." : "Коснись лампады, если готов.") + (lost ? " Присядь и коснись, чтобы вернуться к Ядру." : "")
                        : "Фонаря Тьмы нет. Присядь и коснись " + (k == Kind.TOLLS ? "колокола" : "лампады") + ": дорогу домой покажут.").withStyle(ChatFormatting.GOLD), true);
            }
        }
        if (won(d, Kind.LAMPS) && seconds % 2 == 0) {
            BlockPos o = d.pos(Kind.LAMPS);
            for (ServerPlayer p : level.players()) {
                if (road(d, s, p.position()) > 40) continue;
                Vec3 from = Vec3.atCenterOf(s.corePos), way = Vec3.atCenterOf(o).subtract(from).multiply(1, 0, 1);
                double len = way.length();
                for (double k = s.radius; k < len; k += 5) {
                    int x = Mth.floor(from.x + way.x * k / len), z = Mth.floor(from.z + way.z * k / len);
                    if (p.distanceToSqr(x, p.getY(), z) > 48 * 48 || !level.hasChunkAt(new BlockPos(x, 64, z))) continue;
                    level.sendParticles(p, ModParticles.LIGHT_MOTE.get(), true, x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 0.6, z + 0.5, 2, 0.3, 0.3, 0.3, 0.01);
                }
            }
        }
    }

    private static String hint(Kind k) {
        return switch (k) {
            case TOLLS -> "Слышите? Где-то там качнулся колокол. Ветра сегодня нет.";
            case HOUSE -> "За Стеной дымит труба. Кто-то топит, и давно.";
            case LAMPS -> "Там стоит башня. Раньше по ней находили дорогу.";
            case RING -> "Камни не растут по кругу сами. Кто-то ходил там с огнём.";
        };
    }

    /** Places the game has told about: until they are won, or until somebody has been inside. Only the words that were said then. */
    static void quests(List<Quests.Quest> out, ServerLevel level) {
        Data d = data(level);
        for (Kind k : Kind.values()) {
            BlockPos o = d.pos(k);
            if (o != null && !d.site(k).getBoolean("won")) Quests.place(out, "hold" + k.ordinal(), ModItems.DARK_LANTERN.get(), "Что-то во Тьме", "«" + hint(k) + "» Ищи искру в небе.", o, 0);
        }
        for (Lairs.Kind k : Lairs.Kind.values()) {
            BlockPos o = Lairs.pos(d, k);
            if (o != null && !d.lairs.getCompound(k.name()).getBoolean("seen")) Quests.place(out, "lair" + k.ordinal(), ModItems.DARK_LANTERN.get(), "Что-то большое во Тьме", "«" + k.hint + "» Ищи искру в небе.", o, 0);
        }
    }

    static net.minecraft.network.chat.MutableComponent where(WorldState s, BlockPos o, String before) {
        double dx = o.getX() - s.corePos.getX(), dz = o.getZ() - s.corePos.getZ();
        int i = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0), 8);
        return Component.literal(before + "на " + DIRS[i] + ", ~" + (int) Math.hypot(dx, dz) + " бл. от Ядра. Ищите искру в небе. Сама Тьма внутрь не заходит, фонарь там не тратится.").withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    // ------------------------------------------------------------------ hands

    private static Kind at(ServerLevel level, BlockPos pos) {
        Data d = data(level);
        for (Kind k : Kind.values()) {
            BlockPos o = d.pos(k);
            if (o != null && flat(o, pos.getX() + 0.5, pos.getZ() + 0.5) < k.radius + 1 && Math.abs(pos.getY() - o.getY()) < 24) return k;
        }
        return null;
    }

    private static boolean bell(ServerLevel level, BlockPos pos) {
        BlockPos o = data(level).pos(Kind.TOLLS);
        return o != null && o.above(3).equals(pos);
    }

    @SubscribeEvent
    public static void rightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level) || level != p.server.overworld()) return;
        Kind here = at(level, e.getPos());
        if (here != null && e.getPos().equals(chest(here, data(level).pos(here))) && data(level).site(here).getCompound("wait").contains(p.getStringUUID())) {
            data(level).site(here).getCompound("wait").remove(p.getStringUUID());
            data(level).setDirty();
        }
        if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && level.getBlockState(e.getPos()).is(Blocks.BELL) && bell(level, e.getPos())) touch(p, e.getPos());
        // Those who sneak with something in hand still reach the lamp.
        if (level.getBlockState(e.getPos()).getBlock() instanceof HoldFireBlock) e.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }

    /** The bell and the chest stay whole. */
    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level && level == level.getServer().overworld() && e.getState().is(Blocks.BELL) && bell(level, e.getPos()) && !e.getPlayer().isCreative()) e.setCanceled(true);
    }

    private static boolean rested(ServerLevel level, CompoundTag t, Kind k) {
        return !t.getBoolean("won") || level.getDayTime() / 24000 - t.getLong("day") >= k.restDays;
    }

    static void touch(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        if (level != p.server.overworld() || Rescue.isFallen(p.getUUID())) return;
        Kind k = at(level, pos);
        WorldState s = WorldState.get(p.server);
        if (k == null && s.corePos != null && p.isShiftKeyDown() && Lairs.at(level, pos) != null && Border.distToCenter(s, p.position()) > s.radius) home(level, s, p);
        if (k == null || s.corePos == null) return;
        if (run != null && run.kind == k) {
            help(level, run, pos, p.getMainHandItem(), p);
            return;
        }
        CompoundTag t = data(level).site(k);
        if (p.isShiftKeyDown() && Border.distToCenter(s, p.position()) > s.radius) {
            home(level, s, p);
            return;
        }
        if (k == Kind.RING && t.getBoolean("won") && refuel(level, p, t)) return;
        if (!rested(level, t, k)) {
            say(p, "Здесь пока тихо. Они вернутся дня через " + (k.restDays - (level.getDayTime() / 24000 - t.getLong("day"))) + ".");
            return;
        }
        if (run != null) {
            say(p, "Сейчас держат другое место.");
            return;
        }
        begin(level, k, Crowd.near(level, data(level).pos(k), k.radius + 20), false);
        help(level, run, pos, ItemStack.EMPTY, p);
        for (ServerPlayer o : present(level, run)) {
            o.sendSystemMessage(Component.literal(k.title + ". ").withStyle(ChatFormatting.GOLD).append(Component.literal(k.rule).withStyle(ChatFormatting.GRAY)));
            line(o, "Награда", "сундук со своей добычей для каждого" + (data(level).site(k).getBoolean("won") ? "." : ", Луч, и навсегда: " + k.gift));
            run.bar.addPlayer(o);
        }
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
    }

    /** Whoever is left there without a lantern is led back to the light. */
    static void home(ServerLevel level, WorldState s, ServerPlayer p) {
        double dx = p.getX() - s.corePos.getX() - 0.5, dz = p.getZ() - s.corePos.getZ() - 0.5, d = Math.hypot(dx, dz), r = Math.max(2, s.radius - 4);
        int x = Mth.floor(s.corePos.getX() + 0.5 + dx / d * r), z = Mth.floor(s.corePos.getZ() + 0.5 + dz / d * r);
        level.getChunk(x >> 4, z >> 4);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
        if (p.isPassenger()) p.stopRiding();
        p.teleportTo(level, x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, p.getYRot(), p.getXRot());
        p.playNotifySound(ModSounds.ITEM_BEACON.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        say(p, "Свет провёл тебя назад.");
    }

    /** The ring, once walked, fills both lanterns, once a day for each Keeper. */
    private static boolean refuel(ServerLevel level, ServerPlayer p, CompoundTag t) {
        long day = level.getDayTime() / 24000;
        CompoundTag used = t.getCompound("filled");
        String id = p.getUUID().toString();
        if (used.contains(id) && used.getLong(id) == day) return false;
        boolean any = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(ModItems.DARK_LANTERN.get()) && s.getDamageValue() > 0) {
                s.setDamageValue(0);
                any = true;
            } else if (s.getItem() instanceof LightLanternItem && LightLanternItem.charge(s) < LightLanternItem.maxCharge(s)) {
                LightLanternItem.setCharge(s, LightLanternItem.maxCharge(s));
                any = true;
            }
        }
        if (!any) return false;
        used.putLong(id, day);
        t.put("filled", used);
        data(level).setDirty();
        p.playNotifySound(ModSounds.ITEM_RECHARGE.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        say(p, "Круг наполнил твои фонари. Завтра наполнит снова.");
        return true;
    }

    private static void begin(ServerLevel level, Kind k, int keepers, boolean test) {
        BlockPos o = data(level).pos(k);
        run = new Run(k, o, keepers, test);
        run.age = Crowd.age(WorldState.get(level.getServer()));
        lamps(level, k, o, false);
        BlockPos chest = chest(k, o);
        // an old chest stays until the place is won again: somebody may not have opened it yet
        if (k == Kind.HOUSE) {
            run.next = test ? 1 : 45;
            fire(level, o, true);
        } else if (k == Kind.RING) {
            fire(level, o.above(), true);
            level.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(o).inflate(k.radius + 4, 12, k.radius + 4), f -> f.getTags().contains("fw_hold")).forEach(net.minecraft.world.entity.Entity::discard);
            CompoundTag t = new CompoundTag();
            t.put("block_state", NbtUtils.writeBlockState(ModBlocks.LIGHT_WARDEN.get().defaultBlockState()));
            CompoundTag b = new CompoundTag();
            b.putInt("block", 15);
            b.putInt("sky", 15);
            t.put("brightness", b);
            run.flame = EntityType.BLOCK_DISPLAY.create(level);
            if (run.flame != null) {
                run.flame.load(t);
                run.flame.addTag("fw_hold");
                Vec3 at = flamePos(run);
                run.flame.moveTo(at.x - 0.5, at.y - 0.5, at.z - 0.5, 0, 0);
                level.addFreshEntity(run.flame);
            }
        }
        play(level, o, ModSounds.EVENT_START.get(), 0.9F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.DARK_WAVE, o, k.radius + 14, 64);
        FadedWorld.LOGGER.info("Hold {} started, keepers {}, chest {}", k, keepers, chest);
    }

    /** A hand on the bell or on a lamp while the place is being held. */
    private static void help(ServerLevel level, Run r, BlockPos pos, ItemStack in, ServerPlayer p) {
        switch (r.kind) {
            case TOLLS -> {
                if (r.rest > 0 || r.coming > 0) {
                    if (p != null && r.tolls > 0) say(p, "Колокол ещё дрожит.");
                    return;
                }
                if (r.tolls >= 7) return;
                r.tolls++;
                r.rest = 10;
                r.coming = 4;
                r.quiet = 0;
                play(level, r.o, ModSounds.BUILD_TOWER_BELL.get(), 1.2F, 1.05F - r.tolls * 0.06F);
                Ambience.fx(level, FxPacket.Kind.LIGHT_RING, r.o.above(3), 13, 64);
                for (DarkMonster m : r.mobs) {
                    if (!m.isAlive() || flat(r.o, m.getX(), m.getZ()) > 13) continue;
                    m.hurt(level.damageSources().magic(), 14);
                    Vec3 away = m.position().subtract(Vec3.atCenterOf(r.o)).multiply(1, 0, 1).normalize();
                    m.setDeltaMovement(away.x * 1.1, 0.35, away.z * 1.1);
                    m.hurtMarked = true;
                }
            }
            case LAMPS -> {
                BlockState st = level.getBlockState(pos);
                if (st.getBlock() instanceof HoldFireBlock && !st.getValue(HoldFireBlock.LIT) && pos.getY() < r.o.getY() + 6) {
                    fire(level, pos, true);
                    level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
                }
            }
            case HOUSE -> {
                int add = in.is(ModItems.SMOLDERING_EMBER.get()) ? 30 : in.is(net.minecraft.tags.ItemTags.COALS) ? 15 : 0;
                if (add == 0 || r.life >= 100) return;
                in.shrink(1);
                r.life = Math.min(100, r.life + add);
                level.playSound(null, pos, ModSounds.CORE_FEED.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
            }
            default -> { }
        }
    }

    private static void fire(ServerLevel level, BlockPos p, boolean lit) {
        level.setBlock(p, ModBlocks.HOLD_FIRE.get().defaultBlockState().setValue(HoldFireBlock.LIT, lit), 3);
    }

    /** All lamps of a place at once. */
    private static void lamps(ServerLevel level, Kind k, BlockPos o, boolean lit) {
        switch (k) {
            case HOUSE -> fire(level, o, lit);
            case LAMPS -> {
                for (int[] g : PLINTHS) fire(level, o.offset(g[0], 1, g[1]), lit);
                fire(level, o.above(14), lit);
            }
            case RING -> {
                fire(level, o.above(), lit);
                for (int i = 0; i < 8; i++) fire(level, o.offset(stand(i)[0], 1, stand(i)[1]), lit);
            }
            default -> { }
        }
    }

    private static BlockPos chest(Kind k, BlockPos o) {
        return switch (k) {
            case TOLLS -> o.offset(-1, 1, 0);
            case HOUSE -> o.offset(-3, 0, 1);
            case LAMPS -> o.offset(-2, 0, 0);
            case RING -> o.offset(0, 0, 3);
        };
    }

    private static List<ServerPlayer> present(ServerLevel level, Run r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.isAlive() && flat(r.o, p.getX(), p.getZ()) < r.kind.radius + 20) out.add(p);
        return out;
    }

    private static void play(ServerLevel level, BlockPos at, SoundEvent sound, float volume, float pitch) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(Vec3.atCenterOf(at)) < 64 * 64) p.playNotifySound(sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ------------------------------------------------------------------ every second of a defence

    private static void second(MinecraftServer server, WorldState s, Run r) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> here = present(level, r);
        for (ServerPlayer p : new ArrayList<>(r.bar.getPlayers())) if (!here.contains(p)) r.bar.removePlayer(p);
        for (ServerPlayer p : here) if (!r.bar.getPlayers().contains(p)) r.bar.addPlayer(p);
        boolean standing = r.test || here.stream().anyMatch(p -> !Rescue.isFallen(p.getUUID()));
        r.away = standing ? 0 : r.away + 1;
        if (r.away > 25) {
            fail(level, r, "Некому держать. Тени разошлись, место ждёт.");
            return;
        }
        if (!r.test && !here.isEmpty()) r.keepers = Crowd.of(here.size());
        r.seconds++;
        for (DarkMonster m : r.mobs) if (!m.isAlive()) r.work.remove(m);
        r.mobs.removeIf(m -> !m.isAlive());
        switch (r.kind) {
            case TOLLS -> tolls(level, s, r);
            case HOUSE -> house(level, s, r);
            case LAMPS -> lampsSecond(level, s, r);
            case RING -> ringSecond(level, s, r);
        }
    }

    private static void bar(Run r, String text, double part) {
        r.bar.setName(Component.literal(r.kind.title + " · " + text));
        r.bar.setProgress((float) Mth.clamp(part, 0, 1));
    }

    /** Who may come: its weight in the draw, from which part of the defence on, how many of it in one defence for a lone Keeper and for two (more for a bigger company), and whether it needs an errand. */
    private record Foe(java.util.function.Supplier<? extends EntityType<? extends DarkMonster>> type, int weight, double from, int solo, int company, boolean errand) {}

    private static final List<Foe> FOES = new ArrayList<>();

    /** Adds a creature to every defence; call it once at start-up. */
    public static void foe(java.util.function.Supplier<? extends EntityType<? extends DarkMonster>> type, int weight, double from, int solo, int company, boolean errand) {
        FOES.add(new Foe(type, weight, from, solo, company, errand));
    }

    static {
        foe(ModEntities.WEEPER, 6, 0, 99, 99, false);
        foe(ModEntities.WHISPERER, 4, 0.12, 99, 99, true);      // gone at a glance, but somebody has to look
        foe(ModEntities.SKULKER, 5, 0, 99, 99, false);
        foe(ModEntities.DUSTLING, 3, 0.1, 3, 6, false);
        foe(ModEntities.SOOTER, 2, 0.35, 1, 3, false);
        foe(ModEntities.GLUTTON, 3, 0.55, 1, 3, false);
    }

    private static Foe draw(Run r, double part, boolean errand) {
        List<Foe> may = new ArrayList<>();
        int sum = 0;
        for (Foe f : FOES) {
            if (part < f.from || f.errand && !errand || r.came.getOrDefault(f, 0) >= (r.keepers <= 1 ? f.solo : f.company * r.keepers / 2)) continue;
            may.add(f);
            sum += f.weight;
        }
        int k = RANDOM.nextInt(sum);
        for (Foe f : may) if ((k -= f.weight) < 0) return f;
        return FOES.get(0);
    }

    /** A shadow comes out of the dark at this angle; errand is what it wants there, or null when it wants the Keepers; part is how much of the defence is behind. */
    private static DarkMonster send(ServerLevel level, WorldState s, Run r, double angle, BlockPos errand, double part) {
        double dist = r.kind.radius + 5;
        int x = Mth.floor(r.o.getX() + 0.5 + Math.cos(angle) * dist), z = Mth.floor(r.o.getZ() + 0.5 + Math.sin(angle) * dist);
        Foe foe = r.test ? FOES.get(0) : draw(r, part, errand != null);
        DarkMonster m = NightEvents.spawnAtPos(level, s, foe.type.get(), x, z);
        if (m == null) return null;
        r.came.merge(foe, 1, Integer::sum);
        m.setErrand(errand);
        r.mobs.add(m);
        r.work.put(m, new int[]{-1, 0, 0, 0, 999});
        FightBar.add("hold", r.kind.title, m, r.o);
        return m;
    }

    /** Sends it on; whoever gets stuck on the way melts into the dark and steps out of it a little closer. */
    private static double walk(ServerLevel level, Run r, DarkMonster m, BlockPos to) {
        double d = Math.sqrt(m.distanceToSqr(to.getX() + 0.5, m.getY(), to.getZ() + 0.5));
        m.setErrand(to);
        int[] w = r.work.get(m);
        if (m.getTarget() != null || d < 2 || m instanceof com.snowikss.fadedworld.entity.WeeperEntity we && we.isFrozen()) {
            w[3] = 0;
            return d;
        }
        m.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.0);
        if (d < w[4] - 0.7) {
            w[4] = (int) d;
            w[3] = 0;
        } else if (++w[3] > 9) {
            Vec3 step = new Vec3(to.getX() + 0.5 - m.getX(), 0, to.getZ() + 0.5 - m.getZ()).normalize().scale(Math.min(5, d - 1.5));
            int x = Mth.floor(m.getX() + step.x), z = Mth.floor(m.getZ() + step.z);
            int y = Math.abs(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - to.getY()) <= 3 ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : to.getY();
            slip(level, m, new Vec3(x + 0.5, y, z + 0.5));
            w[3] = 0;
            w[4] = 999;
        }
        return d;
    }

    private static void slip(ServerLevel level, DarkMonster m, Vec3 to) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 14, 0.3, 0.8, 0.3, 0.02);
        m.teleportTo(to.x, to.y, to.z);
        m.getNavigation().stop();
        level.sendParticles(ParticleTypes.LARGE_SMOKE, to.x, to.y + 1, to.z, 14, 0.3, 0.8, 0.3, 0.02);
    }

    private static void tolls(ServerLevel level, WorldState s, Run r) {
        if (r.rest > 0) r.rest--;
        if (r.coming > 0 && --r.coming == 0) {
            int t = r.tolls - 1, n = Crowd.mobs(r.age, r.keepers, new int[]{1, 1, 2, 2, 2, 3, 3}[t], new int[]{2, 3, 3, 4, 5, 6, 7}[t], new int[]{3, 3, 4, 5, 6, 7, 8}[t], new int[]{4, 4, 5, 6, 7, 9, 10}[t]);
            double a = RANDOM.nextDouble() * Math.PI * 2;
            for (int i = 0; i < n && r.mobs.size() < r.cap() + 2; i++) {
                DarkMonster m = send(level, s, r, a + i * (Math.PI * 2 / n) + RANDOM.nextDouble() * 0.5, null, r.tolls / 7.0);
                if (m != null) m.getNavigation().moveTo(r.o.getX(), r.o.getY(), r.o.getZ(), 1.0);
            }
        }
        for (DarkMonster m : r.mobs) if (m.getTarget() == null && r.seconds % 2 == 0) m.getNavigation().moveTo(r.o.getX() + 0.5, r.o.getY() + 1, r.o.getZ() + 0.5, 0.9);
        boolean calm = r.mobs.isEmpty() && r.coming == 0;
        r.quiet = calm ? r.quiet + 1 : 0;
        int wait = 30;
        if (calm && r.tolls >= 7 || r.tolls >= 3 && r.quiet > wait) win(level, s, r, r.tolls >= 7 ? 3 : r.tolls >= 5 ? 2 : 1);
        else if (r.quiet > 60) fail(level, r, "Колокол затих. Трёх ударов не было, и ничего не случилось.");
        else bar(r, "бей в колокол: удар " + r.tolls + " из 7" + (r.rest > 0 ? " · дрожит" : r.tolls >= 3 && calm ? " · бить дальше или замолчать? " + Math.max(0, wait - r.quiet) : " · можно бить"), r.tolls / 7.0);
    }

    private static boolean shut(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).blocksMotion();
    }

    private static void house(ServerLevel level, WorldState s, Run r) {
        int hold = Crowd.pick(r.began, 200, 270, 285, 300);
        if (r.next > 0 && r.mobs.isEmpty() && r.seconds < 45 && !r.test) {
            r.next--;
            bar(r, "придут через " + CoreManager.time(r.next), r.next / 45.0);
            if (r.next == 10) play(level, r.o, ModSounds.WEEP.get(), 0.7F, 0.8F);
            return;
        }
        double gone = (r.fed += 1) / hold;
        if (gone < 1 && --r.next <= 0 && r.mobs.size() < r.cap()) {
            int k = RANDOM.nextInt(OPENINGS.length);
            int[] g = OPENINGS[k];
            DarkMonster m = send(level, s, r, Math.atan2(g[4], g[3]) + (RANDOM.nextDouble() - 0.5) * 0.5, r.o.offset(g[0] + g[3], 0, g[2] + g[4]), gone);
            if (m != null) r.work.get(m)[0] = k;
            r.next = Crowd.pick(r.keepers, 20, 12, 10, 9) - (int) (gone * 6);
        }
        for (DarkMonster m : new ArrayList<>(r.mobs)) {
            int[] w = r.work.get(m);
            if (w == null || w[0] < 0) continue;
            if (w[2] == 1) {
                if (walk(level, r, m, r.o) < 2.7) {
                    r.life -= 3;
                    level.sendParticles(ParticleTypes.SQUID_INK, r.o.getX() + 0.5, r.o.getY() + 1, r.o.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
                    if (r.seconds % 2 == 0) play(level, r.o, ModSounds.DARK_BURN.get(), 0.7F, 0.7F);
                }
                continue;
            }
            int[] g = OPENINGS[w[0]];
            BlockPos low = r.o.offset(g[0], g[1], g[2]);
            if (walk(level, r, m, r.o.offset(g[0] + g[3], 0, g[2] + g[4])) > 2.2) continue;
            BlockPos stop = shut(level, low.above()) ? low.above() : shut(level, low) ? low : null;
            w[1]++;
            if (stop != null) {
                if (w[1] % 2 == 1) level.playSound(null, stop, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8F, 0.6F + RANDOM.nextFloat() * 0.1F);
                level.levelEvent(2001, stop, net.minecraft.world.level.block.Block.getId(level.getBlockState(stop)));
                if (w[1] < 8 || level.getBlockState(stop).getDestroySpeed(level, stop) < 0) continue;
                level.destroyBlock(stop, true);
                w[1] = 0;
            } else if (w[1] >= 2) {
                w[2] = 1;
                w[4] = 999;
                slip(level, m, Vec3.atBottomCenterOf(r.o.offset(g[0] - 2 * g[3], 0, g[2] - 2 * g[4])));
                play(level, r.o, ModSounds.AMBUSH_CRACK.get(), 0.8F, 0.8F);
            }
        }
        if (r.life <= 0) fail(level, r, "Лампада погасла. Дом снова пуст, но он подождёт.");
        else if (gone >= 1) win(level, s, r, 0);
        else {
            r.bar.setColor(r.life > 50 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
            bar(r, "не дай лампаде погаснуть: " + r.life + "% · до утра в доме " + CoreManager.time((int) (hold - r.fed)), r.life / 100.0);
        }
    }

    private static void lampsSecond(ServerLevel level, WorldState s, Run r) {
        int need = Crowd.pick(r.began, 660, 800, 840, 880);
        List<BlockPos> burning = new ArrayList<>();
        for (int[] g : PLINTHS) {
            BlockPos p = r.o.offset(g[0], 1, g[1]);
            if (level.getBlockState(p).getBlock() instanceof HoldFireBlock && level.getBlockState(p).getValue(HoldFireBlock.LIT)) burning.add(p);
        }
        r.fed += burning.size();
        r.dark = burning.isEmpty() ? r.dark + 1 : 0;
        if (--r.next <= 0 && r.mobs.size() < r.cap() && !burning.isEmpty()) {
            BlockPos to = burning.get(RANDOM.nextInt(burning.size()));
            double a = Math.atan2(to.getZ() - r.o.getZ(), to.getX() - r.o.getX()) + (RANDOM.nextDouble() - 0.5) * 1.2;
            send(level, s, r, a, to, r.fed / need);
            r.next = Crowd.pick(r.keepers, 19, 11, 9, 8) - (int) (r.fed / need * 5);
        }
        for (DarkMonster m : new ArrayList<>(r.mobs)) {
            int[] w = r.work.get(m);
            BlockPos to = null;
            double best = 1e9;
            for (BlockPos b : burning) if (m.distanceToSqr(Vec3.atCenterOf(b)) < best) {
                best = m.distanceToSqr(Vec3.atCenterOf(b));
                to = b;
            }
            if (to == null || w == null) continue;
            if (walk(level, r, m, to.below()) > 2.7) {
                w[1] = 0;
                continue;
            }
            level.sendParticles(ParticleTypes.SQUID_INK, to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5, 8, 0.2, 0.3, 0.2, 0.02);
            if (++w[1] < 4) continue;
            w[1] = 0;
            fire(level, to, false);
            burning.remove(to);
            play(level, to, ModSounds.DARK_BURN.get(), 1.0F, 0.6F);
        }
        if (r.dark > 25) fail(level, r, "Лампады погасли. Маяк снова спит, но огонь можно разжечь заново.");
        else if (r.fed >= need) win(level, s, r, 0);
        else bar(r, burning.isEmpty() ? "всё погасло! " + (25 - r.dark) : "зажигай лампады: горит " + burning.size() + " из 3", r.fed / need);
    }

    private static Vec3 flamePos(Run r) {
        return new Vec3(r.o.getX() + 0.5 + Math.cos(r.angle) * 7, r.o.getY() + 1.6, r.o.getZ() + 0.5 + Math.sin(r.angle) * 7);
    }

    /** Every tick: the light moves on its own, slowly, so it has to do it often. */
    private static void flame(ServerLevel level, Run r) {
        Vec3 at = flamePos(r);
        boolean led = r.test;
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.isAlive() && !Rescue.isFallen(p.getUUID()) && p.position().distanceToSqr(at) < 5.5 * 5.5) led = true;
        r.held = false;
        for (DarkMonster m : r.mobs) if (m.isAlive() && Math.hypot(m.getX() - at.x, m.getZ() - at.z) < 2.6) r.held = true;
        double step = 2 * Math.PI / (20 * Crowd.pick(r.began, 170, 215, 225, 235));
        if (r.held) r.angle = Math.max(r.lit == 0 ? 0 : (r.lit - 1) * Math.PI / 4, r.angle - step);
        else if (led) r.angle += step;
        else return;
        at = flamePos(r);
        if (r.flame != null) r.flame.setPos(at.x - 0.5, at.y - 0.5, at.z - 0.5);
        if (level.getServer().getTickCount() % 4 == 0) level.sendParticles(r.held ? ParticleTypes.SQUID_INK : ModParticles.LIGHT_MOTE.get(), at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.01);
        if (r.lit < 8 && r.angle >= r.lit * Math.PI / 4) {
            int[] f = stand(r.lit++);
            fire(level, r.o.offset(f[0], 1, f[1]), true);
            play(level, r.o, ModSounds.UI_RAYS_UNLOCK.get(), 0.7F, 0.8F + r.lit * 0.05F);
        }
    }

    private static void ringSecond(ServerLevel level, WorldState s, Run r) {
        double part = r.angle / (Math.PI * 2);
        BlockPos to = BlockPos.containing(flamePos(r)).atY(r.o.getY());
        if (--r.next <= 0 && r.mobs.size() < r.cap() && part < 0.97) {
            send(level, s, r, r.angle + (RANDOM.nextBoolean() ? 1 : -1) * (0.7 + RANDOM.nextDouble() * 1.2), to, part);
            r.next = Crowd.pick(r.keepers, 19, 11, 9, 8) - (int) (part * 5);
        }
        for (DarkMonster m : r.mobs) if (r.work.containsKey(m)) walk(level, r, m, to);
        if (part >= 1) win(level, s, r, 0);
        else if (r.seconds > 1500) fail(level, r, "Огонь устал ждать и вернулся в середину круга.");
        else bar(r, r.held ? "тень держит огонь, отгони её!" : "веди огонь по кругу: лампад " + r.lit + " из 8", part);
    }

    // ------------------------------------------------------------------ the end of it

    private static void stop(ServerLevel level) {
        Run r = run;
        run = null;
        if (r == null) return;
        r.bar.removeAllPlayers();
        for (DarkMonster m : r.mobs) if (m.isAlive()) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 14, 0.3, 0.8, 0.3, 0.02);
            m.discard();
        }
        if (r.flame != null) r.flame.discard();
        FightBar.end("hold");
    }

    private static void fail(ServerLevel level, Run r, String why) {
        FadedWorld.LOGGER.info("Hold {} lost after {} s", r.kind, r.seconds);
        List<ServerPlayer> here = present(level, r);
        stop(level);
        lamps(level, r.kind, r.o, false);
        play(level, r.o, ModSounds.EVENT_LOST.get(), 0.9F, 1.0F);
        for (ServerPlayer p : here) p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.DARK_PURPLE));
    }

    private static void line(ServerPlayer p, String head, String text) {
        p.sendSystemMessage(Component.literal("  " + head + ": ").withStyle(ChatFormatting.YELLOW).append(Component.literal(text).withStyle(ChatFormatting.GRAY)));
    }

    /** A pillar of light over the chest for everyone who has not opened it since the last defence. */
    private static void pillar(ServerLevel level, Data d, Kind k, BlockPos o, CompoundTag t) {
        CompoundTag wait = t.getCompound("wait");
        if (wait.isEmpty()) return;
        BlockPos c = chest(k, o);
        for (ServerPlayer p : level.players()) {
            if (!wait.contains(p.getStringUUID()) || p.distanceToSqr(Vec3.atCenterOf(c)) > 48 * 48) continue;
            level.sendParticles(p, ParticleTypes.END_ROD, true, c.getX() + 0.5, c.getY() + 3, c.getZ() + 0.5, 10, 0.05, 1.4, 0.05, 0);
            level.sendParticles(p, ModParticles.LIGHT_MOTE.get(), true, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 4, 0.4, 0.3, 0.4, 0.01);
        }
    }

    private static void win(ServerLevel level, WorldState s, Run r, int tier) {
        FadedWorld.LOGGER.info("Hold {} won after {} s", r.kind, r.seconds);
        List<ServerPlayer> here = present(level, r);
        stop(level);
        lamps(level, r.kind, r.o, true);
        Data d = data(level);
        CompoundTag t = d.site(r.kind);
        boolean first = !t.getBoolean("won");
        t.putBoolean("won", true);
        t.putLong("day", level.getDayTime() / 24000);
        d.setDirty();
        Direction face = switch (r.kind) {
            case RING -> Direction.SOUTH;
            case TOLLS -> Direction.WEST;
            default -> Direction.EAST;
        };
        LootChests.place(level, chest(r.kind, r.o), face, FadedWorld.id("chests/hold_" + r.kind.name().toLowerCase(java.util.Locale.ROOT) + (tier > 0 ? "_" + tier : "")), RANDOM.nextLong());
        play(level, r.o, ModSounds.EVENT_WON.get(), 1.0F, 1.0F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_WAVE, r.o, r.kind.radius + 14, 96);
        CompoundTag wait = new CompoundTag();
        for (ServerPlayer p : here) {
            wait.putBoolean(p.getStringUUID(), true);
            GREETED.add(r.kind.name() + p.getUUID());
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 90, 30));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal("Награда ждёт в сундуке под столбом света").withStyle(ChatFormatting.YELLOW)));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal("Место удержано").withStyle(ChatFormatting.GOLD)));
            p.sendSystemMessage(Component.literal(r.kind.title + ": что вы получили").withStyle(ChatFormatting.GOLD));
            line(p, "Сундук", "у каждого своя добыча" + (tier > 0 ? ", ступень " + tier + " из 3" : "") + ".");
            line(p, "Навсегда", r.kind.gift);
            line(p, "Снова", "защитить это место за новый сундук можно через " + r.kind.restDays + " дн.");
            if (first) Rays.give(level.getServer(), s.player(p.getUUID()), 1, r.kind.title);
        }
        t.put("wait", wait);
        if (first) s.addJournal(r.kind.title + ": место удержано. " + r.kind.gift);
    }

    // ------------------------------------------------------------------ tests

    /** For pictures: the building alone, its lamps burning, two guests from the dark. */
    public static void show(ServerLevel level, BlockPos o, Kind k) {
        HoldBuilds.build(level, o, k, 7);
        lamps(level, k, o, true);
        for (int i = 0; i < 2; i++) {
            DarkMonster m = i == 0 ? ModEntities.WEEPER.get().create(level) : ModEntities.GLUTTON.get().create(level);
            if (m == null) continue;
            m.setNoAi(true);
            float yaw = i == 0 ? 100 : 60;
            m.moveTo(o.getX() + (i == 0 ? 6.5 : 7.5), o.getY(), o.getZ() + (i == 0 ? 5.5 : -1.5), yaw, 0);
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
            level.addFreshEntity(m);
        }
    }

    /** Admin: puts a place that is not there yet as near as possible, or says where it is. */
    public static String force(MinecraftServer server, String name) {
        WorldState s = WorldState.get(server);
        if (s.corePos == null) return "no core";
        Kind k;
        try {
            k = Kind.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return "one of tolls, house, lamps, ring";
        }
        Data d = data(server.overworld());
        for (int i = 0; i < 60 && d.site(k) == null; i++) settle(server, s, k, true);
        BlockPos o = d.pos(k);
        return o == null ? "Hold " + k + ": no room" : "Hold " + k + " at " + o.getX() + " " + o.getY() + " " + o.getZ();
    }

    private static void run(MinecraftServer server, WorldState s, int seconds) {
        for (int i = 0; i < seconds && run != null; i++) {
            if (run.kind == Kind.RING) for (int t = 0; t < 20; t++) flame(server.overworld(), run);
            second(server, s, run);
        }
    }

    /** Stops the shadows that came so far, as a blade would. */
    private static void slay() {
        if (run != null) for (DarkMonster m : run.mobs) m.discard();
    }

    private static DarkMonster bring(MinecraftServer server, WorldState s) {
        for (int i = 0; i < 30 && run != null && run.mobs.isEmpty(); i++) run(server, s, 1);
        return run == null || run.mobs.isEmpty() ? null : run.mobs.get(0);
    }

    /** Server self test: every place is built, attacked, defended and won without a player. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        ServerLevel level = server.overworld();
        Data d = data(level);
        StringBuilder out = new StringBuilder("Holds:");
        int own = 0, chests = 0;
        for (Kind k : Kind.values()) {
            String at = force(server, k.name());
            BlockPos o = d.pos(k);
            if (o == null) return out + " " + at;
            if (run != null) stop(level);
            begin(level, k, 1, true);
            Run r = run;
            boolean hurt = false, mended = false;
            switch (k) {
                case TOLLS -> {
                    help(level, r, o, ItemStack.EMPTY, null);
                    DarkMonster m = bring(server, s);
                    run(server, s, 12);
                    if (m != null) {
                        m.moveTo(o.getX() + 4.5, o.getY(), o.getZ() + 0.5);
                        float hp = m.getHealth();
                        help(level, r, o, ItemStack.EMPTY, null);
                        hurt = m.getHealth() < hp;
                    }
                    for (int i = 0; i < 400 && run != null; i++) {
                        slay();
                        help(level, r, o, ItemStack.EMPTY, null);
                        run(server, s, 1);
                    }
                    mended = r.tolls == 7;
                }
                case HOUSE -> {
                    for (int[] g : OPENINGS) for (int y = 0; y < 2; y++) level.setBlock(o.offset(g[0], g[1] + y, g[2]), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
                    DarkMonster m = bring(server, s);
                    if (m != null) {
                        int[] g = OPENINGS[r.work.get(m)[0]];
                        r.next = 1000;
                        m.moveTo(o.getX() + 0.5 + g[0] + g[3] * 1.5, o.getY(), o.getZ() + 0.5 + g[2] + g[4] * 1.5);
                        run(server, s, 7);
                        boolean whole = shut(level, o.offset(g[0], g[1] + 1, g[2])) && r.work.get(m)[2] == 0;
                        run(server, s, 13);
                        hurt = whole && r.work.get(m)[2] == 1;
                        m.moveTo(o.getX() + 1.7, o.getY(), o.getZ() + 0.5);
                        run(server, s, 3);
                        hurt &= r.life < 100;
                        int life = r.life;
                        help(level, r, o, new ItemStack(ModItems.SMOLDERING_EMBER.get()), null);
                        mended = r.life > life;
                        r.next = 1;
                    }
                }
                case LAMPS -> {
                    for (int[] g : PLINTHS) help(level, r, o.offset(g[0], 1, g[1]), ItemStack.EMPTY, null);
                    DarkMonster m = bring(server, s);
                    BlockPos p = o.offset(PLINTHS[0][0], 1, PLINTHS[0][1]);
                    if (m != null) {
                        m.moveTo(p.getX() + 2.2, o.getY(), p.getZ() + 0.5);
                        run(server, s, 5);
                        hurt = !level.getBlockState(p).getValue(HoldFireBlock.LIT);
                        help(level, r, p, ItemStack.EMPTY, null);
                        mended = level.getBlockState(p).getValue(HoldFireBlock.LIT);
                    }
                }
                case RING -> {
                    DarkMonster m = bring(server, s);
                    if (m != null) {
                        double a = r.angle;
                        Vec3 f = flamePos(r);
                        m.moveTo(f.x + 1, o.getY(), f.z);
                        run(server, s, 1);
                        hurt = r.angle < a && r.held;
                        slay();
                        a = r.angle;
                        run(server, s, 1);
                        mended = r.angle > a;
                    }
                }
            }
            for (int i = 0; i < 900 && run != null; i++) {
                slay();
                run(server, s, 1);
            }
            if (run != null) stop(level);
            BlockPos c = chest(k, o);
            boolean waits = level.getBlockEntity(c) != null && LootChests.unrolled(level.getBlockEntity(c));
            if (waits) chests++;
            if (LootChests.personal(level, c)) own++;
            out.append(' ').append(k).append(" harmed ").append(hurt).append(" mended ").append(mended).append(" won ").append(won(d, k)).append(';');
        }
        // A single block laid by a hand keeps the place away.
        // Tried on a lawn of its own high in the air, so that it does not depend on the land around.
        BlockPos lawn = new BlockPos(s.corePos.getX() + 900, 220, s.corePos.getZ() + 900);
        int n = Kind.HOUSE.radius + 6;
        loaded(level, lawn, n, true);
        for (BlockPos b : BlockPos.betweenClosed(lawn.offset(-n, -5, -n), lawn.offset(n, -1, n))) level.setBlock(b, Blocks.DIRT.defaultBlockState(), 2 | 16);
        boolean wild = suits(level, s, lawn, Kind.HOUSE.radius, 4) == lawn.getY();
        level.setBlock(lawn.offset(5, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), 2);
        boolean guard = wild && suits(level, s, lawn, Kind.HOUSE.radius, 4) == Integer.MIN_VALUE;
        for (BlockPos b : BlockPos.betweenClosed(lawn.offset(-n, -5, -n), lawn.offset(n, 0, n))) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
        java.util.Set<Foe> kinds = new java.util.HashSet<>();
        for (int i = 0; i < 400; i++) kinds.add(draw(new Run(Kind.HOUSE, lawn, 1, true), 0.9, true));
        BlockPos tower = d.pos(Kind.LAMPS);
        Vec3 half = Vec3.atCenterOf(s.corePos).lerp(Vec3.atCenterOf(tower), 0.7);
        return out + " chests " + chests + ", own loot " + own + ", " + Ruins.chestReport(level, s) + ", hands kept " + (wild ? guard : "untested") + ", road " + open(level, s, half) + ", foes " + kinds.size();
    }

    private Holds() {}
}
