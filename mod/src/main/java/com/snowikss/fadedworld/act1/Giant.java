package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.client.model.LightGiant;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The fight with the Light itself, on a crust of light that floats over the dark, far from the home land but in the same world.
 * A cut does nothing to it; it has to be made to lay its heart bare, in each of its three phases in another way.
 */
final class Giant {
    /** The middle of the floor: where the feet are. */
    static final int CX = 600, CY = 110, CZ = 0;
    private static final int R = 23, TILE = 5, FLAGS = 2 | 16, STEP = 4;
    private static final Vec3 C = new Vec3(CX + 0.5, CY, CZ + 0.5);
    private static final int[][] SPRINGS = {{15, 9}, {-15, 9}, {15, -9}, {-15, -9}};
    private static final double SKY = 5;
    /** What it can lose each time the heart is bare; three times a phase. */
    private static final double BARE = 24;

    private enum Mode { RISE, FIGHT, OPEN, CHANGE, END }

    private static LightGiantEntity me;
    private static Mode mode;
    private static int phase, clock, blow = -1, rest, stuck, empty, hot, lostR, lostL, turn;
    private static int move, length;
    private static boolean landed, asked;
    /** How it ends up there (see Act1State.ending), and since when; -1 = they go home and come back later. */
    private static int ended, since;
    private static Vec3 aim;
    private static double health, limit;
    private static ServerPlayer prey;
    /** Tiles of the floor: 1 = cracked, 2 = gone; and when they are whole again. */
    private static final int[] TILES = new int[100];
    private static final long[] HEALS = new long[100];
    private static final Set<UUID> INSIDE = new HashSet<>(), WATER = new HashSet<>();
    private static final Map<UUID, Integer> WAIT = new HashMap<>();
    private static final Map<UUID, Long> SWUNG = new HashMap<>();
    private static final List<LightBlade> BLADES = new ArrayList<>();

    static void clear() {
        me = null;
        mode = null;
        phase = clock = rest = stuck = empty = hot = lostR = lostL = turn = ended = since = 0;
        asked = false;
        blow = -1;
        prey = null;
        INSIDE.clear();
        WATER.clear();
        WAIT.clear();
        SWUNG.clear();
        BLADES.clear();
    }

    /** This player is up there. */
    static boolean fights(Entity p) {
        return Math.abs(p.getX() - C.x) < 90 && Math.abs(p.getZ() - C.z) < 90;
    }

    static boolean open(Act1State s) {
        return s.stage >= 2 && Home.taken(s) == HomeLand.PARTS && (s.giant < 3 || s.ending == 0) && !Home.blooming();
    }

    /** The crack in the light one goes through, on her glade. */
    static Spot crack() {
        return Home.land().on(7, -20);
    }

    // ------------------------------------------------------------------ the place

    private static int tile(double x, double z) {
        int a = Mth.floor((x - CX + 25) / TILE), b = Mth.floor((z - CZ + 25) / TILE);
        return a < 0 || b < 0 || a > 9 || b > 9 ? -1 : a * 10 + b;
    }

    private static BlockState skin(int x, int z, int state) {
        int a = Math.floorMod(x + 25, TILE), b = Math.floorMod(z + 25, TILE), n = Math.floorMod(x * 734287 + z * 912931 + x * z * 31, 11);
        if (state == 2) return Blocks.AIR.defaultBlockState();
        boolean edge = a == 0 || b == 0;
        if (state == 1) return (n < 4 ? Blocks.CRYING_OBSIDIAN : n < 7 ? Blocks.BLACKSTONE : Blocks.SANDSTONE).defaultBlockState();
        // a sun laid out in stone: a disc, two rings, sixteen rays between them
        double d = Math.hypot(x, z), turn = Math.atan2(z, x) / (Math.PI / 8), off = Math.abs(turn - Math.round(turn)) * Math.PI / 8 * d;
        boolean longRay = Math.floorMod(Math.round(turn), 2) == 0;
        if (d < 4.5) return (d < 2 ? Blocks.OCHRE_FROGLIGHT : d < 3.4 ? Blocks.HONEYCOMB_BLOCK : Blocks.CHISELED_SANDSTONE).defaultBlockState();
        if (Math.abs(d - 9) < 0.6 || Math.abs(d - 19) < 0.6) return Blocks.HONEYCOMB_BLOCK.defaultBlockState();
        if (d < (longRay ? 18 : 13) && off < (longRay ? 1.3 - d * 0.045 : 0.6)) return (off < 0.5 && longRay && n < 5 ? Blocks.OCHRE_FROGLIGHT : Blocks.YELLOW_TERRACOTTA).defaultBlockState();
        if (d > 21) return (n < 5 ? Blocks.BROWN_TERRACOTTA : Blocks.CUT_SANDSTONE).defaultBlockState();
        return (edge && n < 6 ? Blocks.CUT_SANDSTONE : n == 7 ? Blocks.SANDSTONE : n == 8 && d > 10 ? Blocks.WHITE_TERRACOTTA : Blocks.SMOOTH_SANDSTONE).defaultBlockState();
    }

