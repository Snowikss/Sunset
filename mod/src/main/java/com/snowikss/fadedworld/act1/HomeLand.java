package com.snowikss.fadedworld.act1;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The land of the Darkness, without Minecraft: one valley with her tree in the middle, always the same. The light stands all around it and has
 * burnt everything but the glade at the tree. Nine parts are to be taken back, three to a ring; each is held by one beacon and has a place of its own.
 * Every thing here has two looks, burnt and alive: HomeBuild knows them. y = 0 is GROUND; x goes east, z south, the door of the tree looks north.
 * tools/act1/HomeLandTest.java walks through it and draws it.
 */
public final class HomeLand extends Act1Map {
    public static final int SIDE = 98, GLADE = 25, PARTS = 9, FLAT = 8, WATER = 3;
    /** Where the wall of the light stands while none, the first, and the second ring of parts are taken, and when all is ours. */
    public static final int[] WALL = {57, 76, 94};
    private static final double[] RINGS = {GLADE, 54, 74, 200};

    public enum Skin { GRASS, MOSS, PATH, PAVED, FLOOR, SHORE, BED, ROCK, SOIL }

    /** What stands on the ground. Up to CAP one cannot walk through it. */
    public enum Bit { TRUNK, ROOT, ROCK, MOSSY, BRICK, BROKEN, PILLAR, TILE, PLANK, RAIL, WEB, STEM, CAP, THING, LEAF, BLOOM, WATER, LILY, PICKLE, REED, GRASS, FERN, FERN_TOP, SPROUT, ROOTS, ALLIUM, ORCHID, BELL, CRYSTAL, BUSH, VINE, SLAB;
        public boolean solid() {
            return ordinal() <= THING.ordinal();
        }
    }

    /** A part of the land: its name, the way it lies in degrees, how far its beacon stands. */
    public record Part(String name, double turn, double far) {}

    public static final List<Part> PART = List.of(new Part("Озеро", 300, 47), new Part("Ночной лес", 180, 46), new Part("Старая деревня", 60, 46),
            new Part("Поющие камни", 0, 66), new Part("Ущелье", 120, 67), new Part("Затонувший сад", 240, 66),
            new Part("Лестница в небо", 300, 86), new Part("Спящий великан", 180, 86), new Part("Последний причал", 60, 86));

    /** Where one wakes, and where the gate to the raids stands. */
    public static final Spot WAKE = new Spot(0, FLAT, -19), GATE = new Spot(-15, FLAT, -13);
    /** Where the houses of the shadows and the moon pool stand once they are built, and the stone of the Ray. */
    public static final List<Spot> HOUSES = List.of(new Spot(-17, FLAT, 4), new Spot(-9, FLAT, 15), new Spot(13, FLAT, 12), new Spot(3, FLAT, 19));
    public static final Spot PERCH = new Spot(15, FLAT, -9);

    public final Map<Spot, Bit> bits = new HashMap<>();
    /** Where the beacons stand, and where somebody waits by them, one to a part. */
    public final List<Spot> beacons = new ArrayList<>(), lost = new ArrayList<>();
    /** Where the land gives something, and to which part it belongs (0 = the glade, from 1 the parts). */
    public final Map<Spot, Integer> gifts = new java.util.LinkedHashMap<>();
    private final int[][] h = new int[SIDE * 2 + 1][SIDE * 2 + 1], part = new int[SIDE * 2 + 1][SIDE * 2 + 1];
    private final Skin[][] skin = new Skin[SIDE * 2 + 1][SIDE * 2 + 1];
    private final boolean[][] kept = new boolean[SIDE * 2 + 1][SIDE * 2 + 1];
    private final double[][] road = new double[SIDE * 2 + 1][SIDE * 2 + 1];
    public final List<List<double[]>> roads = new ArrayList<>();
    private final Random r = new Random(40213);

    public HomeLand() {
        super(true);
        for (Skin[] s : skin) Arrays.fill(s, Skin.GRASS);
        parts();
        lay();
        hills();
        ease();
        paint();
        for (int i = 0; i < PARTS; i++) beacons.add(beacon(i));
        pier();
        village();
        stones();
        bridge();
        garden();
        stairs();
        giant();
        harbour();
        for (int i = 0; i < PARTS; i++) {
            site(i, 5, SITES);
            site(i, 3, POSTS);
            site(i, 3, POSTS);
        }
        for (int i = 0; i < PARTS; i++) shelter(i);
        for (Spot s : HOUSES) keep(s.x(), s.z(), 5.5);
        keep(GATE.x(), GATE.z(), 5.5);
        keep(PERCH.x(), PERCH.z(), 2);
        woods();
        mushrooms();
        gifts();
        meadows();
    }

    // ------------------------------------------------------------------ what stands where

    private static boolean in(int x, int z) {
        return Math.abs(x) <= SIDE && Math.abs(z) <= SIDE;
    }

    public int height(int x, int z) {
        return in(x, z) ? h[x + SIDE][z + SIDE] : FLAT;
    }

    private void height(int x, int z, int y) {
        if (in(x, z)) h[x + SIDE][z + SIDE] = y;
    }

    public Skin skin(int x, int z) {
        return in(x, z) ? skin[x + SIDE][z + SIDE] : Skin.GRASS;
    }

    private void skin(int x, int z, Skin s) {
        if (in(x, z)) skin[x + SIDE][z + SIDE] = s;
    }

