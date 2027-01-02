package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.*;
import java.awt.image.BufferedImage;
import java.util.*;

/** Spreads the light over the land of a raid, walks to every chest as a thief would, along the dark, and draws what it has seen. */
public final class RaidLandTest {
    static final int S = RaidLand.SIDE, W = S * 2 + 1, TOP = 40, LOW = 2;
    static byte[] light(RaidLand m) {
        byte[] l = new byte[W * W * TOP]; ArrayDeque<Integer> q = new ArrayDeque<>();
        boolean[] shut = new boolean[l.length];
        for (int x = -S; x <= S; x++) for (int z = -S; z <= S; z++) for (int y = -LOW; y < TOP - LOW; y++) { Spot s = new Spot(x, y, z); Tile t = m.tiles.get(s); var d = m.deco.get(s); int i = i(x, y, z);
            shut[i] = y < m.height(x, z) || t != null && t != Tile.LAMP && t != Tile.HEART && t != Tile.HEDGE && t != Tile.CHEST && t != Tile.PROP && t != Tile.POST || d == RaidLand.Deco.DECK || d != null && d.ordinal() >= RaidLand.Deco.STONE.ordinal() && d.ordinal() <= RaidLand.Deco.DARK_LOG.ordinal();
            if (t == Tile.LAMP || t == Tile.HEART) { l[i] = 15; q.add(i); } }
        while (!q.isEmpty()) { int i = q.poll(), v = l[i], y = i % TOP, z = i / TOP % W, x = i / TOP / W;
            for (int[] d : new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}) { int a = x+d[0], b = y+d[1], c = z+d[2]; if (a<0||b<0||c<0||a>=W||b>=TOP||c>=W) continue; int n = (a*W+c)*TOP+b; if (shut[n] || l[n] >= v-1) continue; l[n] = (byte)(v-1); q.add(n); } }
        return l;
    }
    static int i(int x, int y, int z) { return ((x + S) * W + z + S) * TOP + y + LOW; }
    static int lit(RaidLand m, byte[] l, int x, int z) { int y = m.height(x, z); return Math.max(l[i(x, y, z)], l[i(x, y + 1, z)]); }

    public static void main(String[] a) throws Exception {
        int bad = 0, seeds = a.length > 1 ? Integer.parseInt(a[1]) : 40; StringBuilder worst = new StringBuilder();
        for (int seed = 1; seed <= seeds; seed++) { int hard = seed % 5; long t0 = System.nanoTime();
            RaidLand m = new RaidLand(seed * 7919, hard); long ms = (System.nanoTime() - t0) / 1000000; byte[] l = light(m);
            int[] cost = new int[W * W]; int[] from = new int[W * W]; Arrays.fill(cost, Integer.MAX_VALUE);
            PriorityQueue<int[]> q = new PriorityQueue<>(Comparator.comparingInt(c -> c[0])); int start = (RaidLand.IN.x() + S) * W + RaidLand.IN.z() + S; cost[start] = 0; from[start] = -1; q.add(new int[]{0, start});
            while (!q.isEmpty()) { int[] c = q.poll(); if (c[0] > cost[c[1]]) continue; int x = c[1] / W - S, z = c[1] % W - S;
                for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) { int nx = x+d[0], nz = z+d[1]; if (Math.hypot(nx, nz) > RaidLand.REACH - 1 || !m.free(nx, nz) || m.height(nx, nz) - m.height(x, z) > 1) continue;
                    int n = (nx + S) * W + nz + S, v = c[0] + 1 + (lit(m, l, nx, nz) >= 5 ? 1000 : 0); if (v < cost[n]) { cost[n] = v; from[n] = c[1]; q.add(new int[]{v, n}); } } }
            int dark = 0, all = 0, most = 0, lost = 0; double sum = 0; Set<Integer> ways = new HashSet<>();
            for (int x = -60; x <= 60; x++) for (int z = -60; z <= 60; z++) if (Math.hypot(x, z) < 60 && m.free(x, z)) { all++; if (lit(m, l, x, z) < 5) dark++; }
            for (Spot c : m.chests) { int best = Integer.MAX_VALUE, at = -1; for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) { int n = (c.x()+d[0]+S)*W+c.z()+d[1]+S; if (cost[n] < best) { best = cost[n]; at = n; } }
                if (at < 0) { lost++; System.out.println("  lost " + c + " " + m.skin(c.x(), c.z())); continue; } most = Math.max(most, best / 1000); sum += best / 1000; for (; at >= 0; at = from[at]) ways.add(at); }
            int stuck = 0; for (Spot[] w : m.routes) for (Spot s : w) if (!m.bridge.containsKey(new Spot(s.x(), 0, s.z())) && cost[(s.x()+S)*W+s.z()+S] == Integer.MAX_VALUE) { stuck++; if (stuck < 3) System.out.println("  stuck " + s + " " + m.skin(s.x(), s.z()) + " " + m.at(s.x(), 0, s.z()) + " " + m.deco.get(s) + " lost of " + w.length); }
            boolean memory = false; for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) memory |= cost[(RaidLand.OLD.x()+d[0]+S)*W+RaidLand.OLD.z()+d[1]+S] < Integer.MAX_VALUE;
            boolean ok = lost == 0 && stuck == 0 && memory && m.houses.size() >= 11 && m.chests.size() >= 13 && dark > all * 0.5 && dark < all * 0.85 && m.lamps.size() >= 9;
            if (!ok || seed <= 3) System.out.println((ok ? "" : "FAIL ") + "land " + seed + ": " + ms + " ms, houses " + m.houses.size() + ", lamps " + m.lamps.size() + ", chests " + m.chests.size() + ", walkers " + m.routes.size() + ", things " + m.props.size() + ", dark " + dark * 100 / all + "%, steps in the light to a chest: most " + most + ", mean " + Math.round(sum / m.chests.size()) + ", lost " + lost + ", stuck " + stuck + ", memory " + memory + ", blocks " + (m.tiles.size() + m.deco.size()));
            if (!ok) bad++;
            if (a.length > 0 && seed <= 2) draw(m, l, ways, a[0] + "/land_" + seed + ".png"); }
        System.out.println(bad == 0 ? "RAID LAND OK" : "RAID LAND BAD " + bad); if (bad > 0) System.exit(1);
    }

    static void draw(RaidLand m, byte[] l, Set<Integer> ways, String to) throws Exception {
        int k = 5; BufferedImage p = new BufferedImage(W * k, W * k, BufferedImage.TYPE_INT_RGB);
        int[] skins = {0x6f9a3e, 0x86a848, 0x5f7f36, 0x58702f, 0xa08050, 0x8c8276, 0xb08a70, 0x8c4a38, 0x6b4a2e, 0xcdb98a, 0x807a60, 0x8a6238, 0x777a72};
        for (int x = -S; x <= S; x++) for (int z = -S; z <= S; z++) { int y = m.height(x, z), c = skins[m.skin(x, z).ordinal()], top = y;
            for (int g = TOP - LOW - 1; g >= y; g--) { Spot s = new Spot(x, g, z); Tile t = m.tiles.get(s); var d = m.deco.get(s); if (t == null && d == null) continue; top = g;
                c = t != null ? switch (t) { case ROOF, WALL, LOG -> 0xb5532f; case LAMP, HEART -> 0xffffff; case CHEST -> 0xffe040; case HEDGE -> 0x2f5a22; case HAY -> 0xd8b040; case PROP -> 0xd07a50; case MEMORY, MEMORY_TOP -> 0xc060ff; default -> 0x555555; }
                    : switch (d) { case WATER, LILY -> 0x3a78b0; case DECK, RAIL -> 0xa07040; case STONE, MOSSY -> 0x7c8076; case OAK, OAK_LOG -> 0x4a7a2c; case BIRCH, BIRCH_LOG -> 0x7fa04a; case DARK, DARK_LOG -> 0x2c5426; case BLOSSOM -> 0xd88ab0; case WHEAT -> 0xd0b048; case SUN, SUN_TOP -> 0xf0c020; case GRASS, TALL, TALL_TOP, FERN, FERN_TOP -> blend(c, 0x5c8a34); default -> 0xd06080; };
                break; }
            int v = l[i(x, Math.min(top + (m.tiles.containsKey(new Spot(x, top, z)) || m.deco.containsKey(new Spot(x, top, z)) ? 1 : 0), TOP - LOW - 1), z)]; double b = v >= 5 ? 0.45 + v / 15.0 * 0.75 : 0.26 + v * 0.02, e = 1 + (m.height(x, z) - m.height(x - 1, z - 1)) * 0.14 ;
            b *= e; double rr = (c >> 16 & 255) * b * (v >= 5 ? 1.1 : 0.75), gg = (c >> 8 & 255) * b * (v >= 5 ? 0.95 : 0.8), bb = (c & 255) * b * (v >= 5 ? 0.7 : 1) + (v < 5 ? 26 : 0);
            if (ways.contains((x + S) * W + z + S)) { rr = v >= 5 ? 255 : 120; gg = v >= 5 ? 40 : 230; bb = v >= 5 ? 40 : 255; }
            if (Math.round(Math.hypot(x, z)) == RaidLand.REACH) { rr = 255; gg = 190; bb = 90; }
            int q = (int) Math.min(255, rr) << 16 | (int) Math.min(255, gg) << 8 | (int) Math.min(255, bb); for (int i = 0; i < k; i++) for (int j = 0; j < k; j++) p.setRGB((x + S) * k + i, (z + S) * k + j, q); }
        javax.imageio.ImageIO.write(p, "png", new java.io.File(to));
    }
    static int blend(int a, int b) { return ((a >> 1) & 0x7f7f7f) + ((b >> 1) & 0x7f7f7f); }
}
