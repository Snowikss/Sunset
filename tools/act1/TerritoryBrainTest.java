package com.snowikss.fadedworld.act1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;
import com.snowikss.fadedworld.act1.TerritoryBrain.CellState;
import com.snowikss.fadedworld.act1.TerritoryBrain.Kind;
import com.snowikss.fadedworld.act1.TerritoryBrain.Settings;
import com.snowikss.fadedworld.act1.TerritoryBrain.Snapshot;
import com.snowikss.fadedworld.act1.TerritoryBrain.TickResult;

public final class TerritoryBrainTest {
    private final UUID a = new UUID(0, 1);
    private final UUID b = new UUID(0, 2);
    private int passed, failed;

    public static void main(String[] args) {
        TerritoryBrainTest test = new TerritoryBrainTest();
        try {
            test.fieldRules();
            test.growthRules();
            test.wailerRules();
            test.lanternRules();
            test.capturedRepairRules();
            test.barrierRules();
            test.disconnectedRules();
            test.cacheRules();
            test.voiceRules();
            test.timeAndOrderRules();
            test.snapshotRules();
            test.inputRules();
            test.benchmark();
        } catch (Throwable t) {
            test.failed++;
            System.out.println("FAIL unexpected exception: actual=1 expected=0");
            t.printStackTrace(System.out);
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n",
                test.failed == 0 ? "OK" : "FAIL", test.passed + test.failed,
                test.passed, test.failed);
        if (test.failed != 0) System.exit(1);
    }

    private void near(String name, double actual, double expected) {
        boolean ok = Double.isFinite(actual) && Math.abs(actual - expected) <= 1e-8;
        check(ok);
        System.out.printf(Locale.ROOT, "%s %s: actual=%.12f expected=%.12f%n",
                ok ? "OK" : "FAIL", name, actual, expected);
    }
    private void check(boolean ok) { if (ok) passed++; else failed++; }
    private void yes(String name, boolean actual) { near(name, actual ? 1 : 0, 1); }
    private void no(String name, boolean actual) { near(name, actual ? 1 : 0, 0); }
    private void equal(String name, Object actual, Object expected) {
        boolean ok = actual.equals(expected);
        yes(name, ok);
        if (!ok) System.out.println("  actual=" + actual + " expected=" + expected);
    }
    private void rejects(String name, Runnable action) {
        try { action.run(); no(name, true); }
        catch (IllegalArgumentException expected) { yes(name, true); }
    }
    private static Cell c(int x, int z) { return new Cell(x, z); }
    private static Cell c(int x) { return c(x, 0); }
    private TerritoryBrain grid() { return new TerritoryBrain(15, 15, c(0)); }
    private TerritoryBrain line() {
        return new TerritoryBrain(Settings.defaults(), 15, 1, c(0), Map.of(c(-3), Kind.BLOCKED));
    }
    private TerritoryBrain grownLine(int count) {
        TerritoryBrain t = line();
        t.addPower(count);
        t.tick(40.0 * count);
        return t;
    }

