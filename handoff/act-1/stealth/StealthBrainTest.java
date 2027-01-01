package com.snowikss.fadedworld.act1;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.snowikss.fadedworld.act1.StealthBrain.LightBudget;
import com.snowikss.fadedworld.act1.StealthBrain.Observation;
import com.snowikss.fadedworld.act1.StealthBrain.Position;
import com.snowikss.fadedworld.act1.StealthBrain.Settings;
import com.snowikss.fadedworld.act1.StealthBrain.State;
import com.snowikss.fadedworld.act1.StealthBrain.Village;
import com.snowikss.fadedworld.act1.StealthBrain.Watcher;

public final class StealthBrainTest {
    private final StealthBrain brain = new StealthBrain();
    private final UUID a = new UUID(0, 1);
    private final UUID b = new UUID(0, 2);
    private final UUID w1 = new UUID(0, 11);
    private final UUID w2 = new UUID(0, 12);
    private final Position p1 = new Position(1, 2, 3);
    private final Position p2 = new Position(4, 5, 6);
    private int passed;
    private int failed;

    public static void main(String[] args) {
        StealthBrainTest test = new StealthBrainTest();
        try {
            test.gainRules();
            test.watcherRules();
            test.villageRules();
            test.lightRules();
            test.fractionalSteps();
            test.inputRules();
        } catch (Throwable t) {
            test.failed++;
            System.out.println("FAIL unexpected exception: actual=1 expected=0");
            t.printStackTrace(System.out);
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n",
                test.failed == 0 ? "OK" : "FAIL",
                test.passed + test.failed, test.passed, test.failed);
        if (test.failed != 0) System.exit(1);
    }

    private void near(String name, double actual, double expected) {
        boolean ok = Double.isFinite(actual) && Math.abs(actual - expected) <= 1e-8;
        if (ok) passed++; else failed++;
        System.out.printf(java.util.Locale.ROOT, "%s %s: actual=%.12f expected=%.12f%n",
                ok ? "OK" : "FAIL", name, actual, expected);
    }

    private void yes(String name, boolean actual) { near(name, actual ? 1 : 0, 1); }
    private void no(String name, boolean actual) { near(name, actual ? 1 : 0, 0); }
    private void state(String name, State actual, State expected) {
        near(name, actual.ordinal(), expected.ordinal());
    }

    private void less(String name, double actual, double limit) {
        boolean ok = Double.isFinite(actual) && actual < limit;
        if (ok) passed++; else failed++;
        System.out.printf(java.util.Locale.ROOT, "%s %s: actual=%.12f expected<%.12f%n",
                ok ? "OK" : "FAIL", name, actual, limit);
    }

    private void rejects(String name, Runnable action) {
        try { action.run(); no(name, true); }
        catch (IllegalArgumentException e) { yes(name, true); }
    }

    private Observation obs(double d, double angle, boolean los, int light,
                            boolean sneak, boolean run, int items, Position pos) {
        return new Observation(d, angle, los, light, sneak, run, items, pos);
    }

    private Observation seen(double d, Position pos) {
        return obs(d, 0, true, 15, false, false, 0, pos);
    }

    private double gain(double current, double dt, Observation o, boolean alert) {
        return brain.gain(current, dt, o.distance(), o.angleDegrees(), o.lineOfSight(),
                o.light(), o.sneaking(), o.sprinting(), o.resources(), alert);
    }

