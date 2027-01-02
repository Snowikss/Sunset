package com.snowikss.fadedworld.act1;
import java.util.*;
/** Nothing of the garden stands where something else does; prints the first village. */
public class GardenTest {
    public static void main(String[] a) {
        boolean ok = true; int least = 9999;
        for (int seed = 0; seed < 60; seed++) {
            Act1Map m = new Act1Map(seed, seed % 5); Garden g = new Garden(m, seed); int plants = 0;
            for (var e : g.all.entrySet()) { var s = e.getKey(); var p = e.getValue();
                if (p.name().startsWith("BLOOM")) { ok &= m.at(s.x(), s.y(), s.z()) == Act1Map.Tile.HEDGE; continue; }
                if (s.y() >= 0) { plants++; ok &= m.at(s.x(), s.y(), s.z()) == Act1Map.Tile.AIR && m.at(s.x(), -1, s.z()) == Act1Map.Tile.GRASS; }
                ok &= Act1Map.inside(s.x(), s.z()); }
            least = Math.min(least, plants);
            if (seed == 0) for (int z = -29; z <= 29; z++) { StringBuilder b = new StringBuilder();
                for (int x = -29; x <= 29; x++) { var t = m.at(x, 0, z); var p = g.all.get(new Act1Map.Spot(x, 0, z)); var f = g.all.get(new Act1Map.Spot(x, -1, z));
                    b.append(t != Act1Map.Tile.AIR ? t == Act1Map.Tile.WALL || t == Act1Map.Tile.LOG ? '#' : t == Act1Map.Tile.GLASS ? 'O' : t == Act1Map.Tile.CHEST ? 'C' : t == Act1Map.Tile.POST ? 'L' : 'h'
                        : p != null ? p == Garden.Plant.GRASS || p == Garden.Plant.FERN ? '"' : p.ordinal() >= Garden.Plant.WHEAT.ordinal() && p.ordinal() <= Garden.Plant.BEET.ordinal() ? 'w' : '*' : f != null ? f.ordinal() < 3 ? '=' : '-' : m.at(x, -1, z) == Act1Map.Tile.PATH ? '.' : ' '); }
                System.out.println(b); } }
        System.out.println(ok && least > 250 ? "GARDEN OK, plants at least " + least : "GARDEN BROKEN " + ok + " " + least);
        if (!ok || least <= 250) System.exit(1);
    }
}
