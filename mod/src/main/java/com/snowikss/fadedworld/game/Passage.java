package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.PassagePacket;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Torn places in the Wall. When a place stands right behind the Wall, the Wall is half open there: players walk through to the place
 * without a lantern and without harm, nobody else does, and beyond the place itself the Darkness stays closed. Far places get none.
 */
public final class Passage {
    /** Half of the width in blocks. */
    public static final double HALF = 2.6;
    /** The longest walk between the Wall and the edge of a place. */
    static final double SHORT = 8, QUIET = 18;

    /** A way from the Core's side to the middle of a place; {@code x, z} and {@code r} are the place, {@code from} is where the light ends. */
    public record Rift(double cx, double cz, double x, double z, double r, double from, double half, boolean quiet) {
        double along(double px, double pz) {
            double d = Math.hypot(x - cx, z - cz);
            return ((px - cx) * (x - cx) + (pz - cz) * (z - cz)) / d;
        }

        /** Signed distance to the middle line. */
        double side(double px, double pz) {
            double d = Math.hypot(x - cx, z - cz);
            return ((px - cx) * (z - cz) - (pz - cz) * (x - cx)) / d;
        }

        boolean holds(double px, double pz) {
            double t = along(px, pz);
            return t > from - 2 && t < Math.hypot(x - cx, z - cz) && Math.abs(side(px, pz)) <= half;
        }
    }

    private static List<Rift> rifts = List.of();
    private static final Set<Long> KNOWN = new HashSet<>();
    private static boolean started;

    public static void clear() {
        rifts = List.of();
        KNOWN.clear();
        started = false;
    }

    /** The way to a round place with this open radius, or null when it is too far from the Wall or already in the light. */
    static Rift to(WorldState s, double x, double z, double r, double longest, double half, boolean quiet) {
        double cx = s.corePos.getX() + 0.5, cz = s.corePos.getZ() + 0.5, d = Math.hypot(x - cx, z - cz);
        if (d <= s.radius || d - r - s.radius > longest) return null;
        return new Rift(cx, cz, x, z, r, s.radius, half, quiet);
    }

    public static void everySecond(MinecraftServer server, WorldState s) {
        List<Rift> now = new ArrayList<>();
        ServerLevel level = server.overworld();
        if (s.corePos != null && !s.prelude) {
            BlockPos quiet = Quiet.center(s);
            if (quiet != null && Quiet.open(s)) add(now, to(s, quiet.getX() + 0.5, quiet.getZ() + 0.5, Quiet.RADIUS + 2, QUIET, HALF, true));
            for (Holds.Way w : Holds.ways(level)) add(now, to(s, w.x() + 0.5, w.z() + 0.5, w.radius(), w.road() ? 1e9 : SHORT, w.road() ? 4 : HALF, false));
        }
        rifts = List.copyOf(now);
        Set<Long> keys = new HashSet<>();
        for (Rift r : rifts) {
            BlockPos at = new BlockPos((int) Math.floor(r.x), 0, (int) Math.floor(r.z));
            keys.add(at.asLong());
            // After a start of the server the old ones are no news.
            if (started && !KNOWN.contains(at.asLong())) announce(level, r);
        }
        KNOWN.clear();
        KNOWN.addAll(keys);
        started = true;
        PassagePacket pk = new PassagePacket(rifts.stream().map(r -> new PassagePacket.Tear((float) r.x, (float) r.z, (float) r.r, (float) r.half)).toList());
        for (ServerPlayer p : level.players()) Net.to(p, pk);
    }

    private static void add(List<Rift> list, Rift r) {
        if (r != null) list.add(r);
    }

    /** Only a sound at the Wall: where it is, the diary tells. */
    private static void announce(ServerLevel level, Rift r) {
        BlockPos mouth = mouth(level, r, 0);
        if (level.hasChunkAt(mouth)) level.playSound(null, mouth, ModSounds.WALL_PULSE.get(), SoundSource.AMBIENT, 2.0F, 0.5F);
    }