    private void gainRules() {
        Observation close = seen(0, p1);
        Observation far = seen(12, p1);
        near("full light close in 0.6 s", gain(0, 0.6, close, false), 100);
        near("full light close in 0.3 s", gain(0, 0.3, close, false), 50);
        near("full light 12 blocks in 3 s", gain(0, 3, far, false), 100);
        near("full light 12 blocks in 1.5 s", gain(0, 1.5, far, false), 50);
        yes("visible at 24", brain.isVisible(seen(24, p1)));
        no("invisible beyond 24", brain.isVisible(seen(24.001, p1)));
        near("outside range decay", gain(40, 1, seen(24.001, p1), false), -12);
        yes("visible at +60 degrees", brain.isVisible(obs(3, 60, true, 15, false, false, 0, p1)));
        yes("visible at -60 degrees", brain.isVisible(obs(3, -60, true, 15, false, false, 0, p1)));
        no("outside +60", brain.isVisible(obs(3, 60.001, true, 15, false, false, 0, p1)));
        no("outside -60", brain.isVisible(obs(3, -60.001, true, 15, false, false, 0, p1)));
        near("behind watcher decay", gain(40, 1, obs(1, 180, true, 15, false, false, 0, p1), false), -12);
        Observation wall = obs(1, 0, false, 15, false, false, 0, p1);
        no("wall blocks vision", brain.isVisible(wall));
        near("wall decay", gain(40, 1, wall, false), -12);
        Observation dark = obs(0, 0, true, 0, false, false, 0, p1);
        near("dark close slower", gain(0, 0.6, dark, false), 15);
        near("dark close eventually detected", gain(0, 4, dark, false), 100);
        yes("dark range 5", brain.isVisible(obs(5, 0, true, 0, false, false, 0, p1)));
        no("dark beyond 5", brain.isVisible(obs(5.001, 0, true, 0, false, false, 0, p1)));
        near("dark beyond 5 decay", gain(40, 1, obs(5.001, 0, true, 0, false, false, 0, p1), false), -12);
        yes("intermediate light extends range", brain.isVisible(obs(10, 0, true, 8, false, false, 0, p1)));
        double base = gain(0, 0.1, close, false);
        near("sneak x0.5", gain(0, 0.1, obs(0, 0, true, 15, true, false, 0, p1), false), base * 0.5);
        near("sprint x1.6", gain(0, 0.1, obs(0, 0, true, 15, false, true, 0, p1), false), base * 1.6);
        near("one resource +5 percent", gain(0, 0.1, obs(0, 0, true, 15, false, false, 1, p1), false), base * 1.05);
        near("four resources +20 percent", gain(0, 0.1, obs(0, 0, true, 15, false, false, 4, p1), false), base * 1.20);
        near("alert x1.5", gain(0, 0.1, close, true), base * 1.5);
        near("combined modifiers", gain(0, 0.1, obs(0, 0, true, 15, true, true, 4, p1), true), base * 0.5 * 1.6 * 1.2 * 1.5);
        Observation sound = obs(1, 180, false, 0, false, true, 0, p1);
        no("sound through wall not visible", brain.isVisible(sound));
        yes("sound behind wall audible", brain.isAudible(sound));
        near("sound only gain", gain(0, 0.5, sound, false), 20);
        near("sound only cap", gain(0, 100, sound, false), 60);
        near("sound near cap", gain(59, 100, sound, false), 1);
        near("sound at cap", gain(60, 100, sound, false), 0);
        near("sound above cap holds", gain(80, 100, sound, false), 0);
        yes("sound range 7", brain.isAudible(obs(7, 180, false, 0, false, true, 0, p1)));
        no("sound beyond 7", brain.isAudible(obs(7.001, 180, false, 0, false, true, 0, p1)));
        near("sound beyond 7 decay", gain(40, 1, obs(7.001, 180, false, 0, false, true, 0, p1), false), -12);
        no("walking silent", brain.isAudible(wall));
        near("sound alert multiplier", gain(0, 0.1, sound, true), 6);
        Observation both = obs(0, 0, true, 0, false, true, 0, p1);
        near("vision continues above hearing cap", gain(60, 1, both, false), 40);
        Observation weakVision = obs(2, 0, true, 0, false, true, 0, p1);
        double visual = gain(60, 0.1, weakVision, false) / 0.1;
        less("weak vision below hearing rate", visual, 40);
        near("mixed senses cross cap mid-step", gain(50, 0.5, weakVision, false), 10 + 0.25 * visual);
        near("decay 12 per second", gain(50, 2, wall, false), -24);
        near("decay floor", gain(5, 10, wall, false), -5);
        near("gain ceiling", gain(99, 10, close, false), 1);
        near("zero dt visible", gain(33, 0, close, false), 0);
        near("zero dt invisible", gain(33, 0, wall, false), 0);
        less("distance smooth near 12", Math.abs(gain(0, 0.1, seen(11.999, p1), false) - gain(0, 0.1, seen(12.001, p1), false)), 0.01);
        less("vision fades near 24", gain(0, 0.1, seen(23.999, p1), false), 0.0001);
        less("vision fades near 60 degrees", gain(0, 0.1, obs(1, 59.999, true, 15, false, false, 0, p1), false), 0.0001);
        less("hearing fades near 7", gain(0, 0.1, obs(6.999, 180, false, 0, false, true, 0, p1), false), 0.0001);
        double previous = -1;
        for (int light = 0; light <= 15; light++) {
            double v = gain(0, 0.1, obs(0, 0, true, light, false, false, 0, p1), false);
            less("monotonic light " + light, previous, v);
            previous = v;
        }
        double accumulated = 50;
        for (int i = 0; i < 50; i++) accumulated += gain(accumulated, 0.01, weakVision, false);
        near("split mixed step", accumulated, 50 + gain(50, 0.5, weakVision, false));
        near("same input same gain", gain(50, 0.5, weakVision, false), gain(50, 0.5, weakVision, false));
    }

