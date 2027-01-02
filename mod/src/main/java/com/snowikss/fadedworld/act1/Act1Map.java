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
public class Act1Map {
    /** A house: its middle, and where its front looks. */
    public record Home(int x, int z, int dx, int dz) {}

    /** A thing with a model of its own (the kinds of CandleHouseBlock): its middle, and where its front looks. */
    public record Prop(int kind, int x, int z, int dx, int dz) {
        /** A place on it, counted from its middle when it looks north, on the map. */
        int[] at(int side, int back) {
            return new int[]{x - dz * side - dx * back, z + dx * side - dz * back};
        }
    }

    public enum Tile { AIR, GRASS, PATH, PLANKS, WALL, LOG, ROOF, GLASS, HEDGE, HAY, CHEST, POST, LAMP, HEART, HEART_BASE, GLOOM, TRUNK, CROWN, HUT, SCRAP, MEMORY, MEMORY_TOP, PROP }

    public record Spot(int x, int y, int z) {
        Spot up(int n) {
            return new Spot(x, y + n, z);
        }
    }

    /** Everything closer than RING is the village. The barrier stands at WIDE at first and gives way to RING, STEP blocks at a time. */
    public static final int RING = 30, WIDE = 38, STEP = 2, EDGE = 62;
    public static final Spot START = new Spot(0, 0, 42), SCRAP = new Spot(0, 1, 47);

    /** Where the three shadows are lost in the dark wood. */
    public static final List<Spot> LOST = List.of(new Spot(-26, 0, 38), new Spot(-46, 0, 6), new Spot(41, 0, 21));

    public final Map<Spot, Tile> tiles = new LinkedHashMap<>();
    public final List<Home> houses = new ArrayList<>();
    public final List<Prop> props = new ArrayList<>();
    public final List<Spot> chests = new ArrayList<>(), lamps = new ArrayList<>();
    /** Where each villager walks, round and round. */
    public final List<Spot[]> routes = new ArrayList<>();
    /** The place in the village that is the same every time. */
    public static final Spot MEMORY = new Spot(-8, 0, -8);

    public static boolean inside(double x, double z) {
        return Math.hypot(x, z) < RING - 0.5;
    }

    /** On the lit side of a barrier that stands at this distance. */
    public static boolean within(double x, double z, int ring) {
        return Math.hypot(x, z) < ring - 0.5;
    }

    /** Whether the barrier is solid here. */
    public static boolean glass(int x, int y, int z, int ring, boolean cracked) {
        return Math.round(Math.hypot(x, z)) == ring && y >= 0 && y < 8 && (y > 2 || !hole(x, z) && !(cracked && cracks(x, z)));
    }

    /** The middles of the holes: in front of the hut, in the west, in the north-east, and the one that is torn later. */
    public static List<Spot> holes(int ring, boolean cracked) {
        int k = (int) Math.round(ring * Math.sqrt(0.5));
        List<Spot> out = new ArrayList<>(List.of(new Spot(0, 0, ring), new Spot(-ring, 0, -1), new Spot(k, 0, -k)));
        if (cracked) out.add(new Spot(-k, 0, k));
        return out;
    }

    /** How far from the middle the shadows walk round the light. */
    public static double round(int ring) {
        return Math.min(ring + 3.5, 40.4);
    }

    /** What grows on the lit meadow between the village and the barrier. */
    public static Garden.Plant meadow(int x, int z, int ring) {
        if (Math.hypot(x, z) > ring - 1.6 || Math.abs(x) < 2 && z > 0) return null;
        int n = Math.floorMod(x * 734287 + z * 912931 + x * z * 31, 97);
        double wild = Math.sin(x * 0.31 + 1) + Math.cos(z * 0.27) + Math.sin((x + z) * 0.17);
        if (n < 4 + 9 * Math.max(0, wild)) return new Garden.Plant[]{Garden.Plant.DAISY, Garden.Plant.POPPY, Garden.Plant.CORNFLOWER, Garden.Plant.DANDELION}[Math.floorMod((int) Math.floor(Math.atan2(z, x) * 3), 4)];
        return n < 34 + 9 * wild ? n % 9 == 0 ? Garden.Plant.FERN : Garden.Plant.GRASS : null;
    }

