package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Home;
import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.Act1Map.Tile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * What makes the village of the Light look lived in: the paved place round its heart, worn ways, flowers along the walls, plots, meadows.
 * Without Minecraft. It only changes the look: nothing of it stops anybody, hides anybody or shines; {@link Act1Map} does not know it.
 */
public final class Garden {
    /** The ones with two blocks of height have a second one named ..._TOP. */
    public enum Plant { PAVED, PAVED_WORN, PAVED_RIM, WORN, PEBBLES, SOIL, PODZOL, MOSS,
        GRASS, FERN, DAISY, DANDELION, POPPY, CORNFLOWER, TULIP_RED, TULIP_ORANGE, TULIP_WHITE, TULIP_PINK, ALLIUM, BLUET, PETALS, WHEAT, CARROT, BEET,
        ROSE, ROSE_TOP, LILAC, LILAC_TOP, PEONY, PEONY_TOP, SUNFLOWER, SUNFLOWER_TOP, BLOOM, BLOOM_TOP }

    /** Every house has its own flowers, by its kind. */
    private static final Plant[][] WALLS = {{Plant.TULIP_RED, Plant.ROSE, Plant.POPPY, Plant.DAISY}, {Plant.ALLIUM, Plant.LILAC, Plant.CORNFLOWER, Plant.TULIP_WHITE}, {Plant.DANDELION, Plant.SUNFLOWER, Plant.TULIP_ORANGE, Plant.DAISY}},
        MEADOWS = {{Plant.DAISY, Plant.BLUET}, {Plant.POPPY, Plant.DAISY}, {Plant.CORNFLOWER, Plant.ALLIUM}, {Plant.DANDELION, Plant.TULIP_ORANGE}, {Plant.PETALS, Plant.TULIP_PINK}};
    private static final Plant[] PLOTS = {Plant.WHEAT, Plant.CARROT, Plant.BEET};
    private static final int PLACE = 5;

    public final Map<Spot, Plant> all = new LinkedHashMap<>();
    private final Act1Map map;
    private final Random r;

    public Garden(Act1Map map, int seed) {
        this.map = map;
        r = new Random(seed * 31L + 4711);
        place();
        for (int i = 0; i < map.houses.size(); i++) yard(map.houses.get(i), i % 3);
        ways();
        for (int i = 0; i < 26; i++) meadow(MEADOWS[i % MEADOWS.length]);
        for (int x = -Act1Map.RING; x <= Act1Map.RING; x++) for (int z = -Act1Map.RING; z <= Act1Map.RING; z++) {
            double wild = Math.sin(x * 0.31 + 1) + Math.cos(z * 0.27) + Math.sin((x + z) * 0.17);
            if (r.nextDouble() < 0.10 + 0.13 * Math.max(0, wild)) plant(x, z, r.nextInt(7) == 0 ? Plant.FERN : Plant.GRASS);
        }
        map.tiles.forEach((s, t) -> {
            if (t == Tile.HEDGE && r.nextInt(5) < 2) all.put(s, s.y() == 0 ? Plant.BLOOM : Plant.BLOOM_TOP);
        });
    }

    /** Grass is there and nothing stands on it. */
    private boolean green(int x, int z) {
        return Act1Map.inside(x, z) && map.at(x, -1, z) == Tile.GRASS && map.at(x, 0, z) == Tile.AIR && map.at(x, 1, z) == Tile.AIR;
    }

    /** A plant before a chest or a lamp would catch the click that is meant for it. */
    private boolean inTheWay(int x, int z) {
        for (Spot s : map.chests) if (Math.abs(s.x() - x) <= 1 && Math.abs(s.z() - z) <= 1) return true;
        for (Spot s : map.lamps) if (Math.abs(s.x() - x) <= 1 && Math.abs(s.z() - z) <= 1) return true;
        for (Act1Map.Prop p : map.props) if (Math.abs(p.x() - x) <= 1 && Math.abs(p.z() - z) <= 1) return true;
        return Math.abs(Act1Map.MEMORY.x() - x) <= 1 && Math.abs(Act1Map.MEMORY.z() - z) <= 1 || Math.hypot(x, z) > Act1Map.RING - 2;
    }