    private void watcherRules() {
        Watcher w = new Watcher();
        Set<UUID> both = Set.of(a, b);
        state("initial calm", w.state(), State.CALM);
        w.tick(0.234, both, Map.of(a, seen(0, p1)), false);
        near("notice below suspicion", w.notice(a), 39);
        state("below 40 calm", w.state(a), State.CALM);
        w.tick(0.012, both, Map.of(a, seen(0, p1), b, seen(12, p2)), false);
        near("notice A", w.notice(a), 41);
        near("independent notice B", w.notice(b), 0.4);
        state("above 40 suspicious", w.state(a), State.SUSPICIOUS);
        state("overall suspicious", w.state(), State.SUSPICIOUS);
        yes("A last seen", w.lastSeen(a).orElseThrow().equals(p1));
        yes("B last seen", w.lastSeen(b).orElseThrow().equals(p2));
        w.tick(1, both, Map.of(), false);
        near("A decays to 29", w.notice(a), 29);
        state("hysteresis below 40", w.state(a), State.SUSPICIOUS);
        w.tick(14.0 / 12.0, both, Map.of(), false);
        near("A at 15", w.notice(a), 15);
        state("at 15 still suspicious", w.state(a), State.SUSPICIOUS);
        w.tick(0.1, both, Map.of(), false);
        state("below 15 calm", w.state(a), State.CALM);
        yes("last seen survives loss of sight", w.lastSeen(a).orElseThrow().equals(p1));
        w.tick(0.1, both, Map.of(a, obs(1, 180, false, 0, false, true, 0, p2)), false);
        yes("hearing does not change last seen", w.lastSeen(a).orElseThrow().equals(p1));
        w.tick(0, both, Map.of(a, seen(0, p2)), false);
        yes("zero dt does not update last seen", w.lastSeen(a).orElseThrow().equals(p1));
        w.tick(1, both, Map.of(a, seen(0, p2)), false);
        near("A max notice", w.notice(a), 100);
        state("A alarm at 100", w.state(a), State.ALARM);
        state("overall alarm", w.state(), State.ALARM);
        yes("last seen updated by sight", w.lastSeen(a).orElseThrow().equals(p2));
        w.tick(0.1, both, Map.of(), false);
        state("local alarm falls to suspicious", w.state(a), State.SUSPICIOUS);
        w.tick(1, Set.of(b), Map.of(a, seen(0, p1)), false);
        near("departed player cleared", w.notice(a), 0);
        no("departed last seen cleared", w.lastSeen(a).isPresent());
        state("departed state cleared", w.state(a), State.CALM);
        w.tick(0.1, both, Map.of(a, seen(0, p1)), false);
        near("rejoined player starts fresh", w.notice(a), 100.0 / 6);
        w.removePlayer(a);
        near("explicit removal", w.notice(a), 0);
        Watcher threshold = new Watcher();
        threshold.tick(0.24, Set.of(a), Map.of(a, seen(0, p1)), false);
        near("exact suspicious threshold", threshold.notice(a), 40);
        state("at 40 suspicious", threshold.state(a), State.SUSPICIOUS);
        Watcher independent = new Watcher();
        near("watcher instances independent", independent.notice(a), 0);
    }

