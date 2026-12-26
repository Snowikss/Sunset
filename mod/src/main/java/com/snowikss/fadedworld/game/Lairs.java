package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Two big buildings beyond the Wall, each with a hall for one rare beast and rooms with chests around it. They come after the first
 * places of {@link Holds}, by the same rules: only on wild ground, in old worlds too, open without a lantern.
 */
public final class Lairs {
    private static final Random RANDOM = new Random();

    public enum Kind {
        MILL(Beasts.Kind.MOTH, "Прядильня", 22, 10, 10, 12, 2, "За Стеной стоит прядильня. Станки молчат, а нить всё тянется."),
        CHOIR(Beasts.Kind.RINGER, "Немой собор", 25, 8, 13, 10, 4, "Там собор. На его башнях нет колоколов. Кто-то снял их, чтобы стало тихо.");

        final Beasts.Kind beast;
        final String title, hint;
        final int radius, height, after;
        /** Half sizes of the hall, inside. */
        final int halfX, halfZ;

        Kind(Beasts.Kind beast, String title, int radius, int halfX, int halfZ, int height, int after, String hint) {
            this.beast = beast;
            this.title = title;
            this.radius = radius;
            this.halfX = halfX;
            this.halfZ = halfZ;
            this.height = height;
            this.after = after;
            this.hint = hint;
        }