    /** Where the way leaves the light; {@code y} is used while the ground there is not loaded. */
    private static BlockPos mouth(ServerLevel level, Rift r, int y) {
        double d = Math.hypot(r.x - r.cx, r.z - r.cz);
        BlockPos at = BlockPos.containing(r.cx + (r.x - r.cx) / d * r.from, y, r.cz + (r.z - r.cz) / d * r.from);
        return level.hasChunkAt(at) ? at.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ())) : at;
    }

    static void quests(List<Quests.Quest> out, WorldState s, ServerLevel level) {
        for (Rift r : rifts) {
            Quests.place(out, "tear" + (int) Math.floor(r.x) + "_" + (int) Math.floor(r.z), ModItems.DARK_SHARD.get(), "Проход в Стене", "Стена Тьмы здесь разошлась. Можно пройти без фонаря.",
                    mouth(level, r, s.corePos.getY()), 0);
        }
    }

    /** Whether a point lies on one of the ways through the Wall. */
    public static boolean allows(Vec3 at) {
        for (Rift r : rifts) if (r.holds(at.x, at.z)) return true;
        return false;
    }

    /** On the way to the quiet place its peace already holds. */
    static boolean quiet(Vec3 at) {
        for (Rift r : rifts) if (r.quiet && r.holds(at.x, at.z)) return true;
        return false;
    }

    /** Where the way to the quiet place leaves the light, or null. */
    static Vec3 quietMouth() {
        for (Rift r : rifts) {
            double d = Math.hypot(r.x - r.cx, r.z - r.cz);
            if (r.quiet) return new Vec3(r.cx + (r.x - r.cx) / d * r.from, 0, r.cz + (r.z - r.cz) / d * r.from);
        }
        return null;
    }

    /** Shadows and other foes are pressed out of the way sideways; the place itself and its fights are not touched. */
    public static void tick(MinecraftServer server) {
        if (rifts.isEmpty() || server.getTickCount() % 4 != 0) return;
        ServerLevel level = server.overworld();
        for (Rift r : rifts) {
            double d = Math.hypot(r.x - r.cx, r.z - r.cz), ux = (r.x - r.cx) / d, uz = (r.z - r.cz) / d, end = d - r.r;
            if (end <= r.from) continue;
            // A long road is a row of short boxes: one box around a slanting line would be huge.
            for (double t = r.from; t < end; t += 12) {
                double to = Math.min(end, t + 12);
                if (!level.hasChunkAt(BlockPos.containing(r.cx + ux * t, 0, r.cz + uz * t))) continue;
                AABB box = new AABB(r.cx + ux * t, level.getMinBuildHeight(), r.cz + uz * t, r.cx + ux * to, level.getMaxBuildHeight(), r.cz + uz * to).inflate(r.half + 1, 0, r.half + 1);
                for (Mob m : level.getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy)) press(r, m, end);
            }
        }
    }

    static boolean press(Rift r, Mob m, double end) {
        double t = r.along(m.getX(), m.getZ()), side = r.side(m.getX(), m.getZ());
        if (t < r.from + 0.5 || t > end || Math.abs(side) > r.half + 0.6) return false;
        double d = Math.hypot(r.x - r.cx, r.z - r.cz), k = (side < 0 ? -1 : 1) * 0.4 / d;
        m.setDeltaMovement((r.z - r.cz) * k, m.getDeltaMovement().y, -(r.x - r.cx) * k);
        m.hurtMarked = true;
        if (m instanceof DarkMonster && m.getTarget() != null && r.holds(m.getTarget().getX(), m.getTarget().getZ())) m.setTarget(null);
        return true;
    }

    /** For the server test: the shape of a way, which places get one, and that a shadow is pressed out of it. */
    public static String selfTest(MinecraftServer server) {
        WorldState s = WorldState.get(server);
        if (s.corePos == null) return "Passage: no core";
        double cx = s.corePos.getX() + 0.5, cz = s.corePos.getZ() + 0.5, R = s.radius;
        Rift near = to(s, cx + R + 20, cz, 13, SHORT, HALF, false), far = to(s, cx + R + 40, cz, 13, SHORT, HALF, false), lit = to(s, cx + R - 1, cz, 13, SHORT, HALF, false);
        if (near == null) return "Passage: none";
        String shape = near.holds(cx + R + 4, cz) + " " + near.holds(cx + R + 4, cz + 5) + " " + near.holds(cx + R + 24, cz) + " " + near.holds(cx - R - 4, cz);
        Mob m = com.snowikss.fadedworld.registry.ModEntities.WEEPER.get().create(server.overworld());
        boolean out = false;
        if (m != null) {
            m.moveTo(cx + R + 3, 80, cz + 1);
            out = press(near, m, R + 7) && near.side(m.getX() + m.getDeltaMovement().x, m.getZ() + m.getDeltaMovement().z) * near.side(m.getX(), m.getZ()) > near.side(m.getX(), m.getZ()) * near.side(m.getX(), m.getZ());
            m.discard();
        }
        return "Passage: shape " + shape + ", far " + (far != null) + ", lit " + (lit != null) + ", shadow out " + out;
    }

    private Passage() {}
}