    private void villageRules() {
        Village v = new Village();
        Watcher first = v.addWatcher(w1);
        Watcher second = v.addWatcher(w2);
        Set<UUID> both = Set.of(a, b);
        Map<UUID, Map<UUID, Observation>> scene = Map.of(w1, Map.of(a, seen(0, p1)), w2, Map.of(b, seen(1, p2)));
        no("no initial alarm", v.isAlarm());
        no("no capture before alarm", v.tick(0.2, both, scene).contains(a));
        no("still no alarm", v.isAlarm());
        Set<UUID> caught = v.tick(0.4, both, scene);
        yes("one watcher triggers village alarm", v.isAlarm());
        near("trigger watcher reaches 100", first.notice(a), 100);
        less("other watcher below 100", second.notice(b), 100);
        yes("trigger player caught", caught.contains(a));
        yes("other watcher catches other player", caught.contains(b));
        yes("all players searched", v.searchTargets().equals(both));
        yes("search B even without individual alarm", v.isSearching(b));
        no("alarm not post-alert", v.isAlert());
        near("zero dt catches nobody", v.tick(0, both, scene).size(), 0);
        near("capture radius strict", v.tick(0.1, both, Map.of(w1, Map.of(a, seen(1.5, p1)))).size(), 0);
        near("capture requires line of sight", v.tick(0.1, both, Map.of(w1, Map.of(a, obs(1, 0, false, 15, false, true, 0, p1)))).size(), 0);
        near("capture requires field of view", v.tick(0.1, both, Map.of(w1, Map.of(a, obs(1, 180, true, 15, false, true, 0, p1)))).size(), 0);
        yes("capture below 1.5", v.tick(0.1, both, Map.of(w2, Map.of(b, seen(1.499, p2)))).contains(b));
        near("sight resets timer", v.unseenSeconds(), 0);
        v.tick(19, both, Map.of());
        yes("alarm lasts 19 unseen seconds", v.isAlarm());
        near("19 unseen seconds", v.unseenSeconds(), 19);
        v.tick(0.1, both, Map.of(w2, Map.of(b, seen(12, p2))));
        near("another player resets unseen timer", v.unseenSeconds(), 0);
        v.tick(19, both, Map.of(w1, Map.of(a, obs(1, 180, false, 0, false, true, 0, p1))));
        yes("hearing alone does not end alarm early", v.isAlarm());
        near("hearing does not reset sight timer", v.unseenSeconds(), 19);
        v.tick(1, both, Map.of());
        no("alarm ends at 20", v.isAlarm());
        yes("post-alarm alert", v.isAlert());
        near("alert begins at 120", v.alertRemainingSeconds(), 120);
        near("search stops", v.searchTargets().size(), 0);
        v.tick(119, both, Map.of());
        near("alert last second", v.alertRemainingSeconds(), 1);
        yes("alert at 119 seconds", v.isAlert());
        v.tick(1, both, Map.of());
        no("alert ends at 120", v.isAlert());
        near("alert time floor", v.alertRemainingSeconds(), 0);

        Village split = new Village();
        Watcher sw = split.addWatcher(w1);
        split.tick(0.6, both, sceneForA());
        split.tick(139.9, both, Map.of());
        near("large step alarm and alert boundaries", split.alertRemainingSeconds(), 0.1);
        split.tick(0.2, both, Map.of(w1, Map.of(a, seen(12, p1))));
        near("rate changes when alert expires mid-step", sw.notice(a), 100.0 / 3 * (0.1 * 1.5 + 0.1));
        no("alert expired mid-step", split.isAlert());
        split.tick(2, both, sceneForA());
        yes("alarm can retrigger", split.isAlarm());
        split.tick(20, Set.of(), sceneForA());
        no("departed players do not sustain alarm", split.isAlarm());
        near("departed player memory cleared", sw.notice(a), 0);
        no("departed last position cleared", sw.lastSeen(a).isPresent());
        yes("alert after all players leave", split.isAlert());
        split.tick(0.1, both, Map.of(w1, Map.of(a, seen(12, p1))));
        near("post-alarm alert actually boosts gain", sw.notice(a), 5);
        split.tick(0.4, both, sceneForA());
        yes("alert can become alarm again", split.isAlarm());
        no("new alarm clears alert timer", split.isAlert());
        split.removePlayer(a);
        no("explicit removal from search", split.isSearching(a));
        near("explicit removal from watcher", sw.notice(a), 0);
        split.tick(1, Set.of(b), Map.of());
        yes("remaining player still searched", split.isSearching(b));
        split.tick(0.1, both, Map.of());
        yes("new player searched during alarm", split.isSearching(a));
        Village independent = new Village();
        no("village instances independent", independent.isAlarm());
        Village reversed = new Village();
        reversed.addWatcher(w2);
        reversed.addWatcher(w1);
        yes("watcher order does not change capture", reversed.tick(0.6, both, scene).equals(caught));
        yes("watcher order does not change alarm", reversed.isAlarm());
        Village hearing = new Village();
        Watcher hw = hearing.addWatcher(w1);
        hearing.tick(100, Set.of(a), Map.of(w1, Map.of(a, obs(1, 180, false, 0, false, true, 0, p1))));
        near("hearing-only village notice capped", hw.notice(a), 60);
        no("hearing alone cannot trigger alarm", hearing.isAlarm());
        hearing.removeWatcher(w1);
        no("no watcher no capture", !hearing.tick(1, Set.of(a), Map.of()).isEmpty());
    }

