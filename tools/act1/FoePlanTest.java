package com.snowikss.fadedworld.act1;

/** Fights in numbers: how many cuts and how many blows, and where the shield is. */
public final class FoePlanTest {
    private static int bad;

    private static void is(boolean ok, String what) {
        if (!ok) { bad++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        is(FoePlan.facing(0, 0, 5) > 0.99 && FoePlan.facing(90, -5, 0) > 0.99 && FoePlan.facing(0, 0, -5) < -0.99, "yaw 0 looks south, 90 west");
        is(FoePlan.cut(FoePlan.KNIGHT, 1, false, true) == 0 && FoePlan.cut(FoePlan.KNIGHT, 1, true, true) > 0 && FoePlan.cut(FoePlan.KNIGHT, -1, false, true) > FoePlan.BLADE, "the shield covers the front only while he waits");
        for (int k = 0; k < FoePlan.KINDS.length; k++) {
            FoePlan.Kind f = FoePlan.KINDS[k];
            int cuts = (int) Math.ceil(f.health() / FoePlan.BLADE), ambush = (int) Math.ceil(f.health() / FoePlan.cut(k, 1, false, false)), blows = (int) Math.ceil(1 / f.heat());
            is(cuts >= 4 && cuts <= 9 && ambush < cuts && blows >= 3, "kind " + k + ": cuts " + cuts + ", blows " + blows);
            is(f.blow() * FoePlan.LANDS >= 12, "kind " + k + " can be dodged: " + f.blow() * FoePlan.LANDS);
        }
        boolean[] met = new boolean[4];
        for (int[] g : FoePlan.GUARDS) { int fresh = 0; for (int k : g) if (!met[k]) { met[k] = true; fresh++; } is(fresh <= 1, "one new kind at a time"); }
        is(met[0] && met[1] && met[2] && met[3], "all are met");
        is(!FoePlan.sees(0, 0, -10, false, false) && FoePlan.sees(0, 0, 10, false, false) && !FoePlan.sees(0, 0, 10, true, false), "behind it and low one is not seen");
        System.out.println(bad == 0 ? "FOES OK" : "FOES BAD " + bad);
        if (bad > 0) System.exit(1);
    }
}
