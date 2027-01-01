package com.snowikss.fadedworld.act1;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

public final class TerritoryBrain {
    public record Settings(
            int defaultWidth, int defaultHeight, int cellSizeBlocks,
            double maxDarkness, double lossThreshold, double hallRadius,
            double growthPerSecond, double extraNeighborBonus,
            double fullCellPower, double waterMultiplier,
            double wailerRadius, double wailerMultiplier,
            double lanternRadius, double lanternStrength,
            double disconnectedGraceSeconds, double disconnectedDecayPerSecond,
            double idleDecayPerSecond, double voiceTargetFraction,
            double voiceExponent, double maxStepSeconds) {

        public Settings {
            dimensions(defaultWidth, defaultHeight);
            require(cellSizeBlocks > 0, "Invalid cell size");
            positive(maxDarkness, lossThreshold, growthPerSecond, fullCellPower,
                    waterMultiplier, wailerRadius, wailerMultiplier, lanternRadius,
                    lanternStrength, disconnectedGraceSeconds, disconnectedDecayPerSecond,
                    idleDecayPerSecond, voiceTargetFraction, voiceExponent, maxStepSeconds);
            nonnegative(hallRadius, extraNeighborBonus);
            require(lossThreshold < maxDarkness && waterMultiplier <= 1
                    && wailerMultiplier >= 1 && voiceTargetFraction <= 1
                    && voiceExponent < 1, "Inconsistent settings");
            require(Double.isFinite(growthPerSecond * (1 + 3 * extraNeighborBonus)
                    * wailerMultiplier), "Growth rate overflow");
        }

        public static Settings defaults() {
            return new Settings(96, 96, 4, 100, 50, 2,
                    2.5, 0.25, 1, 0.5, 3, 4, 3, 5,
                    60, 1, 0.5, 0.6, 0.5, 0.25);
        }
    }

    public record Cell(int x, int z) implements Comparable<Cell> {
        @Override public int compareTo(Cell other) {
            int c = Integer.compare(x, other.x);
            return c != 0 ? c : Integer.compare(z, other.z);
        }
    }

    public enum Kind { NORMAL, WATER, BLOCKED }

    public record Wailer(Cell cell, boolean active) {
        public Wailer { required(cell, "Missing wailer cell"); }
    }

    public record Lantern(Cell cell, double radius, double strength, boolean lit) {
        public Lantern {
            required(cell, "Missing lantern cell");
            positive(radius);
            nonnegative(strength);
        }
    }

    public record TickResult(List<Cell> captured, List<Cell> lost, List<String> openedCaches) {
        public TickResult {
            captured = immutableList(captured);
            lost = immutableList(lost);
            openedCaches = immutableList(openedCaches);
        }
    }

    public record CellState(Kind kind, double darkness, boolean captured,
                            double disconnectedSeconds) {
        public CellState {
            required(kind, "Missing kind");
            nonnegative(darkness, disconnectedSeconds);
        }
    }

    // Cell states are stored in x-major, then z-major order.
    public record Snapshot(Settings settings, int width, int height, Cell hall,
                           double power, double powerCorrection, List<CellState> cells,
                           Map<UUID, Wailer> wailers, Map<UUID, Lantern> lanterns,
                           Map<String, Cell> caches, Set<String> openedCaches,
                           List<Cell> pendingCaptured, List<Cell> pendingLost,
                           List<String> pendingOpened) {
        public Snapshot {
            required(settings, "Missing settings");
            required(hall, "Missing hall");
            dimensions(width, height);
            nonnegative(power);
            require(Double.isFinite(powerCorrection) && Math.abs(powerCorrection) <= Math.ulp(power)
                    && (power != 0 || powerCorrection == 0), "Invalid power correction");
            cells = immutableList(cells);
            wailers = immutableMap(wailers);
            lanterns = immutableMap(lanterns);
            caches = immutableMap(caches);
            openedCaches = immutableSet(openedCaches);
            pendingCaptured = immutableList(pendingCaptured);
            pendingLost = immutableList(pendingLost);
            pendingOpened = immutableList(pendingOpened);
        }
    }

