package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.Act1Map.Tile;
import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;
import com.snowikss.fadedworld.act1.TerritoryBrain.Kind;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The land outside the barrier in the game: burnt where the light has been, dark and in bloom where it is ours. The sums are {@link TerritoryBrain}'s. */
final class Land {
    private static final int OUT = 20 * 120, FLAGS = 2 | 16;
    private static final UUID GARDENER = new UUID(0, 1);

    private static TerritoryBrain brain;
    private static int base;
    private static final Map<Cell, List<Spot>> CROWNS = new HashMap<>();
    /** When a lantern that was put out burns again. */
    private static final Map<Integer, Long> DARK = new HashMap<>();
    private static final Set<Integer> BURNING = new HashSet<>();

    static void clear() {
        brain = null;
        CROWNS.clear();
        DARK.clear();
        calm = 0;
        BURNING.clear();
    }

    static void ready(ServerLevel level, Act1State state, Act1Map map, boolean fresh) {
        map.tiles.forEach((s, t) -> {
            if (t == Tile.CROWN) CROWNS.computeIfAbsent(LandPlan.cell(s), c -> new ArrayList<>()).add(s);
        });
        brain = LandPlan.create(state.ring);
        base = brain.capturedCount();
        if (!state.land.isEmpty()) {
            try {
                brain = read(state.land, brain);
            } catch (RuntimeException e) {
                com.snowikss.fadedworld.FadedWorld.LOGGER.warn("Act1: the saved land does not fit, it starts anew", e);
            }
        }
        if (fresh) {
            for (int x = -LandPlan.GRID / 2; x < LandPlan.GRID / 2; x++) for (int z = -LandPlan.GRID / 2; z < LandPlan.GRID / 2; z++) {
                Cell c = new Cell(x, z);
                if (brain.kind(c) != Kind.BLOCKED && brain.isCaptured(c)) paint(level, map, c, true);
            }
        }
        for (int i = 0; i < LandPlan.LANTERNS.size(); i++) lantern(level, i, !fallen(i));
    }

    // ------------------------------------------------------------------ what is kept

    private static CompoundTag write() {
        TerritoryBrain.Snapshot s = brain.snapshot();
        CompoundTag t = new CompoundTag();
        byte[] dark = new byte[s.cells().size()], ours = new byte[dark.length];
        for (int i = 0; i < dark.length; i++) {
            dark[i] = (byte) s.cells().get(i).darkness();
            ours[i] = (byte) (s.cells().get(i).captured() ? 1 : 0);
        }
        t.putByteArray("dark", dark);
        t.putByteArray("ours", ours);
        t.putDouble("power", s.power());
        ListTag found = new ListTag();
        for (String c : s.openedCaches()) found.add(StringTag.valueOf(c));
        t.put("found", found);
        return t;
    }

    private static TerritoryBrain read(CompoundTag t, TerritoryBrain fresh) {
        TerritoryBrain.Snapshot s = fresh.snapshot();
        byte[] dark = t.getByteArray("dark"), ours = t.getByteArray("ours");
        if (dark.length != s.cells().size() || ours.length != dark.length) throw new IllegalArgumentException("size");
        List<TerritoryBrain.CellState> cells = new ArrayList<>();
        for (int i = 0; i < dark.length; i++) {
            var was = s.cells().get(i);
            // the hall land is whole always; the rest keeps what it had, within what the sums allow
            cells.add(was.kind() == Kind.BLOCKED || was.captured() ? was : new TerritoryBrain.CellState(was.kind(), ours[i] == 1 ? Math.max(51, dark[i]) : Math.min(99, dark[i]), ours[i] == 1, 0));
        }
        Set<String> found = new HashSet<>();
        for (Tag c : t.getList("found", Tag.TAG_STRING)) found.add(c.getAsString());
        return TerritoryBrain.restore(new TerritoryBrain.Snapshot(s.settings(), s.width(), s.height(), s.hall(), t.getDouble("power"), 0, cells, Map.of(), Map.of(), s.caches(), found,
                List.of(), List.of(), List.of()));
    }

    // ------------------------------------------------------------------ time