        ResourceLocation loot() {
            return new ResourceLocation(FadedWorld.MODID, "chests/lair_" + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** The shadows that hide in the side rooms, and how many more of them this visit may bring. */
    private static final List<DarkMonster> shades = new ArrayList<>();
    private static int seconds;

    static {
        LairSense.SOURCES.add((level, at, reach) -> {
            if (level != level.getServer().overworld()) return null;
            net.minecraft.world.phys.Vec3 best = null;
            for (Kind k : Kind.values()) {
                BlockPos o = pos(Holds.data(level), k);
                if (o == null || !home(level, k, o)) continue;
                net.minecraft.world.phys.Vec3 door = net.minecraft.world.phys.Vec3.atBottomCenterOf(o.offset(0, 0, k.halfZ + 2));     // the way from the porch into the hall
                if (door.distanceTo(at) < reach && (best == null || door.distanceToSqr(at) < best.distanceToSqr(at))) best = door;
            }
            return best;
        });
    }

    static void clear() {
        shades.clear();
        seconds = 0;
    }

    static BlockPos pos(Holds.Data d, Kind k) {
        return d.lairs.contains(k.name()) ? BlockPos.of(d.lairs.getCompound(k.name()).getLong("pos")) : null;
    }

    /** The building this block belongs to. */
    static Kind at(ServerLevel level, BlockPos p) {
        Holds.Data d = Holds.data(level);
        for (Kind k : Kind.values()) {
            BlockPos o = pos(d, k);
            if (o != null && Holds.flat(o, p.getX() + 0.5, p.getZ() + 0.5) < k.radius + 1 && Math.abs(p.getY() - o.getY()) < 32) return k;
        }
        return null;
    }

    private static boolean inHall(Kind k, BlockPos o, BlockPos p) {
        return Math.abs(p.getX() - o.getX()) <= k.halfX + 1 && Math.abs(p.getZ() - o.getZ()) <= k.halfZ + 1;
    }

    // ------------------------------------------------------------------ finding a place

    /** Called on a day that has brought no new place yet, before the smaller places are looked for. Tells whether a big building is due. */
    static boolean settle(MinecraftServer server, WorldState s, Holds.Data d) {
        for (Kind k : Kind.values()) {
            if (pos(d, k) != null) continue;
            if (d.sites.size() < k.after) return false;
            if (!settle(server, s, d, k, false)) return true;
            d.lastDay = server.overworld().getDayTime() / 24000;
            d.setDirty();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Voices.sayTo(p, "narrator", k.hint, 140);
                p.sendSystemMessage(Holds.where(s, pos(d, k), "Во Тьме проступило что-то большое: ").append(Quests.way("lair" + k.ordinal())));
            }
            return true;
        }
        return false;
    }

    private static boolean settle(MinecraftServer server, WorldState s, Holds.Data d, Kind k, boolean force) {
        ServerLevel level = server.overworld();
        String what = "Lair " + k;
        BlockPos seen = force ? null : Holds.scouted(what), last = null;
        boolean looked = false;
        int asked = 0;          // the shape of unseen land takes a while to work out: a few spots at a time
        double out = Holds.light(s) + k.radius + 14, more = Math.min(force ? 500 : 70, d.lairTries * (force ? 9 : 3)), a = RANDOM.nextDouble() * Math.PI * 2;
        int looks = force ? 4 : 12;
        boolean any = force && d.lairTries > 5, sea = any || d.lairTries > Holds.SEA, waiting = seen != null;
        int slope = any ? 24 : 6 + Math.min(8, d.lairTries);
        for (int i = 0; i < looks; i++, a += Math.PI * 2 / looks) {
            double r = out + (force ? more : RANDOM.nextDouble() * more) + RANDOM.nextInt(10);
            BlockPos at = i == 0 && seen != null ? seen : new BlockPos(Mth.floor(s.corePos.getX() + 0.5 + Math.cos(a) * r), 0, Mth.floor(s.corePos.getZ() + 0.5 + Math.sin(a) * r));
            if (!Holds.loaded(level, at, k.radius + 12, force)) {
                if (!waiting && asked++ < 3 && Holds.promising(level, s, at, k.radius, slope, sea)) last = Holds.closer(level, last, at);
                continue;
            }
            looked = true;
            if (at == seen) Holds.looked(what);
            int y = Holds.suits(level, s, at, k.radius, slope, sea);
            if (y == Integer.MIN_VALUE) continue;
            int tries = d.lairTries;
            d.lairTries = 0;
            Holds.looked(what);
            Holds.WHY.clear();
            long started = System.nanoTime();
            BlockPos o = at.atY(y);
            raise(level, o, k);
            CompoundTag t = new CompoundTag();
            t.putLong("pos", o.asLong());
            d.lairs.put(k.name(), t);
            d.setDirty();
            FadedWorld.LOGGER.info("Lair {} stands at {}, {} ms, after {} tries", k, o, (System.nanoTime() - started) / 1000000, tries);
            return true;
        }
        if (looked || !waiting && last == null) Holds.nothing(d, what, true);
        if (!force) Holds.scout(level, what, last, k.radius + 12);
        return false;
    }

    private static void raise(ServerLevel level, BlockPos o, Kind k) {
        Holds.clearing(level, o, k.radius, 10, 32);
        LairBuilds.build(level, o, k, level.getSeed() ^ o.asLong());
        master(level, o, k);
    }

    /** Tells the beast of this building where its hall is; calling it again changes nothing. */
    private static void master(ServerLevel level, BlockPos o, Kind k) {
        Beasts.lair(level, k.beast, o, k.halfX, k.halfZ, k.height);
    }

    private static boolean home(ServerLevel level, Kind k, BlockPos o) {
        Beasts.Lair l = Beasts.nearest(level, net.minecraft.world.phys.Vec3.atBottomCenterOf(o), 4);
        return l != null && l.kind() == k.beast && l.home();
    }

    static void reset(ServerLevel level) {
        for (Kind k : Kind.values()) Beasts.forget(level, k.beast);
    }

    // ------------------------------------------------------------------ every second

    static void second(ServerLevel level, WorldState s, Holds.Data d) {
        seconds++;
        shades.removeIf(m -> !m.isAlive());
        for (Kind k : Kind.values()) {
            BlockPos o = pos(d, k);
            if (o == null) continue;
            if (seconds % 30 == 1) master(level, o, k);
            CompoundTag t = d.lairs.getCompound(k.name());
            List<ServerPlayer> inside = new ArrayList<>();
            for (ServerPlayer p : level.players()) {
                double far = Holds.flat(o, p.getX(), p.getZ());
                if (!t.getBoolean("seen") && far < 200 && seconds % 2 == 0) level.sendParticles(p, ParticleTypes.END_ROD, true, o.getX() + 0.5, o.getY() + 36, o.getZ() + 0.5, 6, 0.3, 4, 0.3, 0);
                if (p.isSpectator() || p.isCreative() || far > k.radius || Math.abs(p.getY() - o.getY()) > 12) continue;
                inside.add(p);
                if (seconds % 14 == 0 && LightItems.burningDarkLantern(p).isEmpty() && !inHall(k, o, p.blockPosition()))
                    p.displayClientMessage(Component.literal("Присядь и коснись лампады у входа, чтобы вернуться к Ядру.").withStyle(ChatFormatting.GOLD), true);
            }
            if (inside.isEmpty()) continue;
            if (!t.getBoolean("seen")) {
                t.putBoolean("seen", true);
                s.addJournal(k.title + ": внутрь вошли.");
                d.setDirty();
            }
            lurk(level, s, d, k, o, t, inside);
        }
    }

    /** A few shadows wait in the side rooms, up to five a day; never in the hall and never right beside anyone. */
    private static void lurk(ServerLevel level, WorldState s, Holds.Data d, Kind k, BlockPos o, CompoundTag t, List<ServerPlayer> inside) {
        long day = level.getDayTime() / 24000;
        if (t.getLong("day") != day || !t.contains("left")) {
            t.putLong("day", day);
            t.putInt("left", 5);
            d.setDirty();
        }
        if (seconds % 15 != 0 || t.getInt("left") <= 0 || shades.size() >= (inside.size() > 1 ? 3 : 2)) return;
        if (inside.stream().allMatch(p -> inHall(k, o, p.blockPosition()))) return;        // the hall is for its own master
        for (int i = 0; i < 20; i++) {
            BlockPos p = LairBuilds.corner(k, o, RANDOM);
            if (!free(level, p) || inside.stream().anyMatch(q -> q.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) < 8 * 8)) continue;
            DarkMonster m = (RANDOM.nextBoolean() ? ModEntities.WEEPER.get() : ModEntities.SKULKER.get()).create(level);
            if (m == null) return;
            m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, RANDOM.nextFloat() * 360, 0);
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.EVENT, null, null);
            m.applyDarknessStage(DarknessGrowth.stage(s));
            m.setPersistenceRequired();
            level.addFreshEntity(m);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 15, 0.3, 0.8, 0.3, 0.02);
            shades.add(m);
            t.putInt("left", t.getInt("left") - 1);
            d.setDirty();
            return;
        }
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return empty(level, p) && empty(level, p.above()) && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty();
    }

    private static boolean empty(ServerLevel level, BlockPos p) {
        BlockState b = level.getBlockState(p);
        return b.getCollisionShape(level, p).isEmpty() && !b.is(Blocks.COBWEB);
    }

    // ------------------------------------------------------------------ tests

    /** For pictures: the building alone. */
    public static void show(ServerLevel level, BlockPos o, Kind k) {
        LairBuilds.build(level, o, k, 7);
    }

    /** Admin: puts a building that is not there yet as near as possible, or says where it is. */
    public static String force(MinecraftServer server, String name) {
        WorldState s = WorldState.get(server);
        if (s.corePos == null) return "no core";
        Kind k;
        try {
            k = Kind.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return "one of mill, choir";
        }
        Holds.Data d = Holds.data(server.overworld());
        for (int i = 0; i < 60 && pos(d, k) == null; i++) settle(server, s, d, k, true);
        BlockPos o = pos(d, k);
        return o == null ? "Lair " + k + ": no room" : "Lair " + k + " at " + o.getX() + " " + o.getY() + " " + o.getZ();
    }

    /** Server self test: both stand, their halls are empty and closed but for the door, and every chest can be walked to. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        ServerLevel level = server.overworld();
        Holds.Data d = Holds.data(level);
        StringBuilder out = new StringBuilder("Lairs:");
        for (Kind k : Kind.values()) {
            String said = force(server, k.name());
            BlockPos o = pos(d, k);
            if (o == null) return out + " " + said;
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> next = new ArrayDeque<>();
            next.add(o.offset(0, 0, k.radius - 1));
            while (!next.isEmpty()) {
                BlockPos p = next.poll();
                if (Holds.flat(o, p.getX() + 0.5, p.getZ() + 0.5) > k.radius || !free(level, p) || !seen.add(p)) continue;
                for (Direction g : Direction.Plane.HORIZONTAL) next.add(p.relative(g));
            }
            int chests = 0, own = 0, reached = 0;
            for (BlockPos c : LairBuilds.chests(k, o)) {
                if (level.getBlockEntity(c) != null && LootChests.unrolled(level.getBlockEntity(c))) chests++;
                if (LootChests.personal(level, c)) own++;
                for (Direction g : Direction.Plane.HORIZONTAL) if (seen.contains(c.relative(g))) {
                    reached++;
                    break;
                }
            }
            // The hall: a level floor, and no way out of it but the door.
            boolean floor = true;
            for (int x = -k.halfX; x <= k.halfX; x++) for (int z = -k.halfZ; z <= k.halfZ; z++)
                if (!level.getBlockState(o.offset(x, -1, z)).isFaceSturdy(level, o.offset(x, -1, z), Direction.UP)) floor = false;
            int holes = 0;
            for (int x = -k.halfX - 1; x <= k.halfX + 1; x++) for (int z = -k.halfZ - 1; z <= k.halfZ + 1; z++) for (int y = 0; y <= k.height; y++) {
                boolean rim = Math.abs(x) > k.halfX || Math.abs(z) > k.halfZ || y == k.height;
                if (rim && level.getBlockState(o.offset(x, y, z)).getCollisionShape(level, o.offset(x, y, z)).isEmpty()) holes++;
            }
            out.append(' ').append(k).append(" chests ").append(chests).append(" own ").append(own).append(" reached ").append(reached)
                    .append(" hall ").append(seen.contains(o)).append(" floor ").append(floor).append(" holes ").append(holes).append(';');
        }
        int home = 0;
        for (Kind k : Kind.values()) if (home(level, k, pos(d, k))) home++;
        return out + " open " + Holds.open(level, s, net.minecraft.world.phys.Vec3.atCenterOf(pos(d, Kind.MILL))) + ", beasts at home " + home;
    }

    private Lairs() {}
}
