package com.snowikss.fadedworld.act1;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

public final class StealthBrain {
    public record Settings(
            double maxNotice,
            double visionRange, double halfFovDegrees,
            double closeDetectionSeconds, double referenceDistance,
            double referenceDetectionSeconds,
            int maxLight, double darkVisionRange, double darkRateMultiplier,
            double sneakMultiplier, double sprintMultiplier,
            double resourceMultiplierPerItem,
            double hearingRange, double hearingCap, double hearingBaseRate,
            double alertMultiplier, double decayPerSecond,
            double suspiciousThreshold, double calmThreshold,
            double alarmTimeoutSeconds, double alertDurationSeconds,
            double catchDistance,
            double lightBudgetMaxSeconds, int brightLightFrom, int normalLightFrom,
            double brightDrainRate, double normalDrainRate,
            double darkRecoveryRate, double outsideRecoveryRate,
            double fadeStartFraction) {

        public Settings {
            positive(maxNotice, visionRange, halfFovDegrees, closeDetectionSeconds,
                    referenceDistance, referenceDetectionSeconds, darkVisionRange,
                    darkRateMultiplier, sneakMultiplier, sprintMultiplier,
                    hearingRange, hearingCap, hearingBaseRate, alertMultiplier,
                    decayPerSecond, suspiciousThreshold, calmThreshold,
                    alarmTimeoutSeconds, alertDurationSeconds, catchDistance,
                    lightBudgetMaxSeconds, brightDrainRate, normalDrainRate,
                    darkRecoveryRate, outsideRecoveryRate);
            nonnegative(resourceMultiplierPerItem, fadeStartFraction);
            if (halfFovDegrees > 180 || referenceDistance >= visionRange
                    || referenceDetectionSeconds < closeDetectionSeconds
                    || darkVisionRange > visionRange || darkRateMultiplier > 1
                    || hearingCap >= maxNotice || calmThreshold >= suspiciousThreshold
                    || suspiciousThreshold >= maxNotice || fadeStartFraction >= 1
                    || maxLight < 2 || normalLightFrom <= 0
                    || brightLightFrom <= normalLightFrom || brightLightFrom > maxLight) {
                throw new IllegalArgumentException("Inconsistent settings");
            }
        }

        public static Settings defaults() {
            return new Settings(
                    100, 24, 60, 0.6, 12, 3,
                    15, 5, 0.15, 0.5, 1.6, 0.05,
                    7, 60, 25, 1.5, 12, 40, 15,
                    20, 120, 1.5, 60, 12, 5,
                    2, 1, 0.5, 5, 0.5);
        }

        /** Heard and noticed less (1 = as it is), and so many seconds in the light. */
        public Settings with(double seen, double light) {
            return new Settings(maxNotice, visionRange, halfFovDegrees, closeDetectionSeconds / seen, referenceDistance, referenceDetectionSeconds / seen, maxLight, darkVisionRange,
                    darkRateMultiplier, sneakMultiplier, sprintMultiplier, resourceMultiplierPerItem, hearingRange * seen, hearingCap, hearingBaseRate, alertMultiplier, decayPerSecond,
                    suspiciousThreshold, calmThreshold, alarmTimeoutSeconds, alertDurationSeconds, catchDistance, light, brightLightFrom, normalLightFrom, brightDrainRate, normalDrainRate,
                    darkRecoveryRate, outsideRecoveryRate, fadeStartFraction);
        }

        // What the game runs on: a player has time to see that they are seen. By a lamp at 12 blocks some 8 seconds, close by about 2.
        public static Settings tuned() {
            Settings d = defaults();
            return new Settings(d.maxNotice, 20, 52,
                    1.6, d.referenceDistance, 7.5,
                    d.maxLight, d.darkVisionRange, 0.4, 0.4,
                    1.4, 0.03, 6,
                    d.hearingCap, 18, 1.3, 18,
                    d.suspiciousThreshold, d.calmThreshold, d.alarmTimeoutSeconds,
                    d.alertDurationSeconds, d.catchDistance, d.lightBudgetMaxSeconds,
                    d.brightLightFrom, d.normalLightFrom, d.brightDrainRate, d.normalDrainRate,
                    d.darkRecoveryRate, d.outsideRecoveryRate, 0.6);
        }

        public Settings withLightBudgetMaxSeconds(double seconds) {
            return new Settings(maxNotice, visionRange, halfFovDegrees,
                    closeDetectionSeconds, referenceDistance, referenceDetectionSeconds,
                    maxLight, darkVisionRange, darkRateMultiplier, sneakMultiplier,
                    sprintMultiplier, resourceMultiplierPerItem, hearingRange,
                    hearingCap, hearingBaseRate, alertMultiplier, decayPerSecond,
                    suspiciousThreshold, calmThreshold, alarmTimeoutSeconds,
                    alertDurationSeconds, catchDistance, seconds, brightLightFrom,
                    normalLightFrom, brightDrainRate, normalDrainRate,
                    darkRecoveryRate, outsideRecoveryRate, fadeStartFraction);
        }
    }

