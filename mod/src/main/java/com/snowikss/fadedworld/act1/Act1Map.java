package com.snowikss.fadedworld.act1;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The plan of the first place of act 1, without Minecraft: a small village of the light inside its barrier, the dark around it and the hut
 * with the scrap of shadow. Everything here is a placeholder. y = 0 is where feet stand, y = -1 is the ground. x goes east, z south.
 * tools/act1/Act1MapTest.java walks through it: every route, chest and hole in the barrier has to be reachable.
 */
public final class Act1Map {
    public enum Tile { AIR, GRASS, PATH, PLANKS, WALL, LOG, ROOF, GLASS, HEDGE, HAY, CHEST, POST, LAMP, HEART, HEART_BASE, GLOOM, TRUNK, CROWN, HUT, SCRAP }

    public record Spot(int x, int y, int z) {
        Spot up(int n) {
            return new Spot(x, y + n, z);
        }
    }

    /** The barrier stands at this distance; everything closer is the village. */
    public static final int RING = 30, EDGE = 62;
    /** Where the barrier has holes: see {@link #hole}. */
    public static final List<Spot> HOLES = List.of(new Spot(0, 0, 30), new Spot(-30, 0, -1), new Spot(21, 0, -21));
    public static final Spot START = new Spot(0, 0, 42), SCRAP = new Spot(0, 1, 47);

    /** Where the three shadows are lost in the dark wood. */
    public static final List<Spot> LOST = List.of(new Spot(-26, 0, 38), new Spot(-46, 0, 6), new Spot(41, 0, 21));

    public final Map<Spot, Tile> tiles = new LinkedHashMap<>();
    public final List<Spot> chests = new ArrayList<>(), lamps = new ArrayList<>();
    /** Where each villager walks, round and round. */
    public final List<Spot[]> routes = List.of(
            way(4, 4, -4, 4, -4, -4, 4, -4),
            way(0, 9, -10, 9, -12, 0, -4, 0),
            way(7, 1, 13, 1, 13, 15, 2, 15, 2, 9),
            way(-4, -7, -9, -17, 4, -14, 4, -7),
            way(10, -5, 22, -5, 22, 3, 12, 2),
            way(-6, 16, -18, 17, -23, 10, -22, 3, -12, 2));

    public static boolean inside(double x, double z) {
        return Math.hypot(x, z) < RING - 0.5;
    }

