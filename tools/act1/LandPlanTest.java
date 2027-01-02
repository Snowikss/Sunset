package com.snowikss.fadedworld.act1;

import java.util.*;

/** Plays the capture through: six things a trip, a trip every hundred seconds, the lanterns put out or not, she tends the land or not. */
public final class LandPlanTest {
    public static void main(String[] a) {
        String with = play(true, true), lit = play(false, true), alone = play(true, false);
        System.out.println("land, lanterns out: " + with + "\nland, lanterns burn: " + lit + "\nland, she grows flowers: " + alone);
        TerritoryBrain b = LandPlan.create(Act1Map.RING);
        boolean ok = b.kind(LandPlan.CRACK_LAND) != TerritoryBrain.Kind.BLOCKED;
        for (var c : LandPlan.CACHES.values()) ok &= b.kind(c) != TerritoryBrain.Kind.BLOCKED && !b.isCaptured(c);
        for (var l : LandPlan.LANTERNS) ok &= LandPlan.create(Act1Map.WIDE).kind(LandPlan.cell(l)) != TerritoryBrain.Kind.BLOCKED;
        System.out.println(ok && !with.contains("crack never") ? "LAND OK" : "LAND BAD");
        if (!ok) System.exit(1);
    }
    static String play(boolean out, boolean tend) {
        int ring = Act1Map.WIDE; StringBuilder back = new StringBuilder(); TerritoryBrain b = LandPlan.create(ring);
        int base = b.capturedCount(), t = 0, crack = -1, goal = -1, lost = 0; Set<Integer> fallen = new TreeSet<>();
        for (; t < 3600 && (crack < 0 || goal < 0); t++) {
            if (t % 100 == 0) b.addPower(6 * LandPlan.FOOD);
            for (int i = 0; i < 3; i++) { var s = LandPlan.LANTERNS.get(i);
                if (b.isCaptured(LandPlan.cell(s))) fallen.add(i);
                boolean burn = LandPlan.burns(b, s) && !fallen.contains(i);
                b.putLantern(LandPlan.id(i), LandPlan.cell(s), burn && !(out && t % 200 < 120) || !burn && !fallen.contains(i)); }
            if (tend && t % 20 == 0) b.putWailer(new UUID(0, 0), LandPlan.front(b), true);
            lost += b.tick(1).lost().size();
            if (LandPlan.ring(b.capturedCount() - base) < ring) { ring -= Act1Map.STEP; back.append(' ').append(t); var was = b.snapshot(); var fresh = LandPlan.create(ring); var f = fresh.snapshot(); base = fresh.capturedCount();
                List<TerritoryBrain.CellState> cells = new ArrayList<>(); for (int i = 0; i < f.cells().size(); i++) { var n = f.cells().get(i); var o = was.cells().get(i); cells.add(n.kind() == TerritoryBrain.Kind.BLOCKED || n.captured() || o.kind() == TerritoryBrain.Kind.BLOCKED ? n : o); }
                b = TerritoryBrain.restore(new TerritoryBrain.Snapshot(f.settings(), f.width(), f.height(), f.hall(), was.power(), 0, cells, Map.of(), Map.of(), f.caches(), new HashSet<>(was.openedCaches()), List.of(), List.of(), List.of())); }
            if (crack < 0 && b.isCaptured(LandPlan.CRACK_LAND)) crack = t;
            if (goal < 0 && b.capturedCount() - base >= LandPlan.GOAL) goal = t;
        }
        return "barrier back at" + back + ", base " + base + ", eligible " + b.eligibleCount() + ", crack " + (crack < 0 ? "never" : crack + " s") + ", goal " + (goal < 0 ? "never" : goal + " s") + ", lanterns fallen " + fallen + ", lost " + lost + ", taken " + (b.capturedCount() - base);
    }
}
