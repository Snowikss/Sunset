package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;
import com.snowikss.fadedworld.act1.TerritoryBrain.Kind;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The land around the barrier as {@link TerritoryBrain} sees it, without Minecraft: what can be taken, what stands in the way, where the Gardener goes. */
public final class LandPlan {
    public static final int GRID = 32, GOAL = 60;
    /** What one thing carried home gives the land, in cells. */
    public static final double FOOD = 3;
    public static final Cell HALL = new Cell(0, 11);
    /** The lanterns of the light out in the dark. */
    public static final List<Spot> LANTERNS = List.of(new Spot(-18, 2, 37), new Spot(20, 2, 38), new Spot(-37, 2, 22));
    /** So much land taken: the barrier draws back once more. */
    private static final int[] RETREATS = {14, 26, 38, 50};
    public static final Cell CRACK_LAND = new Cell(-7, 6);
    /** Things hidden in the land: they come to light with it. */
    public static final Map<String, Cell> CACHES = Map.of("a", new Cell(-5, 9), "b", new Cell(4, 10), "c", new Cell(-3, 13), "d", new Cell(6, 7));

    public static TerritoryBrain.Settings settings() {
        return new TerritoryBrain.Settings(GRID, GRID, 4, 100, 50, 2, 1.6, 0.25, 1, 0.5, 3, 5, 3.2, 20, 60, 1, 0.05, 0.6, 0.5, 0.25);
    }

    /** Where the barrier stands when so much land is ours. It never comes back. */
    public static int ring(int taken) {
        int r = Act1Map.WIDE;
        for (int n : RETREATS) if (taken >= n) r -= Act1Map.STEP;
        return Math.max(Act1Map.RING, r);
    }

    public static Map<Cell, Kind> kinds(int ring) {
        Map<Cell, Kind> out = new HashMap<>();
        for (int x = -GRID / 2; x < GRID / 2; x++) for (int z = -GRID / 2; z < GRID / 2; z++) {
            double d = Math.hypot(x * 4 + 2, z * 4 + 2);
            if (d < ring + 3 || d > Act1Map.EDGE - 1) out.put(new Cell(x, z), Kind.BLOCKED);
        }
        return out;
    }

    public static TerritoryBrain create(int ring) {
        TerritoryBrain b = new TerritoryBrain(settings(), GRID, GRID, HALL, kinds(ring));
        CACHES.forEach(b::addCache);
        return b;
    }

    public static Cell cell(Spot s) {
        return new Cell(Math.floorDiv(s.x(), 4), Math.floorDiv(s.z(), 4));
    }

    public static UUID id(int lantern) {
        return new UUID(1, lantern);
    }

    /** The edge of our land where she works: first towards the barrier, then wherever the edge is closest to home. */
    public static Cell front(TerritoryBrain b) {
        boolean open = b.isCaptured(CRACK_LAND);
        Cell to = open ? HALL : CRACK_LAND, best = HALL;
        double far = Double.MAX_VALUE;
        for (int x = b.minX() + 1; x < b.minX() + GRID - 1; x++) for (int z = b.minZ() + 1; z < b.minZ() + GRID - 1; z++) {
            Cell c = new Cell(x, z);
            if (!b.isCaptured(c) || !b.isConnected(c) || !edge(b, c)) continue;
            double d = Math.hypot(x - to.x(), z - to.z());
            if (d < far) {
                far = d;
                best = c;
            }
        }
        return best;
    }

    private static boolean edge(TerritoryBrain b, Cell c) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Cell n = new Cell(c.x() + d[0], c.z() + d[1]);
            if (b.kind(n) != Kind.BLOCKED && !b.isCaptured(n)) return true;
        }
        return false;
    }

    /** Whether a lit lantern burns our land now. */
    public static boolean burns(TerritoryBrain b, Spot lantern) {
        Cell c = cell(lantern);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            if (Math.hypot(x, z) < 3.8 && Math.abs(c.x() + x) < GRID / 2 && Math.abs(c.z() + z) < GRID / 2 && b.isCaptured(new Cell(c.x() + x, c.z() + z))) return true;
        }
        return false;
    }

    private LandPlan() {}
}
