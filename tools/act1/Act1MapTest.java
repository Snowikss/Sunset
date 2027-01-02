package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.*;
import java.util.*;

/** Walks through the plan: from the hut into the barrier, along every route, to every chest; spreads the light and draws the map. */
public final class Act1MapTest {
    static int bad;
    static Act1Map m = new Act1Map();
    static boolean quiet;
    static void check(String what, boolean ok) { if (!quiet || !ok) System.out.println((ok ? "OK " : "FAIL ") + what); if (!ok) bad++; }
    static int ring = Act1Map.RING; static boolean cracked;
    static boolean free(int x, int z) { return m.at(x, 0, z) == Tile.AIR && m.at(x, 1, z) == Tile.AIR && !Act1Map.glass(x, 0, z, ring, cracked); }

    static Set<Long> flood(int x0, int z0, boolean in) {
        Set<Long> seen = new HashSet<>(); ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x0, z0}); seen.add(key(x0, z0));
        while (!q.isEmpty()) { int[] c = q.poll();
            for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) { int x = c[0]+d[0], z = c[1]+d[1];
                if (Math.hypot(x, z) > Act1Map.EDGE || in && !Act1Map.within(x, z, ring) || !free(x, z) || !seen.add(key(x, z))) continue;
                q.add(new int[]{x, z}); } }
        return seen;
    }
    /** The ways of the shadows: from place to place, never into the light. */
    static void ways() {
        List<Spot> to = new ArrayList<>(Act1Map.LOST);
        to.add(new Spot(0, 0, 44)); to.add(new Spot(-ring - 2, 0, -4)); to.add(new Spot(-5, 0, 41)); to.add(new Spot(ring > 34 ? 8 : 4, 0, ring > 34 ? 40 : ring + 4)); to.add(new Spot(-3, 0, (int) Act1Map.round(ring)));
        boolean out = true, there = true;
        for (Spot a : to) for (Spot b : to) { double x = a.x(), z = a.z(); int n = 0;
            while (Math.hypot(b.x() - x, b.z() - z) > 1 && n++ < 2000) {
                double[] w = Act1Map.around(x, z, b.x(), b.z(), ring); double tx = w == null ? b.x() : w[0], tz = w == null ? b.z() : w[1], d = Math.hypot(tx - x, tz - z);
                x += (tx - x) / Math.max(d, .5) * .5; z += (tz - z) / Math.max(d, .5) * .5; out &= Math.hypot(x, z) > ring + .9; }
            there &= n < 400; }
        check("the shadows come everywhere " + ring, there); check("the shadows stay out of the light " + ring, out); check("the scout has a place " + ring, free(ring > 34 ? 8 : 4, ring > 34 ? 40 : ring + 4));
        Set<Long> dark = flood(0, 42, false);
        check("the fourth hole leads into the village", flood(4, 4, true).contains(key(-19, 20)) && flood(4, 4, true).contains(key(-20, 20)));
        for (Spot s : Act1Map.LOST) check("the lost one at " + s + " can be reached", dark.contains(key(s.x(), s.z())));
    }
    static long key(int x, int z) { return (x + 1000L) * 10000 + z + 1000; }

    static Map<Spot, Integer> light(Set<Spot> out) {
        Map<Spot, Integer> l = new HashMap<>(); ArrayDeque<Spot> q = new ArrayDeque<>();
        for (var e : m.tiles.entrySet()) if ((e.getValue() == Tile.LAMP && !out.contains(e.getKey())) || e.getValue() == Tile.HEART) { l.put(e.getKey(), 15); q.add(e.getKey()); }
        while (!q.isEmpty()) { Spot s = q.poll(); int v = l.get(s);
            for (int[] d : new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}) { Spot n = new Spot(s.x()+d[0], s.y()+d[1], s.z()+d[2]);
                Tile t = m.at(n.x(), n.y(), n.z()); if (n.y() < 0 || n.y() > 12) continue;
                int w = v - 1; if (t == Tile.HEDGE || t == Tile.CROWN) w = v - 1; else if (t != Tile.AIR && t != Tile.GLASS && t != Tile.POST) continue;
                if (w > l.getOrDefault(n, 0)) { l.put(n, w); q.add(n); } } }
        return l;
    }

    static void place(int seed) {
        Set<Long> all = flood(Act1Map.START.x(), Act1Map.START.z(), false), in = flood(3, 3, true);
        check("start is free", free(Act1Map.START.x(), Act1Map.START.z()));
        check("the village is reachable from the hut", all.contains(key(3, 3)));
        for (int[] h : new int[][]{{0, ring}, {-ring, -1}, {(int) Math.round(ring * Math.sqrt(.5)), -(int) Math.round(ring * Math.sqrt(.5))}}) check("hole " + h[0] + " " + h[1], free(h[0], h[1]) && all.contains(key(h[0], h[1])));
        int leaks = 0;
        for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) if (Act1Map.within(x, z, ring) && free(x, z))
            for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) { int nx = x+d[0], nz = z+d[1]; if (!Act1Map.within(nx, nz, ring) && free(nx, nz) && !Act1Map.hole(nx, nz)) leaks++; }
        check("the barrier has no other holes: " + leaks, leaks == 0);
        for (int i = 0; i < m.routes.size(); i++) { Spot[] w = m.routes.get(i); boolean ok = true;
            for (int k = 0; k < w.length; k++) { Spot s = w[k], t = w[(k + 1) % w.length]; ok &= in.contains(key(s.x(), s.z()));
                int n = Math.max(Math.abs(s.x()-t.x()), Math.abs(s.z()-t.z()));
                for (int j = 0; j <= n; j++) { int x = s.x()+Math.round((t.x()-s.x())*j/(float)n), z = s.z()+Math.round((t.z()-s.z())*j/(float)n); if (!free(x, z)) { ok = false; System.out.println("  route " + i + " blocked at " + x + " " + z + " " + m.at(x,0,z)); } } }
            check("route " + i, ok); }
        for (Spot c : m.chests) { boolean ok = m.at(c.x(), 0, c.z()) == Tile.CHEST, near = false; for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) near |= in.contains(key(c.x()+d[0], c.z()+d[1])); check("chest " + c, ok && near); }
        for (Spot c : m.lamps) check("lamp " + c, m.at(c.x(), 2, c.z()) == Tile.LAMP && m.at(c.x(), 0, c.z()) == Tile.POST);
        var l = light(Set.of()); int dark = 0, mid = 0, bright = 0;
        StringBuilder map = new StringBuilder();
        for (int z = -32; z <= 50; z++) { for (int x = -32; x <= 32; x++) { int v = l.getOrDefault(new Spot(x, 0, z), 0);
                if (Act1Map.inside(x, z) && free(x, z)) { if (v < 5) dark++; else if (v < 12) mid++; else bright++; }
                Tile t = m.at(x, 0, z); map.append(t == Tile.AIR ? (Act1Map.inside(x, z) ? (v < 5 ? ' ' : v < 12 ? '.' : ':') : ' ') : t == Tile.GLASS ? '#' : t == Tile.CHEST ? 'C' : t == Tile.POST ? 'L' : t == Tile.HEDGE ? 'h' : t == Tile.HAY ? 'H' : t == Tile.TRUNK ? 't' : t == Tile.PROP ? 'P' : 'X'); } map.append('\n'); }
        if (!quiet || seed == 1) { System.out.println(map); } if (!quiet || seed == 1) System.out.println("dark " + dark + " half " + mid + " bright " + bright);
        check("there is enough shade " + seed, dark > (dark + mid + bright) * 0.27 && dark < (dark + mid + bright) * 0.75);
    }

    public static void main(String[] a) {
        for (ring = Act1Map.WIDE; ; ring -= Act1Map.STEP) { quiet = ring != Act1Map.RING; ways(); place(0); if (ring == Act1Map.RING) break; }
        quiet = true; int same = 0; String first = new Act1Map().chests.toString();
        for (int seed = 1; seed <= 300; seed++) { m = new Act1Map(seed * 7919, seed % 5); if (m.chests.toString().equals(first)) same++; check("walkers " + seed, m.routes.size() == 6 + seed % 5); place(seed); }
        quiet = false; check("every number gives another village, fallen back " + same, same < 3); m = new Act1Map();
        StealthBrain b = new StealthBrain(StealthBrain.Settings.tuned());
        for (int[] c : new int[][]{{15,4},{15,12},{7,8},{4,8},{0,4},{0,2}}) { double n = 0, t = 0; while (n < 100 && t < 60) { n += b.gain(n, 0.05, c[1], 0, true, c[0], false, false, 0, false); t += 0.05; } System.out.printf("light %d, %d blocks: seen after %.1f s, sneaking %.1f%n", c[0], c[1], t, t * 2); if (c[0] == 0 && c[1] == 4) check("darkness close by", t > 6 && t < 14); }
        System.out.println(bad == 0 ? "MAP OK" : "MAP BAD " + bad); if (bad > 0) System.exit(1);
    }
}