    private final Settings settings;
    private final int width, height, minX, minZ, size, hallIndex;
    private final Cell hall;
    private final Kind[] kinds;
    private final double[] darkness, disconnected, pressure, growth;
    private final boolean[] captured, protectedLand, connected, boosted;
    private final int[] neighbors, queue;
    private final TreeMap<UUID, Wailer> wailers = new TreeMap<>();
    private final TreeMap<UUID, Lantern> lanterns = new TreeMap<>();
    private final TreeMap<String, Cell> caches = new TreeMap<>();
    private final Map<Integer, TreeSet<String>> cacheByIndex = new HashMap<>();
    private final TreeSet<String> openedCaches = new TreeSet<>();
    private final TreeSet<Cell> pendingCaptured = new TreeSet<>();
    private final TreeSet<Cell> pendingLost = new TreeSet<>();
    private final TreeSet<String> pendingOpened = new TreeSet<>();
    private int capturedCount, eligibleCount, protectedCount;
    private boolean auraDirty = true;
    private double power, powerCorrection;

    public TerritoryBrain() { this(Settings.defaults()); }

    public TerritoryBrain(Settings settings) {
        this(settings, required(settings, "Missing settings").defaultWidth(),
                settings.defaultHeight(), new Cell(0, 0), Map.of());
    }

    public TerritoryBrain(int width, int height, Cell hall) {
        this(Settings.defaults(), width, height, hall, Map.of());
    }

    public TerritoryBrain(Settings settings, int width, int height, Cell hall) {
        this(settings, width, height, hall, Map.of());
    }

    public TerritoryBrain(Settings settings, int width, int height, Cell hall,
                          Map<Cell, Kind> initialKinds) {
        this.settings = required(settings, "Missing settings");
        size = dimensions(width, height);
        this.width = width;
        this.height = height;
        minX = -(width / 2);
        minZ = -(height / 2);
        this.hall = required(hall, "Missing hall");
        hallIndex = index(hall);
        required(initialKinds, "Missing initial kinds");
        for (var entry : initialKinds.entrySet()) {
            index(entry.getKey());
            required(entry.getValue(), "Missing kind");
        }
        kinds = new Kind[size];
        Arrays.fill(kinds, Kind.NORMAL);
        for (var entry : initialKinds.entrySet()) kinds[index(entry.getKey())] = entry.getValue();
        darkness = new double[size];
        disconnected = new double[size];
        pressure = new double[size];
        growth = new double[size];
        captured = new boolean[size];
        protectedLand = new boolean[size];
        connected = new boolean[size];
        boosted = new boolean[size];
        neighbors = new int[size * 4];
        queue = new int[size];
        for (int i = 0; i < size; i++) {
            int x = i / height, z = i % height, base = i * 4;
            neighbors[base] = x > 0 ? i - height : -1;
            neighbors[base + 1] = x + 1 < width ? i + height : -1;
            neighbors[base + 2] = z > 0 ? i - 1 : -1;
            neighbors[base + 3] = z + 1 < height ? i + 1 : -1;
            protectedLand[i] = Math.hypot((double) (x + minX) - hall.x(),
                    (double) (z + minZ) - hall.z()) <= settings.hallRadius();
            if (kinds[i] != Kind.BLOCKED) {
                eligibleCount++;
                if (protectedLand[i]) {
                    captured[i] = true;
                    darkness[i] = settings.maxDarkness();
                    capturedCount++;
                    protectedCount++;
                }
            }
        }
        rebuildConnectivity();
    }

    public Settings settings() { return settings; }
    public int width() { return width; }
    public int height() { return height; }
    public int minX() { return minX; }
    public int minZ() { return minZ; }
    public Cell hall() { return hall; }
    public Cell cellAtBlock(int x, int z) {
        Cell cell = new Cell(Math.floorDiv(x, settings.cellSizeBlocks()),
                Math.floorDiv(z, settings.cellSizeBlocks()));
        index(cell);
        return cell;
    }
    public boolean isCaptured(Cell cell) { return captured[index(cell)]; }
    public boolean isConnected(Cell cell) { return connected[index(cell)]; }
    public double darkness(Cell cell) { return darkness[index(cell)]; }
    public double disconnectedSeconds(Cell cell) { return disconnected[index(cell)]; }
    public Kind kind(Cell cell) { return kinds[index(cell)]; }
    public int capturedCount() { return capturedCount; }
    public int eligibleCount() { return eligibleCount; }
    public double capturedFraction() {
        return eligibleCount == 0 ? 0 : (double) capturedCount / eligibleCount;
    }
    public double power() { return power; }

