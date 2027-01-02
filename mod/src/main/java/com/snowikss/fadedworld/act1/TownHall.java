package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** How the hut grows into the town hall, block after block, without Minecraft. Three stages; the Porter lays them in this order. */
public final class TownHall {
    public enum Part { BRICK, LOG, PLANK, GLASS, TILE, TILE_EAST, TILE_WEST, TABLE, FENCE, SLAB, CRYSTAL, BANNER }

    /** What a stage takes from the stock. */
    public static final int PRICE = 6, STAGES = 3;
    /** Where he stands while he builds; the table with the map. */
    public static final Spot SITE = new Spot(6, 0, 46), TABLE = new Spot(3, 0, 48);

    private static final List<List<Map.Entry<Spot, Part>>> PLAN = List.of(list(1), list(2), list(3));

    public static List<Map.Entry<Spot, Part>> stage(int i) {
        return PLAN.get(i);
    }

    private static List<Map.Entry<Spot, Part>> list(int stage) {
        Map<Spot, Part> out = new LinkedHashMap<>();
        switch (stage) {
            case 1 -> {
                out.put(TABLE, Part.TABLE);
                // an upper floor that stands out a little over the walls
                for (int x = -5; x <= 5; x++) for (int z = 42; z <= 51; z++) if (edge(x, z)) out.put(new Spot(x, 4, z), (x + z) % 2 == 0 ? Part.LOG : Part.PLANK);
                for (int y = 5; y <= 7; y++) for (int x = -5; x <= 5; x++) for (int z = 42; z <= 51; z++) {
                    if (!edge(x, z)) continue;
                    boolean post = Math.abs(x) == 5 && (z == 42 || z == 51 || z == 46) || Math.abs(x) == 2 && (z == 42 || z == 51);
                    boolean window = y == 6 && (Math.abs(x) <= 1 || Math.abs(x) == 5 && (z == 44 || z == 48 || z == 49));
                    out.put(new Spot(x, y, z), post ? Part.LOG : window ? Part.GLASS : y == 5 ? Part.BRICK : Part.PLANK);
                }
            }
            case 2 -> {
                for (int k = 0; k <= 6; k++) for (int z = 41; z <= 52; z++) {
                    int w = 6 - k, y = 7 + k;
                    if (w == 0) out.put(new Spot(0, y, z), Part.TILE);
                    else {
                        out.put(new Spot(-w, y, z), Part.TILE_EAST);
                        out.put(new Spot(w, y, z), Part.TILE_WEST);
                    }
                    if (z == 42 || z == 51) for (int x = -w + 1; x < w; x++) if (y > 7) out.put(new Spot(x, y, z), y == 9 && Math.abs(x) == 0 ? Part.GLASS : Part.PLANK);
                }
            }
            default -> {
                // the porch and the spire
                for (int s : new int[]{-3, 3}) for (int y = 0; y < 3; y++) out.put(new Spot(s, y, 41), Part.FENCE);
                for (int x = -4; x <= 4; x++) for (int z = 40; z <= 42; z++) out.put(new Spot(x, 3, z), Part.SLAB);
                for (int x = -1; x <= 1; x++) for (int z = 45; z <= 47; z++) for (int y = 12; y <= 15; y++) {
                    if (x == 0 && z == 46) continue;
                    boolean corner = x != 0 && z != 46;
                    out.put(new Spot(x, y, z), corner ? Part.LOG : y == 14 ? Part.GLASS : Part.BRICK);
                }
                for (int x = -2; x <= 2; x++) for (int z = 44; z <= 48; z++) out.put(new Spot(x, 16, z), Part.SLAB);
                for (int x = -1; x <= 1; x++) for (int z = 45; z <= 47; z++) out.put(new Spot(x, 17, z), Part.TILE);
                out.put(new Spot(0, 18, 46), Part.TILE);
                out.put(new Spot(0, 19, 46), Part.CRYSTAL);
                for (int s : new int[]{-3, 3}) out.put(new Spot(s, 2, 42), Part.BANNER);
            }
        }
        return new ArrayList<>(out.entrySet());
    }

    private static boolean edge(int x, int z) {
        return Math.abs(x) == 5 || z == 42 || z == 51;
    }

    private TownHall() {}
}