    private void fieldRules() {
        TerritoryBrain t = new TerritoryBrain();
        near("default width", t.width(), 96);
        near("default height", t.height(), 96);
        near("default min x", t.minX(), -48);
        near("default min z", t.minZ(), -48);
        equal("default hall", t.hall(), c(0));
        near("default eligible", t.eligibleCount(), 9216);
        near("initial circle count", t.capturedCount(), 13);
        near("initial fraction", t.capturedFraction(), 13.0 / 9216);
        near("initial power", t.power(), 0);
        near("initial voice", t.voiceClarity(), 0);
        equal("negative block floor", t.cellAtBlock(-1, -5), c(-1, -2));
        equal("positive block floor", t.cellAtBlock(7, 4), c(1, 1));
        equal("block size", t.cellAtBlock(8, 0), c(2));
        yes("negative boundary in field", t.kind(c(-48, -48)) == Kind.NORMAL);
        yes("positive boundary in field", t.kind(c(47, 47)) == Kind.NORMAL);
        yes("hall protected", t.isCaptured(c(0)));
        yes("radius inclusive", t.isCaptured(c(-2)));
        yes("diagonal inside circle", t.isCaptured(c(1, 1)));
        no("square corner outside circle", t.isCaptured(c(2, 2)));
        near("hall darkness", t.darkness(c(-2)), 100);
        near("empty darkness", t.darkness(c(3)), 0);
        near("initial no capture events", t.tick(0.25).captured().size(), 0);
        TerritoryBrain small = new TerritoryBrain(Settings.defaults(), 5, 7, c(-1, 1),
                Map.of(c(-1, 1), Kind.WATER, c(-2, 1), Kind.BLOCKED));
        near("custom width", small.width(), 5);
        near("custom height", small.height(), 7);
        yes("water inside hall protected", small.isCaptured(c(-1, 1)));
        no("blocked inside hall excluded", small.isCaptured(c(-2, 1)));
        near("blocked darkness zero", small.darkness(c(-2, 1)), 0);
        near("blocked denominator", small.eligibleCount(), 34);
        small.setKind(c(-2, 1), Kind.NORMAL);
        yes("reopened hall land immediately captured", small.isCaptured(c(-2, 1)));
        near("reopened denominator", small.eligibleCount(), 35);
        small.setKind(c(-2, 1), Kind.BLOCKED);
        no("closed protected land immediately lost", small.isCaptured(c(-2, 1)));
        TickResult r = small.tick(0.25);
        equal("immediate capture event", r.captured(), List.of(c(-2, 1)));
        equal("immediate loss event", r.lost(), List.of(c(-2, 1)));
        small.putLantern(a, c(-1, 1), 20, 1000, true);
        small.tick(120);
        near("hall immune to lantern", small.darkness(c(-1, 1)), 100);
        small.setKind(c(-1, 1), Kind.BLOCKED);
        no("hall cell can be blocked", small.isCaptured(c(-1, 1)));
        no("blocked hall has no root", small.isConnected(c(0, 1)));
        small.tick(120);
        near("protected land immune to disconnection", small.darkness(c(0, 1)), 100);
        small.setKind(c(-1, 1), Kind.NORMAL);
        yes("hall root restored", small.isConnected(c(0, 1)));
        TerritoryBrain tiny = new TerritoryBrain(1, 1, c(0));
        tiny.setKind(c(0), Kind.BLOCKED);
        near("all blocked fraction", tiny.capturedFraction(), 0);
        near("all blocked count", tiny.capturedCount(), 0);
        Settings custom = new Settings(7, 5, 8, 200, 80, 1,
                4, 0.5, 2, 0.25, 2, 3, 2, 4, 30, 2, 1, 0.5, 0.75, 0.125);
        TerritoryBrain configurable = new TerritoryBrain(custom);
        near("custom settings default width", configurable.width(), 7);
        near("custom settings default height", configurable.height(), 5);
        equal("custom settings block size", configurable.cellAtBlock(-8, 9), c(-1, 1));
        near("custom hall radius", configurable.capturedCount(), 5);
        near("custom darkness maximum", configurable.darkness(c(0)), 200);
        configurable.addPower(20);
        configurable.tick(1);
        near("custom growth rate", configurable.darkness(c(2)), 4);
        near("custom neighbor bonus", configurable.darkness(c(1, 1)), 6);
        near("custom full cell power", configurable.power(), 19.6);
    }

    private void growthRules() {
        TerritoryBrain t = grid();
        t.addPower(20);
        t.setKind(c(-3), Kind.WATER);
        t.tick(1);
        near("one connected neighbor rate", t.darkness(c(3)), 2.5);
        near("two connected neighbors rate", t.darkness(c(2, 1)), 3.125);
        near("water half rate", t.darkness(c(-3)), 1.25);
        near("diagonal not a neighbor", t.darkness(c(2, 2)), 0);
        near("second layer cannot grow yet", t.darkness(c(4)), 0);
        near("no loss of protected darkness", t.darkness(c(1)), 100);
        // Seed a connected ring around a single hole to test higher neighbor counts.
        TerritoryBrain three = grid();
        three = seed(three, Map.of(c(2, 1), 100.0, c(2, -1), 100.0,
                c(3, 1), 100.0, c(3, -1), 100.0));
        three.addPower(100);
        three.tick(1);
        near("three neighbors add 50 percent", three.darkness(c(3)), 3.75);
        TerritoryBrain four = seed(three, Map.of(c(4, 1), 100.0, c(4), 100.0, c(3), 0.0));
        four.tick(1);
        near("four neighbors add 75 percent", four.darkness(c(3)), 4.375);
        TerritoryBrain single = line();
        single.addPower(1);
        single.tick(39.75);
        near("before capture threshold", single.darkness(c(3)), 99.375);
        no("not captured below 100", single.isCaptured(c(3)));
        TickResult r = single.tick(0.25);
        yes("capture at exactly 100", single.isCaptured(c(3)));
        equal("one capture event", r.captured(), List.of(c(3)));
        near("full cell costs one power", single.power(), 0);
        near("no same step chain", single.darkness(c(4)), 0);
        single.tick(100);
        near("no power keeps captured cell", single.darkness(c(3)), 100);
        near("no power stops frontier", single.darkness(c(4)), 0);
        TerritoryBrain idle = line();
        idle.addPower(0.025);
        idle.tick(1);
        near("partial power exact spending", idle.darkness(c(3)), 2.5);
        near("empty after spending", idle.power(), 0);
        idle.tick(1);
        near("unlit no power idle decay", idle.darkness(c(3)), 2);
        idle.setKind(c(2), Kind.BLOCKED);
        idle.addPower(10);
        idle.tick(1);
        near("unconnected unclaimed idle decay", idle.darkness(c(3)), 1.5);
        idle.tick(20);
        near("idle lower clamp", idle.darkness(c(3)), 0);
        TerritoryBrain scarce = new TerritoryBrain(9, 1, c(0));
        scarce.addPower(0.01);
        scarce.tick(0.25);
        near("shortage left proportional", scarce.darkness(c(-3)), 0.5);
        near("shortage right proportional", scarce.darkness(c(3)), 0.5);
        near("shortage all power used", scarce.power(), 0);
        TerritoryBrain ratio = new TerritoryBrain(9, 1, c(0));
        ratio.setKind(c(-3), Kind.WATER);
        ratio.addPower(0.006);
        ratio.tick(0.25);
        near("unequal demand water share", ratio.darkness(c(-3)), 0.2);
        near("unequal demand normal share", ratio.darkness(c(3)), 0.4);
        near("unequal demand spent all", ratio.power(), 0);
        TerritoryBrain water = line();
        water.setKind(c(3), Kind.WATER);
        water.addPower(1);
        water.tick(80);
        yes("water captures after 80 seconds", water.isCaptured(c(3)));
        near("water full cost unchanged", water.power(), 0);
        water.setKind(c(3), Kind.NORMAL);
        yes("water to normal preserves capture", water.isCaptured(c(3)));
        water.setKind(c(3), Kind.BLOCKED);
        no("blocked captured loss immediate", water.isCaptured(c(3)));
        near("blocked captured darkness cleared", water.darkness(c(3)), 0);
        water.setKind(c(3), Kind.WATER);
        no("reopened non-hall land must regrow", water.isCaptured(c(3)));
        near("reopened non-hall starts empty", water.darkness(c(3)), 0);
    }