    public double voiceClarity() {
        int extra = capturedCount - protectedCount;
        if (extra <= 0) return 0;
        double span = settings.voiceTargetFraction() * eligibleCount - protectedCount;
        if (span <= 0) return 1;
        return Math.pow(Math.min(1, extra / span), settings.voiceExponent());
    }

    public void addPower(double amount) {
        nonnegative(amount);
        if (amount == 0) return;
        double adjusted = amount - powerCorrection;
        double sum = power + adjusted;
        require(Double.isFinite(sum), "Power overflow");
        powerCorrection = (sum - power) - adjusted;
        power = sum;
    }

    // Blocking is immediate; its events are delivered by the next positive tick.
    public void setKind(Cell cell, Kind kind) {
        int i = index(cell);
        required(kind, "Missing kind");
        Kind previous = kinds[i];
        if (previous == kind) return;
        kinds[i] = kind;
        boolean changed = false;
        if (kind == Kind.BLOCKED) {
            eligibleCount--;
            if (protectedLand[i]) protectedCount--;
            if (captured[i]) {
                lose(i);
                changed = true;
            }
            darkness[i] = 0;
            disconnected[i] = 0;
        } else if (previous == Kind.BLOCKED) {
            eligibleCount++;
            if (protectedLand[i]) {
                protectedCount++;
                capture(i);
                changed = true;
            }
        }
        if (changed) rebuildConnectivity();
    }

    public void putWailer(UUID id, Cell cell, boolean active) {
        required(id, "Missing wailer id");
        index(cell);
        wailers.put(id, new Wailer(cell, active));
        auraDirty = true;
    }

    public void removeWailer(UUID id) {
        required(id, "Missing wailer id");
        if (wailers.remove(id) != null) auraDirty = true;
    }

    public void putLantern(UUID id, Cell cell, boolean lit) {
        putLantern(id, cell, settings.lanternRadius(), settings.lanternStrength(), lit);
    }

    public void putLantern(UUID id, Cell cell, double radius, double strength, boolean lit) {
        required(id, "Missing lantern id");
        index(cell);
        Lantern lantern = new Lantern(cell, radius, strength, lit);
        lanterns.put(id, lantern);
        auraDirty = true;
    }

    public void removeLantern(UUID id) {
        required(id, "Missing lantern id");
        if (lanterns.remove(id) != null) auraDirty = true;
    }

    public void addCache(String id, Cell cell) {
        validId(id);
        int i = index(cell);
        require(!caches.containsKey(id), "Duplicate cache id");
        caches.put(id, cell);
        cacheByIndex.computeIfAbsent(i, ignored -> new TreeSet<>()).add(id);
        if (captured[i]) openCache(id);
    }

    public TickResult tick(double dt) {
        nonnegative(dt);
        if (dt == 0) return new TickResult(List.of(), List.of(), List.of());
        double limit = settings.maxStepSeconds();
        require(dt <= limit || dt - limit < dt, "Time step cannot be represented");
        if (auraDirty) rebuildAuras();
        double remaining = dt;
        while (remaining > limit) {
            step(limit);
            remaining -= limit;
        }
        if (remaining > 0) step(remaining);
        TickResult result = new TickResult(new ArrayList<>(pendingCaptured),
                new ArrayList<>(pendingLost), new ArrayList<>(pendingOpened));
        pendingCaptured.clear();
        pendingLost.clear();
        pendingOpened.clear();
        return result;
    }