    private boolean plant(int x, int z, Plant p) {
        Plant ground = all.get(new Spot(x, -1, z));
        if (!green(x, z) || inTheWay(x, z) || all.containsKey(new Spot(x, 0, z)) || ground != null && ground != Plant.SOIL && ground != Plant.PODZOL && ground != Plant.MOSS) return false;
        all.put(new Spot(x, 0, z), p);
        if (p == Plant.ROSE || p == Plant.LILAC || p == Plant.PEONY || p == Plant.SUNFLOWER) all.put(new Spot(x, 1, z), Plant.values()[p.ordinal() + 1]);
        return true;
    }

    private void floor(int x, int z, Plant p) {
        if (Act1Map.inside(x, z) && map.at(x, 0, z) != Tile.WALL && map.at(x, -1, z) != Tile.PLANKS) all.put(new Spot(x, -1, z), p);
    }

    private void place() {
        for (int x = -PLACE; x <= PLACE; x++) for (int z = -PLACE; z <= PLACE; z++) {
            double d = Math.hypot(x, z);
            if (d < PLACE - 0.7) floor(x, z, r.nextInt(4) == 0 ? Plant.PAVED_WORN : Plant.PAVED);
            else if (d < PLACE + 0.3) floor(x, z, Plant.PAVED_RIM);
        }
    }

    private void yard(Home h, int kind) {
        int sx = h.dz(), sz = h.dx();                                  // along the front
        for (int k = 4; k <= 7; k++) for (int w = -1; w <= 1; w++) {
            if (Math.abs(w) == 1 && r.nextInt(5) < k - 4) continue;
            floor(h.x() + h.dx() * k + sx * w, h.z() + h.dz() * k + sz * w, r.nextInt(6) == 0 ? Plant.PEBBLES : Plant.WORN);
        }
        floor(h.x() - h.dx() * 4, h.z() - h.dz() * 4, Plant.WORN);
        for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
            if (Math.max(Math.abs(a), Math.abs(b)) != 4) continue;
            int x = h.x() + a, z = h.z() + b, front = a * h.dx() + b * h.dz(), side = a * sx + b * sz;
            boolean door = Math.abs(front) == 4 && Math.abs(side) <= 1, corner = Math.abs(a) == 4 && Math.abs(b) == 4;
            if (door || r.nextInt(6) == 0 || !green(x, z)) continue;
            floor(x, z, r.nextInt(3) == 0 ? Plant.PODZOL : Plant.SOIL);
            Plant[] own = WALLS[kind];
            Plant p = corner ? own[1] : own[r.nextInt(own.length)];
            // before the windows of the front only low ones
            if (front == 4 && !corner && p == own[1]) p = own[0];
            plant(x, z, p);
        }
        // a plot beside the house, on the side where there is room
        int first = r.nextBoolean() ? 1 : -1;
        for (int s : new int[]{first, -first}) {
            boolean room = true;
            for (int u = 6; u <= 9; u++) for (int v = -2; v <= 2; v++) room &= green(h.x() + sx * s * u + h.dx() * v, h.z() + sz * s * u + h.dz() * v);
            if (!room) continue;
            for (int u = 6; u <= 9; u++) for (int v = -2; v <= 2; v++) {
                int x = h.x() + sx * s * u + h.dx() * v, z = h.z() + sz * s * u + h.dz() * v;
                floor(x, z, Plant.SOIL);
                if (r.nextInt(9) != 0) plant(x, z, PLOTS[(u + kind) % PLOTS.length]);
            }
            break;
        }
    }

    /** The ways the villagers walk are worn wider than one block, and not evenly. */
    private void ways() {
        map.tiles.forEach((s, t) -> {
            if (t != Tile.PATH || all.containsKey(s)) return;
            if (r.nextInt(20) == 0) all.put(s, Plant.PEBBLES);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = s.x() + d[0], z = s.z() + d[1];
                if (r.nextInt(100) < 34 && Act1Map.inside(x, z) && map.at(x, -1, z) == Tile.GRASS && !all.containsKey(new Spot(x, 0, z))) all.putIfAbsent(new Spot(x, -1, z), r.nextInt(12) == 0 ? Plant.PEBBLES : Plant.WORN);
            }
        });
    }

    private void meadow(Plant[] of) {
        int x = r.nextInt(51) - 25, z = r.nextInt(51) - 25;
        double size = 1.6 + r.nextDouble() * 1.8;
        for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
            double d = Math.hypot(a, b) / size;
            if (d > 1 || r.nextDouble() > 0.95 - 0.55 * d) continue;
            plant(x + a, z + b, r.nextInt(4) == 0 ? Plant.GRASS : of[r.nextInt(5) < 3 ? 0 : 1]);
        }
    }
}