    /** Nothing yet: for RaidLand, which fills it by itself. */
    Act1Map(boolean nothing) {}

    /** The village of the first day. */
    public Act1Map() {
        this(0, 0);
    }

    /** Another village for every number except 0; the barrier, its holes, the dark wood and the hut stay. */
    public Act1Map(int seed, int hard) {
        Random r = new Random(1207);
        for (int x = -RING - 1; x <= RING + 1; x++) for (int z = -RING - 1; z <= RING + 1; z++) {
            long d = Math.round(Math.hypot(x, z));
            if (d <= RING) put(x, -1, z, Tile.GRASS);
        }
        // the heart of the village, lit for good
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) put(x, 0, z, Tile.HEART_BASE);
        put(0, 1, 0, Tile.HEART_BASE);
        put(0, 2, 0, Tile.HEART);

        if (seed == 0 || !village(new Random(seed), hard)) classic();
        paths();
        furnish(new Random(seed * 17L + 3));

        hut();
        for (int i = 0; i < 3000; i++) {
            int x = r.nextInt(EDGE * 2 + 1) - EDGE, z = r.nextInt(EDGE * 2 + 1) - EDGE, h = 4 + r.nextInt(4);
            double d = Math.hypot(x, z);
            if (d < WIDE + 4 || d > EDGE - 2 || Math.abs(x) < 7 && z > 0 || crowded(x, z) || LOST.stream().anyMatch(s -> Math.hypot(s.x - x, s.z - z) < 5)
                    || java.util.stream.Stream.of(new Spot(-18, 2, 37), new Spot(20, 2, 38), new Spot(-37, 2, 22)).anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 4)
                    || Math.abs(x) > 4 && Math.abs(x) < 21 && z > 42 && z < 59) continue;
            for (int y = 0; y < h; y++) put(x, y, z, Tile.TRUNK);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = h - 1; y <= h + 1; y++) {
                if (Math.abs(dx) + Math.abs(dz) + Math.abs(y - h) * 2 <= 3 && !tiles.containsKey(new Spot(x + dx, y, z + dz))) put(x + dx, y, z + dz, Tile.CROWN);
            }
        }
    }

    private void classic() {
        routes.addAll(List.of(
            way(4, 4, -4, 4, -4, -4, 4, -4),
            way(0, 9, -10, 9, -12, 0, -4, 0),
            way(7, 1, 13, 1, 13, 15, 2, 15, 2, 9),
            way(-4, -7, -9, -17, 4, -14, 4, -7),
            way(10, -5, 22, -5, 22, 3, 12, 2),
            way(-6, 16, -18, 17, -23, 10, -22, 3, -12, 2)));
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
    }

    // ------------------------------------------------------------------ a village from a number

    private boolean village(Random r, int hard) {
        Map<Spot, Tile> empty = new LinkedHashMap<>(tiles);
        for (int i = 0; i < 400; i++) {
            if (attempt(r, hard)) return true;
            tiles.clear();
            tiles.putAll(empty);
            chests.clear();
            lamps.clear();
            houses.clear();
            routes.clear();
        }
        return false;
    }

    /** The straight ways from the four holes to the middle stay open. */
    private static boolean lane(int x, int z, int wide) {
        return z > 0 && Math.abs(x) <= wide || x < 0 && Math.abs(z + 1) <= wide || x > 0 && z < 0 && Math.abs(x + z) <= wide * 3 / 2 || x < 0 && z > 0 && Math.abs(x + z) <= wide * 3 / 2;
    }

    private boolean free(int x, int z) {
        return at(x, 0, z) == Tile.AIR && at(x, 1, z) == Tile.AIR;
    }

    private boolean roomy(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!free(x + dx, z + dz)) return false;
        return Math.hypot(x, z) < RING - 3;
    }

    private boolean attempt(Random r, int hard) {
        put(MEMORY.x, 0, MEMORY.z, Tile.MEMORY);
        put(MEMORY.x, 1, MEMORY.z, Tile.MEMORY_TOP);
        List<int[]> homes = new ArrayList<>();
        int want = hard >= 3 ? 6 : 5;
        for (int i = 0; i < 400 && homes.size() < want; i++) {
            int x = r.nextInt(47) - 23, z = r.nextInt(47) - 23;
            if (Math.hypot(Math.abs(x) + 3, Math.abs(z) + 3) > RING - 2.5 || Math.max(Math.abs(x), Math.abs(z)) < 8 || lane(x, z, 5)
                    || Math.max(Math.abs(x - MEMORY.x), Math.abs(z - MEMORY.z)) < 6 || homes.stream().anyMatch(h -> Math.max(Math.abs(h[0] - x), Math.abs(h[1] - z)) < 9)) continue;
            homes.add(new int[]{x, z});
            boolean east = Math.abs(x) > Math.abs(z);
            house(x, z, east ? -Integer.signum(x) : 0, east ? 0 : -Integer.signum(z));
            chest(x + (r.nextBoolean() ? 2 : -2), z + (r.nextBoolean() ? 2 : -2));
        }
        if (homes.size() < want) return false;
        for (int i = 0; i < 300 && lamps.size() < 7 + hard / 2; i++) {
            int x = r.nextInt(53) - 26, z = r.nextInt(53) - 26;
            if (!roomy(x, z) || lane(x, z, 1) || Math.hypot(x, z) < 8 || lamps.stream().anyMatch(l -> Math.hypot(l.x - x, l.z - z) < 11)) continue;
            lamp(x, z);
        }
        for (int i = 0; i < 300 && chests.size() < want + 3; i++) {
            int x = r.nextInt(49) - 24, z = r.nextInt(49) - 24;
            if (!roomy(x, z) || lane(x, z, 2) || Math.hypot(x, z) < 6 || chests.stream().anyMatch(c -> Math.hypot(c.x - x, c.z - z) < 7)) continue;
            chest(x, z);
        }
        java.util.Set<Long> steps = new java.util.HashSet<>();
        int walkers = 6 + hard;
        for (int i = 0; i < walkers; i++) {
            boolean found = false;
            for (int t = 0; t < 200 && !found; t++) {
                double a = (i + r.nextDouble()) * Math.PI * 2 / walkers, far = 5 + r.nextDouble() * 13, turn = r.nextDouble() * 7;
                Spot[] way = new Spot[3 + r.nextInt(3)];
                for (int k = 0; k < way.length; k++) {
                    double b = turn + k * Math.PI * 2 / way.length, wide = 4 + r.nextDouble() * 5;
                    way[k] = new Spot((int) Math.round(Math.cos(a) * far + Math.cos(b) * wide), 0, (int) Math.round(Math.sin(a) * far + Math.sin(b) * wide));
                }
                found = clear(way, steps, false);
                if (!found) continue;
                clear(way, steps, true);
                routes.add(way);
            }
            if (!found) return false;
        }
        for (int i = 0, n = 0; i < 400 && n < 16; i++) {
            int x = r.nextInt(53) - 26, z = r.nextInt(53) - 26, dx = r.nextInt(2), long_ = 1 + r.nextInt(3);
            boolean ok = true;
            for (int k = -1; k <= long_; k++) ok &= roomy(x + dx * k, z + (1 - dx) * k) && !lane(x + dx * k, z + (1 - dx) * k, 1) && !steps.contains(key(x + dx * k, z + (1 - dx) * k));
            if (!ok || Math.hypot(x, z) < 5) continue;
            Tile t = r.nextInt(3) == 0 ? Tile.HAY : Tile.HEDGE;
            for (int k = 0; k < long_; k++) pile(x + dx * k, z + (1 - dx) * k, t);
            n++;
        }
        return whole();
    }

    private static long key(int x, int z) {
        return (x + 1000L) * 10000 + z + 1000;
    }

    /** Nothing stands on the round of a villager, not even a corner beside it. */
    private boolean clear(Spot[] way, java.util.Set<Long> steps, boolean mark) {
        for (int i = 0; i < way.length; i++) {
            Spot a = way[i], b = way[(i + 1) % way.length];
            if (Math.hypot(a.x, a.z) > RING - 4) return false;
            int n = Math.max(1, Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)));
            for (int k = 0; k <= n; k++) {
                int x = a.x + Math.round((b.x - a.x) * k / (float) n), z = a.z + Math.round((b.z - a.z) * k / (float) n);
                if (mark) steps.add(key(x, z));
                else if (!roomy(x, z)) return false;
            }
        }
        return true;
    }

    /** Every hole, chest, lamp, round and the one old place can be walked to. */
    private boolean whole() {
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        q.add(new int[]{3, 3});
        seen.add(key(3, 3));
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : sides) {
                int x = c[0] + d[0], z = c[1] + d[1];
                if (inside(x, z) && free(x, z) && seen.add(key(x, z))) q.add(new int[]{x, z});
            }
        }
        List<Spot> near = new ArrayList<>(chests);
        near.addAll(lamps);
        near.add(MEMORY);
        for (Spot s : near) if (java.util.Arrays.stream(sides).noneMatch(d -> seen.contains(key(s.x + d[0], s.z + d[1])))) return false;
        for (Spot[] way : routes) for (Spot s : way) if (!seen.contains(key(s.x, s.z))) return false;
        for (int[] h : new int[][]{{0, 29}, {-29, -1}, {20, -20}, {-20, 20}}) if (!seen.contains(key(h[0], h[1]))) return false;
        return chests.size() >= 7 && lamps.size() >= 6;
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

    /** The fourth one, which is not there at first: it is torn later. */
    static boolean cracks(int x, int z) {
        return x < 0 && z > 0 && Math.abs(x + z) <= 2;
    }

    private boolean crowded(int x, int z) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (at(x + dx, 0, z + dz) == Tile.TRUNK) return true;
        return false;
    }

    /** From one place in the dark to another the straight way may cut through the light: then the next point of the way round it, else null. */
    public static double[] around(double x, double z, double tx, double tz, int ring) {
        double dx = tx - x, dz = tz - z, len2 = dx * dx + dz * dz;
        double k = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(x * dx + z * dz) / len2));
        if (Math.hypot(x + dx * k, z + dz * k) > ring + 1.8) return null;
        double a = Math.atan2(z, x), turn = Math.atan2(tz, tx) - a;
        turn = Math.atan2(Math.sin(turn), Math.cos(turn));
        a += Math.signum(turn) * Math.min(Math.abs(turn), 0.25);
        return new double[]{Math.cos(a) * round(ring), Math.sin(a) * round(ring)};
    }

    static final int TREE = 8, STALL = 9, HIVES = 10, CART = 11, LAUNDRY = 12, GARLAND = 13, BENCH = 14;
    /** Kind, how many, how near the heart and how far from it. */
    private static final int[][] THINGS = {{STALL, 1, 6, 11}, {GARLAND, 3, 6, 11}, {BENCH, 3, 5, 12}, {TREE, 5, 7, 24}, {STALL, 1, 9, 22}, {CART, 2, 6, 22}, {HIVES, 2, 12, 24}, {LAUNDRY, 2, 9, 24}, {GARLAND, 2, 11, 23}};

    /** What a thing is solid with: side, back, height. */
    static int[][] body(int kind) {
        return switch (kind) {
            case TREE -> new int[][]{{0, 0, 2}};
            case STALL -> new int[][]{{-1, -1, 1}, {0, -1, 1}, {1, -1, 1}, {-1, 0, 1}, {0, 0, 1}, {1, 0, 1}, {-1, 1, 2}, {0, 1, 2}, {1, 1, 2}};
            case CART -> new int[][]{{-1, -1, 1}, {0, -1, 1}, {1, -1, 1}, {-1, 0, 1}, {0, 0, 1}, {1, 0, 1}, {-1, 1, 1}, {0, 1, 1}, {1, 1, 1}};
            case LAUNDRY -> new int[][]{{-2, 0, 2}, {2, 0, 2}};
            case GARLAND -> new int[][]{{-3, 0, 3}, {3, 0, 3}};
            default -> new int[][]{{-1, 0, 1}, {0, 0, 1}, {1, 0, 1}};
        };
    }

    /** Things to look at, and to hide behind. They never take a way from anybody. */
    private void furnish(Random r) {
        java.util.Set<Long> steps = new java.util.HashSet<>();
        for (Spot[] way : routes) clear(way, steps, true);
        for (int[] t : THINGS) for (int i = 0, n = 0; i < 500 && n < t[1]; i++) {
            double a = r.nextDouble() * Math.PI * 2, far = t[2] + r.nextDouble() * (t[3] - t[2]);
            int x = (int) Math.round(Math.cos(a) * far), z = (int) Math.round(Math.sin(a) * far);
            boolean east = Math.abs(x) > Math.abs(z);
            int dx = east ? -Integer.signum(x) : 0, dz = east ? 0 : -Integer.signum(z);        // it looks at the heart
            if ((t[0] == CART || t[0] == LAUNDRY || t[0] == TREE) && r.nextBoolean()) {
                int k = dx;
                dx = -dz;
                dz = k;
            }
            Prop p = new Prop(t[0], x, z, dx, dz);
            if (!fits(p, steps)) continue;
            Tile of = t[0] == TREE || t[0] == LAUNDRY || t[0] == GARLAND ? Tile.POST : Tile.PROP;
            for (int[] b : body(p.kind)) {
                int[] c = p.at(b[0], b[1]);
                for (int y = 0; y < b[2]; y++) put(c[0], y, c[1], of);
            }
            if (!whole()) {
                for (int[] b : body(p.kind)) {
                    int[] c = p.at(b[0], b[1]);
                    for (int y = 0; y < b[2]; y++) put(c[0], y, c[1], Tile.AIR);
                }
                continue;
            }
            props.add(p);
            n++;
        }
    }

    private boolean fits(Prop p, java.util.Set<Long> steps) {
        for (int[] b : body(p.kind)) {
            int[] c = p.at(b[0], b[1]);
            if (!roomy(c[0], c[1]) || lane(c[0], c[1], 1) || steps.contains(key(c[0], c[1])) || Math.hypot(c[0], c[1]) < 5) return false;
        }
        if (p.kind == LAUNDRY || p.kind == GARLAND) for (int k = -4; k <= 4; k++) {
            int[] c = p.at(k, 0);
            if (!free(c[0], c[1])) return false;
        }
        int wide = p.kind == TREE || p.kind == STALL ? 8 : p.kind == GARLAND || p.kind == LAUNDRY ? 7 : 6;
        for (Home h : houses) if (Math.max(Math.abs(h.x - p.x), Math.abs(h.z - p.z)) < wide) return false;
        for (Spot s : lamps) if (Math.hypot(s.x - p.x, s.z - p.z) < 3.5) return false;
        for (Spot s : chests) if (Math.hypot(s.x - p.x, s.z - p.z) < 3) return false;
        for (Prop o : props) if (Math.hypot(o.x - p.x, o.z - p.z) < (o.kind == p.kind ? 8 : 5)) return false;
        return Math.hypot(MEMORY.x - p.x, MEMORY.z - p.z) > 5;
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
        houses.add(new Home(cx, cz, dx, dz));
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
