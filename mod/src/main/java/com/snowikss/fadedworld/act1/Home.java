package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The land of the Darkness in the game: nine parts, each burnt by a beacon until somebody puts it out by hand. Then the part blooms from the beacon
 * outwards, and when a whole ring of parts is ours the wall of the light goes back. The land itself is {@link HomeLand}, its blocks {@link HomeBuild}.
 */
final class Home {
    /** Raise it after any change of the land: the world is set anew. */
    private static final int PLAN = 5;
    private static final int CLICKS = 4, FORGET = 20 * 8, RIPE = 20 * 60 * 5, FLAGS = 2 | 16;
    /** Seconds in the beam until nothing is left of a shadow; seconds to get well behind a cover or on our own land. */
    private static final double BURN = 1.25, REST = 3;

    private static HomeLand land;
    private static final Map<UUID, Double> HEAT = new HashMap<>();
    private static final Map<Integer, int[]> PUT_OUT = new HashMap<>();
    /** When a gift is there again; absent = it is there now. */
    private static final Map<Spot, Long> EMPTY = new HashMap<>();
    /** Columns that still have to change, and the part they belong to. */
    private static final ArrayDeque<int[]> QUEUE = new ArrayDeque<>();
    private static int turning;
    private static boolean held;

    static HomeLand land() {
        if (land == null) land = new HomeLand();
        return land;
    }

    static void clear() {
        HEAT.clear();
        PUT_OUT.clear();
        EMPTY.clear();
        QUEUE.clear();
        turning = 0;
        held = false;
    }

    // ------------------------------------------------------------------ what is ours

    static boolean ours(Act1State s, int part) {
        return part == 0 || (s.parts >> part - 1 & 1) != 0;
    }

    static int taken(Act1State s) {
        return Integer.bitCount(s.parts);
    }

    /** Which ring of parts is fought for now: 0, 1, 2. */
    static int ringOf(Act1State s) {
        return (s.parts & 7) != 7 ? 0 : (s.parts & 63) != 63 ? 1 : 2;
    }

    static int wall(Act1State s) {
        return HomeLand.WALL[ringOf(s)];
    }

    static boolean lit(Act1State s, int beacon) {
        return !ours(s, beacon + 1);
    }

    // ------------------------------------------------------------------ the place

    static void ready(ServerLevel level, Act1State s) {
        land();
        // the light does not come nearer again when a single part was lost
        s.ring = Math.max(s.ring <= HomeLand.WALL[2] ? s.ring : 0, wall(s));
        boolean fresh = s.homeBuilt != PLAN;
        if (fresh) {
            HomeBuild.all(level, land, s.parts, s.ring);
            s.homeBuilt = PLAN;
            s.painted = s.parts;
            s.setDirty();
        } else for (int i = 0; i < HomeLand.PARTS; i++) if ((s.parts >> i & 1) != 0 && (s.painted >> i & 1) == 0) bloom(i);
        for (int i = 0; i < HomeLand.PARTS; i++) beacon(level, i, lit(s, i));
        for (var g : land.gifts.entrySet()) gift(level, g.getKey(), ours(s, g.getValue()));
    }