    /** 0 is the glade, which was never lost; 1 to 9 are the parts. */
    public int part(int x, int z) {
        return in(x, z) ? part[x + SIDE][z + SIDE] : PARTS;
    }

    public double road(int x, int z) {
        return in(x, z) ? road[x + SIDE][z + SIDE] : 99;
    }

    /** Which beacon stands there, or -1. */
    public int beaconAt(int x, int z) {
        for (int i = 0; i < PARTS; i++) if (beacons.get(i).x() == x && beacons.get(i).z() == z) return i;
        return -1;
    }

    /** Where the feet of somebody are who stands there. */
    public Spot on(int x, int z) {
        return new Spot(x, height(x, z), z);
    }

    private static Spot polar(double turn, double far) {
        return new Spot((int) Math.round(Math.cos(Math.toRadians(turn)) * far), 0, (int) Math.round(Math.sin(Math.toRadians(turn)) * far));
    }

    private void put(int x, int y, int z, Bit b) {
        bits.putIfAbsent(new Spot(x, y, z), b);
    }

    private void set(int x, int y, int z, Bit b) {
        bits.put(new Spot(x, y, z), b);
    }

    @Override
    public Tile at(int x, int y, int z) {
        if (y < 0) return Tile.GRASS;
        Bit b = bits.get(new Spot(x, height(x, z) + y, z));
        return b != null && b.solid() ? Tile.WALL : Tile.AIR;
    }

    public boolean free(int x, int z) {
        return at(x, 0, z) == Tile.AIR && at(x, 1, z) == Tile.AIR;
    }