    private void step(double dt) {
        double demand = 0;
        double max = settings.maxDarkness();
        double rounding = Math.min(128 * Math.ulp(max), max * 1e-12);
        // All positive requests use the old topology and darkness.
        for (int i = 0; i < size; i++) {
            growth[i] = 0;
            if (kinds[i] == Kind.BLOCKED || protectedLand[i] || power == 0
                    || darkness[i] >= max || (captured[i] && !connected[i])) continue;
            double rate = growthRate(i) - pressure[i];
            if (rate > 0) {
                double delta = Math.min(max - darkness[i], rate * dt);
                growth[i] = delta;
                demand += delta / max;
            }
        }
        double available = power / settings.fullCellPower();
        double requestedCost = demand * settings.fullCellPower();
        // Treat only near-equal costs as equal to avoid floating-point dust.
        double tolerance = Math.min(64 * Math.ulp(settings.fullCellPower()),
                Math.abs(requestedCost) * 1e-10);
        boolean close = power > 0 && Double.isFinite(requestedCost)
                && Math.abs(power - requestedCost) <= tolerance;
        double scale = demand > available && !close ? available / demand : 1;
        boolean topologyChanged = false;
        for (int i = 0; i < size; i++) {
            if (kinds[i] == Kind.BLOCKED || protectedLand[i]) continue;
            if (captured[i]) {
                // Connected land uses the same net rate before and after capture.
                // Only positive net growth (including repair) spends power.
                double loss = pressure[i] * dt;
                if (connected[i]) {
                    if (pressure[i] > 0) {
                        loss = Math.max(0, pressure[i] - growthRate(i)) * dt;
                    }
                } else {
                    double grace = settings.disconnectedGraceSeconds();
                    double old = disconnected[i];
                    double untilDecay = Math.max(0, grace - old);
                    double decayTime = Math.max(0, dt - untilDecay);
                    disconnected[i] = Math.min(grace, old + dt);
                    loss += decayTime * settings.disconnectedDecayPerSecond();
                }
                double old = darkness[i];
                double threshold = settings.lossThreshold();
                darkness[i] = Math.max(0, old - loss);
                if (growth[i] > 0 && scale > 0) {
                    darkness[i] = Math.min(max, darkness[i] + growth[i] * scale);
                }
                if (old > threshold && Math.abs(darkness[i] - threshold) <= rounding) {
                    darkness[i] = threshold;
                }
                if (darkness[i] < threshold) {
                    lose(i);
                    topologyChanged = true;
                }
            } else if (growth[i] > 0 && scale > 0) {
                double old = darkness[i];
                double delta = growth[i] * scale;
                darkness[i] = Math.min(max, old + delta);
                if (darkness[i] >= max || (scale == 1 && delta > rounding
                        && max - darkness[i] <= rounding)) {
                    capture(i);
                    topologyChanged = true;
                }
            } else if (darkness[i] > 0) {
                // Negative net growth is free; unlit idle land decays.
                double rate = growthRate(i) - pressure[i];
                double decay = pressure[i] > 0 ? Math.max(0, -rate)
                        : settings.idleDecayPerSecond();
                darkness[i] = Math.max(0, darkness[i] - decay * dt);
            }
        }
        if (demand > 0) {
            if (close || demand >= available) {
                power = powerCorrection = 0;
            } else {
                double adjusted = -requestedCost - powerCorrection;
                double next = power + adjusted;
                powerCorrection = (next - power) - adjusted;
                power = next;
                if (power <= 0) power = powerCorrection = 0;
            }
        }
        if (topologyChanged) rebuildConnectivity();
    }

    private double growthRate(int i) {
        int count = 0;
        for (int n = i * 4; n < i * 4 + 4; n++) {
            int neighbor = neighbors[n];
            if (neighbor >= 0 && connected[neighbor]) count++;
        }
        if (count == 0) return 0;
        double rate = settings.growthPerSecond() * (1 + (count - 1) * settings.extraNeighborBonus());
        if (kinds[i] == Kind.WATER) rate *= settings.waterMultiplier();
        if (boosted[i]) rate *= settings.wailerMultiplier();
        return rate;
    }

    private void capture(int i) {
        captured[i] = true;
        darkness[i] = settings.maxDarkness();
        disconnected[i] = 0;
        capturedCount++;
        pendingCaptured.add(cell(i));
        Set<String> ids = cacheByIndex.get(i);
        if (ids != null) for (String id : ids) openCache(id);
    }