    public Act1Map() {
        Random r = new Random(1207);
        for (int x = -RING - 1; x <= RING + 1; x++) for (int z = -RING - 1; z <= RING + 1; z++) {
            long d = Math.round(Math.hypot(x, z));
            if (d <= RING) put(x, -1, z, Tile.GRASS);
            if (d == RING) for (int y = 0; y < 8; y++) if (y > 2 || !hole(x, z)) put(x, y, z, Tile.GLASS);
        }
        paths();
        // the heart of the village, lit for good
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(x, 0, z, Tile.HEART_BASE);
        put(0, 1, 0, Tile.HEART_BASE);
        put(0, 2, 0, Tile.HEART);

        house(-17, -11, 1, 0);
        house(16, -13, -1, 0);
        house(-17, 9, 1, 0);
        house(18, 9, -1, 0);
        house(0, -22, 0, 1);

        chest(-19, -13);
        chest(18, -15);
        chest(-19, 11);
        chest(20, 11);
        chest(-2, -24);
        chest(7, -3);
        chest(-7, 6);
        chest(4, 18);

        for (int[] l : new int[][]{{-11, -7}, {10, -8}, {-10, 13}, {11, 5}, {0, -16}, {24, -2}, {1, 22}}) lamp(l[0], l[1]);

        for (int[] h : new int[][]{{-7, 20}, {-8, 20}, {-9, 20}, {7, 21}, {8, 21}, {9, 21}, {-24, -4}, {-24, -5}, {-24, -6}, {24, -9}, {24, -10}, {9, 11}, {9, 12},
                {-7, -11}, {-7, -12}, {8, -19}, {9, -19}, {-10, -23}, {-11, -23}, {-25, 6}, {-25, 7}, {25, 4}, {25, 5}, {-14, 22}, {-15, 22}, {15, 21}, {16, 20}}) pile(h[0], h[1], Tile.HEDGE);
        for (int[] h : new int[][]{{6, -3}, {6, -2}, {-8, 6}, {-8, 7}, {3, 18}, {-3, 12}, {-3, 13}, {-14, -3}, {-15, -3}, {15, -3}, {16, -3}, {-7, -2}, {7, 7}}) pile(h[0], h[1], Tile.HAY);

        hut();
        for (int i = 0; i < 3000; i++) {
            int x = r.nextInt(EDGE * 2 + 1) - EDGE, z = r.nextInt(EDGE * 2 + 1) - EDGE, h = 4 + r.nextInt(4);
            double d = Math.hypot(x, z);
            if (d < RING + 5 || d > EDGE - 2 || Math.abs(x) < 7 && z > 0 || crowded(x, z) || LOST.stream().anyMatch(s -> Math.hypot(s.x - x, s.z - z) < 5)
                    || LandPlan.LANTERNS.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 4)
                    || x > 4 && x < 21 && z > 42 && z < 59) continue;
            for (int y = 0; y < h; y++) put(x, y, z, Tile.TRUNK);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = h - 1; y <= h + 1; y++) {
                if (Math.abs(dx) + Math.abs(dz) + Math.abs(y - h) * 2 <= 3 && !tiles.containsKey(new Spot(x + dx, y, z + dz))) put(x + dx, y, z + dz, Tile.CROWN);
            }
        }
    }

    public Tile at(int x, int y, int z) {
        Tile t = tiles.get(new Spot(x, y, z));
        return t != null ? t : y < 0 ? Tile.GLOOM : Tile.AIR;
    }

    private void put(int x, int y, int z, Tile t) {
        Spot s = new Spot(x, y, z);
        if (t == Tile.AIR) tiles.remove(s);
        else tiles.put(s, t);
    }

    /** Three holes in the barrier: in front of the hut, in the west and behind the north-eastern house. */
    static boolean hole(int x, int z) {
        return z > 0 && Math.abs(x) <= 1 || x < 0 && Math.abs(z + 1) <= 1 || x > 0 && z < 0 && Math.abs(x + z) <= 2;
    }

    /** The fourth one, which is not there at first: see LandPlan.CRACK. */
    static boolean cracks(int x, int z) {
        return x < 0 && z > 0 && Math.abs(x + z) <= 2;
    }

    private boolean crowded(int x, int z) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (at(x + dx, 0, z + dz) == Tile.TRUNK) return true;
        return false;
    }

    /** From one place in the dark to another the straight way may cut through the light: then the next point of the way round it, else null. */
    public static double[] around(double x, double z, double tx, double tz, double round) {
        double dx = tx - x, dz = tz - z, len2 = dx * dx + dz * dz;
        double k = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(x * dx + z * dz) / len2));
        if (Math.hypot(x + dx * k, z + dz * k) > RING + 1.8) return null;
        double a = Math.atan2(z, x), turn = Math.atan2(tz, tx) - a;
        turn = Math.atan2(Math.sin(turn), Math.cos(turn));
        a += Math.signum(turn) * Math.min(Math.abs(turn), 0.4);
        return new double[]{Math.cos(a) * round, Math.sin(a) * round};
    }

    private void paths() {
        for (Spot[] way : routes) for (int i = 0; i < way.length; i++) {
            Spot a = way[i], b = way[(i + 1) % way.length];
            int n = Math.max(1, Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)));
            for (int k = 0; k <= n; k++) put(a.x + Math.round((b.x - a.x) * k / (float) n), -1, a.z + Math.round((b.z - a.z) * k / (float) n), Tile.PATH);
        }
        for (int z = 5; z < RING; z++) put(0, -1, z, Tile.PATH);
    }

    /** Seven by seven: a way in towards (dx, dz), a narrow one out of the back wall. */
    private void house(int cx, int cz, int dx, int dz) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            boolean wall = Math.abs(x) == 3 || Math.abs(z) == 3, corner = Math.abs(x) == 3 && Math.abs(z) == 3;
            put(cx + x, -1, cz + z, Tile.PLANKS);
            boolean door = wall && !corner && (x == dx * 3 && z == dz * 3 || x == -dx * 3 && z == -dz * 3);
            if (wall) for (int y = door ? 2 : 0; y < 3; y++) put(cx + x, y, cz + z, corner ? Tile.LOG : Tile.WALL);
            put(cx + x, 3, cz + z, Tile.ROOF);
            if (Math.abs(x) < 3 && Math.abs(z) < 3) put(cx + x, 4, cz + z, Tile.ROOF);
        }
    }

    private void chest(int x, int z) {
        put(x, 0, z, Tile.CHEST);
        chests.add(new Spot(x, 0, z));
    }

    private void lamp(int x, int z) {
        put(x, 0, z, Tile.POST);
        put(x, 1, z, Tile.POST);
        put(x, 2, z, Tile.LAMP);
        lamps.add(new Spot(x, 2, z));
    }

    private void pile(int x, int z, Tile t) {
        put(x, 0, z, t);
        put(x, 1, z, t);
    }

    private void hut() {
        for (int x = -4; x <= 4; x++) for (int z = 43; z <= 50; z++) {
            boolean wall = Math.abs(x) == 4 || z == 50 || z == 43;
            put(x, -1, z, Tile.HUT);
            if (wall && !(z == 43 && Math.abs(x) <= 1)) for (int y = 0; y < 4; y++) put(x, y, z, Tile.HUT);
            put(x, 4, z, Tile.HUT);
        }
        put(SCRAP.x, 0, SCRAP.z, Tile.HUT);
        put(SCRAP.x, 1, SCRAP.z, Tile.SCRAP);
    }

    private static Spot[] way(int... xz) {
        Spot[] out = new Spot[xz.length / 2];
        for (int i = 0; i < out.length; i++) out[i] = new Spot(xz[i * 2], 0, xz[i * 2 + 1]);
        return out;
    }
}