    private boolean roomy(int x, int z, int wide) {
        for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) if (!free(x + a, z + b) || kept(x + a, z + b)) return false;
        return true;
    }

    private boolean kept(int x, int z) {
        return !in(x, z) || kept[x + SIDE][z + SIDE];
    }

    private void keep(int cx, int cz, double wide) {
        for (int x = (int) (cx - wide); x <= cx + wide; x++) for (int z = (int) (cz - wide); z <= cz + wide; z++) if (in(x, z) && Math.hypot(x - cx, z - cz) <= wide) kept[x + SIDE][z + SIDE] = true;
    }

    private static double smooth(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    static double hash(int x, int z, int k) {
        long n = x * 374761393L + z * 668265263L + k * 2147483647L + 91138233L;
        n = (n ^ n >>> 13) * 1274126177L;
        return ((n ^ n >>> 16) & 0xFFFFF) / (double) 0xFFFFF;
    }

    static double noise(double x, double z, int k) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = smooth(0, 1, x - ix), fz = smooth(0, 1, z - iz);
        double a = hash(ix, iz, k) * (1 - fx) + hash(ix + 1, iz, k) * fx, b = hash(ix, iz + 1, k) * (1 - fx) + hash(ix + 1, iz + 1, k) * fx;
        return a * (1 - fz) + b * fz;
    }

    // ------------------------------------------------------------------ the shape of the land

    private void parts() {
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            double wild = noise(x / 7.0, z / 7.0, 1) - 0.5, d = Math.hypot(x, z) + 4 * wild;
            int ring = 0;
            while (d > RINGS[ring]) ring++;
            if (ring == 0) continue;
            double turn = Math.toDegrees(Math.atan2(z, x)) + 400 * wild / Math.max(d, 20);
            int best = 0;
            double near = 999;
            for (int i = ring * 3 - 3; i < ring * 3; i++) {
                double off = Math.abs(((turn - PART.get(i).turn) % 360 + 540) % 360 - 180);
                if (off < near) {
                    near = off;
                    best = i;
                }
            }
            part[x + SIDE][z + SIDE] = best + 1;
        }
    }

    /** From the glade to every beacon; the far ones go past the near. */
    private void lay() {
        for (int i = 0; i < PARTS; i++) {
            Part p = PART.get(i);
            List<double[]> way = new ArrayList<>();
            double from = i < 3 ? 13 : i < 6 ? 27 : PART.get(i - 6).far + 3, to = p.far - 3, wave = i * 1.7;
            for (double d = from; d <= to; d += 0.5) {
                double bend = (i < 3 ? 13 : 10) * Math.sin((d - from) / (to - from) * Math.PI) * Math.sin(wave + 1), turn = Math.toRadians(p.turn + (i >= 3 && i < 6 ? 26 * (1 - smooth(from, to, d)) : 0) + bend);
                way.add(new double[]{Math.cos(turn) * d, Math.sin(turn) * d});
            }
            roads.add(way);
        }
        List<double[]> round = new ArrayList<>();
        for (double a = 0; a < 360; a += 1.5) round.add(new double[]{Math.cos(Math.toRadians(a)) * 14, Math.sin(Math.toRadians(a)) * 14});
        roads.add(round);
        for (double[] row : road) Arrays.fill(row, 99);
        for (List<double[]> way : roads) for (double[] p : way) for (int x = (int) p[0] - 9; x <= p[0] + 9; x++) for (int z = (int) p[1] - 9; z <= p[1] + 9; z++) {
            if (in(x, z)) road[x + SIDE][z + SIDE] = Math.min(road[x + SIDE][z + SIDE], Math.hypot(x - p[0], z - p[1]));
        }
    }

    private static final Spot LAKE = polar(313, 39);

    /** How far from the shore: below 0 is water. */
    private static double lake(double x, double z) {
        double a = Math.atan2(z - LAKE.z(), x - LAKE.x());
        return Math.hypot(x - LAKE.x(), z - LAKE.z()) - 11.5 - 1.8 * Math.sin(a * 3 + 1) - 1.1 * Math.sin(a * 5);
    }

    /** The gorge runs across the way to the south-west. */
    private static double gorge(double x, double z) {
        double d = Math.hypot(x, z), turn = Math.toDegrees(Math.atan2(z, x)), off = Math.abs(((turn - 120) % 360 + 540) % 360 - 180);
        return Math.abs(d - 60 - 2.5 * Math.sin(turn / 9)) + Math.max(0, off - 34) * 0.9;
    }

    /** The sea that lies at the far south-east. */
    private static double sea(double x, double z) {
        Spot s = polar(60, 104);
        return Math.hypot(x - s.x(), z - s.z()) - 24 - 2 * Math.sin(Math.atan2(z - s.z(), x - s.x()) * 7);
    }

    private static double pond(double x, double z) {
        Spot s = polar(240, 65);
        return Math.hypot(x - s.x(), z - s.z()) - 9.5 - 1.3 * Math.sin(Math.atan2(z - s.z(), x - s.x()) * 4);
    }

    private void hills() {
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            double d = Math.hypot(x, z), y = 2.5 + 7.5 * noise(x / 25.0, z / 25.0, 2) + 2 * noise(x / 9.0, z / 9.0, 3);
            y += smooth(70, 96, d) * 9 * noise(x / 17.0, z / 17.0, 4) * smooth(2, 12, road(x, z));
            Spot hill = polar(0, 66), sky = polar(300, 84);
            y += 8 * (1 - smooth(3, 17, Math.hypot(x - hill.x(), z - hill.z())));       // the stones stand on a hill
            y += 7 * (1 - smooth(5, 15, Math.hypot(x - sky.x(), z - sky.z())));
            y = FLAT + (y - FLAT) * smooth(GLADE - 4, GLADE + 11, d);
            double water = Math.min(Math.min(lake(x, z), sea(x, z)), pond(x, z));
            y = Math.min(y, WATER + Math.max(0, water) * 0.5);
            if (water < 0) y = Math.max(-2, WATER - 1 + water * 0.55);
            double deep = gorge(x, z);
            if (deep < 4.2) y = -3 + Math.max(0, deep - 2.6) * 3;
            if (water < 1 || deep < 5) kept[x + SIDE][z + SIDE] = true;
            h[x + SIDE][z + SIDE] = (int) Math.round(y);
        }
        for (int i = 0; i < PARTS; i++) {
            Spot b = polar(PART.get(i).turn, PART.get(i).far);
            level(b.x(), b.z(), 3, height(b.x(), b.z()));
        }
    }

    private void level(int cx, int cz, int wide, int y) {
        for (int x = cx - wide; x <= cx + wide; x++) for (int z = cz - wide; z <= cz + wide; z++) if (in(x, z) && Math.hypot(x - cx, z - cz) < wide + 0.5) {
            height(x, z, y);
            kept[x + SIDE][z + SIDE] = true;
        }
    }

    /** No step is higher than one block, but for shores and the gorge. */
    private void ease() {
        for (int k = 0; k < 30; k++) for (int x = -SIDE + 1; x < SIDE; x++) for (int z = -SIDE + 1; z < SIDE; z++) {
            if (kept(x, z)) continue;
            int least = 99;
            for (int[] d : SIDES) least = Math.min(least, gorge(x + d[0], z + d[1]) < 5 ? 99 : Math.max(WATER - 1, height(x + d[0], z + d[1])));
            height(x, z, Math.min(height(x, z), least + 1));
        }
        for (boolean[] row : kept) Arrays.fill(row, false);
    }

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private void paint() {
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            double water = Math.min(Math.min(lake(x, z), sea(x, z)), pond(x, z)), way = road(x, z), n = noise(x / 6.0, z / 6.0, 5), fine = hash(x, z, 6);
            if (height(x, z) < WATER && gorge(x, z) > 5) {
                skin(x, z, Skin.BED);
                for (int y = height(x, z); y < WATER; y++) put(x, y, z, Bit.WATER);
            } else if (gorge(x, z) < 5.4) skin(x, z, Skin.ROCK);
            else if (way < 1.1 + n * 0.8) skin(x, z, fine < 0.3 ? Skin.PAVED : Skin.PATH);
            else if (water < 2 + n * 2) skin(x, z, Skin.SHORE);
            else if (n > 0.60) skin(x, z, Skin.MOSS);
        }
    }

    private boolean water(int x, int z) {
        return skin(x, z) == Skin.BED;
    }

    // ------------------------------------------------------------------ the beacons and what hides from them

    /** A mound of pale stone; the beacon itself is a block of its own on top of it. */
    private Spot beacon(int i) {
        Spot b = polar(PART.get(i).turn, PART.get(i).far);
        int y = height(b.x(), b.z());
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.hypot(x, z) < 2.4) {
            skin(b.x() + x, b.z() + z, Skin.PAVED);
            if (Math.hypot(x, z) < 1.1) put(b.x() + x, y, b.z() + z, Bit.PILLAR);
        }
        keep(b.x(), b.z(), 3.4);
        return new Spot(b.x(), y + 1, b.z());
    }

    /** How far the beam of a beacon reaches. */
    public static final int BEAM = 24;
    /** How high the lamp stands over its foot. */
    public static final int LAMP = 3;

    /** One arm in the first ring, then two, then three; each has its own pace. The same sum on the server and for the picture. Radians. */
    public static int arms(int beacon) {
        return 1 + beacon / 3;
    }

    public static double angle(int beacon, int arm, double seconds) {
        double round = 10 + beacon / 3 * 4;
        return (beacon % 2 == 0 ? 1 : -1) * seconds % round / round * Math.PI * 2 + beacon * 1.9 + arm * Math.PI * 2 / arms(beacon);
    }

    /** How bright a beacon shines there: 1 in the middle of the beam, 0 beside it. */
    public static double beam(int beacon, double seconds, double turn, double far) {
        if (far > BEAM) return 0;
        double best = 0;
        for (int k = 0; k < arms(beacon); k++) {
            double off = Math.abs(Math.IEEEremainder(turn - angle(beacon, k, seconds), Math.PI * 2));
            best = Math.max(best, 1 - smooth(0.16, 0.34, off));
        }
        return best * (1 - smooth(BEAM - 5, BEAM, far));
    }

    /** Rocks and stumps of walls all around a beacon: from one to the next it takes some steps. */
    private void shelter(int i) {
        Spot b = beacons.get(i);
        int n = 0;
        for (int t = 0; t < 900 && n < 15; t++) {
            double a = r.nextDouble() * 7, far = 6 + r.nextDouble() * (BEAM - 7);
            int x = (int) Math.round(b.x() + Math.cos(a) * far), z = (int) Math.round(b.z() + Math.sin(a) * far);
            if (Math.hypot(x, z) < GLADE + 2 || Math.hypot(x, z) > SIDE - 6 || road(x, z) < 2.2 || water(x, z) || gorge(x, z) < 7 || !roomy(x, z, 2)) continue;
            n++;
            keep(x, z, 2.6);
            int y = height(x, z);
            if (i == 2 || i == 8) {
                // a piece of wall, across the way of the light
                boolean along = Math.abs(Math.cos(a)) > 0.7;
                for (int k = -2; k <= 2; k++) for (int u = 0; u < 3 - Math.abs(k) / 2 + (hash(x + k, z, 8) < 0.3 ? 1 : 0); u++) {
                    int px = along ? x : x + k, pz = along ? z + k : z;
                    for (int g = Math.min(y, height(px, pz)); g <= y + u; g++) put(px, g, pz, hash(px + g, pz, 9) < 0.4 ? Bit.BROKEN : Bit.BRICK);
                }
            } else {
                double size = 1.5 + r.nextDouble() * 0.9;
                for (int p = -2; p <= 2; p++) for (int q = -2; q <= 2; q++) for (int u = 0; u < 4; u++) if (Math.sqrt(p * p + q * q * 1.5 + u * u * 0.55) < size) {
                    for (int g = height(x + p, z + q); g <= y + u; g++) put(x + p, g, z + q, hash(x + p + g, z + q, 9) < 0.45 ? Bit.MOSSY : Bit.ROCK);
                }
            }
        }
        // behind the nearest cover somebody waits, or something lies
        Spot best = null;
        double least = 99;
        for (int x = b.x() - 16; x <= b.x() + 16; x++) for (int z = b.z() - 16; z <= b.z() + 16; z++) {
            double d = Math.hypot(x - b.x(), z - b.z()), home = Math.hypot(x, z);
            if (d < 6 || d > 16 || !in(x, z) || Math.hypot(x, z) > WALL[2] - 3 || part(x, z) != i + 1 || water(x, z) || gorge(x, z) < 6 || !roomyFor(x, z) || !hidden(b, x, z)) continue;
            double want = Math.abs(d - 9) + home * 0.05;
            if (want < least) {
                least = want;
                best = on(x, z);
            }
        }
        lost.add(best == null ? on((int) (b.x() * 0.8), (int) (b.z() * 0.8)) : best);
    }

    /** A level place for a building: its part, its middle, and the quarter turns of its front, which looks at the road. */
    public record Site(int part, Spot at, int turn) {}

    /** One in every part for what one finds there, and two for the small posts of the Light. */
    public final List<Site> SITES = new ArrayList<>(), POSTS = new ArrayList<>();

    private void site(int i, int wide, List<Site> into) {
        Spot b = beacons.get(i), best = null;
        double least = 1e9;
        // where the land is steep a worse place has to do
        for (int slack = 0; slack < 4 && best == null; slack++) for (int x = b.x() - 32; x <= b.x() + 32; x++) for (int z = b.z() - 32; z <= b.z() + 32; z++) {
            double d = Math.hypot(x - b.x(), z - b.z());
            if (!in(x, z) || part(x, z) != i + 1 || d < wide + 7 - slack * 1.5 || Math.hypot(x, z) < GLADE + wide + 3 || Math.hypot(x, z) > WALL[i / 3] - wide - 3 + slack || road(x, z) < wide + 1.5 || !roomy(x, z, wide + 1)) continue;
            int low = 99, high = -99;
            boolean wet = false;
            for (int p = -wide - 2; p <= wide + 2; p++) for (int q = -wide - 2; q <= wide + 2; q++) {
                low = Math.min(low, height(x + p, z + q));
                high = Math.max(high, height(x + p, z + q));
                wet |= water(x + p, z + q) || gorge(x + p, z + q) < 6;
            }
            if (wet || high - low > 4 + slack * 2) continue;
            double want = (high - low) * 3 + Math.abs(road(x, z) - wide - 3) + Math.abs(d - (wide > 3 ? 17 : 13)) * 0.3 + hash(x, z, 31) * 3;
            if (want < least) {
                least = want;
                best = new Spot(x, height(x, z), z);
            }
        }
        if (best == null) return;
        // the nearest piece of road
        double near = 99, dx = 0, dz = -1;
        for (int p = -14; p <= 14; p++) for (int q = -14; q <= 14; q++) if (road(best.x() + p, best.z() + q) < 1.2 && Math.hypot(p, q) < near) {
            near = Math.hypot(p, q);
            dx = p;
            dz = q;
        }
        int turn = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 3 : 1 : dz > 0 ? 0 : 2;       // as Direction.from2DDataValue counts: south, west, north, east
        for (int p = -wide - 4; p <= wide + 4; p++) for (int q = -wide - 4; q <= wide + 4; q++) {
            int x = best.x() + p, z = best.z() + q, off = Math.max(0, Math.max(Math.abs(p), Math.abs(q)) - wide);
            if (!in(x, z) || off > 0 && kept(x, z) || water(x, z)) continue;
            if (off == 0 || bits.get(new Spot(x, height(x, z), z)) == null) height(x, z, Math.max(best.y() - off, Math.min(best.y() + off, height(x, z))));
        }
        keep(best.x(), best.z(), wide * 1.42 + 1);
        into.add(new Site(i, on(best.x(), best.z()), turn));
    }

    private boolean roomyFor(int x, int z) {
        for (int[] d : SIDES) if (!free(x + d[0], z + d[1]) || height(x + d[0], z + d[1]) != height(x, z)) return false;
        return free(x, z);
    }

    /** Something stands between the lamp of a beacon and the breast of whoever is there. */
    public boolean hidden(Spot beacon, int x, int z) {
        double bx = beacon.x() + 0.5, by = beacon.y() + LAMP + 0.5, bz = beacon.z() + 0.5, px = x + 0.5, py = height(x, z) + 1, pz = z + 0.5, d = Math.hypot(px - bx, pz - bz);
        for (double t = 1.6; t < d - 0.4; t += 0.25) {
            int cx = (int) Math.floor(bx + (px - bx) * t / d), cy = (int) Math.floor(by + (py - by) * t / d), cz = (int) Math.floor(bz + (pz - bz) * t / d);
            if (cy < height(cx, cz)) return true;
            Bit b = bits.get(new Spot(cx, cy, cz));
            if (b != null && b.solid() && b != Bit.RAIL) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ the nine places

    /** The lake: a pier that goes out to the middle. */
    private void pier() {
        double turn = Math.atan2(-LAKE.z(), -LAKE.x());
        for (double d = 1; d < 15; d += 0.4) for (int s = -1; s <= 1; s++) {
            int x = (int) Math.round(LAKE.x() + Math.cos(turn) * d - Math.sin(turn) * s), z = (int) Math.round(LAKE.z() + Math.sin(turn) * d + Math.cos(turn) * s);
            if (!water(x, z) && lake(x, z) > 1) continue;
            set(x, WATER, z, hash(x, z, 30) < 0.12 && d > 3 ? Bit.SLAB : Bit.PLANK);
            if (Math.abs(s) == 1 && Math.floorMod(x + z, 4) == 0) for (int y = height(x, z); y < WATER; y++) set(x, y, z, Bit.TRUNK);
        }
        keep(LAKE.x(), LAKE.z(), 15);
    }

    private void wall(int x, int z, int tall) {
        if (!in(x, z)) return;
        int y = height(x, z);
        for (int k = 0; k < tall; k++) put(x, y + k, z, hash(x + k * 7, z, 10) < 0.35 ? Bit.BROKEN : Bit.BRICK);
    }

    /** Houses of those who lived here with her: floors, corners, a gable, a well. */
    private void village() {
        Spot c = polar(60, 40);
        int[][] homes = {{-9, -4, 3, 3}, {8, -7, 4, 3}, {-7, 9, 3, 4}, {10, 6, 3, 3}};
        for (int i = 0; i < homes.length; i++) {
            int cx = c.x() + homes[i][0], cz = c.z() + homes[i][1], a = homes[i][2], b = homes[i][3];
            if (road(cx, cz) < 5) {
                cx += cx > c.x() ? 4 : -4;
            }
            int y = height(cx, cz);
            for (int x = -a - 1; x <= a + 1; x++) for (int z = -b - 1; z <= b + 1; z++) height(cx + x, cz + z, y);
            for (int x = -a; x <= a; x++) for (int z = -b; z <= b; z++) {
                skin(cx + x, cz + z, hash(cx + x, cz + z, 11) < 0.25 ? Skin.MOSS : Skin.FLOOR);
                boolean edge = Math.abs(x) == a || Math.abs(z) == b, corner = Math.abs(x) == a && Math.abs(z) == b;
                if (!edge || z == -b && Math.abs(x) < 1) continue;
                int tall = corner ? 4 : (int) (noise((cx + x) / 2.5, (cz + z) / 2.5, 12 + i) * 5.4);
                if (x == a && i % 2 == 0) tall = 5 - Math.abs(z);       // one gable still stands
                wall(cx + x, cz + z, tall);
            }
            keep(cx, cz, 6.5);
        }
        // the well
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) put(c.x() + 1 + x, height(c.x() + 1, c.z()), c.z() + z, Bit.BRICK);
        for (int s = -1; s <= 1; s += 2) for (int k = 1; k < 4; k++) put(c.x() + 1 + s, height(c.x() + 1, c.z()) + k, c.z(), Bit.TRUNK);
        for (int x = -1; x <= 1; x++) put(c.x() + 1 + x, height(c.x() + 1, c.z()) + 4, c.z(), Bit.TILE);
        keep(c.x() + 1, c.z(), 3);
    }

    /** A ring of tall stones, two of them with a third on top. */
    private void stones() {
        Spot c = polar(0, 66);
        for (int i = 0; i < 11; i++) {
            double a = i * Math.PI * 2 / 11 + 0.28;
            int x = (int) Math.round(c.x() + Math.cos(a) * 9), z = (int) Math.round(c.z() + Math.sin(a) * 9), y = height(x, z);
            if (road(x, z) < 1.6) continue;
            for (int p = -1; p <= 1; p++) for (int k = 0; k < 3; k++) set(x + (Math.abs(Math.cos(a)) > 0.7 ? 0 : p), y + k, z + (Math.abs(Math.cos(a)) > 0.7 ? p : 0), Bit.THING);
            things.put(key(x, z), new Thing(MENHIR, new Spot(x, y, z), Math.abs(Math.cos(a)) > 0.7 ? 1 : 0));
            keep(x, z, 2);
        }
    }

    /** The bridge over the gorge: its middle has fallen, a trunk lies there instead. */
    private void bridge() {
        List<double[]> way = roads.get(4);
        double[] over = way.stream().min(java.util.Comparator.comparingDouble(p -> gorge(p[0], p[1]))).orElseThrow();
        int top = FLAT - 2;
        for (double[] p : way) top = Math.hypot(p[0] - over[0], p[1] - over[1]) < 7 ? Math.max(top, 0) : top;
        int y = Math.max(height((int) Math.round(over[0] * 0.88), (int) Math.round(over[1] * 0.88)), height((int) Math.round(over[0] * 1.13), (int) Math.round(over[1] * 1.13)));
        for (int x = (int) over[0] - 11; x <= over[0] + 11; x++) for (int z = (int) over[1] - 11; z <= over[1] + 11; z++) {
            double deep = gorge(x, z), side = road(x, z);
            if (side > 2.4) continue;
            if (deep < 5.2) {
                put(x, y - 1, z, Bit.TILE);
                if (side > 1.6) put(x, y, z, Bit.RAIL);
                if (deep > 2.4 && deep < 3.6) for (int k = height(x, z); k < y - 1; k++) put(x, k, z, Bit.BRICK);
            } else {
                // the ground comes up to it
                double to = Math.hypot(x - over[0], z - over[1]);
                height(x, z, (int) Math.round(y + (height(x, z) - y) * smooth(5, 11, to)));
            }
        }
        for (int x = (int) over[0] - 12; x <= over[0] + 12; x++) for (int z = (int) over[1] - 12; z <= over[1] + 12; z++) if (road(x, z) < 3.4 && in(x, z)) kept[x + SIDE][z + SIDE] = true;
        deck = y;
    }

    /** The height at which one walks over the gorge. */
    public int deck;

    /** An orchard under water: trees in rows stand in it to the knees. */
    private void garden() {
        Spot c = polar(240, 65);
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
            int x = c.x() + i * 5 + k, z = c.z() + k * 5 - i;
            if (pond(x, z) > 3 || Math.hypot(x - beacons.get(5).x(), z - beacons.get(5).z()) < 4 || road(x, z) < 2) continue;
            tree(x, z, WILLOW);
        }
        for (double a = 0; a < 7; a += 0.16) {
            int x = (int) Math.round(c.x() + Math.cos(a) * 14), z = (int) Math.round(c.z() + Math.sin(a) * 14);
            if (road(x, z) < 2.5 || noise(x / 3.0, z / 3.0, 17) < 0.42 || gorge(x, z) < 7 || water(x, z)) continue;
            wall(x, z, 1);
            if (Math.floorMod(x + z * 3, 5) == 0) wall(x, z, 3);
        }
    }

    /** Steps that wind up around a pillar and end in the air. */
    private void stairs() {
        Spot c = polar(287, 84);
        int y = height(c.x(), c.z());
        level(c.x(), c.z(), 5, y);
        for (int k = 0; k < 17; k++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (k < 13 || hash(x + k, z, 18) < 0.55) put(c.x() + x, y + k, c.z() + z, hash(x * 5 + k, z, 19) < 0.3 ? Bit.BROKEN : Bit.BRICK);
        for (int k = 0; k < 44; k++) {
            double a = k * 0.33;
            int up = k / 3;
            for (double d = 2; d <= 4; d += 0.5) {
                int x = (int) Math.round(c.x() + Math.cos(a) * d), z = (int) Math.round(c.z() + Math.sin(a) * d);
                if (k > 30 && hash(k, 3, 20) < 0.3) continue;
                put(x, y + up, z, Bit.TILE);
            }
        }
        keep(c.x(), c.z(), 5);
    }

    /** Somebody very large who lay down here long ago: a back, a head, a hand, all stone and moss. */
    private void giant() {
        Spot c = polar(192, 83);
        double[][] balls = {{0, 0, 7, 5}, {0, 7, 6.2, 4.6}, {1, 13, 5.4, 4}, {-1, -9.5, 4.4, 4.4}, {-6.5, -5, 2.4, 2.1}, {-9, -8, 2.2, 1.8}, {-10.5, -11, 2.3, 1.4}, {6, 17, 2.8, 2.3}, {5, 21, 2.6, 1.9}};
        int y = height(c.x(), c.z());
        for (double[] b : balls) for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int k = -3; k <= 6; k++) {
            if (Math.pow(x / b[2], 2) + Math.pow(z / b[2], 2) + Math.pow(k / b[3], 2) > 1) continue;
            int px = (int) Math.round(c.x() + b[0]) + x, pz = (int) Math.round(c.z() + b[1]) + z;
            if (!in(px, pz) || road(px, pz) < 2 || k + y < height(px, pz)) continue;
            put(px, y + k, pz, noise(px / 3.0, pz / 3.0 + k, 21) > 0.48 ? Bit.MOSSY : Bit.ROCK);
        }
        // two closed eyes
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) for (int z = -18; z < 0; z++) {
            Spot e = new Spot(c.x() - 1 + s * 2, y + 1, c.z() + z);
            if (bits.containsKey(e)) {
                bits.put(new Spot(e.x() + k * s, e.y(), e.z()), Bit.TILE);
                break;
            }
        }
        keep(c.x(), c.z() + 3, 14);
    }

    /** A landing at the sea, with the ribs of a ship. */
    private void harbour() {
        Spot s = polar(60, 104);
        double turn = Math.atan2(-s.z(), -s.x());
        for (double d = 12; d < 27; d += 0.4) for (int k = -1; k <= 1; k++) {
            int x = (int) Math.round(s.x() + Math.cos(turn + 0.32) * d - Math.sin(turn + 0.32) * k), z = (int) Math.round(s.z() + Math.sin(turn + 0.32) * d + Math.cos(turn + 0.32) * k);
            if (!in(x, z) || !water(x, z)) continue;
            set(x, WATER, z, hash(x, z, 31) < 0.2 ? Bit.SLAB : Bit.PLANK);
        }
        Spot w = polar(44, 86);
        for (int i = -4; i <= 4; i++) for (double a = 0; a <= Math.PI; a += 0.2) {
            double wide = 3.4 * Math.sqrt(1 - Math.pow(i / 5.0, 2));
            if (i % 2 != 0 && Math.sin(a) < 0.85) continue;
            int x = (int) Math.round(w.x() + Math.cos(a) * wide), y = (int) Math.round(height(w.x(), w.z()) + 3.2 - Math.sin(a) * 3.4), z = w.z() + i * 2;
            if (in(x, z) && y >= height(x, z)) put(x, y, z, Bit.TRUNK);
        }
        keep(w.x(), w.z(), 9);
    }

    // ------------------------------------------------------------------ what grows

    private boolean open(int x, int z) {
        return in(x, z) && free(x, z) && !kept(x, z) && !water(x, z) && gorge(x, z) > 5.5;
    }

    /** From where one wakes the door of her house is to be seen. */
    private static boolean lane(int x, int z, double wide) {
        return Math.abs(x) < wide && z < -9 && z > -36;
    }

    private void woods() {
        List<int[]> stems = new ArrayList<>();
        for (int i = 0; i < 40000; i++) {
            int x = r.nextInt(SIDE * 2 - 5) - SIDE + 3, z = r.nextInt(SIDE * 2 - 5) - SIDE + 3, where = part(x, z);
            double d = Math.hypot(x, z), thick = where == 2 ? 0.9 : where == 8 ? 0.45 : where == 7 || where == 9 ? 0.12 : 0.03 + 0.6 * smooth(0.44, 0.66, noise(x / 12.0, z / 12.0, 14));
            if (lane(x, z, 9) || d < GLADE - 4 || r.nextDouble() > thick || road(x, z) < 3 || !open(x, z) || Math.abs(d - WALL[0]) < 2 || Math.abs(d - WALL[1]) < 2 || Math.abs(d - WALL[2]) < 2) continue;
            double apart = where == 2 ? 5 : 5.8;
            if (stems.stream().anyMatch(s -> Math.hypot(s[0] - x, s[1] - z) < apart) || lost.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 3) || beacons.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 6)) continue;
            stems.add(new int[]{x, z});
            double wet = Math.min(Math.min(lake(x, z), sea(x, z)), pond(x, z)), kind = noise(x / 15.0, z / 15.0, 23) + 0.25 * (hash(x, z, 24) - 0.5);
            tree(x, z, wet < 7 && hash(x, z, 25) < 0.5 || where == 2 && hash(x, z, 25) < 0.14 ? WILLOW : kind < 0.5 ? FIR : OAK);
        }
    }

    /** One of the drawn things: its look when this place is ours (a kind of CandleHouseBlock), its foot, a turn of 0 to 3 quarters. */
    public record Thing(int kind, Spot at, int turn) {}

    public static final int CAP = 26, WILLOW = 28, FIR = 29, OAK = 30, MENHIR = 31, BLOOMS = 32, SEAT = 33, SCORCHED = 34;
    public final Map<Long, Thing> things = new HashMap<>();

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** What is drawn with its foot in this column, or null. */
    public Thing thing(int x, int z) {
        return things.get(key(x, z));
    }

    private void thing(int kind, int x, int z) {
        things.put(key(x, z), new Thing(kind, new Spot(x, height(x, z), z), (int) (hash(x, z, 26) * 4)));
    }

    private void tree(int x, int z, int kind) {
        for (int k = 0; k < (kind == FIR ? 6 : 5); k++) set(x, height(x, z) + k, z, Bit.THING);
        thing(kind, x, z);
    }

    /** The lamps of this land: tall mushrooms whose hats shine from below. */
    private void mushrooms() {
        for (int i = 0, n = 0; i < 6000 && n < 46; i++) {
            int x = r.nextInt(SIDE * 2 - 9) - SIDE + 5, z = r.nextInt(SIDE * 2 - 9) - SIDE + 5;
            double d = Math.hypot(x, z);
            if (lane(x, z, 10) || d < 19 || !open(x, z) || road(x, z) < 2 || road(x, z) > (n % 3 == 0 ? 99 : 5) || Math.abs(d - WALL[0]) < 3 || Math.abs(d - WALL[1]) < 3 || Math.abs(d - WALL[2]) < 3
                    || mushrooms.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 9) || lost.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 3)) continue;
            if (things.values().stream().anyMatch(s -> Math.hypot(s.at.x() - x, s.at.z() - z) < 4)) continue;
            boolean over = false;
            for (int k = 0; k <= 6; k++) for (int[] s : SIDES) over |= bits.containsKey(new Spot(x + s[0], height(x, z) + k, z + s[1]));
            if (over) continue;
            for (int k = 0; k < 5; k++) set(x, height(x, z) + k, z, Bit.THING);
            thing(CAP, x, z);
            mushrooms.add(new Spot(x, height(x, z) + 5, z));
            n++;
        }
    }

    public final List<Spot> mushrooms = new ArrayList<>();

    /** Three things lie in the glade from the beginning, four in every part. */
    private void gifts() {
        for (int part = 0; part <= PARTS; part++) for (int i = 0, n = 0; i < 20000 && n < (part == 0 ? 3 : 4); i++) {
            int x = r.nextInt(SIDE * 2 - 9) - SIDE + 5, z = r.nextInt(SIDE * 2 - 9) - SIDE + 5;
            double d = Math.hypot(x, z);
            if (part(x, z) != part || d < 16 || part == 0 && d > 23 || d > WALL[2] - 4 || !open(x, z) || !roomyFor(x, z) || Math.hypot(x - GATE.x(), z - GATE.z()) < 5
                    || gifts.keySet().stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 11) || part > 0 && Math.hypot(x - beacons.get(part - 1).x(), z - beacons.get(part - 1).z()) < 5) continue;
            gifts.put(on(x, z), part);
            keep(x, z, 1.5);
            n++;
        }
    }

    private static boolean byHouse(int x, int z) {
        for (Spot s : HOUSES) if (Math.hypot(s.x() - x, s.z() - z) < 5.5) return true;
        return false;
    }

    private void meadows() {
        thing(SEAT, 7, -14);
        keep(7, -14, 3);
        for (int i = 0, n = 0; i < 4000 && n < 70; i++) {
            int x = r.nextInt(SIDE * 2 - 9) - SIDE + 5, z = r.nextInt(SIDE * 2 - 9) - SIDE + 5;
            double d = Math.hypot(x, z);
            if (lane(x, z, 2.5) || d < 12 || d > (n < 14 ? GLADE : SIDE - 4) || !open(x, z) || byHouse(x, z) || road(x, z) < 1.6 || skin(x, z) == Skin.BED || things.values().stream().anyMatch(s -> Math.hypot(s.at.x() - x, s.at.z() - z) < 3)) continue;
            thing(BLOOMS, x, z);
            n++;
        }
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            int y = height(x, z);
            Skin s = skin(x, z);
            double n = hash(x, z, 20), wild = noise(x / 7.0, z / 7.0, 21), kind = noise(x / 11.0, z / 11.0, 22);
            if (s == Skin.BED) {
                if (y == WATER - 1 && n < 0.10 && !bits.containsKey(new Spot(x, WATER, z))) put(x, WATER, z, Bit.LILY);
                continue;
            }
            if (byHouse(x, z) || Math.hypot(GATE.x() - x, GATE.z() - z) < 3 || Math.hypot(x, z) < 11 || bits.containsKey(new Spot(x, y, z)) || gifts.containsKey(new Spot(x, y, z)) || gorge(x, z) < 5.2) continue;
            if (s == Skin.SHORE) {
                if (n < 0.22) for (int k = 0; k < 2 + (n < 0.1 ? 1 : 0); k++) put(x, y + k, z, Bit.REED);
                else if (n > 0.9) put(x, y, z, Bit.SPROUT);
            } else if (s == Skin.GRASS || s == Skin.MOSS) {
                if (wild > 0.62 && n < 0.30) {
                    put(x, y, z, Bit.FERN);
                    put(x, y + 1, z, Bit.FERN_TOP);
                } else if (kind > 0.60 && n < 0.34) put(x, y, z, n < 0.18 ? Bit.ALLIUM : Bit.ORCHID);
                else if (kind < 0.34 && n < 0.30) put(x, y, z, n < 0.2 ? Bit.ROOTS : Bit.SPROUT);
                else if (n > 0.992) put(x, y, z, Bit.CRYSTAL);
                else if (n > 0.978) put(x, y, z, Bit.BUSH);
                else if (n < 0.13 + 0.3 * wild) put(x, y, z, Bit.GRASS);
            }
        }
    }
}