    public enum State { CALM, SUSPICIOUS, ALARM }

    public record Position(double x, double y, double z) {
        public Position {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("Invalid position");
            }
        }
    }

    public record Observation(double distance, double angleDegrees,
                              boolean lineOfSight, int light,
                              boolean sneaking, boolean sprinting,
                              int resources, Position position) {
        public Observation {
            Objects.requireNonNull(position, "position");
            validateSensor(distance, angleDegrees, light, resources);
        }
    }

    private record Exposure(boolean visible, boolean audible,
                            double visualRate, double hearingRate) { }

    private final Settings settings;

    public StealthBrain() { this(Settings.defaults()); }

    public StealthBrain(Settings settings) {
        this.settings = Objects.requireNonNull(settings);
    }

    public Settings settings() { return settings; }

    // Returns a signed delta, not the new notice value.
    public double gain(double currentNotice, double dt, double distance,
                       double angleDegrees, boolean lineOfSight, int light,
                       boolean sneaking, boolean sprinting, int resources,
                       boolean villageAlert) {
        nonnegative(dt, currentNotice);
        if (currentNotice > settings.maxNotice()) {
            throw new IllegalArgumentException("Notice above maximum");
        }
        Exposure e = exposure(distance, angleDegrees, lineOfSight, light,
                sneaking, sprinting, resources, villageAlert);
        return evolve(currentNotice, dt, e) - currentNotice;
    }

    public boolean isVisible(Observation o) {
        return exposure(o, false).visible();
    }

    public boolean isAudible(Observation o) {
        return exposure(o, false).audible();
    }

    private Exposure exposure(Observation o, boolean alert) {
        if (o == null) return new Exposure(false, false, 0, 0);
        return exposure(o.distance(), o.angleDegrees(), o.lineOfSight(), o.light(),
                o.sneaking(), o.sprinting(), o.resources(), alert);
    }

    private Exposure exposure(double distance, double angle, boolean los, int light,
                              boolean sneak, boolean sprint, int resources, boolean alert) {
        validateSensor(distance, angle, light, resources);
        if (light > settings.maxLight()) throw new IllegalArgumentException("Invalid light");
        double l = (double) light / settings.maxLight();
        double range = settings.darkVisionRange()
                + (settings.visionRange() - settings.darkVisionRange()) * l;
        double angleAbs = Math.abs(angle);
        boolean visible = los && distance <= range && angleAbs <= settings.halfFovDegrees();
        boolean audible = sprint && distance <= settings.hearingRange();
        double multiplier = (sneak ? settings.sneakMultiplier() : 1)
                * (sprint ? settings.sprintMultiplier() : 1)
                * (1 + resources * settings.resourceMultiplierPerItem())
                * (alert ? settings.alertMultiplier() : 1);
        double visual = 0;
        if (visible) {
            double x = distance / settings.referenceDistance();
            double falloff = 1 + (settings.referenceDetectionSeconds()
                    / settings.closeDetectionSeconds() - 1) * x * x;
            double lightFactor = settings.darkRateMultiplier()
                    + (1 - settings.darkRateMultiplier()) * l;
            visual = settings.maxNotice() / settings.closeDetectionSeconds() / falloff
                    * lightFactor * fade(distance / range)
                    * fade(angleAbs / settings.halfFovDegrees()) * multiplier;
        }
        double hearing = audible ? settings.hearingBaseRate()
                * fade(distance / settings.hearingRange()) * multiplier : 0;
        if (!Double.isFinite(visual) || !Double.isFinite(hearing)) {
            throw new IllegalArgumentException("Non-finite detection rate");
        }
        return new Exposure(visible, audible, visual, hearing);
    }

    // Smoothstep at the outer part of each sensor range.
    private double fade(double fraction) {
        double t = clamp((fraction - settings.fadeStartFraction())
                / (1 - settings.fadeStartFraction()), 0, 1);
        return 1 - t * t * (3 - 2 * t);
    }

    // Use the stronger sense below the hearing cap, then vision only.
    private double evolve(double notice, double dt, Exposure e) {
        if (dt == 0) return notice;
        if (!e.visible() && !e.audible()) {
            return Math.max(0, notice - settings.decayPerSecond() * dt);
        }
        if (reachesTime(dt, timeToMax(notice, e))) return settings.maxNotice();
        double rate = e.visualRate();
        if (notice < settings.hearingCap() && e.hearingRate() > rate) {
            double toCap = (settings.hearingCap() - notice) / e.hearingRate();
            if (dt < toCap) return Math.min(settings.hearingCap(), notice + e.hearingRate() * dt);
            notice = settings.hearingCap();
            dt -= toCap;
        }
        return Math.min(settings.maxNotice(), notice + rate * dt);
    }

    private double timeToMax(double notice, Exposure e) {
        if (notice >= settings.maxNotice()) return 0;
        if (e.visualRate() == 0) return Double.POSITIVE_INFINITY;
        double time = 0;
        if (notice < settings.hearingCap() && e.hearingRate() > e.visualRate()) {
            time = (settings.hearingCap() - notice) / e.hearingRate();
            notice = settings.hearingCap();
        }
        return time + (settings.maxNotice() - notice) / e.visualRate();
    }

    public static final class Watcher {
        private static final class Track {
            double notice;
            State state = State.CALM;
            Position lastSeen;
        }

        private final StealthBrain brain;
        private final Map<UUID, Track> tracks = new TreeMap<>();

        public Watcher() { this(Settings.defaults()); }
        public Watcher(Settings settings) { brain = new StealthBrain(settings); }

        public double notice(UUID player) {
            Track t = tracks.get(Objects.requireNonNull(player));
            return t == null ? 0 : t.notice;
        }

        public State state(UUID player) {
            Track t = tracks.get(Objects.requireNonNull(player));
            return t == null ? State.CALM : t.state;
        }

        // Overall state is the strongest per-player state.
        public State state() {
            State result = State.CALM;
            for (Track t : tracks.values()) {
                if (t.state == State.ALARM) return State.ALARM;
                if (t.state == State.SUSPICIOUS) result = State.SUSPICIOUS;
            }
            return result;
        }

        public Optional<Position> lastSeen(UUID player) {
            Track t = tracks.get(Objects.requireNonNull(player));
            return Optional.ofNullable(t == null ? null : t.lastSeen);
        }

        public void removePlayer(UUID player) { tracks.remove(Objects.requireNonNull(player)); }

        // Missing observations mean no sight and no sound.
        public void tick(double dt, Set<UUID> activePlayers,
                         Map<UUID, Observation> observations, boolean villageAlert) {
            nonnegative(dt);
            Objects.requireNonNull(activePlayers);
            Objects.requireNonNull(observations);
            if (dt == 0) return;
            for (UUID player : activePlayers) brain.exposure(observations.get(player), villageAlert);
            sync(activePlayers);
            advance(dt, observations, villageAlert);
        }

        private void sync(Set<UUID> activePlayers) {
            tracks.keySet().retainAll(activePlayers);
            for (UUID player : activePlayers) tracks.computeIfAbsent(player, k -> new Track());
        }

        private void advance(double dt, Map<UUID, Observation> observations, boolean alert) {
            if (dt == 0) return;
            Settings s = brain.settings;
            for (var entry : tracks.entrySet()) {
                Track t = entry.getValue();
                Observation o = observations.get(entry.getKey());
                Exposure e = brain.exposure(o, alert);
                t.notice = brain.evolve(t.notice, dt, e);
                t.notice = snap(t.notice, s.suspiciousThreshold(), s.suspiciousThreshold());
                t.notice = snap(t.notice, s.calmThreshold(), s.calmThreshold());
                if (e.visible()) t.lastSeen = o.position();
                if (t.notice >= s.maxNotice()) t.state = State.ALARM;
                else if (t.notice >= s.suspiciousThreshold()) t.state = State.SUSPICIOUS;
                else if (t.notice < s.calmThreshold()) t.state = State.CALM;
                else if (t.state == State.ALARM) t.state = State.SUSPICIOUS;
            }
        }

        private boolean seesAnyone(Map<UUID, Observation> observations) {
            for (UUID player : tracks.keySet()) {
                if (brain.exposure(observations.get(player), false).visible()) return true;
            }
            return false;
        }

        private double nextAlarm(Map<UUID, Observation> observations, boolean alert) {
            double time = Double.POSITIVE_INFINITY;
            for (var entry : tracks.entrySet()) {
                Exposure e = brain.exposure(observations.get(entry.getKey()), alert);
                if (e.visible()) time = Math.min(time, brain.timeToMax(entry.getValue().notice, e));
            }
            return time;
        }

        private void collectCaught(Map<UUID, Observation> observations, Set<UUID> caught) {
            for (UUID player : tracks.keySet()) {
                Observation o = observations.get(player);
                if (o != null && o.distance() < brain.settings.catchDistance()
                        && brain.isVisible(o)) caught.add(player);
            }
        }
    }

    public static final class Village {
        private final Settings settings;
        private final Map<UUID, Watcher> watchers = new TreeMap<>();
        private final Set<UUID> active = new TreeSet<>();
        private boolean alarm;
        private double unseenSeconds;
        private double alertRemaining;

        public Village() { this(Settings.defaults()); }
        public Village(Settings settings) { this.settings = Objects.requireNonNull(settings); }

        public Watcher addWatcher(UUID id) {
            return watchers.computeIfAbsent(Objects.requireNonNull(id), k -> new Watcher(settings));
        }

        public void removeWatcher(UUID id) { watchers.remove(Objects.requireNonNull(id)); }
        public boolean isAlarm() { return alarm; }
        public boolean isAlert() { return alertRemaining > 0; }
        public double alertRemainingSeconds() { return alertRemaining; }
        public double unseenSeconds() { return unseenSeconds; }
        public boolean isSearching(UUID player) { return alarm && active.contains(player); }

        public Set<UUID> searchTargets() {
            return Collections.unmodifiableSet(alarm ? new TreeSet<>(active) : new TreeSet<>());
        }

        public void removePlayer(UUID player) {
            active.remove(Objects.requireNonNull(player));
            for (Watcher w : watchers.values()) w.removePlayer(player);
        }

        // Input is a complete roster and a sensor snapshot for this time step.
        // Returns players caught at least once during this step.
        public Set<UUID> tick(double dt, Set<UUID> activePlayers,
                             Map<UUID, Map<UUID, Observation>> byWatcher) {
            nonnegative(dt);
            Objects.requireNonNull(activePlayers);
            Objects.requireNonNull(byWatcher);
            if (dt == 0) return Set.of();
            Set<UUID> roster = new TreeSet<>(activePlayers);
            for (UUID id : byWatcher.keySet()) {
                if (!watchers.containsKey(id)) throw new IllegalArgumentException("Unknown watcher");
                Objects.requireNonNull(byWatcher.get(id));
            }
            for (var entry : watchers.entrySet()) {
                Map<UUID, Observation> obs = observations(byWatcher, entry.getKey());
                for (UUID player : roster) entry.getValue().brain.exposure(obs.get(player), isAlert());
            }
            active.clear();
            active.addAll(roster);
            for (Watcher w : watchers.values()) w.sync(active);

            boolean visible = false;
            for (var entry : watchers.entrySet()) {
                visible |= entry.getValue().seesAnyone(observations(byWatcher, entry.getKey()));
            }
            Set<UUID> caught = new TreeSet<>();
            double remaining = dt;
            // Split at alarm and alert boundaries to preserve elapsed time.
            while (remaining > 0) {
                if (alarm) {
                    collectCaught(byWatcher, caught);
                    if (visible) {
                        unseenSeconds = 0;
                        advance(remaining, byWatcher, false);
                        remaining = 0;
                    } else {
                        double untilEnd = Math.max(0, settings.alarmTimeoutSeconds() - unseenSeconds);
                        double step = Math.min(remaining, untilEnd);
                        advance(step, byWatcher, false);
                        remaining -= step;
                        if (step >= untilEnd || untilEnd - step <= tolerance(settings.alarmTimeoutSeconds())) {
                            alarm = false;
                            unseenSeconds = 0;
                            alertRemaining = settings.alertDurationSeconds();
                        } else {
                            unseenSeconds += step;
                        }
                    }
                } else {
                    boolean alert = isAlert();
                    double next = Double.POSITIVE_INFINITY;
                    for (var entry : watchers.entrySet()) {
                        next = Math.min(next, entry.getValue().nextAlarm(
                                observations(byWatcher, entry.getKey()), alert));
                    }
                    double step = Math.min(remaining, next);
                    if (alert) step = Math.min(step, alertRemaining);
                    advance(step, byWatcher, alert);
                    remaining -= step;
                    if (alert) {
                        alertRemaining = snap(Math.max(0, alertRemaining - step),
                                0, settings.alertDurationSeconds());
                    }
                    if (reachesTime(step, next)) {
                        alarm = true;
                        unseenSeconds = 0;
                        alertRemaining = 0;
                        collectCaught(byWatcher, caught);
                    }
                }
            }
            return Collections.unmodifiableSet(caught);
        }

        private Map<UUID, Observation> observations(Map<UUID, Map<UUID, Observation>> input, UUID id) {
            return input.getOrDefault(id, Map.of());
        }

        private void advance(double dt, Map<UUID, Map<UUID, Observation>> input, boolean alert) {
            for (var entry : watchers.entrySet()) {
                entry.getValue().advance(dt, observations(input, entry.getKey()), alert);
            }
        }

        private void collectCaught(Map<UUID, Map<UUID, Observation>> input, Set<UUID> caught) {
            for (var entry : watchers.entrySet()) {
                entry.getValue().collectCaught(observations(input, entry.getKey()), caught);
            }
        }
    }

    public static final class LightBudget {
        private final Settings settings;
        private double remaining;

        public LightBudget() { this(Settings.defaults()); }
        public LightBudget(Settings settings) {
            this.settings = Objects.requireNonNull(settings);
            remaining = settings.lightBudgetMaxSeconds();
        }

        public double remainingSeconds() { return remaining; }
        public double maxSeconds() { return settings.lightBudgetMaxSeconds(); }
        public boolean isEmpty() { return remaining == 0; }

        public double tick(double dt, int light, boolean insideVillage) {
            nonnegative(dt);
            if (light < 0 || light > settings.maxLight()) throw new IllegalArgumentException("Invalid light");
            if (dt == 0) return remaining;
            double rate;
            if (!insideVillage) rate = settings.outsideRecoveryRate();
            else if (light >= settings.brightLightFrom()) rate = -settings.brightDrainRate();
            else if (light >= settings.normalLightFrom()) rate = -settings.normalDrainRate();
            else rate = settings.darkRecoveryRate();
            remaining = clamp(remaining + rate * dt, 0, maxSeconds());
            remaining = snap(remaining, 0, maxSeconds());
            remaining = snap(remaining, maxSeconds(), maxSeconds());
            return remaining;
        }
    }

    private static void validateSensor(double distance, double angle, int light, int resources) {
        nonnegative(distance);
        if (!Double.isFinite(angle) || Math.abs(angle) > 180 || light < 0 || resources < 0) {
            throw new IllegalArgumentException("Invalid sensor input");
        }
    }

    private static void nonnegative(double... values) {
        for (double v : values) {
            if (!Double.isFinite(v) || v < 0) throw new IllegalArgumentException("Expected finite nonnegative value");
        }
    }

    private static void positive(double... values) {
        for (double v : values) {
            if (!Double.isFinite(v) || v <= 0) throw new IllegalArgumentException("Expected finite positive value");
        }
    }

    // Ignore roundoff at thresholds after repeated fractional steps.
    private static double tolerance(double scale) { return scale * 1e-12; }

    private static boolean reachesTime(double elapsed, double target) {
        return elapsed >= target || (Double.isFinite(target)
                && target - elapsed <= tolerance(elapsed));
    }

    private static double snap(double value, double target, double scale) {
        return Math.abs(value - target) <= tolerance(scale) ? target : value;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