    private void wailerRules() {
        TerritoryBrain t = line();
        t.addPower(20);
        t.putWailer(a, c(0), true);
        t.tick(1);
        near("wailer radius boundary boosts fourfold", t.darkness(c(3)), 10);
        near("wailer cost unchanged per darkness", t.power(), 19.9);
        t.putWailer(b, c(3), true);
        t.tick(1);
        near("wailers do not stack", t.darkness(c(3)), 20);
        t.putWailer(a, c(0), false);
        t.putWailer(b, c(3), false);
        t.tick(1);
        near("inactive wailers no boost", t.darkness(c(3)), 22.5);
        t.putWailer(b, c(-1), true);
        t.tick(1);
        near("wailer outside radius", t.darkness(c(3)), 25);
        t.putWailer(b, c(3), true);
        t.setKind(c(3), Kind.WATER);
        t.tick(1);
        near("water and wailer combine", t.darkness(c(3)), 30);
        t.removeWailer(b);
        t.tick(1);
        near("removed wailer no boost", t.darkness(c(3)), 31.25);
    }

    private void lanternRules() {
        TerritoryBrain t = line();
        t.addPower(10);
        t.putWailer(a, c(3), true);
        t.putLantern(a, c(3), true);
        t.tick(1);
        near("default center pressure 5", t.darkness(c(3)), 5);
        near("pay only net growth", t.power(), 9.95);
        t.putLantern(b, c(3), true);
        t.tick(1);
        near("lantern pressure stacks", t.darkness(c(3)), 5);
        near("zero net no cost", t.power(), 9.95);
        t.removeWailer(a);
        t.tick(0.5);
        near("negative net erodes uncaptured", t.darkness(c(3)), 1.25);
        near("negative net no cost", t.power(), 9.95);
        t.putLantern(a, c(3), false);
        t.removeLantern(b);
        t.tick(1);
        near("extinguished and removed pressure zero", t.darkness(c(3)), 3.75);
        t.putLantern(a, c(3), true);
        t.tick(1);
        near("relit pressure resumes", t.darkness(c(3)), 1.25);
        t.tick(10);
        near("lantern lower clamp", t.darkness(c(3)), 0);
        TerritoryBrain falloff = grid();
        falloff = seed(falloff, Map.of(c(3), 100.0, c(4), 100.0, c(5), 100.0, c(6), 100.0));
        falloff.putLantern(a, c(3), true);
        falloff.tick(1);
        near("captured center net pressure", falloff.darkness(c(3)), 100 - (5 - 3.125));
        near("net falloff distance one", falloff.darkness(c(4)), 100 - (10.0 / 3 - 3.125));
        near("weak light offset by connected growth", falloff.darkness(c(5)), 100);
        near("edge pressure zero", falloff.darkness(c(6)), 100);
        near("hall immune inside lantern radius", falloff.darkness(c(2)), 100);
        TerritoryBrain fractional = grownLine(1);
        fractional.putLantern(a, c(4), true);
        fractional.tick(60);
        near("fractional pressure exact threshold", fractional.darkness(c(3)), 50);
        yes("fractional pressure retains at threshold", fractional.isCaptured(c(3)));
        fractional.tick(0.001);
        no("fractional pressure loses after threshold", fractional.isCaptured(c(3)));
        TerritoryBrain threshold = grownLine(1);
        threshold.putLantern(a, c(3), true);
        threshold.tick(20);
        near("captured exact loss threshold", threshold.darkness(c(3)), 50);
        yes("still captured at 50", threshold.isCaptured(c(3)));
        threshold.putLantern(a, c(3), false);
        threshold.addPower(5);
        threshold.tick(1);
        near("captured cell healed by growth", threshold.darkness(c(3)), 52.5);
        threshold.putLantern(a, c(3), true);
        threshold.tick(1);
        near("relit lamp returns to exact threshold", threshold.darkness(c(3)), 50);
        yes("relit lamp still captured at threshold", threshold.isCaptured(c(3)));
        TickResult lost = threshold.tick(0.25);
        near("below threshold darkness retained", threshold.darkness(c(3)), 49.375);
        no("lost strictly below 50", threshold.isCaptured(c(3)));
        equal("lantern loss event", lost.lost(), List.of(c(3)));
        threshold.putLantern(a, c(3), false);
        threshold.tick(20.25);
        yes("recapture after lantern off", threshold.isCaptured(c(3)));
        TerritoryBrain custom = line();
        custom.addPower(1);
        custom.putLantern(a, c(4), 2, 2, true);
        custom.tick(1);
        near("custom radius and strength", custom.darkness(c(3)), 1.5);
    }

