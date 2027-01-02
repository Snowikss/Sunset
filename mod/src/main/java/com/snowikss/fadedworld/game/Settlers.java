package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.AshBird;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * SPOILERS. The ones who wake up around the Core as it grows. Purely for company: they never work, fight or earn for the Keepers.
 * Lasting facts live in WorldState.settlers; the creatures themselves are made anew whenever somebody is near.
 */
public final class Settlers {
    public static final int NAMES = 0, FLOWERS = 1, BREAD = 2, MUSIC = 3, PLAY = 4, BIRDS = 5, RAIN = 6, STARS = 7, KINDS = 8;
    static final String[] NAME = {"Узелок", "Росток", "Корочка", "Дудка", "Прыг", "Пух", "Капля", "Зорька"};
    private static final int MAX_DEPTH = 3;
    /** How many may be awake after so many ignitions: the first one comes alone, once there is room around the Core. */
    private static final int[] ARRIVED = {0, 0, 1, 4, 8};
    private static final int WAKE_GAP = 12000;

    private static final Random RANDOM = new Random();
    static final Warmling[] ALIVE = new Warmling[KINDS];
    /** Until this game time the one stays inside (scared or asleep). */
    private static final long[] INSIDE = new long[KINDS];
    private static final List<AshBird> BIRDS_ALIVE = new ArrayList<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static final Map<UUID, Integer> STILL = new HashMap<>(), BEYOND = new HashMap<>();
    /** Who should be greeted, and with which lines. */
    private static final Map<UUID, String> GREET = new HashMap<>();
    /** Keepers who are about to tie a message into a knot, until this game time. */
    private static final Map<UUID, Long> TELLING = new HashMap<>();
    private static int seconds, beat, lastStage = -1, testSeconds;
    private static boolean nightWasLoud;
    private static BlockPos circle;

    public static void clear() {
        for (int i = 0; i < KINDS; i++) {
            ALIVE[i] = null;
            INSIDE[i] = 0;
        }
        BIRDS_ALIVE.clear();
        LAST_POS.clear();
        STILL.clear();
        BEYOND.clear();
        GREET.clear();
        TELLING.clear();
        lastStage = -1;
        testSeconds = 0;
        nightWasLoud = false;
        circle = null;
        Defence.clear();
        Friends.clear();
        Household.clear();
        Hunt.clear();
        Mischief.clear();
        Guests.clear();
        CoreTalk.clear();
        Capers.clear();
        Together.clear();
    }

    // ------------------------------------------------------------------ what is remembered

    private static CompoundTag data(WorldState s, int kind) {
        String k = "k" + kind;
        if (!s.settlers.contains(k)) s.settlers.put(k, new CompoundTag());
        return s.settlers.getCompound(k);
    }

    static boolean awake(WorldState s, int kind) {
        return s.settlers.contains("k" + kind) && data(s, kind).getBoolean("awake");
    }

    private static int depth(WorldState s, int kind) {
        return data(s, kind).getInt("depth");
    }

    /** The words in which this one asks for the next thing, or null when it has everything. */
    static String riddle(WorldState s, int kind) {
        List<Lines.Line> hints = Lines.INSTANCE.sequence("folk." + kind + ".hint");
        int d = depth(s, kind);
        return d < Math.min(MAX_DEPTH, hints.size()) ? hints.get(d).text() : null;
    }

    /** Has it already asked somebody for the next thing. */
    static boolean told(WorldState s, int kind) {
        return data(s, kind).getInt("told") > depth(s, kind);
    }

    /** Self test: how many wishes of this one get told, one after another. Leaves everything as it was. */
    static int riddleTest(WorldState s, int kind) {
        CompoundTag d = data(s, kind), was = d.copy();
        int n = 0;
        d.remove("told");
        for (int i = 0; i < MAX_DEPTH; i++) {
            d.putInt("depth", i);
            boolean before = told(s, kind);
            d.putInt("told", i + 1);
            if (riddle(s, kind) != null && !before && told(s, kind)) n++;
        }
        d.putInt("depth", MAX_DEPTH);
        if (riddle(s, kind) != null) n = -1;
        s.settlers.put("k" + kind, was);
        return n;
    }

    /** The one itself, or its house while it is inside. */
    static Vec3 whereIs(WorldState s, int kind) {
        Warmling w = ALIVE[kind];
        if (w != null && !w.isRemoved()) return w.position();
        BlockPos h = home(s, kind);
        return h == null ? null : Vec3.atCenterOf(h);
    }

    private static BlockPos home(WorldState s, int kind) {
        CompoundTag d = data(s, kind);
        return d.contains("home") ? BlockPos.of(d.getLong("home")) : null;
    }

    public static int count(WorldState s) {
        int n = 0;
        for (int i = 0; i < KINDS; i++) if (awake(s, i)) n++;
        return n;
    }

    /** Forgets everything and takes down the houses it still knows about (admin reset). */
    public static void reset(ServerLevel level, WorldState s) {
        for (int i = 0; i < KINDS; i++) {
            BlockPos h = home(s, i);
            if (h != null && level.getBlockState(h).is(ModBlocks.WARM_NEST.get())) level.removeBlock(h, false);
        }
        Village.reset(level, s);
        dismissAll();
        clear();
        s.settlers = new CompoundTag();
        s.setDirty();
    }

    private static void dismissAll() {
        for (int i = 0; i < KINDS; i++) {
            if (ALIVE[i] != null) ALIVE[i].discard();
            ALIVE[i] = null;
        }
        for (AshBird b : BIRDS_ALIVE) b.discard();
        BIRDS_ALIVE.clear();
    }

    // ------------------------------------------------------------------ every second

    public static void everySecond(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        seconds++;
        if (testSeconds > 0) testSeconds--;
        if (!Config.CORE_LIFE.get() || !level.isPositionEntityTicking(state.corePos) || (testSeconds == 0 && nearestTo(level, state.corePos, 112) == null)) {
            dismissAll();
            return;
        }
        long now = level.getGameTime();
        if (lastStage < 0) lastStage = state.stage;
        watchPlayers(level, state);
        wakeNext(level, state, now);

        boolean loud = NightEvents.isActive();
        if (loud) nightWasLoud = true;
        long t = level.getDayTime() % 24000;
        boolean cheering = state.stage > lastStage;
        lastStage = state.stage;
        circle = singing(state, t) && !loud ? gatheringPlace(level, state) : null;

        Defence.everySecond(level, state);
        for (int i = 0; i < KINDS; i++) {
            if (!awake(state, i)) continue;
            checkHome(level, state, i, now);
            boolean bedtime = loud || (t >= bedtime(i) && t < 23300);
            Warmling w = ALIVE[i];
            if (w != null && w.isRemoved()) w = ALIVE[i] = null;
            if (w == null) {
                if (!bedtime && now >= INSIDE[i]) w = comeOut(level, state, i);
                light(level, state, i, w == null);
                if (w == null) continue;
            }
            if (w.errand > 0) {         // Defence or Friends lead it for now
                w.errand--;
                continue;
            }
            if (bedtime) {
                goHome(level, state, w, loud);
                continue;
            }
            w.homeward = 0;
            if (cheering) {
                w.setMood(Warmling.JOY, 200);
                say(w, "folk.ignited", 1);
            }
            live(level, state, w, now, t);
        }
        if (awake(state, FLOWERS) && seconds % 25 == 0) plant(level, state);
        flock(level, state, t, loud);
        boolean calm = !loud && circle == null && (t < 12000 || t > 23600) && state.phase != Phase.IGNITING;
        CoreTalk.everySecond(level, state, calm, circle != null && circle.equals(state.corePos));
        Household.everySecond(level, state, t, calm);
        Hunt.everySecond(level, state, t, calm);
        Mischief.everySecond(level, state, t, calm);
        Guests.everySecond(level, state, t, calm);
        Friends.everySecond(level, state, calm);
        Capers.everySecond(level, state, t, calm);
        Together.everySecond(level, state, calm, circle);
        Village.everySecond(level, state, !loud && (t < 12000 || t > 23600) && state.phase != Phase.IGNITING);
        if (awake(state, STARS) && t >= 13200 && t < bedtime(STARS) && !loud && !level.isRaining() && RANDOM.nextInt(70 - 15 * depth(state, STARS)) == 0) fallingStar(level, state);
    }

    private static int bedtime(int kind) {
        return kind == STARS ? 17500 : 13900 + kind * 40;
    }

    private static boolean singing(WorldState s, long t) {
        return t >= 12000 && t < 13800 && count(s) >= 2 && s.phase != Phase.IGNITING;
    }

    static ServerPlayer nearestTo(ServerLevel level, BlockPos p, double dist) {
        ServerPlayer best = null;
        double bd = dist * dist;
        for (ServerPlayer q : level.players()) {
            if (q.isSpectator()) continue;
            double d = q.distanceToSqr(Vec3.atCenterOf(p));
            if (d < bd) {
                bd = d;
                best = q;
            }
        }
        return best;
    }

