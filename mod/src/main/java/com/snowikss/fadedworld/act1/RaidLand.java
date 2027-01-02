package com.snowikss.fadedworld.act1;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The land of a raid, without Minecraft: a village of the Light among hills, woods, fields and a river, another one for every number.
 * Heights are where the feet stand, over GROUND. Lamps stand only along the roads, far enough from each other that the dark runs between them;
 * tools/act1/RaidLandTest.java walks to every chest through the dark and draws the land.
 */
public final class RaidLand extends Act1Map {
    /** The border of the land, and the half of the square that is built. */
    public static final int REACH = 90, SIDE = 95;
    public enum Skin { GRASS, MEADOW, MOSS, WOODS, ROAD, STONES, PAVED, RIM, SOIL, SAND, BED, FLOOR, ROCK }
    /** What only looks like something: the village does not see it and nobody stumbles over it, but for the trees, rocks and rails. */
    public enum Deco { WATER, DECK, RAIL, STONE, MOSSY, OAK_LOG, BIRCH_LOG, DARK_LOG, OAK, BIRCH, DARK, BLOSSOM,
        GRASS, TALL, TALL_TOP, FERN, FERN_TOP, WHEAT, SUN, SUN_TOP, DAISY, POPPY, CORNFLOWER, DANDELION, ALLIUM, TULIP, LILAC, LILAC_TOP, ROSE, ROSE_TOP, MUSHROOM, LILY, STEP;
        public boolean solid() {
            return this != WATER && ordinal() <= BLOSSOM.ordinal();
        }
    }

    public static final Spot IN = new Spot(0, 0, 84), OLD = new Spot(-36, 0, -30);

    public final Map<Spot, Deco> deco = new HashMap<>();
    /** Everybody who knocks at the same number comes to the same land. */
    public final int seed;
    private final int[][] h = new int[SIDE * 2 + 1][SIDE * 2 + 1];
    private final Skin[][] skin = new Skin[SIDE * 2 + 1][SIDE * 2 + 1];
    private final boolean[][] kept = new boolean[SIDE * 2 + 1][SIDE * 2 + 1];
    private final double[][] road = new double[SIDE * 2 + 1][SIDE * 2 + 1];
    private final List<List<double[]>> roads = new ArrayList<>();
    private final double[] wave = new double[4];
    private final Random r;

    public RaidLand(int seed, int hard) {
        super(true);
        this.seed = seed;
        r = new Random(seed * 7907L + 11);
        for (int i = 0; i < 4; i++) wave[i] = r.nextDouble() * 7;
        for (Skin[] s : skin) Arrays.fill(s, Skin.GRASS);
        lay();
        hills();
        square();
        for (int i = 0; i < roads.size(); i++) street(i);
        ease();
        paint();
        bridges();
        old();
        lamps();
        goods(hard);
        rounds(hard);
        fields();
        woods();
        steps();
        furnish();
        meadows();
    }

    // ------------------------------------------------------------------ what stands where

    private static boolean in(int x, int z) {
        return Math.abs(x) <= SIDE && Math.abs(z) <= SIDE;
    }

    public int height(int x, int z) {
        return in(x, z) ? h[x + SIDE][z + SIDE] : 8;
    }

    /** The middle of a road, a point for every half a block: 0 comes from the way in. */
    public List<double[]> way(int i) {
        return roads.get(i);
    }

    public Skin skin(int x, int z) {
        return in(x, z) ? skin[x + SIDE][z + SIDE] : Skin.WOODS;
    }

    private void skin(int x, int z, Skin s) {
        if (in(x, z)) skin[x + SIDE][z + SIDE] = s;
    }

    private double road(int x, int z) {
        return in(x, z) ? road[x + SIDE][z + SIDE] : 99;
    }

    /** With y from the ground at that place. */
    private void set(int x, int y, int z, Tile t) {
        Spot s = new Spot(x, height(x, z) + y, z);
        deco.remove(s);
        tiles.put(s, t);
    }

    private void put(int x, int y, int z, Deco d) {
        Spot s = new Spot(x, y, z);
        if (!tiles.containsKey(s)) deco.put(s, d);
    }

    @Override
    public Tile at(int x, int y, int z) {
        Tile t = tiles.get(new Spot(x, height(x, z) + y, z));
        return t != null ? t : y < 0 ? Tile.GRASS : Tile.AIR;
    }