    static void tick(ServerLevel level, Act1State state, Act1Map map, double dt) {
        long now = level.getGameTime();
        for (int i = 0; i < LandPlan.LANTERNS.size(); i++) {
            if (fallen(i)) {
                if (BURNING.contains(i)) lantern(level, i, false);
                DARK.remove(i);
            } else if (DARK.getOrDefault(i, Long.MAX_VALUE) <= now) lantern(level, i, true);
        }
        TerritoryBrain.TickResult r = brain.tick(dt);
        for (Cell c : r.captured()) {
            paint(level, map, c, true);
            Vec3 v = middle(c);
            level.sendParticles(ModParticles.DARK_WISP.get(), v.x, v.y + 0.3, v.z, 24, 1.6, 0.2, 1.6, 0.02);
            level.playSound(null, BlockPos.containing(v), com.snowikss.fadedworld.registry.ModSounds.act1("land"), SoundSource.BLOCKS, 0.8F, 1);
            if (c.equals(LandPlan.CRACK_LAND) && !state.cracked) {
                state.cracked = true;
                Act1.barrier(level, true, Act1.ring);
                Spot hole = Act1Map.holes(Act1.ring, true).get(3);
                level.playSound(null, new BlockPos(hole.x(), 65, hole.z()), com.snowikss.fadedworld.registry.ModSounds.act1("tear"), SoundSource.BLOCKS, 1, 1);
                tell(level, "Барьер треснул: на юго-западе новая дыра.");
            }
        }
        for (Cell c : r.lost()) paint(level, map, c, false);
        for (String ignored : r.openedCaches()) Act1.bring(level, 2, "Земля отдала спрятанное");
        if (!r.captured().isEmpty() || !r.lost().isEmpty() || now % 200 < 4) {
            state.land = write();
            state.setDirty();
        }
        if (LandPlan.ring(taken()) < state.ring && now >= calm) {
            calm = now + 20 * 8;
            shrink(level, state, map);
        }
        // the edge that grows now smokes a little
        if (now % 12 < 4) for (int k = 0; k < 40; k++) {
            Cell c = new Cell(level.random.nextInt(LandPlan.GRID) - LandPlan.GRID / 2, level.random.nextInt(LandPlan.GRID) - LandPlan.GRID / 2);
            if (brain.kind(c) == Kind.BLOCKED || brain.isCaptured(c) || brain.darkness(c) < 3) continue;
            level.sendParticles(ModParticles.DARK_WISP.get(), c.x() * 4 + level.random.nextDouble() * 4, 64.15, c.z() * 4 + level.random.nextDouble() * 4, 1 + (int) (brain.darkness(c) / 25), 0.8, 0.05, 0.8, 0.005);
        }
    }

    /** When the barrier may move again: one step at a time, so that each is seen. */
    private static long calm;

    /** The barrier goes back a step, and the land it leaves can be taken. */
    static void shrink(ServerLevel level, Act1State state, Act1Map map) {
        if (state.ring <= Act1Map.RING) return;
        Act1.retreat(level, state);
        state.land = write();
        TerritoryBrain wide = LandPlan.create(state.ring);
        base = wide.capturedCount();
        Set<Cell> had = new HashSet<>();
        for (int x = -LandPlan.GRID / 2; x < LandPlan.GRID / 2; x++) for (int z = -LandPlan.GRID / 2; z < LandPlan.GRID / 2; z++) if (brain.isCaptured(new Cell(x, z))) had.add(new Cell(x, z));
        brain = read(state.land, wide);
        for (int x = -LandPlan.GRID / 2; x < LandPlan.GRID / 2; x++) for (int z = -LandPlan.GRID / 2; z < LandPlan.GRID / 2; z++) {
            Cell c = new Cell(x, z);
            if (brain.isCaptured(c) && !had.contains(c)) paint(level, map, c, true);
        }
        for (int i = 0; i < LandPlan.LANTERNS.size(); i++) brain.putLantern(LandPlan.id(i), LandPlan.cell(LandPlan.LANTERNS.get(i)), BURNING.contains(i));
    }

    private static void tell(ServerLevel level, String text) {
        for (ServerPlayer p : level.players()) Act1.say(p, text, ChatFormatting.LIGHT_PURPLE);
    }

    static void feed(int things) {
        brain.addPower(things * LandPlan.FOOD);
    }

    static boolean hungry() {
        return brain.power() < 0.5;
    }

    static int taken() {
        return brain == null ? 0 : Math.max(0, brain.capturedCount() - base);
    }

    static double voice() {
        return brain == null ? 0 : brain.voiceClarity();
    }

    // ------------------------------------------------------------------ the look

    private static Vec3 middle(Cell c) {
        return new Vec3(c.x() * 4 + 2, 64, c.z() * 4 + 2);
    }

    private static void paint(ServerLevel level, Act1Map map, Cell c, boolean ours) {
        for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) {
            int x = c.x() * 4 + dx, z = c.z() * 4 + dz;
            if (Math.round(Math.hypot(x, z)) <= Act1.ring || map.tiles.containsKey(new Spot(x, -1, z))) continue;
            set(level, x, -1, z, ours ? ModBlocks.GLOOM_GRASS.get() : ModBlocks.ASH_SOIL.get());
            int n = Math.floorMod(x * 734287 + z * 912931 + x * z * 31, 23);
            if (n > 2 || map.at(x, 0, z) != Tile.AIR || !map.at(x, 1, z).equals(Tile.AIR) || Crew.keepsFree(x, z)) continue;
            set(level, x, 0, z, !ours ? Blocks.AIR : n == 0 ? Blocks.ALLIUM : n == 1 ? Blocks.FERN : Blocks.SMALL_AMETHYST_BUD);
        }
        for (Spot s : CROWNS.getOrDefault(c, List.of())) {
            if (ours) level.setBlock(new BlockPos(s.x(), 64 + s.y(), s.z()), Act1.look(Tile.CROWN), FLAGS);
            else set(level, s.x(), s.y(), s.z(), Blocks.AIR);
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, Block b) {
        BlockPos p = new BlockPos(x, 64 + y, z);
        if (!level.getBlockState(p).is(b)) level.setBlock(p, b.defaultBlockState(), FLAGS);
    }