    private static boolean spring(int x, int z) {
        for (int[] s : SPRINGS) if (Math.abs(x - s[0]) <= 1 && Math.abs(z - s[1]) <= 1) return true;
        return false;
    }

    private static void floor(ServerLevel level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -R - 1; x <= R + 1; x++) for (int z = -R - 1; z <= R + 1; z++) {
            double d = Math.hypot(x, z), rag = d + HomeLand.hash(x, z, 90) * 1.6;
            if (rag > R + 0.8) continue;
            level.setBlock(p.set(CX + x, CY - 1, CZ + z), spring(x, z) ? (HomeLand.hash(x, z, 91) < 0.5 ? Blocks.CRYING_OBSIDIAN : Blocks.BLACKSTONE).defaultBlockState() : skin(x, z, 0), FLAGS);
            int deep = 2 + (int) ((R - d) * 0.45 + HomeLand.hash(x, z, 92) * 4);
            for (int y = 2; y <= deep; y++) level.setBlock(p.set(CX + x, CY - y, CZ + z), (y == 2 ? Blocks.BLACK_CONCRETE : HomeLand.hash(x, z + y * 31, 93) < 0.12 ? Blocks.OCHRE_FROGLIGHT : y < 4 ? Blocks.SANDSTONE : Blocks.SMOOTH_SANDSTONE).defaultBlockState(), FLAGS);
        }
        // broken pillars: behind them one is out of the ray
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            int px = (int) Math.round(Math.cos(a) * 20), pz = (int) Math.round(Math.sin(a) * 20), high = 6 + (int) (HomeLand.hash(i, 7, 94) * 9);
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) for (int y = 0; y < high - (int) (HomeLand.hash(x + i * 3, z, 95) * 3); y++)
                level.setBlock(p.set(CX + px + x, CY + y, CZ + pz + z), (y % 4 == 3 ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE).defaultBlockState(), FLAGS);
            // a foot, and what has fallen off
            for (int x = -1; x <= 2; x++) for (int z = -1; z <= 2; z++) if ((x < 0 || x > 1 || z < 0 || z > 1) && HomeLand.hash(x + i * 5, z, 96) < 0.6)
                level.setBlock(p.set(CX + px + x, CY, CZ + pz + z), (HomeLand.hash(x, z + i, 97) < 0.5 ? Blocks.SMOOTH_SANDSTONE_SLAB : Blocks.SANDSTONE_WALL).defaultBlockState(), FLAGS);
        }
        // what has broken off floats round it, and broken rings of the same stone stand in the dark behind
        for (int i = 0; i < 26; i++) {
            double a = i * 2.39996, d = R + 7 + HomeLand.hash(i, 1, 98) * 16;
            int px = (int) Math.round(Math.cos(a) * d), pz = (int) Math.round(Math.sin(a) * d), py = (int) (HomeLand.hash(i, 2, 98) * 26) - 10, big = 1 + (int) (HomeLand.hash(i, 3, 98) * 3);
            for (int x = -big; x <= big; x++) for (int z = -big; z <= big; z++) for (int y = -big * 2; y <= 0; y++)
                if (Math.hypot(x, z) + -y * 0.5 + HomeLand.hash(x + i, z + y * 7, 99) * 0.8 < big + 0.3)
                    level.setBlock(p.set(CX + px + x, CY + py + y, CZ + pz + z), (y == 0 ? Blocks.SMOOTH_SANDSTONE : HomeLand.hash(x, z + y, 93) < 0.15 ? Blocks.OCHRE_FROGLIGHT : Blocks.SANDSTONE).defaultBlockState(), FLAGS);
        }
        for (int ring = 0; ring < 2; ring++) for (int i = 0; i < 360; i++) {
            double a = Math.toRadians(i), r = 21 + ring * 9;
            if (HomeLand.hash(i / 14, ring, 101) < 0.3) continue;
            int across = (int) Math.round(Math.cos(a) * r), up = (int) Math.round(Math.sin(a) * r);
            for (int k = 0; k < 2; k++) for (int w = 0; w < 2; w++) {
                int x = ring == 0 ? across : 36 + w, z = ring == 0 ? -36 - w : across;
                level.setBlock(p.set(CX + x, CY + 6 + up + k, CZ + z), (i % 30 < 3 ? Blocks.OCHRE_FROGLIGHT : i % 7 == 0 ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE).defaultBlockState(), FLAGS);
            }
        }
    }

    private static void tile(ServerLevel level, int i, int state) {
        TILES[i] = state;
        HEALS[i] = level.getGameTime() + 20 * 60;
        for (int a = 0; a < TILE; a++) for (int b = 0; b < TILE; b++) {
            int x = i / 10 * TILE - 25 + a, z = i % 10 * TILE - 25 + b;
            if (Math.hypot(x, z) + HomeLand.hash(x, z, 90) * 1.6 > R + 0.8 || spring(x, z)) continue;
            level.setBlock(new BlockPos(CX + x, CY - 1, CZ + z), skin(x, z, state), FLAGS);
        }
    }

    // ------------------------------------------------------------------ coming and going

    private static void hold(ServerLevel level, boolean on) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced((CX >> 4) + x, (CZ >> 4) + z, on);
    }

    /** For the films too: up there at once. */
    static void enter(ServerLevel level, Act1State s, Collection<ServerPlayer> who) {
        if (me == null) {
            clear();
            hold(level, true);
            floor(level);
            for (int i = 0; i < 100; i++) TILES[i] = 0;
            phase = s.giant;
            me = ModEntities.LIGHT_GIANT.get().create(level);
            me.moveTo(C.x, CY + (phase == 2 ? SKY : 0), C.z - 5, 0, 0);
            me.phase(Math.min(2, phase));
            me.broken(phase > 0 ? 1 : 0);
            level.addFreshEntity(me);
            mode = phase == 3 ? Mode.END : Mode.RISE;
            health = limit = 0;
        }
        for (ServerPlayer p : who) {
            INSIDE.add(p.getUUID());
            p.fallDistance = 0;
            p.teleportTo(level, C.x + level.random.nextInt(5) - 2, CY, C.z + 16, 180, -12);
            p.setDeltaMovement(Vec3.ZERO);
            p.playNotifySound(ModSounds.act1("gate_open"), SoundSource.PLAYERS, 1, 0.6F);
        }
        empty = 0;
    }

    private static void leave(ServerLevel level) {
        for (LightBlade b : BLADES) b.discard();
        if (me != null) me.discard();
        for (int i = 0; i < 100; i++) if (TILES[i] != 0) tile(level, i, 0);
        hold(level, false);
        clear();
    }

    private static List<ServerPlayer> there(Collection<ServerPlayer> active) {
        return active.stream().filter(Giant::fights).toList();
    }

    static void tick(ServerLevel level, Act1State s, Collection<ServerPlayer> active) {
        if (open(s) || me != null) crack(level, s, active);
        if (me == null) return;
        List<ServerPlayer> here = there(active);
        for (ServerPlayer p : here) if (p.getY() < CY - 9) {
            Home.scorch(p, 0.3);
            p.fallDistance = 0;
            p.teleportTo(level, C.x, CY, C.z + 14, 180, 0);
            p.setDeltaMovement(Vec3.ZERO);
        }
        if (here.isEmpty()) {
            if ((empty += STEP) > 60) {
                for (ServerPlayer p : active) Act1.say(p, s.ending == 1 ? "Он спит. Трещина затянулась." : s.ending == 2 ? "Здесь больше никого нет." : mode == Mode.END ? "Он сидит там и ждёт." : "Он остался там. Трещина ждёт, когда будешь готов.", ChatFormatting.LIGHT_PURPLE);
                leave(level);
            }
            return;
        }
        empty = 0;
        think(level, s, here);
    }

    private static void crack(ServerLevel level, Act1State s, Collection<ServerPlayer> active) {
        if (mode == Mode.END) return;
        Vec3 c = Act1.feet(crack());
        long now = level.getGameTime();
        for (int i = 0; i < 5; i++) {
            double h = i * 0.8 + level.random.nextDouble();
            level.sendParticles(ParticleTypes.END_ROD, c.x + Math.sin(h * 2.1) * 0.25, c.y + h, c.z, 1, 0.03, 0.1, 0.03, 0.002);
        }
        level.sendParticles(ModParticles.DARK_WISP.get(), c.x, c.y + 1, c.z, 4, 0.5, 0.9, 0.5, 0.01);
        List<ServerPlayer> home = active.stream().filter(p -> !fights(p)).toList(), by = home.stream().filter(p -> p.position().distanceToSqr(c) < 2.2 * 2.2).toList();
        WAIT.keySet().removeIf(id -> by.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (ServerPlayer p : by) {
            int n = WAIT.merge(p.getUUID(), STEP, Integer::sum);
            if (n == STEP) {
                Act1.say(p, by.size() < home.size() && me == null ? "Он за этой трещиной. Ждём остальных." : "Он за этой трещиной. Стой, и тебя затянет.", ChatFormatting.LIGHT_PURPLE);
                level.playSound(null, p.blockPosition(), ModSounds.act1("gate_touch"), SoundSource.BLOCKS, 1, 0.6F);
            }
        }
        if (by.isEmpty() || me == null && by.size() < home.size() || by.stream().anyMatch(p -> WAIT.get(p.getUUID()) < 60)) return;
        WAIT.clear();
        enter(level, s, by);
    }

    /** Heat goes away slowly up there. @return what the screen shows: 2 = it burns */
    static int burn(ServerPlayer p, double dt) {
        Home.cool(p, dt / 8);
        return 1;
    }

    // ------------------------------------------------------------------ what it does

    private static void think(ServerLevel level, Act1State s, List<ServerPlayer> here) {
        long now = level.getGameTime();
        clock += STEP;
        for (int i = 0; i < 100; i++) if (TILES[i] != 0) {
            if (HEALS[i] <= now) tile(level, i, 0);
            else if (now % 12 < STEP) level.sendParticles(ModParticles.DARK_WISP.get(), CX + i / 10 * TILE - 22.5, CY + 0.1, CZ + i % 10 * TILE - 22.5, TILES[i] * 3, 1.3, 0.1, 1.3, 0.02);
        }
        BLADES.removeIf(Entity::isRemoved);
        for (LightBlade b : BLADES) if (b.stands()) {
            Vec3 u = new Vec3(b.getX() - me.getX(), 0, b.getZ() - me.getZ()).normalize();
            for (int i = 0; i < 3; i++) {
                double d = level.random.nextDouble() * LONG, w = (level.random.nextDouble() - 0.5) * 1.6;
                level.sendParticles(ParticleTypes.SQUID_INK, b.getX() + u.x * d - u.z * w, CY + 0.08, b.getZ() + u.z * d + u.x * w, 1, 0, 0, 0, 0);
            }
        } else if (b.tickCount >= LightBlade.LANDS - 1 && b.tickCount < LightBlade.LANDS + STEP - 1) strike(level, here, b.position(), 2.3, 0.34, 0.7, false);
        switch (mode) {
            case RISE -> {
                if (clock % 12 < STEP) {
                    level.sendParticles(ParticleTypes.END_ROD, me.getX(), CY + 0.5, me.getZ(), 30, 2.5, 0.3, 2.5, 0.12);
                    level.playSound(null, me.blockPosition(), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 2, 0.5F);
                }
                if (clock >= LightGiantEntity.RISE + 10) fight();
            }
            case CHANGE -> {
                if (clock % 20 < STEP) level.playSound(null, me.blockPosition(), phase == 1 ? SoundEvents.ANVIL_LAND : SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.6F, 0.5F);
                if (phase == 2) me.goal = new Vec3(C.x, CY + SKY * Math.min(1, clock / 150.0), C.z);
                if (clock >= LightGiantEntity.CHANGE) fight();
            }
            case OPEN -> {
                bare(level);
                if (phase == 1 && hot >= 3 && limit < 0) {
                    // the hammer sticks, white hot: only the water of the night helps
                    Vec3 h = aim;
                    level.sendParticles(ParticleTypes.LAVA, h.x, h.y + 0.5, h.z, 3, 0.6, 0.3, 0.6, 0);
                    for (ServerPlayer p : here) if (WATER.contains(p.getUUID()) && p.position().distanceToSqr(h) < 5 * 5) {
                        WATER.remove(p.getUUID());
                        level.sendParticles(ParticleTypes.CLOUD, h.x, h.y + 1, h.z, 90, 1.6, 1.2, 1.6, 0.06);
                        level.playSound(null, BlockPos.containing(h), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 2, 0.7F);
                        level.playSound(null, BlockPos.containing(h), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2, 0.5F);
                        bareFor(here, 130);
                        break;
                    }
                }
                if ((stuck -= STEP) <= 0 || limit == 0) close(level, s, here);
            }
            case FIGHT -> fight(level, here);
            case END -> {
                last(level, s, here);
            }
        }
        if (phase == 1) springs(level, here);
    }

    /** It has no strength left: it sinks down until its face is near, and it can be talked to. */
    private static void last(ServerLevel level, Act1State s, List<ServerPlayer> here) {
        me.goal = new Vec3(C.x, CY - 7, C.z - 3);
        me.speed = 0.09;
        ServerPlayer near = here.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(me))).orElse(here.get(0));
        me.eyes = near.position();
        if (ended == 0) {
            if (clock % 12 < STEP) level.sendParticles(ParticleTypes.END_ROD, me.getX(), CY + 2, me.getZ(), 6, 2, 2, 2, 0.01);
            if (clock >= 130 && !asked) {
                asked = true;
                Talk.click(near, me);
            }
            return;
        }
        since += STEP;
        if (ended < 0) {
            if (since >= 20) for (ServerPlayer p : new ArrayList<>(here)) Act1.home(p);
            if (since >= 20) ended = -2;
            return;
        }
        if (since == STEP) for (ServerPlayer p : here) com.snowikss.fadedworld.game.Voices.sayTo(p, "darkness", ended == 1 ? "Спи. Я разбужу." : "Зачем… Он же просто боялся.", 90);
        if (since == 60) me.down(true);
        if (ended == 1) {
            level.sendParticles(ParticleTypes.END_ROD, me.getX(), CY + 1, me.getZ(), 10, 3, 1, 3, 0.03);
            if (since % 40 < STEP) level.playSound(null, me.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2, 0.6F);
        } else {
            // its light runs into whoever took it
            Vec3 from = new Vec3(me.getX(), CY + 3, me.getZ());
            for (ServerPlayer p : here) for (int i = 0; i < 14; i++) {
                Vec3 at = from.lerp(p.getEyePosition(), level.random.nextDouble());
                level.sendParticles(i % 3 == 0 ? ModParticles.DARK_WISP.get() : ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.3, 0.3, 0.3, 0.01);
            }
            if (since % 24 < STEP) level.playSound(null, me.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2, 0.5F);
        }
        if (since == 160) {
            List<ServerPlayer> all = new ArrayList<>(here);
            for (ServerPlayer p : all) Act1.home(p);
            int how = ended;
            com.snowikss.fadedworld.game.Scheduler.later(70, () -> Act1Story.ending(all, how));
        }
    }

    /** It sits there and can be spoken to. */
    static boolean listens() {
        return me != null && mode == Mode.END && ended == 0;
    }

    /** The choice has been made: 1 = it may sleep, 2 = its light is taken. */
    static void end(int how) {
        Act1State s = Act1State.get(net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer());
        ended = s.ending = how;
        since = 0;
        s.setDirty();
    }

    /** Home for now; the crack stays open. */
    static void part() {
        ended = -1;
        since = 0;
    }

    private static void fight() {
        mode = Mode.FIGHT;
        clock = 0;
        rest = 20;
        blow = -1;
        me.strike(0, 0);
        me.held(false);
    }

    private static void fight(ServerLevel level, List<ServerPlayer> here) {
        long now = level.getGameTime();
        if (blow >= 0) {
            blow += STEP;
            during(level, here);
            if (blow >= length) {
                blow = -1;
                me.strike(0, 0);
                rest = phase == 2 ? 26 : 22 - phase * 4;
            }
            return;
        }
        prey = null;
        double near = 1e9;
        for (ServerPlayer p : here) {
            double d = flat(p.position(), me.position());
            if (d < near && !Raids.hidden(p.getUUID(), now)) {
                near = d;
                prey = p;
            }
        }
        rest -= STEP;
        if (prey == null) {
            me.goal = null;
            return;
        }
        me.eyes = prey.position();
        if (phase == 2) {
            double a = now * 0.012;
            me.goal = new Vec3(C.x + Math.cos(a) * 6, CY + SKY + Math.sin(now * 0.05) * 0.6, C.z + Math.sin(a) * 6);
            me.speed = 0.14;
            if (rest <= 0) begin(level, ++turn % 3 == 0 ? LightGiant.RAY : LightGiant.LANCES, turn % 3 == 0 ? 130 : 64);
            return;
        }
        Vec3 to = prey.position();
        if (near > 6) {
            Vec3 d = new Vec3(to.x - me.getX(), 0, to.z - me.getZ()).normalize();
            Vec3 want = new Vec3(to.x - d.x * 5.5, CY, to.z - d.z * 5.5);
            double off = flat(want, C);
            me.goal = off > 15 ? new Vec3(C.x + (want.x - C.x) * 15 / off, CY, C.z + (want.z - C.z) * 15 / off) : want;
            me.speed = 0.13 + 0.05 * (phase == 0 ? 1 - health : 0.5);
        } else me.goal = null;
        if (rest <= 0 && near < 11) {
            boolean wide = near < 7 && level.random.nextInt(5) < 2;
            if (phase == 0) begin(level, wide ? LightGiant.SWEEP : LightGiant.SLAM, wide ? 50 : 58);
            else begin(level, wide ? LightGiant.SWING : LightGiant.SMASH, wide ? 48 : 54);
        }
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static void begin(ServerLevel level, int what, int ticks) {
        move = what;
        length = ticks;
        blow = 0;
        landed = false;
        aim = null;
        if (what != LightGiant.LANCES && what != LightGiant.RAY) me.goal = null;
        me.strike(what, ticks);
        level.playSound(null, me.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.6F, 0.5F + phase * 0.15F);
    }

    private static void during(ServerLevel level, List<ServerPlayer> here) {
        double k = blow / (double) length;
        if (prey != null && (!prey.isAlive() || !fights(prey))) prey = null;
        if (move == LightGiant.LANCES) {
            if (!landed && k > 0.5) {
                landed = true;
                volley(level, here);
            }
            return;
        }
        if (move == LightGiant.RAY) {
            if (prey == null) return;
            if (aim == null) aim = new Vec3(me.getX() + (prey.getX() - me.getX()) * 0.4, CY, me.getZ() + (prey.getZ() - me.getZ()) * 0.4);
            me.eyes = aim;
            if (k > 0.34) {
                Vec3 d = new Vec3(prey.getX() - aim.x, 0, prey.getZ() - aim.z);
                double n = Math.min(d.length(), 0.155 * STEP);
                if (d.length() > 0.01) aim = aim.add(d.normalize().scale(n));
            }
            me.ray(aim);
            if (k > 0.45 && k < 0.86) {
                strike(level, here, aim, 1.7, 0.13, 0.15, false);
                level.sendParticles(ParticleTypes.LAVA, aim.x, aim.y + 0.2, aim.z, 5, 0.6, 0.1, 0.6, 0);
                level.sendParticles(ParticleTypes.EXPLOSION, aim.x, aim.y + 0.3, aim.z, 1, 0.4, 0.1, 0.4, 0);
                if (blow % 12 < STEP) level.playSound(null, BlockPos.containing(aim), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.7F, 1.5F);
                for (LightBlade b : BLADES) if (flat(b.position(), aim) < 1.8) b.end();
            }
            return;
        }
        boolean wide = move == LightGiant.SWEEP || move == LightGiant.SWING;
        if (!landed && k < 0.34 && prey != null) {
            Vec3 d = new Vec3(prey.getX() - me.getX(), 0, prey.getZ() - me.getZ());
            aim = new Vec3(me.getX(), CY, me.getZ()).add(d.normalize().scale(Mth.clamp(d.length(), 4, 8)));
            me.eyes = prey.position();
        }
        if (aim == null) aim = new Vec3(me.getX(), CY, me.getZ()).add(Vec3.directionFromRotation(0, me.getYRot()).scale(6));
        if (!landed && !wide && blow % 8 < STEP) for (int i = 0; i < 14; i++) {
            double a = i * Math.PI / 7;
            level.sendParticles(ParticleTypes.END_ROD, aim.x + Math.cos(a) * 2.6, CY + 0.15, aim.z + Math.sin(a) * 2.6, 1, 0, 0, 0, 0);
        }
        if (landed || k < 0.53) return;
        landed = true;
        if (wide) {
            level.playSound(null, me.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 3, 0.4F);
            double reach = phase == 0 ? 8 : 9.5;
            for (int i = -6; i <= 6; i++) {
                Vec3 d = Vec3.directionFromRotation(0, me.getYRot() + i * 14).scale(reach * 0.8);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, me.getX() + d.x, CY + 1.2, me.getZ() + d.z, 2, 0.5, 0.4, 0.5, 0);
                level.sendParticles(ParticleTypes.FLAME, me.getX() + d.x, CY + 1, me.getZ() + d.z, 4, 0.6, 0.5, 0.6, 0.05);
            }
            for (ServerPlayer p : here) {
                double dx = p.getX() - me.getX(), dz = p.getZ() - me.getZ();
                // low on the ground it goes over one's head, and behind the back there is nothing
                if (Math.hypot(dx, dz) > reach || p.isCrouching() && p.onGround() || FoePlan.facing(me.getYRot(), dx, dz) < 0.05) continue;
                burn(level, p, 0.36, 1.5, dx, dz);
            }
            return;
        }
        level.playSound(null, BlockPos.containing(aim), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.5F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, aim.x, aim.y + 0.5, aim.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            level.sendParticles(ParticleTypes.CLOUD, aim.x + Math.cos(a) * 2, CY + 0.2, aim.z + Math.sin(a) * 2, 0, Math.cos(a), 0.03, Math.sin(a), 0.5);
        }
        strike(level, here, aim, 2.7, 0.45, 1.4, false);
        strike(level, here, aim, 6.5, 0.16, 0.6, true);
        if (phase == 0) {
            int t = tile(aim.x, aim.z);
            if (t < 0) return;
            if (TILES[t] == 0) tile(level, t, 1);
            else if (TILES[t] == 1) {
                // through the cracked floor, and the dark holds on to it
                tile(level, t, 2);
                level.playSound(null, BlockPos.containing(aim), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.5F, 0.5F);
                level.sendParticles(ModParticles.DARK_WISP.get(), aim.x, aim.y, aim.z, 120, 2, 0.5, 2, 0.15);
                hold(here, 130);
                bareFor(here, 130);
            }
        } else if (++hot >= 3) {
            hold(here, 220);
            limit = -1;
            for (ServerPlayer p : here) Act1.say(p, "Молот увяз и раскалился добела.", ChatFormatting.GOLD);
        }
    }

    private static void hold(List<ServerPlayer> here, int ticks) {
        mode = Mode.OPEN;
        clock = 0;
        stuck = ticks;
        me.held(true);
        me.goal = null;
        me.eyes = null;
    }

    private static void bareFor(List<ServerPlayer> here, int ticks) {
        limit = 1.0 / 3;
        stuck = ticks;
        me.playSound(SoundEvents.RAVAGER_STUNNED, 2.5F, 0.5F);
        for (ServerPlayer p : here) p.playNotifySound(ModSounds.act1("notice"), SoundSource.NEUTRAL, 1, 1.5F);
    }

    private static void bare(ServerLevel level) {
        if (limit <= 0) return;
        Vec3 h = heart();
        level.sendParticles(ParticleTypes.END_ROD, h.x, h.y, h.z, 5, 0.4, 0.4, 0.4, 0.06);
        level.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 6, 0.5, 0.5, 0.5, 0.03);
    }

    private static Vec3 heart() {
        Vec3 f = Vec3.directionFromRotation(0, me.getYRot());
        return new Vec3(me.getX() + f.x * 2.4, me.getY() + 5.5, me.getZ() + f.z * 2.4);
    }

    /** It pulls itself together again; or that was the third time. */
    private static void close(ServerLevel level, Act1State s, List<ServerPlayer> here) {
        limit = 0;
        hot = 0;
        me.held(false);
        lostR = lostL = 0;
        me.lost(0, 0);
        level.playSound(null, me.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2, 0.5F);
        if (health < 0.999) {
            fight();
            return;
        }
        health = 0;
        WATER.clear();
        for (LightBlade b : BLADES) b.end();
        s.giant = ++phase;
        s.setDirty();
        clock = 0;
        blow = -1;
        me.strike(0, 0);
        me.goal = new Vec3(C.x, CY, C.z);
        me.speed = 0.1;
        for (ServerPlayer p : here) Home.cool(p, 1);
        if (phase < 3) {
            mode = Mode.CHANGE;
            me.broken(1);
            me.phase(phase);
        } else {
            mode = Mode.END;
            s.sparks += 10;
            for (ServerPlayer p : level.players()) {
                p.playNotifySound(ModSounds.act1("raid_won"), SoundSource.PLAYERS, 1, 0.7F);
                Act1.say(p, "Он опускается на колени. Опусти клинок.", ChatFormatting.GOLD);
            }
        }
    }

    // ------------------------------------------------------------------ what hurts

    private static void strike(ServerLevel level, List<ServerPlayer> here, Vec3 at, double wide, double heat, double push, boolean ground) {
        for (ServerPlayer p : here) {
            double dx = p.getX() - at.x, dz = p.getZ() - at.z;
            if (Math.hypot(dx, dz) > wide || p.getY() > at.y + 3 || ground && !p.onGround()) continue;
            burn(level, p, heat, push, dx, dz);
        }
    }

    private static void burn(ServerLevel level, ServerPlayer p, double heat, double push, double dx, double dz) {
        Home.scorch(p, heat * (Raids.cool(p.getUUID(), level.getGameTime()) ? 0.5 : 1));
        p.knockback(push, -dx, -dz);
        p.hurtMarked = true;
        level.broadcastDamageEvent(p, level.damageSources().mobAttack(me));
        level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 14, 0.3, 0.5, 0.3, 0.05);
    }

    private static void volley(ServerLevel level, List<ServerPlayer> here) {
        int n = 6;
        for (int i = 0; i < n; i++) {
            ServerPlayer p = here.get(i % here.size());
            double a = level.random.nextDouble() * Math.PI * 2, d = i < here.size() ? 0.3 : 2.5 + level.random.nextDouble() * 5;
            double x = p.getX() + Math.cos(a) * d, z = p.getZ() + Math.sin(a) * d, off = Math.hypot(x - C.x, z - C.z);
            if (off > R - 3) {
                x = C.x + (x - C.x) * (R - 3) / off;
                z = C.z + (z - C.z) * (R - 3) / off;
            }
            double fx = x, fz = z;
            com.snowikss.fadedworld.game.Scheduler.later(1 + i * 6, () -> {
                if (me == null || mode != Mode.FIGHT) return;
                LightBlade b = ModEntities.LIGHT_BLADE.get().create(level);
                b.moveTo(fx, CY, fz, 0, 0);
                level.addFreshEntity(b);
                BLADES.add(b);
                level.playSound(null, b.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.HOSTILE, 1.4F, 0.7F);
            });
        }
        // no more than two volleys stand at once
        for (int i = 0; i < BLADES.size() - 6; i++) BLADES.get(i).end();
    }

    // ------------------------------------------------------------------ what hurts it

    private static final double LONG = 8;

    /** The long shadow behind a feather that stands in the ground. */
    private static boolean shade(ServerPlayer p) {
        for (LightBlade b : BLADES) {
            if (!b.stands()) continue;
            Vec3 u = new Vec3(b.getX() - me.getX(), 0, b.getZ() - me.getZ()).normalize();
            double dx = p.getX() - b.getX(), dz = p.getZ() - b.getZ(), along = dx * u.x + dz * u.z, side = Math.abs(dz * u.x - dx * u.z);
            if (along > -0.4 && along < LONG && side < 1.3) return true;
        }
        return false;
    }

    /** Whether the bow can be drawn here. Up there it takes its string from a shadow. */
    static boolean draws(ServerPlayer p) {
        if (me == null || phase != 2 || mode != Mode.FIGHT || !fights(p) || shade(p)) return true;
        Act1.say(p, "Тетива тает: здесь слишком светло.", ChatFormatting.GRAY);
        return false;
    }

    private static boolean wound(ServerPlayer p, double much) {
        if (mode != Mode.OPEN || limit <= 0) {
            ServerLevel level = p.serverLevel();
            level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.8F, 0.6F);
            return false;
        }
        ServerLevel level = p.serverLevel();
        int many = Math.max(1, (int) level.players().stream().filter(Giant::fights).count());
        double part = Math.min(limit, much / (3 * BARE * (1 + 0.6 * (many - 1))));
        limit -= part;
        health = Math.min(1, health + part);
        if (limit < 1e-4) limit = 0;
        if (phase == 0) me.broken((float) health);
        Vec3 h = heart();
        level.sendParticles(ModParticles.DARK_WISP.get(), h.x, h.y, h.z, 30, 0.6, 0.6, 0.6, 0.1);
        level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 0.8F);
        level.playSound(null, me.blockPosition(), SoundEvents.RAVAGER_HURT, SoundSource.HOSTILE, 1.5F, 0.5F);
        return true;
    }

    static void hit(ServerPlayer p, Entity who) {
        if (who != me || me == null || !p.getMainHandItem().is(ModItems.DUSK_BLADE.get())) return;
        long now = p.level().getGameTime();
        if (SWUNG.getOrDefault(p.getUUID(), 0L) > now) return;
        SWUNG.put(p.getUUID(), now + FoePlan.SWING);
        wound(p, FoePlan.BLADE * (1 + 0.25 * Act1State.get(p.server).blade));
    }

    static boolean shot(Entity arrow, Entity by) {
        Float pull = Foes.landed(arrow);
        Vec3 from = arrow.position();
        arrow.discard();
        if (me == null || pull == null || !(by instanceof ServerPlayer p)) return false;
        if (phase != 2 || mode != Mode.FIGHT) return wound(p, FoePlan.BLADE * FoePlan.ARROW * pull);
        if (pull < 0.7F) return false;
        // a feather falls on the side the arrow has come to
        Vec3 f = Vec3.directionFromRotation(0, me.getYRot());
        boolean right = (from.x - me.getX()) * -f.z + (from.z - me.getZ()) * f.x > 0;
        if (right) lostR = Math.min(6, lostR + 2);
        else lostL = Math.min(6, lostL + 2);
        me.lost(lostR, lostL);
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 40, 0.5, 0.8, 0.5, 0.15);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5F, 0.7F);
        if (lostR < 6 && lostL < 6) return true;
        // one wing is bare: down it comes
        List<ServerPlayer> here = there(level.players());
        me.strike(LightGiant.SLAM, 50);
        hold(here, 150);
        me.goal = new Vec3(me.getX(), CY, me.getZ());
        me.speed = 0.5;
        bareFor(here, 150);
        for (LightBlade b : BLADES) b.end();
        level.playSound(null, me.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.5F, 0.5F);
        return true;
    }

    private static void springs(ServerLevel level, List<ServerPlayer> here) {
        for (int[] s : SPRINGS) {
            double x = CX + s[0] + 0.5, z = CZ + s[1] + 0.5;
            level.sendParticles(ParticleTypes.FALLING_OBSIDIAN_TEAR, x, CY + 1.6, z, 2, 0.8, 0.5, 0.8, 0);
            level.sendParticles(ModParticles.DARK_WISP.get(), x, CY + 0.4, z, 2, 0.8, 0.3, 0.8, 0.01);
            for (ServerPlayer p : here) if (Math.hypot(p.getX() - x, p.getZ() - z) < 1.9 && WATER.add(p.getUUID())) {
                level.playSound(null, p.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1, 0.6F);
                Act1.say(p, "Ночная вода в ладонях. Холодная.", ChatFormatting.LIGHT_PURPLE);
            }
        }
        for (ServerPlayer p : here) if (WATER.contains(p.getUUID())) level.sendParticles(ParticleTypes.FALLING_OBSIDIAN_TEAR, p.getX(), p.getY() + 1, p.getZ(), 1, 0.25, 0.2, 0.25, 0);
    }

    // ------------------------------------------------------------------ for the others

    /** The line of the card, null = nobody is up there. */
    static String line(ServerPlayer p) {
        if (me == null || !fights(p) || mode == Mode.END && !listens()) return null;
        if (mode == Mode.END) return "Он больше не дерётся. Поговори с ним";
        return mode == Mode.OPEN && limit > 0 ? "Сердце открыто, бей!" : "Великан Света: " + (phase + 1) + " из 3, держится на " + Math.round((1 - health) * 100) + "%";
    }

    static LightGiantEntity body() {
        return me;
    }

    /** For the films: what it does next, where the other stands. */
    static void order(ServerPlayer p, int what, int ticks) {
        if (me == null) return;
        prey = p;
        mode = Mode.FIGHT;
        begin(p.serverLevel(), what, ticks);
    }

    static void jump(Act1State s, int to, List<ServerPlayer> here) {
        phase = s.giant = to;
        health = 0;
        clock = 0;
        mode = Mode.CHANGE;
        me.strike(0, 0);
        me.broken(1);
        me.phase(to);
        me.goal = C;
        me.speed = 0.1;
    }

    private Giant() {}
}