    /** All of the land is awake while somebody is at home. */
    static void hold(ServerLevel level, boolean on) {
        if (held == on) return;
        held = on;
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) level.setChunkForced(x, z, on);
    }

    private static BlockPos at(Spot s) {
        return new BlockPos(s.x(), 64 + s.y(), s.z());
    }

    /** The body of a beacon, from the mound to its lamp. Where the lamp is the client reads from the block, see client/act1/Beams. */
    private static void beacon(ServerLevel level, int i, boolean lit) {
        Spot b = land.beacons.get(i);
        Models.place(level, lit ? CandleHouseBlock.BEACON : CandleHouseBlock.BEACON_OUT, lit ? CandleHouseBlock.BEACON_OUT : CandleHouseBlock.BEACON, b, net.minecraft.core.Direction.NORTH);
    }

    private static void gift(ServerLevel level, Spot s, boolean there) {
        BlockState want = there ? Act1.thing(CandleHouseBlock.PIECE) : Blocks.AIR.defaultBlockState();
        if (level.getBlockState(at(s)) != want) level.setBlock(at(s), want, FLAGS);
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level, Act1State s, double dt) {
        long now = level.getGameTime();
        for (int n = 0; n < 55 && !QUEUE.isEmpty(); n++) {
            int[] c = QUEUE.poll();
            if (c[2] < 0) {
                done(level, s, -c[2] - 1);
                break;
            }
            HomeBuild.column(level, land, c[0], c[1], s.parts, s.ring, false);
            if (n % 9 == 0) {
                double y = 64 + land.height(c[0], c[1]);
                level.sendParticles(ModParticles.DARK_WISP.get(), c[0] + 0.5, y + 0.4, c[1] + 0.5, 3, 0.5, 0.4, 0.5, 0.02);
                level.sendParticles(ParticleTypes.END_ROD, c[0] + 0.5, y + 0.8, c[1] + 0.5, 1, 0.3, 0.3, 0.3, 0.05);
            }
            if (n == 0 && now % 12 < 4) level.playSound(null, c[0], 64 + land.height(c[0], c[1]), c[1], ModSounds.act1("land"), SoundSource.BLOCKS, 0.7F, 0.8F + level.random.nextFloat() * 0.4F);
        }
        for (var g : land.gifts.entrySet()) {
            if (!ours(s, g.getValue())) continue;
            Long again = EMPTY.get(g.getKey());
            if (again != null && again <= now) {
                EMPTY.remove(g.getKey());
                gift(level, g.getKey(), true);
            }
            if (!EMPTY.containsKey(g.getKey()) && now % 24 < 4) {
                Vec3 v = Act1.feet(g.getKey());
                level.sendParticles(ParticleTypes.WITCH, v.x, v.y + 0.5, v.z, 1, 0.2, 0.3, 0.2, 0);
            }
        }
        PUT_OUT.values().removeIf(p -> p[1] < now);
    }

    /** The part wakes, from its beacon outwards. */
    private static void bloom(int i) {
        Spot b = land.beacons.get(i);
        List<int[]> all = new ArrayList<>();
        for (int x = -HomeLand.SIDE; x <= HomeLand.SIDE; x++) for (int z = -HomeLand.SIDE; z <= HomeLand.SIDE; z++) if (land.part(x, z) == i + 1) all.add(new int[]{x, z, 0});
        all.sort(Comparator.comparingDouble(c -> Math.hypot(c[0] - b.x(), c[1] - b.z()) + HomeLand.hash(c[0], c[1], 60) * 2));
        QUEUE.addAll(all);
        QUEUE.add(new int[]{0, 0, -i - 1});
        turning++;
    }

    private static void done(ServerLevel level, Act1State s, int i) {
        if (ours(s, i + 1)) s.painted |= 1 << i;
        else s.painted &= ~(1 << i);
        s.setDirty();
        turning--;
        beacon(level, i, lit(s, i));
        for (var g : land.gifts.entrySet()) if (g.getValue() == i + 1) gift(level, g.getKey(), !lit(s, i));
        for (Spot b : land.bits.keySet()) if (land.bits.get(b) == HomeLand.Bit.RAIL && land.part(b.x(), b.z()) == i + 1) {
            BlockPos p = at(b);
            level.setBlock(p, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 2);
        }
        if (wall(s) > s.ring) retreat(level, s);
    }

    /** The light gives way: the new wall first, then the old one is gone. */
    private static void retreat(ServerLevel level, Act1State s) {
        int old = s.ring;
        s.ring = wall(s);
        s.setDirty();
        for (int r : new int[]{s.ring, old}) for (int x = -r - 1; x <= r + 1; x++) for (int z = -r - 1; z <= r + 1; z++) {
            if (Math.round(Math.hypot(x, z)) == r) HomeBuild.column(level, land, x, z, s.parts, s.ring, false);
        }
        for (ServerPlayer p : level.players()) {
            level.playSound(null, p.blockPosition(), ModSounds.act1("tear"), SoundSource.BLOCKS, 1, 0.7F);
            Act1.say(p, "Свет отступил. Дальше ещё три места, и маяки там злее.", ChatFormatting.LIGHT_PURPLE);
        }
    }

    // ------------------------------------------------------------------ the beams

    /** What the beams have done to this player, 0 to 1. */
    static double heat(UUID id) {
        return HEAT.getOrDefault(id, 0.0);
    }

    /** A blow of a creature of the Light burns like a beam. */
    static void scorch(ServerPlayer p, double much) {
        HEAT.merge(p.getUUID(), much, (a, b) -> Math.min(1, a + b));
    }

    static void cool(ServerPlayer p, double much) {
        HEAT.computeIfPresent(p.getUUID(), (k, v) -> Math.max(0, v - much));
    }

    static void forget(UUID id) {
        HEAT.remove(id);
    }

    /** @return 0 dark, 1 on burnt land, 2 in a beam now */
    static int burn(ServerPlayer p, Act1State s, double dt, boolean safe) {
        int x = net.minecraft.util.Mth.floor(p.getX()), z = net.minecraft.util.Mth.floor(p.getZ());
        boolean own = ours(s, land.part(x, z)), covered = true, hit = false;
        for (int i = 0; i < HomeLand.PARTS; i++) {
            if (!lit(s, i)) continue;
            Spot b = land.beacons.get(i);
            double dx = p.getX() - b.x() - 0.5, dz = p.getZ() - b.z() - 0.5, d = Math.hypot(dx, dz);
            if (d > HomeLand.BEAM + 1) continue;
            // right under the lamp it shines over one's head
            boolean dark = d < 3.2 || land.hidden(b, x, z);
            covered &= dark;
            hit |= !dark && HomeLand.beam(i, p.level().getGameTime() / 20.0, Math.atan2(dz, dx), d) > 0.35;
        }
        double heat = heat(p.getUUID());
        if (hit && !safe) heat += dt / BURN;
        else if (own || covered) heat -= dt / REST * Folk.rest(s);
        else heat -= dt / 60;
        HEAT.put(p.getUUID(), Math.max(0, Math.min(1, heat)));
        if (hit && p.tickCount % 8 < 4) {
            p.serverLevel().sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1, p.getZ(), 8, 0.25, 0.5, 0.25, 0.02);
            p.playNotifySound(net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25F, 1.6F);
        }
        return hit ? 2 : own ? 0 : 1;
    }

    // ------------------------------------------------------------------ the hands

    private static int beaconAt(Act1State s, BlockPos p) {
        for (int i = 0; i < HomeLand.PARTS; i++) {
            Spot b = land.beacons.get(i);
            if (lit(s, i) && Math.abs(p.getX() - b.x()) <= 1 && Math.abs(p.getZ() - b.z()) <= 1 && p.getY() >= 63 + b.y() && p.getY() <= 64 + b.y() + HomeLand.LAMP) return i;
        }
        return -1;
    }

    private static Spot giftAt(BlockPos p) {
        for (Spot g : land.gifts.keySet()) if (at(g).equals(p)) return g;
        return null;
    }

    static String hint(ServerPlayer p, Act1State s, BlockPos pos) {
        int i = beaconAt(s, pos);
        if (i >= 0 && Foes.guarded(i)) return "Стража не подпускает";
        if (i >= 0) return "ПКМ: гасить маяк " + PUT_OUT.getOrDefault(i, new int[2])[0] + "/" + CLICKS;
        Spot g = giftAt(pos);
        if (g == null || EMPTY.containsKey(g) || !ours(s, land.gifts.get(g))) return "";
        return Act1.carried(p) >= Act1.pockets(p.server) ? "Карманы полны" : "ПКМ: взять осколок ночи";
    }

    /** True if the click was for this. */
    static boolean use(ServerPlayer p, BlockPos pos) {
        Act1State s = Act1State.get(p.server);
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        int i = beaconAt(s, pos);
        if (i >= 0) {
            if (Foes.guarded(i)) {
                Act1.say(p, "Не дают. Сначала стража.", ChatFormatting.GRAY);
                return true;
            }
            int[] n = PUT_OUT.computeIfAbsent(i, k -> new int[2]);
            n[0]++;
            n[1] = (int) now + FORGET;
            Vec3 c = Vec3.atCenterOf(at(land.beacons.get(i)).above(HomeLand.LAMP));
            level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y, c.z, 20, 0.5, 0.6, 0.5, 0.03);
            level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.06);
            level.playSound(null, pos, ModSounds.act1("lamp_out"), SoundSource.BLOCKS, 1, 1.4F - n[0] * 0.18F);
            if (n[0] >= CLICKS) take(level, s, i);
            return true;
        }
        Spot g = giftAt(pos);
        if (g == null || EMPTY.containsKey(g) || !ours(s, land.gifts.get(g))) return false;
        if (!Act1.pocket(p)) return true;
        EMPTY.put(g, now + (s.tending ? RIPE / 2 : RIPE));
        gift(level, g, false);
        Vec3 v = Act1.feet(g);
        level.sendParticles(ParticleTypes.WITCH, v.x, v.y + 0.4, v.z, 14, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, pos, ModSounds.act1("take"), SoundSource.BLOCKS, 0.9F, 1.15F);
        return true;
    }

    /** The beacon is out for good. */
    static void take(ServerLevel level, Act1State s, int i) {
        if (!lit(s, i)) return;
        PUT_OUT.remove(i);
        s.parts |= 1 << i;
        s.setDirty();
        beacon(level, i, false);
        bloom(i);
        Vec3 c = Vec3.atCenterOf(at(land.beacons.get(i)).above(HomeLand.LAMP));
        level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 50, 0.6, 1, 0.6, 0.05);
        level.playSound(null, at(land.beacons.get(i)), ModSounds.act1("tear"), SoundSource.BLOCKS, 1, 0.9F);
        for (ServerPlayer p : level.players()) Act1.say(p, "«" + HomeLand.PART.get(i).name() + "» снова наше. Смотри, как просыпается.", ChatFormatting.LIGHT_PURPLE);
    }

    /** The Light has lit this beacon again, and all round it burns once more. */
    static void lose(ServerLevel level, Act1State s, int i) {
        if (lit(s, i)) return;
        s.parts &= ~(1 << i);
        s.setDirty();
        beacon(level, i, true);
        bloom(i);
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(ModSounds.act1("raid_lost"), SoundSource.PLAYERS, 0.9F, 1);
            Act1.say(p, "«" + HomeLand.PART.get(i).name() + "» снова горит. Ничего, погасим ещё раз.", ChatFormatting.GRAY);
        }
    }

    // ------------------------------------------------------------------ for the others

    /** The nearest gift that can be taken now, or null. */
    static Spot nextGift(ServerPlayer p, Act1State s) {
        return land.gifts.entrySet().stream().filter(g -> ours(s, g.getValue()) && !EMPTY.containsKey(g.getKey())).map(Map.Entry::getKey)
                .min(Comparator.comparingDouble(g -> p.distanceToSqr(Act1.feet(g)))).orElse(null);
    }

    static boolean ripe(Spot g) {
        return land.gifts.containsKey(g) && !EMPTY.containsKey(g);
    }

    /** A gift for one of the shades to fetch: far from the players' own way, so that the nearest stay for them. */
    static Spot anyGift(Act1State s, net.minecraft.world.entity.Entity who) {
        return land.gifts.entrySet().stream().filter(g -> ours(s, g.getValue()) && !EMPTY.containsKey(g.getKey())).map(Map.Entry::getKey)
                .min(Comparator.comparingDouble(g -> who.distanceToSqr(Act1.feet(g)) + HomeLand.hash(g.x() + who.getId(), g.z(), 77) * 400)).orElse(null);
    }

    static boolean pluck(ServerLevel level, Act1State s, Spot g) {
        if (!ripe(g) || !ours(s, land.gifts.get(g))) return false;
        EMPTY.put(g, level.getGameTime() + (s.tending ? RIPE / 2 : RIPE));
        gift(level, g, false);
        level.playSound(null, at(g), ModSounds.act1("take"), SoundSource.NEUTRAL, 0.5F, 1.4F);
        return true;
    }

    /** One that was taken grows again at once, the nearest to whoever waters. */
    static void ripen(ServerLevel level, net.minecraft.world.entity.Entity who) {
        EMPTY.keySet().stream().min(Comparator.comparingDouble(g -> who.distanceToSqr(Act1.feet(g)))).ifPresent(g -> EMPTY.put(g, level.getGameTime()));
    }

    /** The beacon to go to next, or -1. */
    static int nextBeacon(Act1State s) {
        int ring = ringOf(s);
        for (int i = ring * 3; i < ring * 3 + 3; i++) if (lit(s, i)) return i;
        return -1;
    }

    /** Some free place on our land, for those who wander. */
    static Spot somewhere(Act1State s, net.minecraft.util.RandomSource r) {
        for (int t = 0; t < 60; t++) {
            int x = r.nextInt(120) - 60, z = r.nextInt(120) - 60;
            if (Math.hypot(x, z) < 15 || Math.hypot(x, z) > s.ring - 5 || !ours(s, land.part(x, z)) || land.height(x, z) < HomeLand.WATER || !land.free(x, z)) continue;
            return land.on(x, z);
        }
        return new Spot(-9, HomeLand.FLAT, -17);
    }

    static boolean blooming() {
        return turning > 0;
    }

    private Home() {}
}