    private void capturedRepairRules() {
        TerritoryBrain t = line();
        t.setKind(c(4), Kind.BLOCKED);
        t.addCache("repair", c(3));
        t.putWailer(a, c(3), true);
        t.putLantern(a, c(3), true);
        t.addPower(3);
        TickResult first = t.tick(20);
        equal("capture with wailer under lamp", first.captured(), List.of(c(3)));
        equal("first capture opens cache", first.openedCaches(), List.of("repair"));
        near("first capture spends only net growth", t.power(), 2);
        TickResult stable = t.tick(120);
        near("captured under lamp stays full with wailer", t.darkness(c(3)), 100);
        yes("captured under lamp stays captured", t.isCaptured(c(3)));
        equal("no repeated captures or losses under lamp", stable,
                new TickResult(List.of(), List.of(), List.of()));
        near("full land has no repair cost", t.power(), 2);

        t.putLantern(a, c(3), 3, 15, true);
        t.tick(5);
        near("strong lamp exceeds boosted growth", t.darkness(c(3)), 75);
        near("net damage has no cost", t.power(), 2);
        t.putLantern(a, c(3), true);
        TerritoryBrain copy = TerritoryBrain.restore(t.snapshot());
        TickResult healed = t.tick(5);
        equal("repair matches restored events", healed, copy.tick(5));
        equal("repair matches restored state", t.snapshot(), copy.snapshot());
        near("boosted repair under lamp reaches maximum", t.darkness(c(3)), 100);
        near("repair costs same per darkness as capture", t.power(), 1.75);
        equal("repair is not recapture or cache opening", healed,
                new TickResult(List.of(), List.of(), List.of()));

        TerritoryBrain empty = grownLine(1);
        empty.setKind(c(4), Kind.BLOCKED);
        empty.putWailer(a, c(3), true);
        empty.putLantern(a, c(3), 3, 15, true);
        empty.tick(5);
        near("damage still works without power", empty.darkness(c(3)), 75);
        empty.putLantern(a, c(3), true);
        empty.tick(120);
        near("positive net without power holds but cannot heal", empty.darkness(c(3)), 75);
        near("no power created by repair", empty.power(), 0);
        empty.addPower(0.1);
        empty.tick(2);
        near("repair resumes on power supply", empty.darkness(c(3)), 85);
        near("repair spends entire limited supply", empty.power(), 0);
        empty.addPower(1);
        empty.putLantern(b, c(3), true);
        empty.tick(10);
        near("equal boosted growth and light hold damaged land", empty.darkness(c(3)), 85);
        near("equal rates spend no power", empty.power(), 1);
        empty.removeLantern(b);
        empty.setKind(c(3), Kind.WATER);
        empty.tick(10);
        near("water halves repair rate before light subtraction", empty.darkness(c(3)), 85);
        empty.putLantern(a, c(3), 3, 3, true);
        empty.tick(2);
        near("net water repair with weaker light", empty.darkness(c(3)), 89);
        near("water repair cost unchanged per darkness", empty.power(), 0.96);
        empty.setKind(c(2), Kind.BLOCKED);
        empty.removeLantern(a);
        empty.tick(61);
        near("disconnected boosted cell cannot repair", empty.darkness(c(3)), 88);
        near("disconnected repair spends no power", empty.power(), 0.96);

        TerritoryBrain shared = grownLine(1);
        shared.putLantern(a, c(3), true);
        shared.tick(10);
        near("shared fixture has damaged captured cell", shared.darkness(c(3)), 75);
        shared.removeLantern(a);
        shared.addPower(0.01);
        shared.tick(0.25);
        near("repair gets proportional power share", shared.darkness(c(3)), 75.5);
        near("frontier gets proportional power share", shared.darkness(c(4)), 0.5);
        near("shared supply spent once", shared.power(), 0);
    }