    /** Who came back from the dark, and who sits still. */
    private static void watchPlayers(ServerLevel level, WorldState state) {
        for (ServerPlayer p : level.players()) {
            UUID id = p.getUUID();
            Vec3 at = p.position(), last = LAST_POS.put(id, at);
            STILL.put(id, last != null && last.distanceToSqr(at) < 0.01 ? STILL.getOrDefault(id, 0) + 1 : 0);
            double d = Border.distToCenter(state, at);
            if (d > state.radius) {
                BEYOND.merge(id, 1, Integer::sum);
            } else if (d < 24 && BEYOND.getOrDefault(id, 0) > 0) {
                if (BEYOND.remove(id) >= 45) GREET.put(id, "folk.back");
            }
        }
    }

    public static void onLogin(ServerPlayer p) {
        GREET.put(p.getUUID(), "folk.hello");
    }

    public static void onLogout(ServerPlayer p) {
        UUID id = p.getUUID();
        LAST_POS.remove(id);
        STILL.remove(id);
        BEYOND.remove(id);
        GREET.remove(id);
        TELLING.remove(id);
        Friends.forget(id);
    }

    // ------------------------------------------------------------------ waking up

    private static void wakeNext(ServerLevel level, WorldState state, long now) {
        int n = count(state);
        if (n >= ARRIVED[Math.min(state.stage, ARRIVED.length - 1)] || state.phase == Phase.IGNITING || NightEvents.isActive()) return;
        long t = level.getDayTime() % 24000;
        if (t >= 13000 && t < 23300) return;
        if (now < state.settlers.getLong("nextWake")) return;
        // Somebody has to be there to see it.
        ServerPlayer p = nearestTo(level, state.corePos, 20);
        if (p == null) return;
        if (!state.settlers.contains("nextWake")) {
            state.settlers.putLong("nextWake", now + 600);
            state.setDirty();
            return;
        }
        int kind = n;
        data(state, kind).putBoolean("awake", true);
        data(state, kind).putLong("nextHome", now + 900);
        state.settlers.putLong("nextWake", now + WAKE_GAP);
        state.setDirty();
        BlockPos at = openSpot(level, state, 3.5, 7, 30);
        if (at == null) at = state.corePos.offset(2, 0, 2);
        Vec3 c = Vec3.atBottomCenterOf(at);
        // A heap of ash stirs before it stands up.
        for (int i = 0; i < 5; i++) {
            Scheduler.later(1 + i * 12, () -> {
                level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 0.3, c.z, 30, 0.35, 0.3, 0.35, 0.02);
                level.sendParticles(ParticleTypes.SMALL_FLAME, c.x, c.y + 0.2, c.z, 5, 0.2, 0.1, 0.2, 0.01);
                level.playSound(null, BlockPos.containing(c), SettlerSounds.puff(), SoundSource.NEUTRAL, 0.25F, 1.6F);
            });
        }
        Scheduler.later(62, () -> {
            if (!awake(state, kind) || ALIVE[kind] != null) return;
            Warmling w = spawn(level, state, kind, c);
            if (w == null) return;
            level.sendParticles(ParticleTypes.POOF, c.x, c.y + 0.4, c.z, 16, 0.3, 0.3, 0.3, 0.02);
            w.quiet = 0;
            w.wander = 12;
            say(w, "folk." + kind + ".wake", 2);
        });
        INSIDE[kind] = now + 70;
    }

    private static Warmling spawn(ServerLevel level, WorldState state, int kind, Vec3 at) {
        Warmling w = ModEntities.WARMLING.get().create(level);
        if (w == null) return null;
        w.setKind(kind);
        w.setCustomName(Component.literal(NAME[kind]).withStyle(ChatFormatting.GOLD));
        w.moveTo(at.x, at.y, at.z, RANDOM.nextFloat() * 360, 0);
        level.addFreshEntity(w);
        w.quiet = 100;
        ALIVE[kind] = w;
        return w;
    }

    static Warmling comeOut(ServerLevel level, WorldState state, int kind) {
        Vec3 at = doorstep(level, state, kind);
        if (at == null) {
            BlockPos q = openSpot(level, state, 3.5, 8, 20);
            if (q == null) return null;
            at = Vec3.atBottomCenterOf(q);
        }
        Warmling w = spawn(level, state, kind, at);
        if (w != null && nightWasLoud && level.getDayTime() % 24000 < 3000) {
            Warmling ww = w;
            Scheduler.later(60 + kind * 50, () -> say(ww, "folk.after", 1));
            if (kind == 0) Scheduler.later(1200, () -> nightWasLoud = false);
        }
        return w;
    }

    // ------------------------------------------------------------------ houses

    private static Vec3 doorstep(ServerLevel level, WorldState state, int kind) {
        BlockPos h = home(state, kind);
        if (h == null || !level.isLoaded(h)) return null;
        BlockState bs = level.getBlockState(h);
        if (!bs.is(ModBlocks.WARM_NEST.get())) return null;
        Direction f = bs.getValue(WarmNestBlock.FACING);
        for (Direction d : new Direction[]{f, f.getClockWise(), f.getCounterClockWise(), f.getOpposite()}) {
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos q = h.relative(d).above(dy);
                if (level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) {
                    return Vec3.atBottomCenterOf(q);
                }
            }
        }
        return null;
    }

    private static void light(ServerLevel level, WorldState state, int kind, boolean lit) {
        BlockPos h = home(state, kind);
        if (h == null || !level.isLoaded(h)) return;
        BlockState bs = level.getBlockState(h);
        if (bs.is(ModBlocks.WARM_NEST.get()) && bs.getValue(WarmNestBlock.STEP) == 2 && bs.getValue(WarmNestBlock.LIT) != lit) {
            level.setBlock(h, bs.setValue(WarmNestBlock.LIT, lit), 3);
        }
    }

    private static void checkHome(ServerLevel level, WorldState state, int kind, long now) {
        CompoundTag d = data(state, kind);
        BlockPos h = home(state, kind);
        if (h != null) {
            if (!level.isLoaded(h)) return;
            BlockState bs = level.getBlockState(h);
            if (!bs.is(ModBlocks.WARM_NEST.get())) {
                // Taken away: it waits a day for the Keeper to put it somewhere, then starts a new one.
                d.remove("home");
                d.putLong("nextHome", now + 24000);
                state.setDirty();
                if (ALIVE[kind] != null) say(ALIVE[kind], "folk.homeless", 2);
                return;
            }
            Warmling w = ALIVE[kind];
            int step = bs.getValue(WarmNestBlock.STEP);
            if (step < 2 && w != null && seconds % 40 == kind * 3) {
                Vec3 door = doorstep(level, state, kind);
                if (door != null && w.distanceToSqr(door) > 9) {
                    walk(w, door, 1.1);
                    w.wander = 8;
                } else {
                    level.setBlock(h, bs.setValue(WarmNestBlock.STEP, step + 1), 3);
                    level.playSound(null, h, SettlerSounds.build(), SoundSource.BLOCKS, 0.7F, 1.4F);
                    level.sendParticles(ParticleTypes.POOF, h.getX() + 0.5, h.getY() + 0.5, h.getZ() + 0.5, 10, 0.4, 0.4, 0.4, 0.01);
                    w.lookFor(Vec3.atCenterOf(h), 60);
                    if (step == 1) {
                        w.setMood(Warmling.JOY, 80);
                        say(w, "folk.home", 2);
                    }
                }
            }
            return;
        }
        if (ALIVE[kind] == null || now < d.getLong("nextHome")) return;
        d.putLong("nextHome", now + 1200);
        state.setDirty();
        BlockPos at = homeSpot(level, state);
        if (at == null) return;
        // The door looks at the Core.
        Direction f = Direction.getNearest(state.corePos.getX() - at.getX(), 0, state.corePos.getZ() - at.getZ());
        if (f.getAxis().isVertical()) f = Direction.NORTH;
        level.setBlock(at, ModBlocks.WARM_NEST.get().defaultBlockState().setValue(WarmNestBlock.STEP, 0).setValue(WarmNestBlock.FACING, f), 3);
        d.putLong("home", at.asLong());
        walk(ALIVE[kind], Vec3.atBottomCenterOf(at.relative(f)), 1.1);
        ALIVE[kind].wander = 10;
    }

    /** A Keeper put a little house down: whoever has none moves in. */
    public static void onNestPlaced(ServerLevel level, BlockPos pos) {
        WorldState state = WorldState.get(level.getServer());
        if (level != level.getServer().overworld() || state.corePos == null) return;
        for (int i = 0; i < KINDS; i++) {
            if (!awake(state, i)) continue;
            BlockPos h = home(state, i);
            if (h != null && level.isLoaded(h) && level.getBlockState(h).is(ModBlocks.WARM_NEST.get())) continue;
            data(state, i).putLong("home", pos.asLong());
            state.setDirty();
            Warmling w = ALIVE[i];
            if (w != null) {
                Vec3 door = doorstep(level, state, i);
                if (door != null) walk(w, door, 1.3);
                w.wander = 12;
                w.setMood(Warmling.JOY, 80);
                say(w, "folk.moved", 2);
            }
            return;
        }
    }

    /** Only wild ground: nothing built within two blocks, open sky, not under the feet at the Core. */
    static BlockPos homeSpot(ServerLevel level, WorldState state) {
        double far = Math.max(9, Math.min(CoreManager.safeRadius(state, state.radius) - 1, 24));
        for (int attempt = 0; attempt < 60; attempt++) {
            BlockPos q = openSpot(level, state, 7, far, 1);
            if (q == null) continue;
            boolean wild = true;
            for (BlockPos b : BlockPos.betweenClosed(q.offset(-2, -1, -2), q.offset(2, 2, 2))) {
                if (!isWild(level, b)) {
                    wild = false;
                    break;
                }
            }
            for (int dx = -2; dx <= 2 && wild; dx++) for (int dz = -2; dz <= 2; dz++) if (looksBuilt(level, q.offset(dx, 0, dz))) wild = false;
            if (wild && !Village.reserved(state, q)) return q;
        }
        return null;
    }

    /** Nobody put this here: ground, plants, and trunks that still carry their own leaves. */
    static boolean isWild(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (isWild(s)) return true;
        if (!s.is(BlockTags.LOGS)) return false;
        BlockPos.MutableBlockPos q = p.mutable();
        for (int i = 0; i < 24 && level.getBlockState(q).is(BlockTags.LOGS); i++) q.move(Direction.UP);
        for (BlockPos b : BlockPos.betweenClosed(q.offset(-2, -2, -2), q.offset(2, 1, 2))) {
            BlockState l = level.getBlockState(b);
            if (l.is(BlockTags.LEAVES) && l.hasProperty(LeavesBlock.PERSISTENT) && !l.getValue(LeavesBlock.PERSISTENT)) return true;
        }
        return false;
    }

    /** Even a hut of bare dirt or stone is somebody's: its roof is hollow underneath and its walls stand up two blocks from the ground. */
    static boolean looksBuilt(ServerLevel level, BlockPos ground) {
        for (int y = 2; y <= 4; y++) if (level.getBlockState(ground.below(y)).isAir()) return true;
        for (int y = 1; y <= 2; y++) {
            BlockState s = level.getBlockState(ground.above(y));
            if (!s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && s.isFaceSturdy(level, ground.above(y), Direction.UP)) return true;
        }
        return false;
    }

    private static boolean isWild(BlockState s) {
        return s.isAir() || Blight.is(s) && !s.is(BlockTags.LOGS) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(Blocks.CLAY) || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
                || s.is(BlockTags.FLOWERS) || s.is(BlockTags.LEAVES) || s.getBlock() instanceof DarknessBlock || (s.canBeReplaced() && s.getFluidState().isEmpty());
    }

    /** A place on the surface where one can stand, between two distances from the Core. */
    static BlockPos openSpot(ServerLevel level, WorldState state, double min, double max, int attempts) {
        BlockPos c = state.corePos;
        for (int i = 0; i < attempts; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, r = min + RANDOM.nextDouble() * Math.max(0.1, max - min);
            int x = (int) Math.floor(c.getX() + 0.5 + Math.cos(a) * r), z = (int) Math.floor(c.getZ() + 0.5 + Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, c.getY(), z))) continue;
            BlockPos q = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(q.getY() - c.getY()) > 10) continue;
            BlockState at = level.getBlockState(q), under = level.getBlockState(q.below());
            if (!at.getFluidState().isEmpty() || !under.isFaceSturdy(level, q.below(), Direction.UP)) continue;
            if (!at.isAir() && !at.canBeReplaced() && !at.is(BlockTags.FLOWERS)) continue;
            return q;
        }
        return null;
    }

    private static void goHome(ServerLevel level, WorldState state, Warmling w, boolean hurry) {
        Vec3 door = doorstep(level, state, w.kind());
        w.setMood(hurry ? Warmling.JOY : Warmling.CALM, hurry ? 25 : 0);     // hurrying home it waves its arms
        w.tagLeft = 0;
        if (hurry && w.homeward == 0) say(w, "folk.d.panic", 1);
        if (w.homeward == 0 && !hurry && RANDOM.nextInt(3) == 0) say(w, "folk.night", 1);
        w.homeward++;
        if (door == null || w.distanceToSqr(door) < 2.5 || w.homeward > (hurry ? 6 : 25)) {
            vanish(level, w, 0);
            light(level, state, w.kind(), true);
            return;
        }
        walk(w, door, hurry ? 1.7 : 1.1);
    }

    static void vanish(ServerLevel level, Warmling w, int seconds) {
        level.sendParticles(ParticleTypes.WHITE_ASH, w.getX(), w.getY() + 0.4, w.getZ(), 40, 0.25, 0.4, 0.25, 0.02);
        level.playSound(null, w.blockPosition(), SettlerSounds.puff(), SoundSource.NEUTRAL, 0.3F, 1.7F);
        INSIDE[w.kind()] = level.getGameTime() + seconds * 20L;
        w.discard();
        ALIVE[w.kind()] = null;
    }

    // ------------------------------------------------------------------ a day of one of them

    private static void live(ServerLevel level, WorldState state, Warmling w, long now, long t) {
        int kind = w.kind();
        if (!level.getEntitiesOfClass(DarkMonster.class, w.getBoundingBox().inflate(9, 6, 9)).isEmpty()) {
            if (w.speechLeft == 0) say(w, "folk.scared", 2);
            w.setMood(Warmling.JOY, 20);
            Scheduler.later(16, () -> {
                if (ALIVE[kind] == w && !w.isRemoved()) vanish(level, w, 45);
            });
            return;
        }
        if (Border.distToCenter(state, w.position()) > Math.max(30, CoreManager.safeRadius(state, state.radius) + 6) || Math.abs(w.getY() - state.corePos.getY()) > 14) {
            vanish(level, w, 5);
            return;
        }
        if (w.sulk > 0) {
            w.sulk--;
            if (w.sulk == 0) say(w, "folk.forgiven", 1);
            return;
        }
        if (w.tagLeft > 0) return;      // moved every few ticks in tick()

        ServerPlayer p = nearestTo(level, w.blockPosition(), 48);
        if (p != null && GREET.containsKey(p.getUUID()) && greeter(p) == w) {
            greet(level, state, w, p);
            return;
        }
        if (state.phase == Phase.IGNITING) {
            sitAround(w, state.corePos, 5.5, kind);
            if (RANDOM.nextInt(40) == 0) say(w, "folk.igniting", 0);
            return;
        }
        if (circle != null) {
            List<Vec3> seats = circle.equals(Village.built(state, Village.FIRE)) ? Village.seats(level, state, circle) : List.of();
            if (seats.size() > kind && !Together.taken(level, seats.get(kind))) {
                Vec3 seat = seats.get(kind);
                if (w.mood() != Warmling.SIT && !sit(w, seat, circle, 40)) walk(w, seat, 1.2);
                else sit(w, seat, circle, 40);
            } else sitAround(w, circle, 2.8, kind);
            return;
        }
        if (kind == STARS && t >= 13000) {
            if (w.getNavigation().isDone()) {
                w.setMood(Warmling.POINT, 60);
                if (RANDOM.nextInt(14) == 0) say(w, "folk.7.sky", 0);
            }
        }
        if (kind == RAIN && level.isRainingAt(w.blockPosition().above())) {
            w.setMood(Warmling.JOY, 40);
            level.sendParticles(ParticleTypes.SPLASH, w.getX(), w.getY() + 0.1, w.getZ(), 10, 0.3, 0.05, 0.3, 0.1);
            if (RANDOM.nextInt(12) == 0) say(w, "folk.6.rain", 0);
        }
        if (p != null && p.distanceToSqr(w) < 36) near(level, state, w, p);
        if (--w.wander > 0) return;
        w.wander = 6 + RANDOM.nextInt(9);
        wander(level, state, w, p);
    }

    /** The closest one who is free goes to meet the Keeper; Узелок has the right of the first word. */
    private static Warmling greeter(ServerPlayer p) {
        Warmling best = null;
        double bd = 48 * 48;
        for (Warmling w : ALIVE) {
            if (w == null || w.isRemoved() || w.sulk > 0) continue;
            double d = w.distanceToSqr(p) * (w.kind() == NAMES ? 0.2 : 1);
            if (d < bd) {
                bd = d;
                best = w;
            }
        }
        return best;
    }

    private static void greet(ServerLevel level, WorldState state, Warmling w, ServerPlayer p) {
        if (w.distanceToSqr(p) > 9) {
            walk(w, p.position(), 1.6);
            return;
        }
        String key = GREET.remove(p.getUUID());
        w.getNavigation().stop();
        w.lookFor(p.getEyePosition(), 100);
        w.setMood(Warmling.JOY, 70);
        w.wander = 10;
        w.quiet = 0;
        say(w, key, 2, p);
        if (w.kind() == NAMES) {
            Scheduler.later(110, () -> {
                if (!w.isRemoved() && !p.hasDisconnected() && !passKnots(state, w, p) && "folk.hello".equals(key)) aboutPartner(state, w, p);
            });
        }
    }

    private static void near(ServerLevel level, WorldState state, Warmling w, ServerPlayer p) {
        if (RANDOM.nextInt(3) == 0) w.lookFor(p.getEyePosition(), 40);
        PlayerRecord r = state.player(p.getUUID());
        CompoundTag gifts = state.settlers.getCompound("gifts");
        long day = level.getDayTime() / 24000;
        String id = p.getUUID().toString();
        if ((!gifts.contains(id) || gifts.getLong(id) != day) && RANDOM.nextInt(60) == 0) {
            gifts.putLong(id, day);
            state.settlers.put("gifts", gifts);
            state.setDirty();
            Friends.warm(state, p.getUUID(), 1);
            give(level, w, p, Friends.present(state, p.getUUID(), w.kind()));
            say(w, "folk.gift", 2, p);
            return;
        }
        if (RANDOM.nextInt(28) != 0) return;
        int roll = RANDOM.nextInt(12);
        if (roll == 0 && r.hasEcho && !r.echoBroken && !r.echoAway) say(w, "folk.echo", 0, p);
        else if (roll == 1 && r.hasWisp) say(w, "folk.wisp", 0, p);
        else if (roll <= 3 && r.concern >= 35) say(w, "folk.concern", 0, p);
        else if (roll == 4 && STILL.getOrDefault(p.getUUID(), 0) > 15) say(w, "folk.still", 0, p);
        else say(w, "folk." + w.kind() + ".idle", 0, p);
    }

    private static void wander(ServerLevel level, WorldState state, Warmling w, ServerPlayer p) {
        double far = Math.max(8, Math.min(CoreManager.safeRadius(state, state.radius) - 2, 20));
        int roll = RANDOM.nextInt(100);
        if (roll < 28 && p != null && p.distanceToSqr(w) < 24 * 24 && Border.distToCenter(state, p.position()) < far + 4) {
            // Comes over to see what the Keeper is doing, but keeps out of the way.
            Vec3 d = w.position().subtract(p.position()).multiply(1, 0, 1);
            Vec3 at = p.position().add((d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize()).scale(3));
            walk(w, at, 1.1);
            w.lookFor(p.getEyePosition(), 120);
            return;
        }
        if (roll < 52) {
            List<Warmling> free = new ArrayList<>();
            for (Warmling o : ALIVE) if (o != null && o != w && !o.isRemoved() && o.sulk == 0 && o.tagLeft == 0 && o.distanceToSqr(w) < 20 * 20) free.add(o);
            if (!free.isEmpty()) {
                Warmling o = free.get(RANDOM.nextInt(free.size()));
                if (o.distanceToSqr(w) > 6) walk(w, o.position(), 1.1);
                w.wander = Math.max(w.wander, 9);
                o.wander = Math.max(o.wander, 11);
                Scheduler.later(o.distanceToSqr(w) > 6 ? 90 : 10, () -> chat(w, o));
                return;
            }
        }
        if (roll < 72) {
            List<BlockPos> places = Village.allBuilt(state);
            if (!places.isEmpty() && RANDOM.nextInt(3) > 0) {
                BlockPos b = places.get(RANDOM.nextInt(places.size()));
                List<Vec3> seats = Village.seats(level, state, b);
                if (!seats.isEmpty() && RANDOM.nextBoolean()) {
                    Vec3 seat = seats.get(RANDOM.nextInt(seats.size()));
                    for (Warmling o : ALIVE) if (o != null && o != w && o.distanceToSqr(seat) < 0.6) return;
                    walk(w, seat, 1.1);
                    w.wander = 30;
                    Scheduler.later(140, () -> {
                        if (w.isRemoved() || w.errand > 0 || w.homeward > 0 || w.sulk > 0 || w.tagLeft > 0 || circle != null) return;
                        sit(w, seat, b, 400);
                    });
                    return;
                }
                walk(w, Vec3.atBottomCenterOf(b).add(RANDOM.nextInt(5) - 2, 0, RANDOM.nextInt(5) - 2), 1.0);
                w.lookFor(Vec3.atCenterOf(b), 160);
                return;
            }
        }
        if (roll < 78) {
            Vec3 door = doorstep(level, state, w.kind());
            if (door != null) {
                walk(w, door, 1.0);
                return;
            }
        }
        if (w.kind() == FLOWERS && RANDOM.nextInt(4) == 0) {
            // Admires a Keeper's field from its edge. Looks, does not touch.
            for (BlockPos c : BlockPos.withinManhattan(w.blockPosition(), 9, 2, 9)) if (level.getBlockState(c).is(BlockTags.CROPS)) {
                w.lookFor(Vec3.atCenterOf(c), 160);
                say(w, "folk.m.field", 1);
                return;
            }
        }
        BlockPos q = openSpot(level, state, 3.5, far, 12);
        if (q != null) walk(w, Vec3.atBottomCenterOf(q), 0.9 + RANDOM.nextDouble() * 0.4);
        if (w.kind() == PLAY && RANDOM.nextInt(3) == 0) w.setMood(Warmling.JOY, 40);
    }

    private static void chat(Warmling a, Warmling b) {
        if (a.isRemoved() || b.isRemoved() || a.distanceToSqr(b) > 30 || circle != null) return;
        a.lookFor(b.getEyePosition(), 200);
        b.lookFor(a.getEyePosition(), 200);
        a.getNavigation().stop();
        b.getNavigation().stop();
        if (nearestTo((ServerLevel) a.level(), a.blockPosition(), 14) == null) return;
        int n = 0;
        while (Lines.INSTANCE.has("folk.chat." + n)) n++;
        if (n == 0) return;
        List<Lines.Line> talk = Lines.INSTANCE.sequence("folk.chat." + RANDOM.nextInt(n));
        int delay = 0;
        for (int i = 0; i < talk.size(); i++) {
            Lines.Line l = talk.get(i);
            Warmling who = i % 2 == 0 ? a : b, other = who == a ? b : a;
            Scheduler.later(delay + 1, () -> {
                if (!who.isRemoved() && who.sulk == 0) speak(who, Voices.fill(l.text(), Map.of("other", NAME[other.kind()])), l.ticks());
            });
            delay += l.ticks() + 8;
        }
    }

    static void sitAround(Warmling w, BlockPos c, double r, int kind) {
        double a = kind / (double) KINDS * Math.PI * 2 + 0.3;
        Vec3 seat = new Vec3(c.getX() + 0.5 + Math.cos(a) * r, c.getY(), c.getZ() + 0.5 + Math.sin(a) * r);
        double dx = seat.x - w.getX(), dz = seat.z - w.getZ();
        w.lookFor(Vec3.atCenterOf(c), 40);
        if (dx * dx + dz * dz > 1.2 && w.mood() != Warmling.SIT) {
            walk(w, seat, 1.2);
            if (!w.getNavigation().isDone()) return;
        }
        w.getNavigation().stop();
        w.setMood(Warmling.SIT, 40);
        w.setYBodyRot((float) Math.toDegrees(Math.atan2(c.getZ() + 0.5 - w.getZ(), c.getX() + 0.5 - w.getX())) - 90);
    }

    /** Sits down on a stump or a bench if it has come close enough. */
    static boolean sit(Warmling w, Vec3 seat, BlockPos lookAt, int ticks) {
        if (w.distanceToSqr(seat) > 4) return false;
        w.getNavigation().stop();
        w.hopTo(seat);
        w.lookFor(Vec3.atCenterOf(lookAt), ticks);
        w.setMood(Warmling.SIT, ticks);
        w.setYBodyRot((float) Math.toDegrees(Math.atan2(lookAt.getZ() + 0.5 - seat.z, lookAt.getX() + 0.5 - seat.x)) - 90);
        return true;
    }

    static void walk(Warmling w, Vec3 to, double speed) {
        if (w.mood() == Warmling.SIT) w.setMood(Warmling.CALM, 0);
        w.stopHop();
        w.getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    // ------------------------------------------------------------------ words

    static void say(Warmling w, String key, int weight) {
        say(w, key, weight, w.level() instanceof ServerLevel l ? nearestTo(l, w.blockPosition(), 16) : null);
    }

    /** weight 0 = small talk (kept rare), 1 = to the point, 2 = always. */
    static void say(Warmling w, String key, int weight, ServerPlayer to) {
        if (w.isRemoved() || !Lines.INSTANCE.has(key)) return;
        if (weight == 0 && (w.quiet > 0 || to == null || circle != null)) return;
        if (weight == 1 && w.speechLeft > 0) return;
        Lines.Line l = Lines.INSTANCE.pick(key);
        speak(w, Voices.fill(l.text(), Map.of("name", to == null ? "Хранитель" : to.getGameProfile().getName())), l.ticks());
    }

    static void speak(Warmling w, String text, int ticks) {
        if (w.isRemoved()) return;
        w.setSpeech(text, ticks);
        w.quiet = 400 + RANDOM.nextInt(300);
        SettlerSounds.talk(w, 0.5F);
    }

    // ------------------------------------------------------------------ what a Keeper can do with them

    private static boolean wants(int kind, int depth, ItemStack s) {
        Predicate<ItemStack>[] w = wishes(kind);
        return depth < w.length && w[depth].test(s);
    }

    private static Predicate<ItemStack> of(Item... items) {
        return s -> {
            for (Item i : items) if (s.is(i)) return true;
            return false;
        };
    }

    @SuppressWarnings("unchecked")
    private static Predicate<ItemStack>[] wishes(int kind) {
        return switch (kind) {
            case NAMES -> new Predicate[]{of(Items.STRING), of(Items.PAPER), of(Items.FEATHER)};
            case FLOWERS -> new Predicate[]{of(Items.WHEAT_SEEDS), of(Items.BONE_MEAL), (Predicate<ItemStack>) s -> s.is(ItemTags.SMALL_FLOWERS)};
            case BREAD -> new Predicate[]{of(Items.WHEAT), of(Items.COAL, Items.CHARCOAL), of(Items.EGG)};
            case MUSIC -> new Predicate[]{of(Items.STICK), of(Items.STRING), of(Items.LEATHER)};
            case PLAY -> new Predicate[]{(Predicate<ItemStack>) s -> s.is(ItemTags.WOOL), of(Items.APPLE), of(Items.STICK)};
            case BIRDS -> new Predicate[]{of(Items.WHEAT_SEEDS), of(Items.FEATHER), of(Items.EGG)};
            case RAIN -> new Predicate[]{of(Items.CLAY_BALL), of(Items.SUGAR_CANE), of(Items.WATER_BUCKET)};
            default -> new Predicate[]{of(Items.TORCH), of(Items.GLASS), of(Items.GOLD_NUGGET)};
        };
    }

    static ItemStack gift(int kind) {
        Item[] pool = switch (kind) {
            case NAMES -> new Item[]{Items.PAPER, Items.STRING};
            case FLOWERS -> new Item[]{Items.POPPY, Items.DANDELION, Items.CORNFLOWER, Items.OXEYE_DAISY};
            case BREAD -> new Item[]{Items.BREAD, Items.COOKIE};
            case MUSIC -> new Item[]{Items.STICK, Items.BAMBOO};
            case PLAY -> new Item[]{Items.SNOWBALL, Items.APPLE};
            case BIRDS -> new Item[]{Items.FEATHER, Items.EGG};
            case RAIN -> new Item[]{Items.CLAY_BALL, Items.LILY_PAD};
            default -> new Item[]{Items.CANDLE, Items.TORCH};
        };
        return new ItemStack(pool[RANDOM.nextInt(pool.length)]);
    }

    static void give(ServerLevel level, Warmling w, ServerPlayer p, ItemStack s) {
        ItemEntity e = new ItemEntity(level, w.getX(), w.getY() + 0.8, w.getZ(), s);
        Vec3 d = p.position().subtract(w.position()).scale(0.08);
        e.setDeltaMovement(d.x, 0.22, d.z);
        e.setPickUpDelay(12);
        level.addFreshEntity(e);
        SettlerSounds.happy(w, 0.6F);
    }

    public static void onUse(ServerPlayer p, Warmling w) {
        int kind = w.kind();
        if (ALIVE[kind] != w) return;
        ServerLevel level = p.serverLevel();
        WorldState state = WorldState.get(p.server);
        if (Mischief.onTouch(p, w) || Guests.answer(level, p, w, true) || Together.answer(p, w, true)) return;
        if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && w.tagLeft == 0 && !w.isArmed()) {
            Mischief.pet(p, w);
            return;
        }
        if (w.sulk > 0) {
            say(w, "folk.sulk", 1, p);
            return;
        }
        w.lookFor(p.getEyePosition(), 100);
        if (w.tagLeft > 0) {
            caught(level, w, p);
            return;
        }
        int depth = depth(state, kind);
        ItemStack s = p.getMainHandItem();
        boolean letter = kind == NAMES && p.isShiftKeyDown() && s.is(Items.PAPER);
        if (Friends.grant(p, state, w, s)) return;
        if (w.isArmed()) {
            say(w, "folk.d.arm", 2, p);
            return;
        }
        if (!letter && wants(kind, depth, s)) {
            if (!p.isCreative()) {
                if (s.is(Items.WATER_BUCKET)) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                else s.shrink(1);
            }
            data(state, kind).putInt("depth", depth + 1);
            Quests.done(p.server, "k" + kind, NAME[kind]);
            Friends.warm(state, p.getUUID(), 8);
            state.setDirty();
            w.getNavigation().stop();
            w.setMood(Warmling.JOY, 120);
            w.wander = 10;
            level.sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + 1, w.getZ(), 20, 0.3, 0.3, 0.3, 0.04);
            SettlerSounds.happy(w, 0.8F);
            List<Lines.Line> got = Lines.INSTANCE.sequence("folk." + kind + ".got");
            if (depth < got.size()) speak(w, Voices.fill(got.get(depth).text(), Map.of("name", p.getGameProfile().getName())), got.get(depth).ticks() + 30);
            return;
        }
        if (Village.isMaterial(s)) {
            boolean took = Village.accept(p, state, s);
            if (took) Friends.warm(state, p.getUUID(), 1.5);
            w.setMood(Warmling.JOY, took ? 60 : 1);
            say(w, took ? "folk.v.give" : "folk.v.enough", took ? 1 : 2, p);
            if (!took) Village.status(p, state);
            return;
        }
        if (Household.accept(p, state, w, s)) {
            Friends.warm(state, p.getUUID(), 1);
            return;
        }
        if (letter) {
            TELLING.put(p.getUUID(), level.getGameTime() + 800);
            say(w, "folk.0.listen", 2, p);
            return;
        }
        if (kind == NAMES && passKnots(state, w, p)) return;
        w.wander = 8;
        w.getNavigation().stop();
        // The first talk is always about what it wants, so that the wish gets into the list.
        String riddle = riddle(state, kind);
        if (riddle != null && !told(state, kind)) {
            data(state, kind).putInt("told", depth + 1);
            state.setDirty();
            speak(w, Voices.fill(riddle, Map.of("name", p.getGameProfile().getName())), Lines.INSTANCE.sequence("folk." + kind + ".hint").get(depth).ticks());
            return;
        }
        int roll = RANDOM.nextInt(4);
        if (Village.gathering(state) && RANDOM.nextInt(3) == 0) {
            say(w, Village.wish(state), 2, p);
            Village.status(p, state);
            return;
        }
        List<Lines.Line> hints = Lines.INSTANCE.sequence("folk." + kind + ".hint");
        if (kind == PLAY && roll == 0) startTag(w, p);
        else if (kind == NAMES && roll == 0) aboutPartner(state, w, p);
        else if (depth < Math.min(MAX_DEPTH, hints.size()) && roll <= 2) speak(w, Voices.fill(hints.get(depth).text(), Map.of("name", p.getGameProfile().getName())), hints.get(depth).ticks());
        else say(w, "folk." + kind + ".idle", 2, p);
    }

    /** One of the two plates over its head was pressed. */
    public static void onChoice(ServerPlayer p, Warmling w, boolean first) {
        if (ALIVE[w.kind()] != w || w.choice() == Warmling.NOTHING) return;
        if (w.choice() == Warmling.MAY_WE_IN) Guests.answer(p.serverLevel(), p, w, first);
        else if (w.choice() == Warmling.HELP || w.choice() == Warmling.EAT_WITH_US) Together.answer(p, w, first);
        else Mischief.answer(p, w, first);
    }

    public static void onHit(ServerPlayer p, Warmling w) {
        if (ALIVE[w.kind()] != w) return;
        if (Mischief.onTouch(p, w)) return;
        if (w.tagLeft > 0) {
            caught(p.serverLevel(), w, p);
            return;
        }
        p.serverLevel().sendParticles(ParticleTypes.WHITE_ASH, w.getX(), w.getY() + 0.5, w.getZ(), 25, 0.25, 0.3, 0.25, 0.03);
        SettlerSounds.upset(w, 0.5F);
        w.getNavigation().stop();
        w.sulk = 30;
        w.setMood(Warmling.SULK, 600);
        // Turns its back.
        Vec3 away = w.position().add(w.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(4));
        w.lookFor(new Vec3(away.x, w.getEyeY(), away.z), 600);
        w.setYBodyRot((float) Math.toDegrees(Math.atan2(away.z - w.getZ(), away.x - w.getX())) - 90);
        w.quiet = 0;
        w.speechLeft = 0;
        say(w, "folk.hit", 2, p);
        CoreTalk.onHit(p.serverLevel(), WorldState.get(p.server));
    }

    private static void startTag(Warmling w, ServerPlayer p) {
        w.tagLeft = 600;
        w.setMood(Warmling.CALM, 0);
        say(w, "folk.4.tag", 2, p);
    }

    private static void caught(ServerLevel level, Warmling w, ServerPlayer p) {
        w.tagLeft = 0;
        w.getNavigation().stop();
        w.setMood(Warmling.JOY, 100);
        w.wander = 8;
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, w.getX(), w.getY() + 0.7, w.getZ(), 14, 0.4, 0.4, 0.4, 0);
        SettlerSounds.happy(w, 0.8F);
        Friends.warm(WorldState.get(level.getServer()), p.getUUID(), 1.5);
        say(w, "folk.4.caught", 2, p);
    }

    // ------------------------------------------------------------------ knots: news of the others and messages for them

    private static void aboutPartner(WorldState state, Warmling w, ServerPlayer p) {
        PlayerRecord best = null;
        for (PlayerRecord r : state.players.values()) {
            if (r.id.equals(p.getUUID()) || r.lastSeenMillis == 0) continue;
            if (best == null || r.lastSeenMillis > best.lastSeenMillis) best = r;
        }
        if (best == null) {
            say(w, "folk.0.alone", 2, p);
            return;
        }
        boolean online = p.server.getPlayerList().getPlayer(best.id) != null;
        List<Lines.Line> l = Lines.INSTANCE.sequence(online ? "folk.0.online" : "folk.0.away");
        if (l.isEmpty()) return;
        int deep = Math.min(depth(state, NAMES), l.size() - 1);
        TaskPool.Entry task = best.hasTask() ? TaskPool.byKey(best.taskKey) : null;
        speak(w, Voices.fill(l.get(deep).text(), Map.of("partner", best.name, "ago", ago(System.currentTimeMillis() - best.lastSeenMillis),
                "sparks", CoreManager.fmt(best.totalContributed),
                "task", task == null ? "ничего" : best.taskDelivered + " из " + best.taskAmount + " " + task.name())), 200);
    }

    static String ago(long millis) {
        long min = millis / 60_000;
        if (min < 5) return "только что";
        if (min < 60) return min + " мин. назад";
        if (min < 48 * 60) return min / 60 + " ч. назад";
        return min / (60 * 24) + " дн. назад";
    }

    /** Chat while telling: the words go into a knot instead of the chat. Returns true if they were taken. */
    public static boolean onChat(ServerPlayer p, String text) {
        Long until = TELLING.remove(p.getUUID());
        if (until == null || until < p.serverLevel().getGameTime()) return false;
        Warmling w = ALIVE[NAMES];
        if (w == null || w.isRemoved() || w.distanceToSqr(p) > 12 * 12) return false;
        WorldState state = WorldState.get(p.server);
        CompoundTag knots = state.settlers.getCompound("knots");
        String line = p.getGameProfile().getName() + ": «" + (text.length() > 160 ? text.substring(0, 160) + "…" : text) + "»";
        int to = 0;
        for (PlayerRecord r : state.players.values()) {
            if (r.id.equals(p.getUUID())) continue;
            ListTag list = knots.getList(r.id.toString(), Tag.TAG_STRING);
            list.add(StringTag.valueOf(line));
            while (list.size() > 5) list.remove(0);
            knots.put(r.id.toString(), list);
            to++;
        }
        state.settlers.put("knots", knots);
        state.setDirty();
        say(w, to == 0 ? "folk.0.alone" : "folk.0.tied", 2, p);
        return true;
    }

    private static boolean passKnots(WorldState state, Warmling w, ServerPlayer p) {
        CompoundTag knots = state.settlers.getCompound("knots");
        String id = p.getUUID().toString();
        ListTag list = knots.getList(id, Tag.TAG_STRING);
        if (list.isEmpty()) return false;
        List<String> all = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) all.add(list.getString(i));
        knots.remove(id);
        state.setDirty();
        say(w, "folk.0.pass", 2, p);
        w.wander = 12 + all.size() * 5;
        for (int i = 0; i < all.size(); i++) {
            String s = all.get(i);
            Scheduler.later(70 + i * 110, () -> {
                speak(w, s, 105);
                // Also in chat, for one pair of eyes only, so that long words are not lost.
                p.sendSystemMessage(Component.literal(NAME[NAMES] + " развязывает узел. ").withStyle(ChatFormatting.GOLD).append(Component.literal(s).withStyle(ChatFormatting.GRAY)));
            });
        }
        return true;
    }

    // ------------------------------------------------------------------ every tick: the game of tag and the evening song

    public static void tick(MinecraftServer server) {
        WorldState ws = WorldState.get(server);
        if (ws.corePos != null) {
            Defence.tick(server.overworld(), ws);
            Capers.tick(server.overworld());
        }
        Warmling runner = ALIVE[PLAY];
        if (runner != null && !runner.isRemoved() && runner.tagLeft > 0) {
            runner.tagLeft--;
            if (runner.tagLeft == 0) say(runner, "folk.4.won", 2);
            else if (runner.tagLeft % 8 == 0) runAway(server.overworld(), WorldState.get(server), runner);
        }
        if (circle == null) {
            beat = 0;
            return;
        }
        if (CoreTalk.speaking(server.overworld())) return;
        if (server.getTickCount() % 5 == 0) song(server.overworld(), WorldState.get(server));
    }

    /** Runs from somebody, along the ground and inside the light. */
    static void flee(ServerLevel level, WorldState state, Warmling w, ServerPlayer p, double speed) {
        Vec3 d = w.position().subtract(p.position()).multiply(1, 0, 1);
        double a = Math.atan2(d.z, d.x) + (RANDOM.nextDouble() - 0.5) * 1.4, far = Math.max(12, CoreManager.safeRadius(state, state.radius));
        Vec3 to = w.position().add(Math.cos(a) * 7, 0, Math.sin(a) * 7);
        if (Border.distToCenter(state, to) > far) to = w.position().add(Vec3.atCenterOf(state.corePos).subtract(w.position()).multiply(1, 0, 1).normalize().yRot(RANDOM.nextBoolean() ? 0.9F : -0.9F).scale(7));
        BlockPos q = BlockPos.containing(to);
        if (level.isLoaded(q)) walk(w, new Vec3(to.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ()), to.z), speed);
    }

    private static void runAway(ServerLevel level, WorldState state, Warmling w) {
        ServerPlayer p = nearestTo(level, w.blockPosition(), 24);
        if (p == null) return;
        // It keeps to the way it chose unless somebody is about to catch it; a new goal at every step looked like stumbling.
        double near = p.distanceToSqr(w);
        if (!w.getNavigation().isDone() && (near > 9 * 9 || near > 3 * 3 && w.tagLeft % 32 != 0)) return;
        double far = Math.max(9, Math.min(CoreManager.safeRadius(state, state.radius) - 1, 18));
        BlockPos best = null;
        double bs = -1e9;
        for (int i = 0; i < 6; i++) {
            BlockPos q = openSpot(level, state, 3.5, far, 3);
            if (q == null) continue;
            Vec3 c = Vec3.atBottomCenterOf(q);
            double s = Math.sqrt(c.distanceToSqr(p.position())) - 0.6 * Math.sqrt(c.distanceToSqr(w.position()));
            if (s > bs) {
                bs = s;
                best = q;
            }
        }
        if (best != null) walk(w, Vec3.atBottomCenterOf(best), 1.75);
    }

    private static final int o = -1;
    /** Four bars of eight steps for each voice; numbers are note block notes (0 = F sharp). The tune is whole only when all eight sing. */
    private static final int[][] SONG = {
            {5, o, o, o, 5, o, o, o, 1, o, o, o, 1, o, o, o, 8, o, o, o, 8, o, o, o, 3, o, o, o, 3, o, 3, o},
            {o, o, 8, o, 12, o, 8, o, o, o, 8, o, 13, o, 8, o, o, o, 8, o, 15, o, 12, o, o, o, 7, o, 10, o, 7, o},
            {10, o, o, o, o, o, 10, o, 10, o, o, o, o, o, 10, o, 10, o, o, o, o, o, 10, o, 10, o, o, 10, o, o, 10, o},
            {17, o, 15, o, 12, o, o, 15, 17, o, 20, o, 17, o, o, o, 15, o, 12, o, 10, o, 12, o, 10, o, o, o, o, o, 12, 15},
            {o, 17, o, o, o, 17, o, o, o, 17, o, o, o, 20, o, o, o, 15, o, o, o, 20, o, o, o, 15, o, 19, o, 15, o, o},
            {o, o, o, o, o, o, 24, 22, o, o, o, o, o, o, 20, o, o, o, o, o, o, o, 24, 20, o, o, o, o, 22, o, 19, o},
            {5, 8, o, 12, o, 8, o, o, 1, 5, o, 8, o, 5, o, o, 8, 12, o, 15, o, 12, o, o, 3, 7, o, 10, o, 7, o, o},
            {24, o, o, o, o, o, o, o, 20, o, o, o, o, o, o, o, 20, o, o, o, o, o, o, o, 22, o, o, o, 19, o, o, o},
    };

    private static void song(ServerLevel level, WorldState state) {
        int verse = beat / 32, step = beat % 32;
        beat++;
        if (verse % 4 == 3) return;         // a pause to listen to the fire
        for (int i = 0; i < KINDS; i++) {
            Warmling w = ALIVE[i];
            if (w == null || w.isRemoved() || w.mood() != Warmling.SIT) continue;
            int n = SONG[i][step];
            if (n < 0) continue;
            SoundEvent s = SettlerSounds.voice(i);
            float vol = i == BREAD ? 0.18F : i == MUSIC ? 0.55F : 0.35F;
            level.playSound(null, w.getX(), w.getY() + 0.8, w.getZ(), s, SoundSource.RECORDS, vol, (float) Math.pow(2, (n - 12) / 12.0));
            level.sendParticles(ParticleTypes.NOTE, w.getX(), w.getY() + 1.25, w.getZ(), 0, n / 24.0, 0, 0, 1);
        }
    }

    private static BlockPos gatheringPlace(ServerLevel level, WorldState state) {
        if (circle != null && (circle.equals(state.corePos) || level.getBlockState(circle).is(ModBlocks.HEARTH.get()))) return circle;
        BlockPos stage = Village.built(state, Village.FIRE);
        if (stage != null && level.isLoaded(stage)) return stage;
        BlockPos c = state.corePos, best = null;
        double bd = Double.MAX_VALUE;
        int r = (int) Math.min(18, CoreManager.safeRadius(state, state.radius));
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -4, -r), c.offset(r, 5, r))) {
            if (!level.isLoaded(q) || !level.getBlockState(q).is(ModBlocks.HEARTH.get())) continue;
            double d = q.distSqr(c);
            if (d < bd) {
                bd = d;
                best = q.immutable();
            }
        }
        return best == null ? c : best;
    }

    // ------------------------------------------------------------------ what comes back to the world with them

    private static final Block[] BLOOM = {Blocks.DANDELION, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.CORNFLOWER, Blocks.RED_TULIP,
            Blocks.PINK_TULIP, Blocks.ALLIUM, Blocks.LILY_OF_THE_VALLEY, Blocks.BLUE_ORCHID};

    private static boolean isFree(ServerLevel level, BlockPos q) {
        BlockState s = level.getBlockState(q);
        return s.isAir() || s.is(Blocks.GRASS) || s.is(Blocks.FERN);
    }

    private static void plant(ServerLevel level, WorldState state) {
        Warmling w = ALIVE[FLOWERS];
        if (w == null || w.isRemoved() || w.mood() == Warmling.SIT || w.mood() == Warmling.SULK) return;
        int depth = depth(state, FLOWERS);
        List<Long> kept = new ArrayList<>();
        for (long l : state.settlers.getLongArray("flowers")) {
            BlockPos q = BlockPos.of(l);
            if (!level.isLoaded(q) || level.getBlockState(q).is(BlockTags.SMALL_FLOWERS)) kept.add(l);
        }
        if (kept.size() < 10 + depth * 10) {
            BlockPos q = w.blockPosition();
            // Looks for free grass around its feet; tall grass may give way to a flower.
            for (int i = 0; i < 12 && !(isFree(level, q) && level.getBlockState(q.below()).is(Blocks.GRASS_BLOCK)); i++) {
                q = w.blockPosition().offset(RANDOM.nextInt(5) - 2, RANDOM.nextInt(3) - 1, RANDOM.nextInt(5) - 2);
            }
            if (isFree(level, q) && level.getBlockState(q.below()).is(Blocks.GRASS_BLOCK) && level.canSeeSky(q) && q.distSqr(state.corePos) > 16) {
                level.setBlock(q, BLOOM[RANDOM.nextInt(4 + depth * 2)].defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.4, q.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
                w.lookFor(Vec3.atCenterOf(q), 40);
                kept.add(q.asLong());
            }
        }
        state.settlers.putLongArray("flowers", kept);
        state.setDirty();
    }

    private static void fallingStar(ServerLevel level, WorldState state) {
        Warmling w = ALIVE[STARS];
        double a = RANDOM.nextDouble() * Math.PI * 2;
        Vec3 from = Vec3.atCenterOf(state.corePos).add(Math.cos(a) * 45, 55, Math.sin(a) * 45);
        Vec3 dir = new Vec3(-Math.sin(a) * 2.2, -0.7, Math.cos(a) * 2.2);
        for (int i = 0; i < 18; i++) {
            Vec3 at = from.add(dir.scale(i));
            Scheduler.later(1 + i, () -> {
                for (ServerPlayer p : level.players()) level.sendParticles(p, ParticleTypes.END_ROD, true, at.x, at.y, at.z, 4, 0.15, 0.15, 0.15, 0.005);
            });
        }
        if (w != null && !w.isRemoved()) {
            w.lookFor(from.add(dir.scale(9)), 60);
            w.setMood(Warmling.POINT, 80);
            say(w, "folk.7.star", 1);
        }
    }

    // ------------------------------------------------------------------ birds

    private static void flock(ServerLevel level, WorldState state, long t, boolean loud) {
        BIRDS_ALIVE.removeIf(AshBird::isRemoved);
        boolean day = awake(state, BIRDS) && !loud && (t < 12800 || t > 23400) && !level.isRaining();
        if (!day) {
            for (AshBird b : BIRDS_ALIVE) b.leaving = true;
            return;
        }
        if (BIRDS_ALIVE.size() >= 3 + depth(state, BIRDS) * 2 || seconds % 5 != 0) return;
        AshBird b = ModEntities.ASH_BIRD.get().create(level);
        BlockPos q = openSpot(level, state, 6, 14, 10);
        if (b == null || q == null) return;
        Vec3 to = Vec3.atBottomCenterOf(q);
        b.moveTo(to.x + RANDOM.nextInt(20) - 10, to.y + 14, to.z + RANDOM.nextInt(20) - 10, 0, 0);
        level.addFreshEntity(b);
        b.flyTo(to);
        BIRDS_ALIVE.add(b);
    }

    /** Where a bird may sit: near its place, somewhere around the Core, or on the roof of a little house. */
    public static Vec3 perch(AshBird b, int reach) {
        ServerLevel level = (ServerLevel) b.level();
        WorldState state = WorldState.get(level.getServer());
        if (state.corePos == null) return null;
        if (reach > 10 && RANDOM.nextInt(3) == 0) {
            List<BlockPos> roofs = new ArrayList<>();
            for (int i = 0; i < KINDS; i++) {
                BlockPos h = awake(state, i) ? home(state, i) : null;
                if (h != null && level.isLoaded(h) && level.getBlockState(h).is(ModBlocks.WARM_NEST.get()) && level.getBlockState(h).getValue(WarmNestBlock.STEP) == 2) roofs.add(h);
            }
            List<Vec3> perches = Village.perches(level, state);
            if (!perches.isEmpty() && RANDOM.nextInt(3) > 0) return perches.get(RANDOM.nextInt(perches.size()));
            Collections.shuffle(roofs, RANDOM);
            if (!roofs.isEmpty()) return Vec3.atBottomCenterOf(roofs.get(0)).add(0, 14.5 / 16, 0);
        }
        BlockPos q = null;
        if (reach <= 10) {
            int x = b.getBlockX() + RANDOM.nextInt(reach * 2 + 1) - reach, z = b.getBlockZ() + RANDOM.nextInt(reach * 2 + 1) - reach;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (level.getFluidState(at.below()).isEmpty() && Border.distToCenter(state, Vec3.atCenterOf(at)) < 20) q = at;
        }
        if (q == null) q = openSpot(level, state, 5, Math.max(8, Math.min(CoreManager.safeRadius(state, state.radius), 20)), 8);
        return q == null ? null : Vec3.atBottomCenterOf(q).add(RANDOM.nextDouble() * 0.6 - 0.3, 0, RANDOM.nextDouble() * 0.6 - 0.3);
    }

    /** Four times a second for a sitting bird: haste scares it away, stillness calls it closer. */
    public static void birdWatch(AshBird b) {
        ServerLevel level = (ServerLevel) b.level();
        if (b.friend != null) {
            ServerPlayer f = b.friend;
            if (f.isRemoved() || f.hasDisconnected() || STILL.getOrDefault(f.getUUID(), 0) == 0 || f.distanceToSqr(b) > 9 || RANDOM.nextInt(400) == 0) {
                b.friend = null;
                fleeFrom(b, f);
            }
            return;
        }
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double d = p.distanceToSqr(b);
            if (d > 14 * 14) continue;
            int still = STILL.getOrDefault(p.getUUID(), 0);
            double shy = still >= 5 ? 0 : p.isShiftKeyDown() ? 1.8 : p.isSprinting() ? 7 : 4;
            if (d < shy * shy) {
                fleeFrom(b, p);
                return;
            }
            if (still >= 15 && RANDOM.nextInt(60) == 0 && level.canSeeSky(p.blockPosition().above())) {
                for (AshBird o : BIRDS_ALIVE) if (o.friend == p) return;
                // Lands right in front of the one who waits.
                Vec3 look = p.getLookAngle().multiply(1, 0, 1);
                if (look.lengthSqr() < 0.01) return;
                Vec3 at = p.position().add(look.normalize().scale(1.5));
                BlockPos q = BlockPos.containing(at.x, p.getY() + 0.1, at.z);
                if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty() || !level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) return;
                b.friend = p;
                b.flyTo(new Vec3(at.x, q.getY(), at.z));
                b.chirp();
                return;
            }
        }
    }

    private static void fleeFrom(AshBird b, ServerPlayer p) {
        Vec3 best = null;
        for (int i = 0; i < 5; i++) {
            Vec3 q = perch(b, 20);
            if (q != null && (best == null || q.distanceToSqr(p.position()) > best.distanceToSqr(p.position()))) best = q;
        }
        if (best != null) b.flyTo(best);
        // One takes off, the rest follow.
        for (AshBird o : BIRDS_ALIVE) {
            if (o != b && !o.isAloft() && o.friend == null && o.distanceToSqr(b) < 25 && best != null) {
                Vec3 q = perch(o, 20);
                if (q != null) o.flyTo(q);
            }
        }
    }

    // ------------------------------------------------------------------ building together (what and where: Village)

    /** The next pair of hands: they take turns, whoever is free. */
    static Warmling worker(int turn, BlockPos near) {
        for (int i = 0; i < KINDS; i++) {
            Warmling w = ALIVE[(turn + i) % KINDS];
            if (w != null && !w.isRemoved() && w.sulk == 0 && w.tagLeft == 0 && w.homeward == 0 && w.errand == 0 && w.distanceToSqr(Vec3.atCenterOf(near)) < 60 * 60) return w;
        }
        return null;
    }

    static void sendTo(Warmling w, Vec3 to, BlockPos work) {
        w.wander = 6;
        w.lookFor(Vec3.atCenterOf(work), 40);
        walk(w, to, 1.5);
    }

    /** The one nearest to a place says something about it. */
    static void announce(String key, Vec3 at) {
        Warmling best = null;
        for (Warmling w : ALIVE) if (w != null && !w.isRemoved() && w.sulk == 0 && (best == null || w.distanceToSqr(at) < best.distanceToSqr(at))) best = w;
        if (best == null) return;
        best.lookFor(at, 100);
        say(best, key, 2);
    }

    static void cheer(String key, Vec3 at) {
        int glad = 0;
        for (Warmling w : ALIVE) if (w != null && !w.isRemoved() && w.sulk == 0) {
            w.setMood(Warmling.JOY, 160);
            // Three of those who stand near cry out, one after another.
            if (glad < 3 && w.position().distanceToSqr(at) < 24 * 24) Scheduler.later(4 + 9 * glad++, () -> {
                if (!w.isRemoved()) SettlerSounds.happy(w, 0.7F);
            });
        }
        announce(key, at);
    }

    // ------------------------------------------------------------------ admin / CI

    /** Wakes everyone at once and keeps them awake without players for a while. */
    public static String testWake(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        for (int i = 0; i < KINDS; i++) {
            data(state, i).putBoolean("awake", true);
            data(state, i).putInt("depth", MAX_DEPTH);
            if (home(state, i) == null) data(state, i).putLong("nextHome", now);
            INSIDE[i] = 0;
        }
        testSeconds = 260;
        // A test world may start on a shore or a cliff: then there is a lawn around the Core.
        boolean lawn = homeSpot(level, state) == null && homeSpot(level, state) == null;
        if (lawn) for (BlockPos q : BlockPos.betweenClosed(state.corePos.offset(-14, -5, -14), state.corePos.offset(14, 12, 14))) {
            int dx = q.getX() - state.corePos.getX(), dz = q.getZ() - state.corePos.getZ();
            if (dx * dx + dz * dz >= 16) level.setBlock(q, (q.getY() < state.corePos.getY() ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), 2 | 16);
        }
        state.setDirty();
        return "Life: waking " + KINDS + (lawn ? " on a lawn, wild ground here is " + level.getBiome(state.corePos).unwrapKey().map(k -> k.location().toString()).orElse("?") : "");
    }

    /** The test world may start in a desert, so one flower is planted on a patch of grass hung high above the Core. */
    private static void testPlanting(ServerLevel level, WorldState state) {
        Warmling w = ALIVE[FLOWERS];
        if (w == null || w.isRemoved() || w.mood() == Warmling.SIT) return;
        BlockPos c = state.corePos.above(60);
        Vec3 back = w.position();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, 0, -2), c.offset(2, 0, 2))) level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        w.setPos(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5);
        plant(level, state);
        w.setPos(back.x, back.y, back.z);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, 0, -2), c.offset(2, 1, 2))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
    }

    /** A shadow by the Core; ask again in a while with testDefenceReport. */
    public static String testCoreTalk(MinecraftServer server, WorldState state) {
        testSeconds = Math.max(testSeconds, 90);
        return CoreTalk.test(state);
    }

    public static String testDefence(MinecraftServer server, WorldState state) {
        testSeconds = 120;
        return Defence.test(server.overworld(), state);
    }

    /** A table and a fire with everybody round them, and the meal has just been called. */
    public static boolean testMeal(ServerLevel level, WorldState state, BlockPos table) {
        Village.testStand(level, state, Village.TABLE, table);
        Village.testStand(level, state, Village.FIRE, table.offset(6, 0, -2));
        return testFolk(level, table) && Household.mealNow(level, state);
    }

    /** All of them in a row, with nothing to do. */
    public static boolean testFolk(ServerLevel level, BlockPos at) {
        for (int i = 0; i < KINDS; i++) {
            Warmling w = ModEntities.WARMLING.get().create(level);
            if (w == null) return false;
            w.setKind(i);
            w.moveTo(at.getX() + i - 3.5, at.getY(), at.getZ() - 4.5, 0, 0);
            level.addFreshEntity(w);
            ALIVE[i] = w;
        }
        return true;
    }

    /** This guest of the meal has been invited. */
    public static void testHonour(ServerPlayer p) {
        Household.honour(p);
    }

    public static long testChairs() {
        return Household.chairs();
    }

    public static String testMealReport() {
        return Household.stools();
    }

    /** Nobody is left of it, the village neither. */
    public static void testMealEnd(WorldState state) {
        clear();
        for (int i = 0; i < KINDS; i++) if (ALIVE[i] != null) {
            ALIVE[i].discard();
            ALIVE[i] = null;
        }
        state.settlers.remove("village");
    }

    public static String testDefenceReport(WorldState state) {
        return Defence.testReport() + "; " + Friends.test(state);
    }

    public static String testReport(MinecraftServer server, WorldState state) {
        ServerLevel level = server.overworld();
        testPlanting(level, state);
        int out = 0, homes = 0;
        for (int i = 0; i < KINDS; i++) {
            if (ALIVE[i] != null && !ALIVE[i].isRemoved()) out++;
            BlockPos h = home(state, i);
            if (h != null && level.getBlockState(h).is(ModBlocks.WARM_NEST.get())) homes++;
        }
        List<String> missing = new ArrayList<>();
        for (String k : List.of("hello", "back", "gift", "echo", "wisp", "concern", "still", "scared", "night", "after", "home", "homeless", "moved", "ignited", "igniting",
                "hit", "sulk", "forgiven", "0.listen", "0.tied", "0.pass", "0.alone", "0.online", "0.away", "4.tag", "4.caught", "4.won", "v.give", "v.enough", "v.moved", "v.here", "m.give", "m.cook", "m.ready", "m.feast", "m.after", "m.stool", "m.seated", "m.tend", "m.field", "g.knock", "g.whisper", "g.later", "g.no", "g.in", "g.thanks", "g.seat", "g.ours", "g.chest", "g.furnace", "g.bench", "g.bed", "g.flower", "g.books", "g.thing", "t.grab", "t.away", "t.caught", "t.sorry", "t.never", "t.forgiven", "p.pet", "h.go", "h.got", "h.lost", "d.arm", "d.bite", "d.dizzy", "d.won", "d.panic", "f.wish", "f.thanks", "f.never", "f.dont", "f.wait", "f.tug", "f.run", "f.lifted", "6.rain", "7.sky", "7.star", "chat.0")) {
            if (!Lines.INSTANCE.has("folk." + k)) missing.add(k);
        }
        missing.addAll(Capers.missing());
        for (int i = 0; i < Village.plans(); i++) for (String k : List.of("plan", "want", "done")) if (!Lines.INSTANCE.has("folk.v" + i + "." + k)) missing.add("v" + i + "." + k);
        for (int i = 0; i < KINDS; i++) for (String k : List.of("wake", "idle", "hint", "got")) if (!Lines.INSTANCE.has("folk." + i + "." + k)) missing.add(i + "." + k);
        return "Life: " + out + " out, " + homes + " homes, " + state.settlers.getLongArray("flowers").length + " flowers, " + BIRDS_ALIVE.size() + " birds, circle "
                + (circle != null) + ", missing lines " + missing + "; " + Village.report(state);
    }

    private Settlers() {}
}
