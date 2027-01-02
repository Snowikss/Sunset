package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.HomeLand.Bit;
import java.awt.image.BufferedImage;
import java.util.*;

/** Walks from the place where one wakes to everything there is in the land of the Darkness, looks whether the beams can be hidden from, and draws it. */
public final class HomeLandTest {
    static final int S = HomeLand.SIDE, W = S * 2 + 1;
    static int feet(HomeLand m, int x, int z) { // the deck of the bridge and the piers count as ground
        int y = m.height(x, z); for (int k = Math.max(y, HomeLand.WATER); k <= Math.max(y, m.deck) ; k++) { Bit b = m.bits.get(new Spot(x, k, z)); if (b == Bit.TILE && k == m.deck - 1 || (b == Bit.PLANK || b == Bit.SLAB) && k == HomeLand.WATER) return k + 1; } return y; }
    static boolean free(HomeLand m, int x, int y, int z) { for (int k = 0; k < 2; k++) { Bit b = m.bits.get(new Spot(x, y + k, z)); if (b != null && b.solid()) return false; } return true; }
    public static void main(String[] a) throws Exception {
        long t = System.nanoTime(); HomeLand m = new HomeLand(); System.out.println("made in " + (System.nanoTime() - t) / 1000000 + " ms, bits " + m.bits.size() + ", mushrooms " + m.mushrooms.size() + ", things " + m.things.size() + ", gifts " + m.gifts.size());
        int bad = 0; int[][] seen = new int[W][W]; for (int[] r : seen) Arrays.fill(r, -1); ArrayDeque<int[]> q = new ArrayDeque<>(); q.add(new int[]{HomeLand.WAKE.x(), HomeLand.WAKE.z()}); seen[HomeLand.WAKE.x() + S][HomeLand.WAKE.z() + S] = 0;
        while (!q.isEmpty()) { int[] c = q.poll(); int y = feet(m, c[0], c[1]); for (int[] d : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) { int x = c[0] + d[0], z = c[1] + d[1]; if (Math.hypot(x, z) > 93 || Math.hypot(x, z) < 10 || seen[x + S][z + S] >= 0) continue; int n = feet(m, x, z); if (n - y > 1 || y - n > 3 || !free(m, x, n, z)) continue; seen[x + S][z + S] = seen[c[0] + S][c[1] + S] + 1; q.add(new int[]{x, z}); } }
        List<Spot> want = new ArrayList<>(m.lost); want.addAll(m.gifts.keySet()); for (Spot b : m.beacons) want.add(new Spot(b.x() + 2, 0, b.z()));
        for (Spot s : want) { boolean ok = false; for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) ok |= seen[s.x() + dx + S][s.z() + dz + S] >= 0; if (!ok) { bad++; System.out.println("FAIL nobody gets to " + s + " of part " + m.part(s.x(), s.z()) + " " + m.skin(s.x(), s.z())); } }
        for (int i = 0; i < 9; i++) { Spot b = m.beacons.get(i), l = m.lost.get(i); int hid = 0, all = 0; for (int x = b.x() - 22; x <= b.x() + 22; x++) for (int z = b.z() - 22; z <= b.z() + 22; z++) { double d = Math.hypot(x - b.x(), z - b.z()); if (d > 22 || d < 4 || Math.hypot(x, z) > 92 || m.skin(x, z) == HomeLand.Skin.BED) continue; all++; if (m.hidden(b, x, z)) hid++; }
            boolean ok = m.hidden(b, l.x(), l.z()) && hid > all * 0.12 && m.part(b.x(), b.z()) == i + 1; if (!ok) bad++; System.out.println((ok ? "" : "FAIL ") + HomeLand.PART.get(i).name() + ": beacon " + b + ", steps " + seen[b.x() + 2 + S][b.z() + S] + ", hidden from it " + hid * 100 / all + "%, waits at " + l + " " + m.hidden(b, l.x(), l.z()) + ", part " + m.part(b.x(), b.z())); }
        if (m.SITES.size() != 9 || m.POSTS.size() < 14) { bad++; System.out.println("FAIL sites " + m.SITES.size() + ", posts " + m.POSTS.size()); }
        for (var l : List.of(m.SITES, m.POSTS)) for (HomeLand.Site s : l) { int w = l == m.SITES ? 6 : 4, dx = s.turn() == 1 ? -w : s.turn() == 3 ? w : 0, dz = s.turn() == 0 ? w : s.turn() == 2 ? -w : 0; boolean ok = seen[s.at().x() + dx + S][s.at().z() + dz + S] >= 0;
            if (!ok) { bad++; System.out.println("FAIL no way to the door of " + s); } for (Bit b : new Bit[]{m.bits.get(s.at())}) if (b != null && b.solid()) { bad++; System.out.println("FAIL something stands in " + s); } }
        System.out.println("sites " + m.SITES);
        if (a.length > 0) { draw(m, seen, a[0] + "/home_alive.png", true); draw(m, seen, a[0] + "/home_burnt.png", false); }
        System.out.println(bad == 0 ? "HOME OK" : "HOME BAD " + bad); if (bad > 0) System.exit(1);
    }
    static boolean a_quiet = true;
    static void draw(HomeLand m, int[][] seen, String to, boolean ours) throws Exception {
        int k = 5; BufferedImage p = new BufferedImage(W * k, W * k, BufferedImage.TYPE_INT_RGB);
        for (int x = -S; x <= S; x++) for (int z = -S; z <= S; z++) { boolean own = ours || m.part(x, z) == 0; int y = m.height(x, z), top = y, c = own ? switch (m.skin(x, z)) { case GRASS -> 0x3a3560; case MOSS -> 0x2c4a58; case PATH -> 0x5a4a58; case PAVED -> 0x6a6a80; case FLOOR -> 0x4a3a40; case SHORE -> 0x5c5a6c; case BED -> 0x20264a; case ROCK -> 0x44444e; case SOIL -> 0x3a2c30; } : switch (m.skin(x, z)) { case BED, SHORE -> 0xb8a888; case PATH, PAVED -> 0xa89878; case ROCK -> 0x8a8478; default -> 0x9a9488; };
            for (int g = 40; g >= y; g--) { Bit b = m.bits.get(new Spot(x, g, z)); if (b == null) continue; if (!own && (b == Bit.LEAF || b == Bit.BLOOM || b == Bit.VINE || b == Bit.WATER || b.ordinal() > Bit.LILY.ordinal())) continue; top = g; c = own ? switch (b) { case TRUNK, ROOT -> 0x2c2030; case ROCK, MOSSY -> 0x55586a; case BRICK, BROKEN, PILLAR, TILE -> 0x707590; case PLANK, RAIL, SLAB -> 0x6a5058; case CAP -> 0x30a0a0; case PICKLE, STEM -> 0xd0a0ff; case LEAF, VINE -> 0x4a44a0; case BLOOM -> 0xb06ad0; case WATER -> 0x2a3f9a; case LILY -> 0x2f7a6a; case ALLIUM -> 0xa070d0; case ORCHID -> 0x50a0e0; case ROOTS, SPROUT -> 0x2fa090; case CRYSTAL -> 0xe0b0ff; default -> 0x3f5a70; } : b == Bit.TRUNK || b == Bit.ROOT ? 0xd8d0bc : 0x8c877c; break; }
            double e = 1 + (m.height(x, z) - m.height(x - 1, z - 1)) * 0.16 + (top - y) * 0.018; double rr = (c >> 16 & 255) * e, gg = (c >> 8 & 255) * e, bb = (c & 255) * e; long d = Math.round(Math.hypot(x, z)); if (d == 57 || d == 76 || d == 94) { rr = 255; gg = 190; bb = 90; }
            int q = (int) Math.min(255, rr) << 16 | (int) Math.min(255, gg) << 8 | (int) Math.min(255, bb); for (int i = 0; i < k; i++) for (int j = 0; j < k; j++) p.setRGB((x + S) * k + i, (z + S) * k + j, q); }
        var g = p.createGraphics(); if (ours) { g.dispose(); javax.imageio.ImageIO.write(p, "png", new java.io.File(to.replace(".png", "_plain.png"))); g = p.createGraphics(); } for (Spot b : m.beacons) { g.setColor(java.awt.Color.YELLOW); g.fillOval((b.x() + S) * k - 8, (b.z() + S) * k - 8, 20, 20); } for (Spot b : a_quiet ? List.<Spot>of() : m.lost) { g.setColor(java.awt.Color.MAGENTA); g.fillOval((b.x() + S) * k - 4, (b.z() + S) * k - 4, 12, 12); } for (Spot b : m.gifts.keySet()) { g.setColor(java.awt.Color.WHITE); g.fillRect((b.x() + S) * k, (b.z() + S) * k, 6, 6); }
        g.setColor(java.awt.Color.CYAN); g.drawOval((S - 10) * k, (S - 10) * k, 20 * k, 20 * k); javax.imageio.ImageIO.write(p, "png", new java.io.File(to));
    }
}
