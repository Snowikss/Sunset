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
    public enum Bit { TRUNK, ROOT, ROCK, MOSSY, BRICK, BROKEN, PILLAR, TILE, PLANK, RAIL, WEB, STEM, CAP, LEAF, BLOOM, WATER, LILY, PICKLE, REED, GRASS, FERN, FERN_TOP, SPROUT, ROOTS, ALLIUM, ORCHID, BELL, CRYSTAL, BUSH, VINE, SLAB;
        public boolean solid() {
            return ordinal() <= CAP.ordinal();
        }
    }

    /** A part of the land: its name, the way it lies in degrees, how far its beacon stands. */
    public record Part(String name, double turn, double far) {}

    public static final List<Part> PART = List.of(new Part("Озеро", 300, 47), new Part("Ночной лес", 180, 46), new Part("Старая деревня", 60, 46),
            new Part("Поющие камни", 0, 66), new Part("Ущелье", 120, 67), new Part("Затонувший сад", 240, 66),
            new Part("Лестница в небо", 300, 86), new Part("Спящий великан", 180, 86), new Part("Последний причал", 60, 86));

    /** Where one wakes, and where the gate to the raids stands. */
    public static final Spot WAKE = new Spot(0, FLAT, -19), GATE = new Spot(-15, FLAT, -13);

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
        for (int i = 0; i < PARTS; i++) shelter(i);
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

    private static double noise(double x, double z, int k) {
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
            int x = (int) Math.round(c.x() + Math.cos(a) * 9), z = (int) Math.round(c.z() + Math.sin(a) * 9), y = height(x, z), tall = 4 + (int) (hash(x, z, 13) * 3);
            if (road(x, z) < 1.6) continue;
            for (int p = 0; p < 2; p++) for (int k = -1; k < tall - p; k++) put(x + (Math.abs(Math.cos(a)) > 0.7 ? 0 : p), y + k, z + (Math.abs(Math.cos(a)) > 0.7 ? p : 0), hash(x + k, z + p, 13) < 0.3 ? Bit.MOSSY : Bit.ROCK);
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
            tree(x, z, 4, 1.9, true);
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

    private void woods() {
        List<int[]> stems = new ArrayList<>();
        for (int i = 0; i < 14000; i++) {
            int x = r.nextInt(SIDE * 2 - 5) - SIDE + 3, z = r.nextInt(SIDE * 2 - 5) - SIDE + 3, where = part(x, z);
            double d = Math.hypot(x, z), thick = where == 2 ? 0.9 : where == 8 ? 0.30 : where == 7 || where == 9 ? 0.08 : where == 0 ? 0 : 0.02 + 0.22 * smooth(0.55, 0.8, noise(x / 12.0, z / 12.0, 14));
            if (d < GLADE + 3 || r.nextDouble() > thick || road(x, z) < 2.8 || !open(x, z) || Math.abs(d - WALL[0]) < 2 || Math.abs(d - WALL[1]) < 2 || Math.abs(d - WALL[2]) < 2) continue;
            double apart = where == 2 ? 5 : 8;
            if (stems.stream().anyMatch(s -> Math.hypot(s[0] - x, s[1] - z) < apart) || lost.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 3) || beacons.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 6)) continue;
            stems.add(new int[]{x, z});
            boolean old = where == 2 && r.nextInt(4) == 0 || r.nextInt(14) == 0;
            tree(x, z, old ? 11 + r.nextInt(5) : 6 + r.nextInt(4), old ? 4.2 : 2.7, r.nextInt(7) == 0);
        }
    }

    /** A stem that leans a little, some boughs, and a crown of balls at their ends. */
    private void tree(int x, int z, int tall, double wide, boolean bloom) {
        int y = height(x, z);
        boolean old = tall > 10;
        double lean = r.nextDouble() * 7, px = x, pz = z;
        List<double[]> balls = new ArrayList<>();
        for (int k = 0; k < tall; k++) {
            px += Math.cos(lean) * 0.10;
            pz += Math.sin(lean) * 0.10;
            int cx = (int) Math.round(px), cz = (int) Math.round(pz);
            put(cx, y + k, cz, Bit.TRUNK);
            if (old && k < tall * 0.6) {
                put(cx + 1, y + k, cz, Bit.TRUNK);
                put(cx, y + k, cz + 1, Bit.TRUNK);
                put(cx + 1, y + k, cz + 1, Bit.TRUNK);
            }
        }
        if (old) for (int k = 0; k < 6; k++) {
            double a = k * 1.05 + lean;
            for (int s = 1; s <= 3; s++) {
                int cx = (int) Math.round(x + 0.5 + Math.cos(a) * (s + 0.7)), cz = (int) Math.round(z + 0.5 + Math.sin(a) * (s + 0.7));
                for (int g = height(cx, cz); g < y + 3 - s; g++) put(cx, g, cz, Bit.ROOT);
            }
        }
        balls.add(new double[]{px, y + tall, pz, wide});
        for (int k = 0; k < (old ? 6 : 3); k++) {
            double a = lean + k * (old ? 1.05 : 2.1) + r.nextDouble() * 0.5, out = wide * (0.8 + r.nextDouble() * 0.35), up = tall - 1.5 - r.nextDouble() * (old ? 4 : 1.5);
            for (double s = 0; s <= 1; s += 0.15) put((int) Math.round(px + Math.cos(a) * out * s), (int) Math.round(y + up - 2 + 2 * s), (int) Math.round(pz + Math.sin(a) * out * s), Bit.TRUNK);
            balls.add(new double[]{px + Math.cos(a) * out, y + up, pz + Math.sin(a) * out, wide * (0.62 + r.nextDouble() * 0.25)});
        }
        for (double[] b : balls) for (int a = -6; a <= 6; a++) for (int c = -6; c <= 6; c++) for (int k = -4; k <= 5; k++) {
            int cx = (int) Math.round(b[0]) + a, cy = (int) Math.round(b[1]) + k, cz = (int) Math.round(b[2]) + c;
            double d = Math.sqrt(Math.pow(cx - b[0], 2) + 1.9 * Math.pow(cy - b[1], 2) + Math.pow(cz - b[2], 2));
            if (d > b[3] - 0.7 * hash(cx + cy * 31, cz, 16) || cy < height(cx, cz) + 3) continue;
            put(cx, cy, cz, bloom && hash(cx, cz + cy * 17, 17) < 0.5 ? Bit.BLOOM : Bit.LEAF);
            // some of it hangs down
            if (cy < b[1] - 0.5 && hash(cx, cz, 18) < 0.13) for (int g = 1; g <= 1 + hash(cx, cz, 19) * (old ? 5 : 3); g++) if (cy - g > height(cx, cz) + 2) put(cx, cy - g, cz, Bit.VINE);
        }
    }

    /** The lamps of this land: tall mushrooms whose hats shine from below. */
    private void mushrooms() {
        for (int i = 0, n = 0; i < 6000 && n < 46; i++) {
            int x = r.nextInt(SIDE * 2 - 9) - SIDE + 5, z = r.nextInt(SIDE * 2 - 9) - SIDE + 5;
            double d = Math.hypot(x, z);
            if (d < 17 || !open(x, z) || road(x, z) < 2 || road(x, z) > (n % 3 == 0 ? 99 : 5) || Math.abs(d - WALL[0]) < 3 || Math.abs(d - WALL[1]) < 3 || Math.abs(d - WALL[2]) < 3
                    || mushrooms.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 9) || lost.stream().anyMatch(s -> Math.hypot(s.x() - x, s.z() - z) < 3)) continue;
            int y = height(x, z), tall = 2 + r.nextInt(3);
            boolean over = false;
            for (int k = 0; k <= tall + 1; k++) for (int[] s : SIDES) over |= bits.containsKey(new Spot(x + s[0], y + k, z + s[1]));
            if (over) continue;
            for (int k = 0; k < tall; k++) put(x, y + k, z, Bit.STEM);
            put(x, y + tall, z, Bit.PICKLE);            // the light itself
            for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) if (a != 0 || c != 0) put(x + a, y + tall, z + c, Bit.CAP);
            put(x, y + tall + 1, z, Bit.CAP);
            mushrooms.add(new Spot(x, y + tall, z));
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

    private void meadows() {
        for (int x = -SIDE; x <= SIDE; x++) for (int z = -SIDE; z <= SIDE; z++) {
            int y = height(x, z);
            Skin s = skin(x, z);
            double n = hash(x, z, 20), wild = noise(x / 7.0, z / 7.0, 21), kind = noise(x / 11.0, z / 11.0, 22);
            if (s == Skin.BED) {
                if (y == WATER - 1 && n < 0.10 && !bits.containsKey(new Spot(x, WATER, z))) put(x, WATER, z, Bit.LILY);
                continue;
            }
            if (Math.hypot(x, z) < 11 || bits.containsKey(new Spot(x, y, z)) || gifts.containsKey(new Spot(x, y, z)) || gorge(x, z) < 5.2) continue;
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
