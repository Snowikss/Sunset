package com.snowikss.fadedworld.act1;

public final class RaidPlanTest {
    public static void main(String[] a) {
        int xp = 0, won = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= 12; i++) {
            int hard = RaidPlan.hard(won), need = RaidPlan.need(hard, 1);
            xp += RaidPlan.earned(need, hard, true, i % 2 == 0);
            won++;
            out.append(" ").append(i).append(":hard ").append(hard).append(" need ").append(need).append(" level ").append(RaidPlan.level(xp));
        }
        System.out.println("raids" + out);
        boolean ok = RaidPlan.level(0) == 0 && RaidPlan.level(99) == 0 && RaidPlan.level(100) == 1 && RaidPlan.into(120) == 20 && RaidPlan.site(1) == 0 && RaidPlan.site(2) == 1 && RaidPlan.have(6) == 4 && RaidPlan.site(16) == 3
                && RaidPlan.need(0, 2) == 13 && RaidPlan.opens(1) == 0 && RaidPlan.opens(3) == -1;
        System.out.println(ok ? "RAIDS OK" : "RAIDS BAD");
        if (!ok) System.exit(1);
    }
}