    /** Somebody can stand here. */
    public boolean free(int x, int z) {
        int y = height(x, z);
        for (int k = 0; k < 2; k++) {
            Spot s = new Spot(x, y + k, z);
            Deco d = deco.get(s);
            if (tiles.containsKey(s) || d != null && d.solid()) return false;
        }
        return true;
    }

    private boolean roomy(int x, int z, int wide) {
        for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) if (!free(x + a, z + b) || kept[x + a + SIDE][z + b + SIDE] || height(x + a, z + b) != height(x, z) || water(x + a, z + b)) return false;
        return true;
    }

    public boolean water(int x, int z) {
        return deco.get(new Spot(x, 0, z)) == Deco.WATER;
    }

    // ------------------------------------------------------------------ the lie of the land

    private static double smooth(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private double hash(int x, int z, int k) {
        long n = x * 374761393L + z * 668265263L + k * 2147483647L + seed * 1274126177L;
        n = (n ^ n >>> 13) * 1274126177L;
        return ((n ^ n >>> 16) & 0xFFFFF) / (double) 0xFFFFF;
    }

    private double noise(double x, double z, int k) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = smooth(0, 1, x - ix), fz = smooth(0, 1, z - iz);
        double a = hash(ix, iz, k) * (1 - fx) + hash(ix + 1, iz, k) * fx, b = hash(ix, iz + 1, k) * (1 - fx) + hash(ix + 1, iz + 1, k) * fx;
        return a * (1 - fz) + b * fz;
    }

    /** How far from the middle of the river; it runs from north to south, east of the square. */
    private double river(double x, double z) {
        double at = 33 + 9 * Math.sin(z / 24 + wave[0]) + 4 * Math.sin(z / 10 + wave[1]), slope = 9 / 24.0 * Math.cos(z / 24 + wave[0]) + 4 / 10.0 * Math.cos(z / 10 + wave[1]);
        return (x - at) / Math.sqrt(1 + slope * slope);
    }

    /** The roads: from the way in to the square, four more out of it, and one that joins those of the west. */
    private void lay() {
        double[] to = {90, 138 + r.nextInt(14), 186 + r.nextInt(16), 250 + r.nextInt(26), 350 + r.nextInt(24)};
        for (int i = 0; i < to.length; i++) {
            double a = Math.toRadians(to[i]), far = i == 0 ? 88 : 54 + r.nextInt(9), bend = i == 0 ? 4 : 3 + r.nextDouble() * 4, turn = r.nextDouble() * 7;
            List<double[]> way = new ArrayList<>();
            for (double d = 6; d <= far; d += 0.5) {
                double off = bend * Math.sin(d / 13 + turn) * smooth(8, 24, d) * (i == 0 ? 1 - smooth(66, 82, d) : 1);
                way.add(new double[]{Math.cos(a) * d - Math.sin(a) * off, Math.sin(a) * d + Math.cos(a) * off});
            }
            roads.add(way);
        }
        List<double[]> ring = new ArrayList<>();
        double wide = 33 + r.nextInt(5);
        for (double a = 92; a <= to[3]; a += 0.7) {
            double d = wide + 3 * Math.sin(a / 17 + wave[2]);
            ring.add(new double[]{Math.cos(Math.toRadians(a)) * d, Math.sin(Math.toRadians(a)) * d});
        }
        roads.add(ring);
        for (double[] row : road) Arrays.fill(row, 99);
        for (List<double[]> way : roads) for (double[] p : way) for (int x = (int) p[0] - 14; x <= p[0] + 14; x++) for (int z = (int) p[1] - 14; z <= p[1] + 14; z++) {
            if (in(x, z)) road[x + SIDE][z + SIDE] = Math.min(road[x + SIDE][z + SIDE], Math.hypot(x - p[0], z - p[1]));
        }
    }

    private void hills() {
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            double d = Math.hypot(x, z), near = Math.abs(river(x, z));
            double y = 1.4 + 5.2 * noise(x / 27.0, z / 27.0, 1) + 1.6 * noise(x / 9.0, z / 9.0, 2);
            y += (y - 4) * 0.5 * smooth(30, 55, d);
            y = 3 + (y - 3) * smooth(10, 26, d);
            y += smooth(60, 90, d) * (4 + 10 * noise(x / 19.0, z / 19.0, 3)) * smooth(3, 16, road(x, z));
            y = 3 + (y - 3) * smooth(6, 20, Math.hypot(x - IN.x(), z - REACH));       // the way in lies even
            y = Math.min(y, 1 + Math.max(0, near - 4.5) * 0.55);
            h[x + SIDE][z + SIDE] = near < 1.5 ? -1 : near < 3.2 ? 0 : Math.max(1, (int) Math.round(y));
            if (near < 3.2) kept[x + SIDE][z + SIDE] = true;
        }
    }

    private void level(int cx, int cz, int wide, int y) {
        for (int x = cx - wide; x <= cx + wide; x++) for (int z = cz - wide; z <= cz + wide; z++) {
            h[x + SIDE][z + SIDE] = y;
            kept[x + SIDE][z + SIDE] = true;
        }
    }

    /** No step is higher than one block, but for the banks of the river and the steep woods at the border. */
    private void ease() {
        for (int k = 0; k < 24; k++) for (int x = -SIDE + 1; x < SIDE; x++) for (int z = -SIDE + 1; z < SIDE; z++) {
            if (kept[x + SIDE][z + SIDE]) continue;
            int least = 99;
            for (int[] d : SIDES) least = Math.min(least, Math.max(1, height(x + d[0], z + d[1])));
            h[x + SIDE][z + SIDE] = Math.min(height(x, z), least + 1);
        }
        for (boolean[] row : kept) Arrays.fill(row, false);
        for (Home one : houses) for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) kept[one.x() + a + SIDE][one.z() + b + SIDE] = true;
    }

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    // ------------------------------------------------------------------ the village

    private void square() {
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) if (Math.hypot(x, z) < 11.5) {
            h[x + SIDE][z + SIDE] = 3;
            kept[x + SIDE][z + SIDE] = true;
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, Tile.HEART_BASE);
        set(0, 1, 0, Tile.HEART_BASE);
        set(0, 2, 0, Tile.HEART);
    }

    /** Houses on both sides of a road, with their faces to it. */
    private void street(int which) {
        List<double[]> way = roads.get(which);
        for (int side = -1; side <= 1; side += 2) {
            double next = which == 5 ? 8 + r.nextInt(8) : 15 + r.nextInt(5);
            for (int i = 1; i < way.size() - 1; i++) {
                double[] p = way.get(i), q = way.get(i - 1);
                double dx = p[0] - q[0], dz = p[1] - q[1], n = Math.hypot(dx, dz);
                next -= n;
                if (next > 0 || which == 0 && i > way.size() * 0.72) continue;
                double out = 7.2 + r.nextDouble() * 2;
                int x = (int) Math.round(p[0] - dz / n * side * out), z = (int) Math.round(p[1] + dx / n * side * out);
                if (!site(x, z)) continue;
                double fx = p[0] - x, fz = p[1] - z;
                boolean east = Math.abs(fx) > Math.abs(fz);
                home(x, z, east ? (int) Math.signum(fx) : 0, east ? 0 : (int) Math.signum(fz));
                next = 13 + r.nextInt(7);
            }
        }
    }

    private boolean site(int x, int z) {
        if (Math.hypot(x, z) < 18 || Math.hypot(x, z) > 68 || Math.hypot(x - OLD.x(), z - OLD.z()) < 12) return false;
        int low = 99, high = -99;
        for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) {
            if (Math.abs(river(x + a, z + b)) < 5 || road(x + a, z + b) < 1.8 || kept[x + a + SIDE][z + b + SIDE]) return false;
            low = Math.min(low, height(x + a, z + b));
            high = Math.max(high, height(x + a, z + b));
        }
        return high - low <= 3;
    }

    private void home(int cx, int cz, int dx, int dz) {
        int low = 99;
        for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) low = Math.min(low, height(cx + a, cz + b));
        level(cx, cz, 4, low);
        houses.add(new Home(cx, cz, dx, dz));
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            boolean wall = Math.abs(x) == 3 || Math.abs(z) == 3, corner = Math.abs(x) == 3 && Math.abs(z) == 3;
            skin(cx + x, cz + z, Skin.FLOOR);
            boolean door = wall && !corner && (x == dx * 3 && z == dz * 3 || x == -dx * 3 && z == -dz * 3);
            if (wall) for (int y = door ? 2 : 0; y < 3; y++) set(cx + x, y, cz + z, corner ? Tile.LOG : Tile.WALL);
            set(cx + x, 3, cz + z, Tile.ROOF);
            if (Math.abs(x) < 3 && Math.abs(z) < 3) set(cx + x, 4, cz + z, Tile.ROOF);
        }
    }

    private void paint() {
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            if (skin(x, z) == Skin.FLOOR) continue;
            double d = Math.hypot(x, z), near = Math.abs(river(x, z)), way = road(x, z), n = noise(x / 6.0, z / 6.0, 5), fine = hash(x, z, 6);
            if (near < 3.2) {
                skin(x, z, Skin.BED);
                for (int y = height(x, z); y <= 0; y++) put(x, y, z, Deco.WATER);
            } else if (d < 9.6) skin(x, z, fine < 0.25 ? Skin.STONES : Skin.PAVED);
            else if (d < 11) skin(x, z, Skin.RIM);
            else if (way < 1.3 + n * 0.9 && d < REACH) skin(x, z, fine < 0.16 || d < 20 && fine < 0.6 ? Skin.STONES : Skin.ROAD);
            else if (near < 4.6 + n * 1.5) skin(x, z, Skin.SAND);
            else if (d + n * 14 > 66) skin(x, z, n > 0.62 ? Skin.MOSS : Skin.WOODS);
            else if (noise(x / 15.0, z / 15.0, 7) > 0.66) skin(x, z, Skin.MEADOW);
            else if (way < 3.4 && fine < 0.3 && height(x, z) > 1) skin(x, z, Skin.SOIL);
        }
    }

    /** High enough that one can stand in the water under them. */
    private void bridges() {
        for (List<double[]> way : roads) {
            double[] over = way.stream().min(java.util.Comparator.comparingDouble(p -> Math.abs(river(p[0], p[1])))).orElseThrow();
            if (Math.abs(river(over[0], over[1])) > 1) continue;
            for (int x = (int) over[0] - 10; x <= over[0] + 10; x++) for (int z = (int) over[1] - 10; z <= over[1] + 10; z++) {
                double near = Math.abs(river(x, z));
                int from = near < 4.4 ? 3 : near < 5.6 ? 2 : 0;
                if (road(x, z) > 2.6 || from == 0) continue;
                boolean edge = road(x, z) > 1.7;
                if (near < 3.2) {
                    bridge.put(new Spot(x, 0, z), 3);
                    put(x, 2, z, Deco.DECK);
                    if (edge) put(x, 3, z, Deco.RAIL);
                } else {
                    int was = height(x, z);
                    h[x + SIDE][z + SIDE] = Math.max(was, from);
                    skin(x, z, edge ? Skin.ROCK : Skin.STONES);
                    if (edge && from == 3) put(x, 3, z, Deco.RAIL);
                }
            }
        }
    }

    /** Where the deck of a bridge is: one can stand on it, and under it. */
    public final Map<Spot, Integer> bridge = new HashMap<>();

    /** The place that is the same every time. */
    private void old() {
        int y = height(OLD.x(), OLD.z());
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double d = Math.hypot(x, z);
            if (d > 4.3) continue;
            int px = OLD.x() + x, pz = OLD.z() + z;
            for (int k = y; k < y + 4; k++) tiles.remove(new Spot(px, k, pz));
            h[px + SIDE][pz + SIDE] = y;
            kept[px + SIDE][pz + SIDE] = true;
            skin(px, pz, d > 3.2 || hash(px, pz, 8) < 0.3 ? Skin.MOSS : Skin.ROCK);
            if (Math.round(d) == 4 && (Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z, x))), 90) < 14)) for (int k = 0; k < 2 + (int) (hash(px, pz, 9) * 3); k++) put(px, y + k, pz, k == 0 ? Deco.MOSSY : Deco.STONE);
        }
        set(OLD.x(), 0, OLD.z(), Tile.MEMORY);
        set(OLD.x(), 1, OLD.z(), Tile.MEMORY_TOP);
    }

    /** Far from each other: between two of them the road is dark for some steps. */
    private void lamps() {
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(45 + 90 * k);
            while (road((int) Math.round(Math.cos(a) * 10), (int) Math.round(Math.sin(a) * 10)) < 2) a += 0.1;
            lamp((int) Math.round(Math.cos(a) * 10), (int) Math.round(Math.sin(a) * 10));
        }
        for (int i = 0; i < roads.size(); i++) {
            List<double[]> way = roads.get(i);
            int side = r.nextBoolean() ? 1 : -1;
            double next = i == 5 ? 4 : 20;
            for (int k = 1; k < way.size(); k++) {
                double[] p = way.get(k), q = way.get(k - 1);
                double dx = p[0] - q[0], dz = p[1] - q[1], n = Math.hypot(dx, dz);
                if ((next -= n) > 0 || i == 0 && Math.hypot(p[0], p[1]) > 66) continue;
                int x = (int) Math.round(p[0] - dz / n * side * 3), z = (int) Math.round(p[1] + dx / n * side * 3);
                if (road(x, z) < 1.7 || !roomy(x, z, 1) || lamps.stream().anyMatch(l -> Math.hypot(l.x() - x, l.z() - z) < 21)) continue;
                lamp(x, z);
                side = -side;
            }
        }
    }

    private void lamp(int x, int z) {
        set(x, 0, z, Tile.POST);
        set(x, 1, z, Tile.POST);
        set(x, 2, z, Tile.LAMP);
        lamps.add(new Spot(x, height(x, z) + 2, z));
    }

    private void chest(int x, int z) {
        set(x, 0, z, Tile.CHEST);
        chests.add(new Spot(x, height(x, z), z));
    }

    /** In most of the houses, and some out of doors, away from the lamps. */
    private void goods(int hard) {
        List<Home> order = new ArrayList<>(houses);
        java.util.Collections.shuffle(order, r);
        int lit = 0;
        for (int i = 0; i < houses.size(); i++) for (Spot s : RoomPlan.solid(i % 3, houses.get(i))) set(s.x(), s.y(), s.z(), Tile.PROP);
        for (Home one : order.subList(0, Math.min(order.size(), 9 + hard))) {
            Spot box = RoomPlan.chest(0, houses.indexOf(one) % 3, one).cell();
            chest(box.x(), box.z());
            // before some of them a lamp watches the door: put it out, or come from behind
            int s = r.nextBoolean() ? 2 : -2, x = one.x() + one.dx() * 5 + one.dz() * s, z = one.z() + one.dz() * 5 + one.dx() * s;
            if (lit < 7 + hard && road(x, z) > 1.6 && free(x, z) && !water(x, z) && lamps.stream().allMatch(l -> Math.hypot(l.x() - x, l.z() - z) > 13)) {
                lamp(x, z);
                lit++;
            }
        }
        for (int i = 0, n = 0; i < 2000 && n < 6; i++) {
            int x = r.nextInt(121) - 60, z = r.nextInt(121) - 60;
            if (Math.hypot(x, z) < 20 || Math.hypot(x, z) > 60 || road(x, z) < 4 || !roomy(x, z, 1) || lamps.stream().anyMatch(l -> Math.hypot(l.x() - x, l.z() - z) < 9) || chests.stream().anyMatch(c -> Math.hypot(c.x() - x, c.z() - z) < 16)) continue;
            chest(x, z);
            n++;
        }
    }

    /** The first route of those who live in a house and now and then look out of its door. */
    public int hosts;

    /** Each goes up and down a piece of a road; the first ones go round the heart. */
    private void rounds(int hard) {
        routes.add(new Spot[]{on(5, 5), on(-5, 5), on(-5, -5), on(5, -5)});
        for (int i = 0; i < 9 + hard; i++) {
            List<double[]> way = roads.get(i % roads.size());
            int from = i < roads.size() ? 8 : way.size() / 2, last = i % roads.size() == 0 ? way.size() * 2 / 3 : way.size(), to = i < roads.size() ? last / 2 : last - 2;
            List<Spot> out = new ArrayList<>();
            for (int k = from; k <= to; k += 15) out.add(on((int) Math.round(way.get(k)[0]), (int) Math.round(way.get(k)[1])));
            for (int k = out.size() - 2; k > 0; k--) out.add(out.get(k));
            if (out.size() > 1) routes.add(out.toArray(new Spot[0]));
        }
        hosts = routes.size();
        for (int i = 0, n = 0; i < houses.size() && n < 3 + hard / 2; i++) {
            Home h = houses.get((i * 5 + 2) % houses.size());
            if (houses.size() % 5 == 0) h = houses.get(i);
            int x = h.x() + h.dx() * 5, z = h.z() + h.dz() * 5;
            if (!free(x, z) || water(x, z) || Math.abs(height(x, z) - height(h.x(), h.z())) > 1) continue;
            Home own = h;
            if (chests.stream().noneMatch(c -> Math.abs(c.x() - own.x()) < 3 && Math.abs(c.z() - own.z()) < 3)) continue;
            routes.add(new Spot[]{on(h.x(), h.z()), on(x, z)});
            n++;
        }
    }

    private Spot on(int x, int z) {
        Integer deck = bridge.get(new Spot(x, 0, z));
        return new Spot(x, deck != null ? deck : height(x, z), z);
    }

    // ------------------------------------------------------------------ what grows

    private boolean open(int x, int z) {
        return in(x, z) && free(x, z) && !kept[x + SIDE][z + SIDE] && !water(x, z) && chests.stream().noneMatch(c -> Math.abs(c.x() - x) <= 2 && Math.abs(c.z() - z) <= 2);
    }

    private void fields() {
        for (int i = 0, n = 0; i < 300 && n < 7; i++) {
            double a = r.nextDouble() * Math.PI * 2, far = 24 + r.nextDouble() * 36, turn = r.nextDouble() * Math.PI;
            double cx = Math.cos(a) * far, cz = Math.sin(a) * far, long_ = 7 + r.nextDouble() * 6, wide = 5 + r.nextDouble() * 3;
            List<int[]> cells = new ArrayList<>(), rim = new ArrayList<>();
            boolean ok = true;
            for (int x = (int) cx - 15; x <= cx + 15 && ok; x++) for (int z = (int) cz - 15; z <= cz + 15 && ok; z++) {
                double u = Math.abs((x - cx) * Math.cos(turn) + (z - cz) * Math.sin(turn)), v = Math.abs((z - cz) * Math.cos(turn) - (x - cx) * Math.sin(turn));
                if (u > long_ + 1.2 || v > wide + 1.2) continue;
                if (road(x, z) < 2.6 || Math.abs(river(x, z)) < 5 || kept[x + SIDE][z + SIDE] || skin(x, z) == Skin.SOIL && road(x, z) > 4) ok = false;
                if (u < long_ && v < wide) cells.add(new int[]{x, z});
                else rim.add(new int[]{x, z});
            }
            if (!ok || cells.size() < 70) continue;
            boolean sun = n % 3 == 1;
            for (int[] c : cells) {
                if (!free(c[0], c[1])) continue;
                skin(c[0], c[1], Skin.SOIL);
                int y = height(c[0], c[1]);
                double v = (c[1] - cz) * Math.cos(turn) - (c[0] - cx) * Math.sin(turn);
                if (sun && Math.floorMod((int) Math.floor(v), 3) != 0) {
                    put(c[0], y, c[1], Deco.SUN);
                    put(c[0], y + 1, c[1], Deco.SUN_TOP);
                } else if (!sun && hash(c[0], c[1], 11) < 0.95) put(c[0], y, c[1], Deco.WHEAT);
            }
            // a hedge on two of its sides, with gaps
            for (int[] c : rim) {
                double v = (c[1] - cz) * Math.cos(turn) - (c[0] - cx) * Math.sin(turn);
                if (v < 0 && noise(c[0] / 4.0, c[1] / 4.0, 12) > 0.34 && open(c[0], c[1])) for (int k = 0; k < 2; k++) set(c[0], k, c[1], Tile.HEDGE);
            }
            for (int k = 0; k < 3; k++) {
                int[] c = cells.get(r.nextInt(cells.size()));
                if (free(c[0], c[1])) for (int y = 0; y < 2; y++) set(c[0], y, c[1], Tile.HAY);
            }
            n++;
        }
        // hedges behind the houses, where the dark ways are
        for (Home one : houses) for (int s = -4; s <= 4; s++) {
            int x = one.x() - one.dx() * 6 + one.dz() * s, z = one.z() - one.dz() * 6 + one.dx() * s;
            if (Math.abs(s) > 1 && noise(x / 3.0, z / 3.0, 13) > 0.35 && open(x, z) && road(x, z) > 2.5) for (int k = 0; k < 2; k++) set(x, k, z, Tile.HEDGE);
        }
    }

    private void woods() {
        List<int[]> stems = new ArrayList<>();
        for (int i = 0; i < 9000; i++) {
            int x = r.nextInt(SIDE * 2 - 3) - SIDE + 2, z = r.nextInt(SIDE * 2 - 3) - SIDE + 2;
            double d = Math.hypot(x, z), thick = smooth(50, 72, d + 16 * (noise(x / 13.0, z / 13.0, 14) - 0.5));
            boolean bank = Math.abs(river(x, z)) < 9;
            if (r.nextDouble() > 0.025 + thick + (bank ? 0.10 : 0) || d < 14 || Math.abs(d - REACH) < 1.5 || Math.hypot(x, z - IN.z()) < 6 || road(x, z) < 3.4 || !open(x, z) || skin(x, z) == Skin.SOIL || skin(x, z) == Skin.BED) continue;
            double apart = 3.2 + 3.5 * (1 - thick);
            if (stems.stream().anyMatch(s -> Math.hypot(s[0] - x, s[1] - z) < apart) || lamps.stream().anyMatch(l -> Math.hypot(l.x() - x, l.z() - z) < 5) || houses.stream().anyMatch(o -> Math.max(Math.abs(o.x() - x), Math.abs(o.z() - z)) < 7)
                    || chests.stream().anyMatch(c -> Math.hypot(c.x() - x, c.z() - z) < 3)) continue;
            stems.add(new int[]{x, z});
            double kind = noise(x / 16.0, z / 16.0, 15);
            tree(x, z, kind < 0.36 ? 1 : kind > 0.62 && d > 55 ? 2 : 0, r.nextInt(5) == 0 && d < 70);
        }
        for (int i = 0; i < 90; i++) {
            int x = r.nextInt(SIDE * 2 - 9) - SIDE + 5, z = r.nextInt(SIDE * 2 - 9) - SIDE + 5;
            if (Math.hypot(x, z) < 42 || road(x, z) < 5 || Math.abs(Math.hypot(x, z) - REACH) < 3) continue;
            double size = 1 + r.nextDouble() * 1.6;
            int y = height(x, z);
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int k = 0; k < 3; k++) if (Math.hypot(Math.hypot(a, b), k * 1.3) < size && open(x + a, z + b)) {
                for (int g = height(x + a, z + b); g <= y + k; g++) put(x + a, g, z + b, hash(x + a, z + b, g) < 0.5 ? Deco.MOSSY : Deco.STONE);
            }
        }
    }

    /** Round crowns of some balls, not the flat ones of the plain game. */
    private void tree(int x, int z, int kind, boolean bloom) {
        Deco log = kind == 1 ? Deco.BIRCH_LOG : kind == 2 ? Deco.DARK_LOG : Deco.OAK_LOG, leaf = kind == 1 ? Deco.BIRCH : kind == 2 ? Deco.DARK : Deco.OAK;
        int y = height(x, z), tall = kind == 1 ? 7 + r.nextInt(4) : kind == 2 ? 7 + r.nextInt(5) : 5 + r.nextInt(3);
        List<double[]> balls = new ArrayList<>();
        if (kind == 1) for (int k = 0; k < 3; k++) balls.add(new double[]{r.nextDouble() - 0.5, tall - 3 + k * 2, r.nextDouble() - 0.5, 2.3 - k * 0.5});
        else {
            balls.add(new double[]{0, tall + 0.4, 0, kind == 2 ? 3 : 2.6});
            for (int k = 0; k < 3; k++) {
                double a = r.nextDouble() * 7;
                balls.add(new double[]{Math.cos(a) * 2.1, tall - 1.2 + r.nextDouble() * 1.6, Math.sin(a) * 2.1, 1.7 + r.nextDouble() * 0.6});
            }
        }
        for (double[] b : balls) for (int a = -4; a <= 4; a++) for (int c = -4; c <= 4; c++) for (int k = -4; k <= 4; k++) {
            int px = (int) Math.round(x + b[0]) + a, py = (int) Math.round(y + b[1]) + k, pz = (int) Math.round(z + b[2]) + c;
            double d = Math.sqrt(Math.pow(px - x - b[0], 2) + 1.5 * Math.pow(py - y - b[1], 2) + Math.pow(pz - z - b[2], 2));
            if (d > b[3] - 0.5 * hash(px + py * 31, pz, 16) || py < height(px, pz) + 3 || deco.containsKey(new Spot(px, py, pz))) continue;
            put(px, py, pz, bloom && hash(px, pz + py * 17, 17) < 0.4 ? Deco.BLOSSOM : leaf);
        }
        for (int k = 0; k < tall; k++) put(x, y + k, z, log);
    }

    /** The things of the village: stalls and garlands at the square, the rest by the houses. */
    private void furnish() {
        int[] near = {STALL, STALL, GARLAND, GARLAND, GARLAND, BENCH, BENCH, TREE, TREE, STALL}, home = {CART, LAUNDRY, HIVES, BENCH, TREE, LAUNDRY, CART, GARLAND, HIVES};
        for (int i = 0; i < near.length + houses.size() * 2; i++) {
            boolean centre = i < near.length;
            int kind = centre ? near[i] : home[i % home.length];
            Home one = centre ? null : houses.get((i - near.length) % houses.size());
            for (int t = 0; t < 120; t++) {
                double a = r.nextDouble() * Math.PI * 2, d = centre ? 6.5 + r.nextDouble() * 8 : 6 + r.nextDouble() * 5;
                int x = (int) Math.round((centre ? 0 : one.x()) + Math.cos(a) * d), z = (int) Math.round((centre ? 0 : one.z()) + Math.sin(a) * d);
                int dx = Math.abs(x) > Math.abs(z) ? -Integer.signum(x) : 0, dz = dx != 0 ? 0 : z > 0 ? -1 : 1;
                if (!centre) {
                    dx = Math.abs(one.x() - x) > Math.abs(one.z() - z) ? Integer.signum(one.x() - x) : 0;
                    dz = dx != 0 ? 0 : one.z() > z ? 1 : -1;
                }
                if (fits(kind, x, z, dx, dz)) break;
            }
        }
    }

    private boolean fits(int kind, int x, int z, int dx, int dz) {
        List<int[]> at = new ArrayList<>();
        int y = height(x, z);
        for (int[] b : body(kind)) at.add(new int[]{x - dz * b[0] - dx * b[1], z + dx * b[0] - dz * b[1], b[2]});
        for (int[] b : at) for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) {
            int px = b[0] + a, pz = b[1] + c;
            if (!open(px, pz) || height(px, pz) != y || road(px, pz) < 1.6 || skin(px, pz) == Skin.SOIL && road(px, pz) > 4 || routes.get(0)[0].y() == y && Math.abs(Math.max(Math.abs(px), Math.abs(pz)) - 5) < 1) return false;
        }
        for (int[] b : at) for (int k = 0; k < b[2]; k++) set(b[0], k, b[1], Tile.PROP);
        props.add(new Prop(kind, x, z, dx, dz));
        return true;
    }

    /** Where a road goes up a block there is half a block before it: nobody has to jump on a road. */
    private void steps() {
        for (int x = -SIDE + 1; x < SIDE; x++) for (int z = -SIDE + 1; z < SIDE; z++) {
            if (!paved(x, z) || !free(x, z)) continue;
            for (int[] d : SIDES) if (paved(x + d[0], z + d[1]) && height(x + d[0], z + d[1]) == height(x, z) + 1 && free(x + d[0], z + d[1])) {
                put(x, height(x, z), z, Deco.STEP);
                break;
            }
        }
    }

    private boolean paved(int x, int z) {
        Skin s = skin(x, z);
        return s == Skin.ROAD || s == Skin.STONES || s == Skin.PAVED || s == Skin.RIM;
    }

    private void meadows() {
        Deco[][] of = {{Deco.DAISY, Deco.DANDELION}, {Deco.POPPY, Deco.DAISY}, {Deco.CORNFLOWER, Deco.ALLIUM}, {Deco.TULIP, Deco.DANDELION}};
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            Skin s = skin(x, z);
            int y = height(x, z);
            double n = hash(x, z, 20), wild = noise(x / 7.0, z / 7.0, 21);
            if (s == Skin.BED) {
                if (!bridge.containsKey(new Spot(x, 0, z)) && Math.abs(river(x, z)) > 2 && n < 0.10) put(x, 1, z, Deco.LILY);
                continue;
            }
            if (!open(x, z) || s != Skin.GRASS && s != Skin.MEADOW && s != Skin.MOSS && s != Skin.WOODS && s != Skin.SAND || tiles.containsKey(new Spot(x, y, z)) || deco.containsKey(new Spot(x, y, z))) continue;
            if (near(x, z)) continue;
            boolean woods = s == Skin.WOODS || s == Skin.MOSS;
            if (s == Skin.SAND) {
                if (n < 0.16) put(x, y, z, Deco.GRASS);
            } else if (s == Skin.MEADOW && n < 0.34) put(x, y, z, of[(int) (noise(x / 11.0, z / 11.0, 22) * 3.99)][n < 0.2 ? 0 : 1]);
            else if (wild > 0.60 && n < 0.45) two(x, y, z, woods ? Deco.FERN : Deco.TALL);
            else if (woods && n > 0.985) put(x, y, z, Deco.MUSHROOM);
            else if (!woods && n > 0.992) two(x, y, z, n > 0.996 ? Deco.ROSE : Deco.LILAC);
            else if (n < 0.12 + 0.34 * wild) put(x, y, z, Deco.GRASS);
        }
    }

    private void two(int x, int y, int z, Deco d) {
        put(x, y, z, d);
        put(x, y + 1, z, Deco.values()[d.ordinal() + 1]);
    }

    /** A plant before a chest or a lamp would catch the click that is meant for it. */
    private boolean near(int x, int z) {
        for (Spot s : chests) if (Math.abs(s.x() - x) <= 1 && Math.abs(s.z() - z) <= 1) return true;
        for (Spot s : lamps) if (Math.abs(s.x() - x) <= 1 && Math.abs(s.z() - z) <= 1) return true;
        return false;
    }
}
