package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Where the small light feels a lair. Whoever places lairs adds a source once, at start-up:
 * {@code LairSense.SOURCES.add((level, at, reach) -> ...)}.
 */
public final class LairSense {
    /** From this far the light starts to feel a lair, in blocks. */
    public static final double REACH = 96;

    /** Asked about once a second for every player with a light: keep it to a look through known points, load no chunks. */
    @FunctionalInterface
    public interface Source {
        /**
         * The nearest lair whose beast is at home, or null.
         * The point is where the player should come to: best the way into the lair, else its middle.
         */
        Vec3 nearest(ServerLevel level, Vec3 at, double reach);
    }

    public static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    /** Lets the test client feel a lair inside the safe zone. */
    public static boolean everywhere;

    /** The nearest lair in reach over all sources; null as well inside the safe zone, where the light is at peace. */
    public static Vec3 nearest(ServerLevel level, Vec3 at) {
        if (SOURCES.isEmpty()) return null;
        WorldState state = WorldState.get(level.getServer());
        if (!everywhere && level.dimension() == Level.OVERWORLD && state.corePos != null
                && Border.distToCenter(state, at) < CoreManager.safeRadius(state, state.radius)) return null;
        Vec3 best = null;
        for (Source s : SOURCES) {
            Vec3 q = s.nearest(level, at, REACH);
            if (q != null && q.distanceTo(at) < REACH && (best == null || q.distanceToSqr(at) < best.distanceToSqr(at))) best = q;
        }
        return best;
    }

    /** 0 at the edge of its reach, 1 at the lair. */
    public static float strength(double distance) {
        return (float) Math.max(0, Math.min(1, 1 - distance / REACH));
    }

    private LairSense() {}
}