    private void barrierRules() {
        Map<Cell, Kind> ring = new HashMap<>();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
            if (Math.max(Math.abs(x), Math.abs(z)) == 3) ring.put(c(x, z), Kind.BLOCKED);
        TerritoryBrain t = new TerritoryBrain(Settings.defaults(), 11, 11, c(0), ring);
        t.addPower(1000);
        t.tick(200);
        near("closed ring interior fills", t.capturedCount(), 25);
        near("ring denominator", t.eligibleCount(), 97);
        double outside = 0, blocked = 0;
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            int d = Math.max(Math.abs(x), Math.abs(z));
            if (d > 3) outside += t.darkness(c(x, z));
            if (d == 3) blocked += t.darkness(c(x, z));
        }
        near("ring blocks all outside darkness", outside, 0);
        near("ring remains zero darkness", blocked, 0);
        t.setKind(c(3), Kind.NORMAL);
        t.tick(40);
        yes("open gap captures", t.isCaptured(c(3)));
        near("outside no growth on gap capture step", t.darkness(c(4)), 0);
        t.tick(0.25);
        near("gap permits growth beyond ring", t.darkness(c(4)), 0.625);
        t.tick(39.75);
        yes("outside land captures through gap", t.isCaptured(c(4)));
        t.setKind(c(3), Kind.BLOCKED);
        no("closing gap disconnects outside", t.isConnected(c(4)));
        yes("outside initially remains captured", t.isCaptured(c(4)));
    }

    private void disconnectedRules() {
        TerritoryBrain t = grownLine(3);
        yes("far segment initially connected", t.isConnected(c(5)));
        t.setKind(c(3), Kind.BLOCKED);
        no("segment cut off", t.isConnected(c(4)));
        t.addPower(50);
        t.tick(59.75);
        near("grace keeps darkness", t.darkness(c(4)), 100);
        near("disconnected timer", t.disconnectedSeconds(c(4)), 59.75);
        near("disconnected cannot seed growth", t.darkness(c(6)), 0);
        t.tick(0.5);
        near("only time after grace decays", t.darkness(c(4)), 99.75);
        near("grace timer saturates", t.disconnectedSeconds(c(4)), 60);
        t.tick(49.75);
        near("disconnected decay one per second", t.darkness(c(5)), 50);
        yes("disconnected remains captured at 50", t.isCaptured(c(5)));
        TickResult loss = t.tick(0.25);
        no("disconnected loses below 50", t.isCaptured(c(4)));
        no("entire cut segment loses", t.isCaptured(c(5)));
        equal("sorted cut loss events", loss.lost(), List.of(c(4), c(5)));
        near("lost timer resets", t.disconnectedSeconds(c(5)), 0);
        TerritoryBrain reconnect = grownLine(3);
        reconnect.setKind(c(3), Kind.BLOCKED);
        reconnect.tick(20);
        reconnect.setKind(c(3), Kind.NORMAL);
        reconnect.addPower(10);
        reconnect.tick(40);
        yes("bridge recapture reconnects segment", reconnect.isConnected(c(5)));
        near("reconnect resets timer immediately", reconnect.disconnectedSeconds(c(5)), 0);
        near("reconnect at 60 preserves darkness", reconnect.darkness(c(5)), 100);
        reconnect.setKind(c(3), Kind.BLOCKED);
        reconnect.tick(40);
        near("new disconnection has fresh grace", reconnect.darkness(c(5)), 100);
        near("new grace timer", reconnect.disconnectedSeconds(c(5)), 40);
        reconnect.putLantern(a, c(5), true);
        reconnect.tick(21);
        no("lantern acts during disconnected grace", reconnect.isCaptured(c(5)));
        TerritoryBrain both = grownLine(2);
        both.setKind(c(3), Kind.BLOCKED);
        both.tick(60);
        both.putLantern(a, c(4), 1, 2, true);
        both.tick(1);
        near("lamp and disconnected decay additive", both.darkness(c(4)), 97);
    }

    private void cacheRules() {
        TerritoryBrain t = line();
        t.addCache("zeta", c(3));
        t.addCache("alpha", c(3));
        t.addCache("hall", c(0));
        equal("initial hall cache reported", t.tick(0.25).openedCaches(), List.of("hall"));
        t.addPower(5);
        equal("cache closed before first capture", t.tick(39.75).openedCaches(), List.of());
        TickResult r = t.tick(0.25);
        equal("cache ids stable sorted", r.openedCaches(), List.of("alpha", "zeta"));
        t.setKind(c(3), Kind.BLOCKED);
        t.setKind(c(3), Kind.NORMAL);
        TickResult again = t.tick(40);
        yes("cache cell recaptured", t.isCaptured(c(3)));
        equal("cache never reopens", again.openedCaches(), List.of());
        t.addCache("late", c(3));
        equal("late cache on captured cell", t.tick(0.25).openedCaches(), List.of("late"));
        equal("no repeated cache event", t.tick(0.25).openedCaches(), List.of());
    }

    private void voiceRules() {
        TerritoryBrain t = new TerritoryBrain(25, 1, c(0));
        near("voice initially zero", t.voiceClarity(), 0);
        t = seed(t, Map.of(c(3), 100.0));
        near("voice first increment sqrt curve", t.voiceClarity(), Math.sqrt(0.1));
        double first = t.voiceClarity();
        t = seed(t, Map.of(c(4), 100.0));
        near("voice second increment", t.voiceClarity(), Math.sqrt(0.2));
        yes("voice rises faster at beginning", first > t.voiceClarity() - first);
        Map<Cell, Double> extra = new HashMap<>();
        for (int x = 5; x <= 12; x++) extra.put(c(x), 100.0);
        t = seed(t, extra);
        near("60 percent fraction", t.capturedFraction(), 0.6);
        near("voice one at 60 percent", t.voiceClarity(), 1);
        t = seed(t, Map.of(c(-3), 100.0));
        near("voice capped above 60 percent", t.voiceClarity(), 1);
        t.setKind(c(12), Kind.BLOCKED);
        near("voice denominator excludes barriers", t.capturedFraction(), 15.0 / 24);
        TerritoryBrain tiny = new TerritoryBrain(5, 1, c(0));
        near("tiny all initial land voice zero", tiny.voiceClarity(), 0);
    }

    private void timeAndOrderRules() {
        TerritoryBrain t = new TerritoryBrain(15, 15, c(0));
        t.addPower(100);
        t.addCache("a", c(2, 1));
        t.setKind(c(0, 1), Kind.BLOCKED);
        t.setKind(c(0, 1), Kind.NORMAL);
        Snapshot before = t.snapshot();
        equal("zero dt empty result", t.tick(0), new TickResult(List.of(), List.of(), List.of()));
        equal("zero dt preserves entire state and pending events", t.snapshot(), before);
        TerritoryBrain fine = TerritoryBrain.restore(before);
        TickResult large = t.tick(40.125);
        TreeSet<Cell> newCells = new TreeSet<>(), lost = new TreeSet<>();
        TreeSet<String> caches = new TreeSet<>();
        for (int i = 0; i < 161; i++) {
            TickResult r = fine.tick(i == 160 ? 0.125 : 0.25);
            newCells.addAll(r.captured()); lost.addAll(r.lost()); caches.addAll(r.openedCaches());
        }
        equal("large dt equals quarter steps snapshot", t.snapshot(), fine.snapshot());
        equal("large dt capture aggregation", large.captured(), new ArrayList<>(newCells));
        equal("large dt loss aggregation", large.lost(), new ArrayList<>(lost));
        equal("large dt cache aggregation", large.openedCaches(), new ArrayList<>(caches));
        TerritoryBrain left = new TerritoryBrain(21, 21, c(0));
        TerritoryBrain right = new TerritoryBrain(21, 21, c(0));
        left.putLantern(a, c(-4), 3, 1.2, true);
        left.putLantern(b, c(4), 3, 1.2, true);
        right.putLantern(b, c(4), 3, 1.2, true);
        right.putLantern(a, c(-4), 3, 1.2, true);
        left.putWailer(a, c(-3), true); left.putWailer(b, c(3), true);
        right.putWailer(b, c(3), true); right.putWailer(a, c(-3), true);
        left.setKind(c(-3, 1), Kind.WATER); left.setKind(c(3, -1), Kind.WATER);
        right.setKind(c(3, -1), Kind.WATER); right.setKind(c(-3, 1), Kind.WATER);
        left.addPower(33.333); right.addPower(33.333);
        TickResult l = left.tick(60.125), r = right.tick(60.125);
        equal("insertion order identical events", l, r);
        equal("insertion order identical state", left.snapshot(), right.snapshot());
        double maxError = 0;
        int mismatched = 0;
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            maxError = Math.max(maxError, Math.abs(left.darkness(c(x, z)) - left.darkness(c(-x, -z))));
            if (left.isCaptured(c(x, z)) != left.isCaptured(c(-x, -z))) mismatched++;
        }
        near("symmetry darkness max error", maxError, 0);
        near("symmetry capture mismatch count", mismatched, 0);
        yes("symmetry exercised new captures", left.capturedCount() > 13);
        near("symmetry exercised power shortage", left.power(), 0);
        near("independent field untouched", new TerritoryBrain().power(), 0);
    }

    private void snapshotRules() {
        TerritoryBrain original = line();
        original.addCache("old", c(4));
        original.addCache("future", c(6));
        original.addPower(3);
        equal("old cache opened before snapshot", original.tick(120).openedCaches(), List.of("old"));
        original.setKind(c(3), Kind.BLOCKED);
        original.tick(63.125);
        near("save has isolated decay", original.darkness(c(4)), 96.875);
        original.putLantern(a, c(5), 2, 1, true);
        original.putLantern(b, c(6), false);
        original.putWailer(a, c(3), true);
        original.putWailer(b, c(6), false);
        original.addPower(20);
        original.setKind(c(3), Kind.WATER);
        original.setKind(c(1), Kind.BLOCKED);
        original.setKind(c(1), Kind.NORMAL);
        original.addCache("pending", c(1));
        Snapshot save = original.snapshot();
        TerritoryBrain restored = TerritoryBrain.restore(save);
        equal("restore identical full snapshot", restored.snapshot(), save);
        near("restore isolated timer", restored.disconnectedSeconds(c(4)), 60);
        for (int i = 0; i < 8; i++) {
            double dt = i == 0 ? 0 : (i + 1) * 3.125;
            if (i == 3) {
                original.putLantern(a, c(5), false);
                restored.putLantern(a, c(5), false);
            }
            if (i == 5) {
                original.putWailer(b, c(6), true);
                restored.putWailer(b, c(6), true);
            }
            TickResult x = original.tick(dt), y = restored.tick(dt);
            equal("restore matching events " + i, x, y);
            equal("restore matching state " + i, original.snapshot(), restored.snapshot());
            if (i == 1) yes("pending cache survives save", x.openedCaches().contains("pending"));
            no("old cache not reopened " + i, x.openedCaches().contains("old"));
        }
        equal("save immutable after simulation", TerritoryBrain.restore(save).snapshot(), save);
        TerritoryBrain grace = grownLine(2);
        grace.setKind(c(3), Kind.BLOCKED);
        grace.tick(27.125);
        TerritoryBrain graceCopy = TerritoryBrain.restore(grace.snapshot());
        near("partial grace restored exactly", graceCopy.disconnectedSeconds(c(4)), 27.125);
        grace.tick(33); graceCopy.tick(33);
        near("partial grace crossing after restore", graceCopy.darkness(c(4)), 99.875);
        equal("partial grace identical state", grace.snapshot(), graceCopy.snapshot());
        try { save.cells().clear(); no("snapshot cells immutable", true); }
        catch (UnsupportedOperationException e) { yes("snapshot cells immutable", true); }
        try { save.lanterns().clear(); no("snapshot lanterns immutable", true); }
        catch (UnsupportedOperationException e) { yes("snapshot lanterns immutable", true); }
    }

    private void inputRules() {
        TerritoryBrain t = grid();
        t.addPower(10);
        t.addCache("existing", c(3));
        t.putLantern(a, c(0), true);
        t.putWailer(a, c(0), true);
        Snapshot before = t.snapshot();
        rejects("negative dt", () -> t.tick(-1));
        rejects("NaN dt", () -> t.tick(Double.NaN));
        rejects("infinite dt", () -> t.tick(Double.POSITIVE_INFINITY));
        rejects("unrepresentable dt", () -> t.tick(Double.MAX_VALUE));
        rejects("negative power", () -> t.addPower(-1));
        rejects("NaN power", () -> t.addPower(Double.NaN));
        rejects("infinite power", () -> t.addPower(Double.POSITIVE_INFINITY));
        rejects("null kind", () -> t.setKind(c(0), null));
        rejects("out of bounds change", () -> t.setKind(c(8), Kind.NORMAL));
        rejects("out of bounds read", () -> t.darkness(c(Integer.MIN_VALUE)));
        rejects("null cell", () -> t.isCaptured(null));
        rejects("null wailer id", () -> t.putWailer(null, c(0), true));
        rejects("null wailer cell", () -> t.putWailer(a, null, true));
        rejects("outside wailer", () -> t.putWailer(a, c(99), true));
        rejects("null remove wailer", () -> t.removeWailer(null));
        rejects("null lantern id", () -> t.putLantern(null, c(0), true));
        rejects("null lantern cell", () -> t.putLantern(a, null, true));
        rejects("outside lantern", () -> t.putLantern(a, c(99), true));
        rejects("zero lantern radius", () -> t.putLantern(a, c(0), 0, 1, true));
        rejects("NaN lantern radius", () -> t.putLantern(a, c(0), Double.NaN, 1, true));
        rejects("negative lantern strength", () -> t.putLantern(a, c(0), 1, -1, true));
        rejects("infinite lantern strength", () -> t.putLantern(a, c(0), 1, Double.POSITIVE_INFINITY, true));
        rejects("null remove lantern", () -> t.removeLantern(null));
        rejects("duplicate cache", () -> t.addCache("existing", c(0)));
        rejects("blank cache id", () -> t.addCache(" ", c(0)));
        rejects("null cache id", () -> t.addCache(null, c(0)));
        rejects("outside cache", () -> t.addCache("outside", c(99)));
        rejects("zero field dimension", () -> new TerritoryBrain(0, 1, c(0)));
        rejects("negative field dimension", () -> new TerritoryBrain(-1, 1, c(0)));
        rejects("field size overflow", () -> new TerritoryBrain(Integer.MAX_VALUE, 2, c(0)));
        rejects("outside hall", () -> new TerritoryBrain(1, 1, c(1)));
        rejects("null settings", () -> new TerritoryBrain((Settings) null));
        rejects("outside initial kind", () -> new TerritoryBrain(Settings.defaults(), 1, 1, c(0), Map.of(c(1), Kind.WATER)));
        rejects("null snapshot", () -> TerritoryBrain.restore(null));
        rejects("negative saved darkness", () -> new CellState(Kind.NORMAL, -1, false, 0));
        List<CellState> invalid = new ArrayList<>(before.cells());
        invalid.set(0, new CellState(Kind.NORMAL, 101, false, 0));
        rejects("invalid saved darkness", () -> TerritoryBrain.restore(withCells(before, invalid)));
        rejects("wrong saved cell count", () -> TerritoryBrain.restore(withCells(before, List.of())));
        equal("all invalid calls preserve state", t.snapshot(), before);
        TerritoryBrain huge = line();
        huge.addPower(Double.MAX_VALUE);
        rejects("power overflow", () -> huge.addPower(Double.MAX_VALUE));
        yes("overflow leaves old power", huge.power() == Double.MAX_VALUE);
        rejects("invalid settings loss threshold", () -> new Settings(96, 96, 4, 100, 100, 2,
                2.5, 0.25, 1, 0.5, 3, 4, 3, 5, 60, 1, 0.5, 0.6, 0.5, 0.25));
    }

    private void benchmark() {
        TerritoryBrain t = new TerritoryBrain();
        t.addPower(10000);
        for (int i = 0; i < 8; i++) {
            t.putWailer(new UUID(1, i), c(i * 4 - 14, i - 4), true);
            t.putLantern(new UUID(2, i), c(i * 4 - 14, 4 - i), true);
        }
        for (int i = 0; i < 300; i++) t.tick(0.25);
        int count = 1200;
        long start = System.nanoTime();
        for (int i = 0; i < count; i++) t.tick(0.25);
        long elapsed = System.nanoTime() - start;
        System.out.printf(Locale.ROOT,
                "BENCHMARK field=96x96 dt=0.25 steps=%d mean_ms=%.6f captured=%d power=%.6f%n",
                count, elapsed / 1_000_000.0 / count, t.capturedCount(), t.power());
    }

    // Build legal fixture snapshots without exposing a state mutation API.
    private TerritoryBrain seed(TerritoryBrain brain, Map<Cell, Double> darkness) {
        Snapshot s = brain.snapshot();
        List<CellState> states = new ArrayList<>(s.cells());
        for (var e : darkness.entrySet()) {
            int i = (e.getKey().x() - brain.minX()) * brain.height() + e.getKey().z() - brain.minZ();
            states.set(i, new CellState(brain.kind(e.getKey()), e.getValue(), e.getValue() >= s.settings().maxDarkness(), 0));
        }
        return TerritoryBrain.restore(withCells(s, states));
    }
    private Snapshot withCells(Snapshot s, List<CellState> states) {
        return new Snapshot(s.settings(), s.width(), s.height(), s.hall(), s.power(), s.powerCorrection(), states,
                s.wailers(), s.lanterns(), s.caches(), s.openedCaches(),
                s.pendingCaptured(), s.pendingLost(), s.pendingOpened());
    }
}