    private void lose(int i) {
        captured[i] = false;
        disconnected[i] = 0;
        capturedCount--;
        pendingLost.add(cell(i));
    }

    private void openCache(String id) {
        if (openedCaches.add(id)) pendingOpened.add(id);
    }

    // Only called when captured topology changes, or during construction/restore.
    private void rebuildConnectivity() {
        Arrays.fill(connected, false);
        if (!captured[hallIndex]) return;
        int head = 0, tail = 0;
        queue[tail++] = hallIndex;
        connected[hallIndex] = true;
        while (head < tail) {
            int i = queue[head++];
            disconnected[i] = 0;
            for (int n = i * 4; n < i * 4 + 4; n++) {
                int j = neighbors[n];
                if (j >= 0 && captured[j] && !connected[j]) {
                    connected[j] = true;
                    queue[tail++] = j;
                }
            }
        }
    }

    private void rebuildAuras() {
        Arrays.fill(pressure, 0);
        Arrays.fill(boosted, false);
        for (Wailer w : wailers.values()) {
            if (!w.active()) continue;
            double radius = settings.wailerRadius();
            int x0 = lower(w.cell().x(), radius, minX);
            int x1 = upper(w.cell().x(), radius, minX + width - 1);
            int z0 = lower(w.cell().z(), radius, minZ);
            int z1 = upper(w.cell().z(), radius, minZ + height - 1);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                if (Math.hypot((double) x - w.cell().x(), (double) z - w.cell().z()) <= radius)
                    boosted[(x - minX) * height + z - minZ] = true;
            }
        }
        // UUID order makes floating-point accumulation independent of insertion order.
        for (Lantern l : lanterns.values()) {
            if (!l.lit() || l.strength() == 0) continue;
            double radius = l.radius();
            int x0 = lower(l.cell().x(), radius, minX);
            int x1 = upper(l.cell().x(), radius, minX + width - 1);
            int z0 = lower(l.cell().z(), radius, minZ);
            int z1 = upper(l.cell().z(), radius, minZ + height - 1);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                double d = Math.hypot((double) x - l.cell().x(), (double) z - l.cell().z());
                if (d < radius) pressure[(x - minX) * height + z - minZ] += l.strength() * (1 - d / radius);
            }
        }
        auraDirty = false;
    }

    private static int lower(int center, double radius, int min) {
        return (int) Math.max(min, Math.ceil(center - radius));
    }
    private static int upper(int center, double radius, int max) {
        return (int) Math.min(max, Math.floor(center + radius));
    }

    public Snapshot snapshot() {
        List<CellState> cells = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            cells.add(new CellState(kinds[i], darkness[i], captured[i], disconnected[i]));
        }
        return new Snapshot(settings, width, height, hall, power, powerCorrection, cells, wailers, lanterns,
                caches, openedCaches, new ArrayList<>(pendingCaptured),
                new ArrayList<>(pendingLost), new ArrayList<>(pendingOpened));
    }

    public static TerritoryBrain restore(Snapshot snapshot) {
        Snapshot s = required(snapshot, "Missing snapshot");
        TerritoryBrain brain = new TerritoryBrain(s.settings(), s.width(), s.height(), s.hall());
        require(s.cells().size() == brain.size, "Wrong cell count");
        brain.capturedCount = brain.eligibleCount = brain.protectedCount = 0;
        for (int i = 0; i < brain.size; i++) {
            CellState c = s.cells().get(i);
            require(c.darkness() <= s.settings().maxDarkness()
                    && c.disconnectedSeconds() <= s.settings().disconnectedGraceSeconds(), "Invalid saved cell");
            if (c.kind() == Kind.BLOCKED) {
                require(!c.captured() && c.darkness() == 0 && c.disconnectedSeconds() == 0, "Blocked cell has state");
            } else {
                brain.eligibleCount++;
                if (brain.protectedLand[i]) {
                    brain.protectedCount++;
                    require(c.captured() && c.darkness() == s.settings().maxDarkness()
                            && c.disconnectedSeconds() == 0, "Invalid hall land");
                }
                if (c.captured()) {
                    require(c.darkness() >= s.settings().lossThreshold(), "Invalid captured darkness");
                    brain.capturedCount++;
                } else {
                    require(c.darkness() < s.settings().maxDarkness()
                            && c.disconnectedSeconds() == 0, "Invalid uncaptured state");
                }
            }
            brain.kinds[i] = c.kind();
            brain.darkness[i] = c.darkness();
            brain.captured[i] = c.captured();
            brain.disconnected[i] = c.disconnectedSeconds();
        }
        brain.rebuildConnectivity();
        for (int i = 0; i < brain.size; i++)
            require(brain.disconnected[i] == s.cells().get(i).disconnectedSeconds(), "Connected cell has timer");
        brain.power = s.power();
        brain.powerCorrection = s.powerCorrection();
        for (var e : s.wailers().entrySet()) {
            brain.index(e.getValue().cell());
            brain.wailers.put(e.getKey(), e.getValue());
        }
        for (var e : s.lanterns().entrySet()) {
            brain.index(e.getValue().cell());
            brain.lanterns.put(e.getKey(), e.getValue());
        }
        for (var e : s.caches().entrySet()) {
            validId(e.getKey());
            int i = brain.index(e.getValue());
            brain.caches.put(e.getKey(), e.getValue());
            brain.cacheByIndex.computeIfAbsent(i, ignored -> new TreeSet<>()).add(e.getKey());
            require(!brain.captured[i] || s.openedCaches().contains(e.getKey()), "Unopened cache on captured land");
        }
        require(brain.caches.keySet().containsAll(s.openedCaches()), "Unknown opened cache");
        brain.openedCaches.addAll(s.openedCaches());
        for (Cell c : s.pendingCaptured()) { brain.index(c); brain.pendingCaptured.add(c); }
        for (Cell c : s.pendingLost()) { brain.index(c); brain.pendingLost.add(c); }
        require(brain.pendingCaptured.size() == s.pendingCaptured().size()
                && brain.pendingLost.size() == s.pendingLost().size(), "Duplicate pending cell");
        require(brain.openedCaches.containsAll(s.pendingOpened()), "Unknown pending cache");
        brain.pendingOpened.addAll(s.pendingOpened());
        require(brain.pendingOpened.size() == s.pendingOpened().size(), "Duplicate pending cache");
        return brain;
    }

    private int index(Cell cell) {
        required(cell, "Missing cell");
        long x = (long) cell.x() - minX, z = (long) cell.z() - minZ;
        require(x >= 0 && x < width && z >= 0 && z < height, "Cell outside field");
        return (int) x * height + (int) z;
    }
    private Cell cell(int i) { return new Cell(minX + i / height, minZ + i % height); }
    private static int dimensions(int width, int height) {
        long size = (long) width * height;
        require(width > 0 && height > 0 && size <= Integer.MAX_VALUE / 4, "Invalid field size");
        return (int) size;
    }
    private static void validId(String id) {
        require(id != null && !id.isBlank(), "Invalid cache id");
    }
    private static void positive(double... values) {
        for (double value : values) require(Double.isFinite(value) && value > 0, "Expected positive finite number");
    }
    private static void nonnegative(double... values) {
        for (double value : values) require(Double.isFinite(value) && value >= 0, "Expected nonnegative finite number");
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
    private static <T> T required(T value, String message) {
        require(value != null, message);
        return value;
    }
    private static <T> List<T> immutableList(List<T> source) {
        required(source, "Missing list");
        for (T value : source) required(value, "Null list value");
        return List.copyOf(source);
    }
    private static <T extends Comparable<? super T>> Set<T> immutableSet(Set<T> source) {
        required(source, "Missing set");
        TreeSet<T> copy = new TreeSet<>();
        for (T value : source) copy.add(required(value, "Null set value"));
        return Collections.unmodifiableSet(copy);
    }
    private static <K extends Comparable<? super K>, V> Map<K, V> immutableMap(Map<K, V> source) {
        required(source, "Missing map");
        TreeMap<K, V> copy = new TreeMap<>();
        for (var e : source.entrySet()) copy.put(required(e.getKey(), "Null map key"), required(e.getValue(), "Null map value"));
        return Collections.unmodifiableMap(copy);
    }
}
