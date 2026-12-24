package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.BeastEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** SPOILERS. The two rare beasts and their halls: a hall is registered once, the beast is there while somebody is near, and comes back days after its death. */
public final class Beasts {
    public enum Kind {
        MOTH, RINGER;

        public EntityType<? extends BeastEntity> type() {
            return this == MOTH ? ModEntities.MOTHER_MOTH.get() : ModEntities.DEAF_RINGER.get();
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** home: the beast is alive and in its hall right now. */
    public record Lair(Kind kind, Vec3 center, boolean home) {}

    /** Six days of the game, about two hours. */
    private static final long BACK = 6 * 24000L;
    private static final double WAKE = 48, SLEEP = 72;
    private static final Map<Kind, BeastEntity> ALIVE = new EnumMap<>(Kind.class);

    static void clear() {
        ALIVE.clear();
    }

    /**
     * Registers the hall of a beast; may be called as often as one likes. floor is the free block in the middle of the hall just above its floor,
     * halfX and halfZ the distance from it to the walls, height the free height. One hall for each kind: a new place replaces the old one.
     */
    public static void lair(ServerLevel level, Kind kind, BlockPos floor, int halfX, int halfZ, int height) {
        WorldState state = WorldState.get(level.getServer());
        CompoundTag t = state.beasts.getCompound(kind.key());
        if (t.contains("pos") && t.getLong("pos") == floor.asLong() && t.getInt("x") == halfX && t.getInt("z") == halfZ && t.getInt("h") == height) return;
        t.putLong("pos", floor.asLong());
        t.putInt("x", halfX);
        t.putInt("z", halfZ);
        t.putInt("h", height);
        state.beasts.put(kind.key(), t);
        state.setDirty();
        BeastEntity old = ALIVE.remove(kind);
        if (old != null) old.discard();
    }

    /** The hall is gone. */
    public static void forget(ServerLevel level, Kind kind) {
        WorldState state = WorldState.get(level.getServer());
        state.beasts.remove(kind.key());
        state.setDirty();
        BeastEntity old = ALIVE.remove(kind);
        if (old != null) old.discard();
    }

    /** The nearest hall within max blocks, or null. */
    public static Lair nearest(ServerLevel level, Vec3 at, double max) {
        if (level != level.getServer().overworld()) return null;
        WorldState state = WorldState.get(level.getServer());
        Lair best = null;
        double near = max * max;
        for (Kind k : Kind.values()) {
            CompoundTag t = state.beasts.getCompound(k.key());
            if (!t.contains("pos")) continue;
            Vec3 c = Vec3.atBottomCenterOf(BlockPos.of(t.getLong("pos")));
            double d = c.distanceToSqr(at);
            if (d > near) continue;
            near = d;
            best = new Lair(k, c, level.getGameTime() >= t.getLong("back"));
        }
        return best;
    }

    static void everySecond(MinecraftServer server, WorldState state) {
        if (state.beasts.isEmpty()) return;
        ServerLevel level = server.overworld();
        for (Kind k : Kind.values()) {
            BeastEntity e = ALIVE.get(k);
            if (e != null && e.isRemoved()) ALIVE.remove(k);
            CompoundTag t = state.beasts.getCompound(k.key());
            if (!t.contains("pos")) continue;
            BlockPos at = BlockPos.of(t.getLong("pos"));
            double d = Double.MAX_VALUE;
            for (ServerPlayer p : level.players()) if (!p.isSpectator()) d = Math.min(d, p.distanceToSqr(Vec3.atBottomCenterOf(at)));
            e = ALIVE.get(k);
            if (e == null && d < WAKE * WAKE && level.getGameTime() >= t.getLong("back") && level.isPositionEntityTicking(at)) spawn(level, k, t);
            else if (e != null && !e.fading() && d > SLEEP * SLEEP) {
                e.discard();
                ALIVE.remove(k);
            }
        }
    }

    private static BeastEntity spawn(ServerLevel level, Kind k, CompoundTag t) {
        BeastEntity e = k.type().create(level);
        if (e == null) return null;
        BlockPos at = BlockPos.of(t.getLong("pos"));
        e.settle(at, t.getInt("x"), t.getInt("z"), t.getInt("h"));
        e.moveTo(at.getX() + 0.5, at.getY() + (k == Kind.MOTH ? Math.max(1, t.getInt("h") - 5) : 0), at.getZ() + 0.5, level.random.nextInt(4) * 90, 0);
        level.addFreshEntity(e);
        ALIVE.put(k, e);
        return e;
    }

    /** It has fallen: the hall is quiet for some days. */
    public static void slain(ServerLevel level, BeastEntity e) {
        if (ALIVE.get(e.kind()) != e) return;       // one from an egg
        WorldState state = WorldState.get(level.getServer());
        CompoundTag t = state.beasts.getCompound(e.kind().key());
        t.putLong("back", level.getGameTime() + BACK);
        t.putInt("slain", t.getInt("slain") + 1);
        state.beasts.put(e.kind().key(), t);
        state.setDirty();
    }

    /** Everybody who fought gets a full set of their own, also whoever lies on the floor or has already left. */
    public static void gifts(ServerLevel level, BeastEntity e, Set<UUID> fighters) {
        for (UUID id : fighters) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p == null) continue;
            boolean near = p.level() == level && p.distanceToSqr(e) < 40 * 40 && p.isAlive();
            LightFolk.gift(p, "beast_" + e.kind().key(), near ? e.position().add(0, 1.2, 0) : p.position().add(0, 0.5, 0));
            LightFolk.ray(p, e.kind() == Kind.MOTH ? "Матушка Моль" : "Глухой Звонарь");
        }
    }

    // ------------------------------------------------------------------ admin and tests

    /** The place around the player becomes a hall. */
    public static String call(ServerPlayer p, Kind k) {
        WorldState.get(p.server).beasts.remove(k.key());
        lair(p.serverLevel(), k, p.blockPosition(), 10, 10, 10);
        return "Логово здесь: " + k.key();
    }

    public static BeastEntity alive(Kind k) {
        return ALIVE.get(k);
    }

    public static String back(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        for (String k : state.beasts.getAllKeys()) state.beasts.getCompound(k).remove("back");
        state.setDirty();
        return "Твари вернулись: " + state.beasts.getAllKeys();
    }

    /** Server test: one hall for each kind, repeated calls change nothing, a slain beast is away and comes back. */
    public static String selfTest(MinecraftServer server) {
        ServerLevel level = server.overworld();
        WorldState state = WorldState.get(server);
        CompoundTag kept = state.beasts;
        state.beasts = new CompoundTag();
        BlockPos at = new BlockPos(3000, 90, 3000);
        lair(level, Kind.MOTH, at, 10, 10, 12);
        Lair a = nearest(level, Vec3.atCenterOf(at), 40);
        BeastEntity e = spawn(level, Kind.MOTH, state.beasts.getCompound("moth"));
        lair(level, Kind.MOTH, at, 10, 10, 12);
        boolean same = ALIVE.get(Kind.MOTH) == e;
        slain(level, e);
        lair(level, Kind.MOTH, at, 10, 10, 12);
        Lair b = nearest(level, Vec3.atCenterOf(at), 40);
        boolean far = nearest(level, Vec3.atCenterOf(at).add(60, 0, 0), 40) == null;
        String r = "Beasts: home " + (a != null && a.home()) + ", kept " + same + ", away " + (b != null && !b.home()) + ", far " + far + ", bowls " + LureBowlBlock.selfTest();
        forget(level, Kind.MOTH);
        state.beasts = kept;
        return r;
    }

    private Beasts() {}
}