    // ------------------------------------------------------------------ the lanterns of the light

    private static boolean fallen(int i) {
        return brain.isCaptured(LandPlan.cell(LandPlan.LANTERNS.get(i)));
    }

    private static void lantern(ServerLevel level, int i, boolean lit) {
        Spot s = LandPlan.LANTERNS.get(i);
        for (int y = 0; y < 2; y++) set(level, s.x(), y, s.z(), com.snowikss.fadedworld.registry.ModBlocks.CANDLE_POST.get());
        BlockState lamp = Act1.look(Act1Map.Tile.LAMP).setValue(CandleHouseBlock.LIT, lit);
        level.setBlock(new BlockPos(s.x(), 64 + s.y(), s.z()), lamp, FLAGS);
        if (lit) {
            BURNING.add(i);
            DARK.remove(i);
        } else BURNING.remove(i);
        brain.putLantern(LandPlan.id(i), LandPlan.cell(s), lit);
    }

    private static int lanternAt(BlockPos p) {
        for (int i = 0; i < LandPlan.LANTERNS.size(); i++) {
            Spot s = LandPlan.LANTERNS.get(i);
            if (p.getX() == s.x() && p.getZ() == s.z() && p.getY() >= 64 && p.getY() <= 64 + s.y()) return i;
        }
        return -1;
    }

    static boolean use(ServerPlayer p, BlockPos pos) {
        int i = lanternAt(pos);
        if (i < 0 || !BURNING.contains(i)) return false;
        ServerLevel level = p.serverLevel();
        lantern(level, i, false);
        DARK.put(i, level.getGameTime() + OUT);
        Talk.lampOut(p);
        Spot s = LandPlan.LANTERNS.get(i);
        level.playSound(null, pos, com.snowikss.fadedworld.registry.ModSounds.act1("lamp_out"), SoundSource.BLOCKS, 1, 0.9F);
        level.sendParticles(ParticleTypes.SMOKE, s.x() + 0.5, 64.5 + s.y(), s.z() + 0.5, 16, 0.3, 0.3, 0.3, 0.01);
        Act1.say(p, "Фонарь погас на две минуты. Успеет земля дойти до него, не зажжётся больше никогда.", ChatFormatting.LIGHT_PURPLE);
        return true;
    }

    static String hint(BlockPos pos) {
        int i = lanternAt(pos);
        return i < 0 ? "" : BURNING.contains(i) ? "ПКМ: погасить" : "Погашен";
    }

    /** A lantern that burns our land now, or null. */
    static Spot burning() {
        for (int i : BURNING) if (LandPlan.burns(brain, LandPlan.LANTERNS.get(i))) return LandPlan.LANTERNS.get(i);
        return null;
    }

    // ------------------------------------------------------------------ the Gardener

    /** Where she should stand to help the land along: a free spot of the cell at the edge. */
    static Spot front(Spot now) {
        if (now != null) {
            Cell c = LandPlan.cell(now), n = LandPlan.front(brain);
            if (brain.isCaptured(c) && Math.hypot(c.x() - n.x(), c.z() - n.z()) < 2) return now;
        }
        Cell c = LandPlan.front(brain);
        for (int k : new int[]{5, 6, 9, 10, 0, 3, 12, 15}) {
            Spot s = new Spot(c.x() * 4 + k % 4, 0, c.z() * 4 + k / 4);
            if (Act1.free(s) && Math.hypot(s.x(), s.z()) > Act1.ring + 2) return s;
        }
        return new Spot(c.x() * 4 + 2, 0, c.z() * 4 + 2);
    }

    static void tend(Spot at) {
        if (at == null) brain.removeWailer(GARDENER);
        else brain.putWailer(GARDENER, LandPlan.cell(at), true);
    }

    // ------------------------------------------------------------------ for the tests

    static void grow(ServerLevel level, Act1State state, Act1Map map, double seconds, int things) {
        feed(things);
        for (double t = 0; t < seconds; t += 10) {
            for (int i = 0; i < LandPlan.LANTERNS.size(); i++) brain.putLantern(LandPlan.id(i), LandPlan.cell(LandPlan.LANTERNS.get(i)), false);
            brain.putWailer(GARDENER, LandPlan.front(brain), true);
            calm = 0;
            tick(level, state, map, 10);
        }
        brain.removeWailer(GARDENER);
        for (int i = 0; i < LandPlan.LANTERNS.size(); i++) if (!fallen(i)) lantern(level, i, true);
        state.land = write();
    }

    private Land() {}
}