    private Map<UUID, Map<UUID, Observation>> sceneForA() {
        return Map.of(w1, Map.of(a, seen(0, p1)));
    }

    private void lightRules() {
        LightBudget l = new LightBudget();
        near("default max 60", l.maxSeconds(), 60);
        near("starts full", l.remainingSeconds(), 60);
        near("light 15 drain x2", l.tick(2, 15, true), 56);
        near("light 12 drain x2", l.tick(2, 12, true), 52);
        near("light 11 normal drain", l.tick(2, 11, true), 50);
        near("light 5 normal drain", l.tick(2, 5, true), 48);
        near("light 4 recovery", l.tick(2, 4, true), 49);
        near("light 0 recovery", l.tick(2, 0, true), 50);
        near("outside recovery overrides bright light", l.tick(1, 15, false), 55);
        near("outside recovery overrides darkness", l.tick(0.5, 0, false), 57.5);
        near("zero dt budget", l.tick(0, 15, true), 57.5);
        near("upper bound", l.tick(100, 0, true), 60);
        near("lower bound", l.tick(100, 15, true), 0);
        yes("empty budget", l.isEmpty());
        near("recovery from empty", l.tick(1, 4, true), 0.5);
        no("budget no longer empty", l.isEmpty());
        LightBudget large = new LightBudget(Settings.defaults().withLightBudgetMaxSeconds(300));
        near("custom max 300", large.maxSeconds(), 300);
        near("custom starts full", large.remainingSeconds(), 300);
        near("custom bright depletion", large.tick(150, 15, true), 0);
        near("custom outside refill", large.tick(60, 15, false), 300);
        near("budgets independent", l.remainingSeconds(), 0.5);
    }

    private void fractionalSteps() {
        Village v = new Village();
        Watcher w = v.addWatcher(w1);
        for (int i = 0; i < 12; i++) v.tick(0.05, Set.of(a), sceneForA());
        near("12 fractional steps reach 100", w.notice(a), 100);
        yes("12 fractional steps trigger alarm", v.isAlarm());
        for (int i = 0; i < 400; i++) v.tick(0.05, Set.of(a), Map.of());
        no("400 fractional steps end alarm", v.isAlarm());
        near("fractional alarm transition starts full alert", v.alertRemainingSeconds(), 120);
        for (int i = 0; i < 2400; i++) v.tick(0.05, Set.of(a), Map.of());
        no("2400 fractional steps end alert", v.isAlert());
        LightBudget l = new LightBudget();
        for (int i = 0; i < 600; i++) l.tick(0.05, 15, true);
        yes("fractional budget reaches empty", l.isEmpty());
    }

    private void inputRules() {
        rejects("negative dt rejected", () -> gain(0, -1, seen(0, p1), false));
        rejects("NaN dt rejected", () -> gain(0, Double.NaN, seen(0, p1), false));
        rejects("invalid notice rejected", () -> gain(101, 1, seen(0, p1), false));
        rejects("negative distance rejected", () -> seen(-1, p1));
        rejects("invalid light rejected", () -> gain(0, 1, obs(0, 0, true, 16, false, false, 0, p1), false));
        rejects("negative resources rejected", () -> obs(0, 0, true, 0, false, false, -1, p1));
        rejects("invalid max budget rejected", () -> Settings.defaults().withLightBudgetMaxSeconds(0));
    }
}
