package com.snowikss.fadedworld.act1;

import java.util.*;

/** Pure Java, authoritative server-thread state. The game supplies completed sleep,
 * home membership, actual placed objects/buildings and monotonic world time.
 * Buffs are descriptors: the game applies/removes the corresponding effects. */
public final class DreamBrain {
    public enum SourceKind { ITEM, BUILDING }
    public enum Quality { LOW, MEDIUM, HIGH }

    public record Settings(long dayTicks, int itemComfort, int buildingComfort, int maxComfort,
                           int mediumThreshold, int highThreshold,
                           int lowStrengthPercent, int mediumStrengthPercent, int highStrengthPercent) {
        public static final int DREAM_CHOICES = 3;
        public Settings {
            require(dayTicks > 0 && itemComfort > 0 && buildingComfort > 0 && maxComfort > 0,
                    "Invalid comfort settings");
            require(mediumThreshold > 0 && highThreshold > mediumThreshold && highThreshold <= maxComfort,
                    "Invalid quality thresholds");
            require(lowStrengthPercent > 0 && mediumStrengthPercent > lowStrengthPercent
                    && highStrengthPercent > mediumStrengthPercent, "Invalid buff strengths");
        }
        public static Settings defaults() { return new Settings(24000, 1, 5, 100, 25, 60, 100, 125, 150); }
        public Quality quality(int comfort) {
            require(comfort >= 0 && comfort <= maxComfort, "Invalid comfort");
            return comfort >= highThreshold ? Quality.HIGH : comfort >= mediumThreshold ? Quality.MEDIUM : Quality.LOW;
        }
        public int strength(Quality quality) {
            return switch (required(quality)) {
                case LOW -> lowStrengthPercent;
                case MEDIUM -> mediumStrengthPercent;
                case HIGH -> highStrengthPercent;
            };
        }
    }
    /** Stable IDs from world data; the same source ID cannot count in multiple homes. */
    public record ComfortSource(String id, String homeId, SourceKind kind, int units) {
        public ComfortSource {
            id = DreamBrain.id(id); homeId = DreamBrain.id(homeId); required(kind);
            require(units > 0, "Invalid source units");
        }
    }
    /** All text and actual buff mechanics are external data, not hardcoded story. */
    public record DreamDefinition(String id, String textKey, String buffKey) {
        public DreamDefinition { id = DreamBrain.id(id); textKey = DreamBrain.id(textKey); buffKey = DreamBrain.id(buffKey); }
    }
    public record DreamOption(String dreamId, String textKey, String buffKey, Quality quality, int strengthPercent) {
        public DreamOption {
            dreamId = id(dreamId); textKey = id(textKey); buffKey = id(buffKey); required(quality);
            require(strengthPercent > 0, "Invalid buff strength");
        }
    }
    /** An offer is frozen at sleep. selectedDream is null until a choice is committed. */
    public record SleepState(long day, String homeId, int comfort, List<DreamOption> options, String selectedDream) {
        public SleepState {
            require(day >= 0 && comfort >= 0, "Invalid sleep state"); homeId = id(homeId);
            options = list(options);
            require(options.size() == Settings.DREAM_CHOICES, "Wrong dream count");
            Set<String> ids = new HashSet<>();
            for (DreamOption o : options) require(ids.add(o.dreamId()), "Duplicate option");
            require(selectedDream == null || ids.contains(selectedDream), "Unknown selected dream");
        }
    }
    /** Active only in the day in which the completed sleep was reported (normally dawn). */
    public record Buff(String dreamId, String buffKey, Quality quality, int strengthPercent, long day) {}
    public record Snapshot(Settings settings, long seed, long worldTick, Map<String, DreamDefinition> definitions,
                           Set<String> homes, Map<String, ComfortSource> sources,
                           Map<UUID, String> playerHomes, Map<UUID, SleepState> sleeps) {
        public Snapshot {
            required(settings); require(worldTick >= 0, "Invalid world time");
            definitions = sorted(definitions); homes = set(homes); sources = sorted(sources);
            playerHomes = sorted(playerHomes); sleeps = sorted(sleeps);
        }
    }

    private final Settings settings;
    private final long seed;
    private final Map<String, DreamDefinition> definitions;
    private final List<DreamDefinition> pool;
    private final Set<String> homes = new TreeSet<>();
    private final TreeMap<String, ComfortSource> sources = new TreeMap<>();
    private final TreeMap<UUID, String> playerHomes = new TreeMap<>();
    private final TreeMap<UUID, SleepState> sleeps = new TreeMap<>();
    private long worldTick;

    public DreamBrain(long seed, Collection<DreamDefinition> dreams) { this(Settings.defaults(), seed, dreams); }
    public DreamBrain(Settings settings, long seed, Collection<DreamDefinition> dreams) {
        this.settings = required(settings); this.seed = seed;
        TreeMap<String, DreamDefinition> data = new TreeMap<>(); Set<String> buffs = new HashSet<>();
        for (DreamDefinition d : required(dreams)) {
            required(d);
            require(!data.containsKey(d.id()), "Duplicate dream id");
            require(buffs.add(d.buffKey()), "Duplicate buff key"); data.put(d.id(), d);
        }
        require(data.size() >= Settings.DREAM_CHOICES, "Not enough dream definitions");
        definitions = Collections.unmodifiableMap(data); pool = List.copyOf(data.values());
    }
    public Settings settings() { return settings; }
    public long worldTick() { return worldTick; }
    public long day() { return worldTick / settings.dayTicks(); }
    public Map<String, DreamDefinition> definitions() { return definitions; }

    public void addHome(String homeId) { require(homes.add(id(homeId)), "Duplicate home"); }
    private void checkHome(String homeId) { require(homes.contains(id(homeId)), "Unknown home"); }
    /** Several players may share a home; changing home never rerolls the day's dreams. */
    public void assignHome(UUID player, String homeId) { required(player); checkHome(homeId); playerHomes.put(player, homeId); }
    public void unassignHome(UUID player) { playerHomes.remove(required(player)); }
    public String homeOf(UUID player) { return playerHomes.get(required(player)); }
    public void removeHome(String homeId) {
        checkHome(homeId); require(!playerHomes.containsValue(homeId), "Home is assigned");
        for (ComfortSource s : sources.values()) require(!s.homeId().equals(homeId), "Home still has sources");
        // Historical offers retain their original home ID until the day ends.
        homes.remove(homeId);
    }
    /** Upsert by globally unique placement/building ID. Moving a source replaces its old contribution. */
    public void putSource(ComfortSource source) { required(source); checkHome(source.homeId()); sources.put(source.id(), source); }
    public void removeSource(String sourceId) { sources.remove(id(sourceId)); }
    public int comfort(String homeId) {
        checkHome(homeId); long total = 0;
        for (ComfortSource s : sources.values()) {
            if (!s.homeId().equals(homeId)) continue;
            int weight = s.kind() == SourceKind.ITEM ? settings.itemComfort() : settings.buildingComfort();
            total += (long) s.units() * weight;
            if (total >= settings.maxComfort()) return settings.maxComfort();
        }
        return (int) total;
    }
    public Quality quality(String homeId) { return settings.quality(comfort(homeId)); }

    /** Use a persistent, nondecreasing game clock (including sleep-to-dawn jumps).
     * Do not advance while the simulation is paused. A day change expires all offers and buffs. */
    public void advanceTo(long tick) {
        require(tick >= worldTick, "World time moved backwards");
        if (tick / settings.dayTicks() != day()) sleeps.clear();
        worldTick = tick;
    }
    /** Call only after actual successful sleep and after advancing the clock to wake-up time.
     * Repeat callbacks on the same day return the original state, even after a choice. */
    public SleepState completeSleep(UUID player) {
        required(player); SleepState old = sleeps.get(player); if (old != null) return old;
        String home = required(playerHomes.get(player)); int comfort = comfort(home);
        SleepState state = new SleepState(day(), home, comfort, options(player, day(), comfort), null);
        sleeps.put(player, state); return state;
    }
    public Optional<SleepState> sleepState(UUID player) { return Optional.ofNullable(sleeps.get(required(player))); }
    /** expectedDay prevents delayed UI packets from choosing an option in another day. */
    public Buff choose(UUID player, long expectedDay, String dreamId) {
        required(player); id(dreamId); require(expectedDay == day(), "Stale dream offer");
        SleepState s = required(sleeps.get(player));
        require(s.selectedDream() == null, "Dream already chosen today");
        DreamOption chosen = find(s, dreamId);
        sleeps.put(player, new SleepState(s.day(), s.homeId(), s.comfort(), s.options(), dreamId));
        return buff(chosen, s.day());
    }
    public Optional<Buff> activeBuff(UUID player) {
        SleepState s = sleeps.get(required(player));
        return s == null || s.selectedDream() == null ? Optional.empty() : Optional.of(buff(find(s, s.selectedDream()), s.day()));
    }
    private static DreamOption find(SleepState state, String dreamId) {
        for (DreamOption o : state.options()) if (o.dreamId().equals(dreamId)) return o;
        throw new IllegalArgumentException("Dream not offered");
    }
    private static Buff buff(DreamOption o, long day) {
        return new Buff(o.dreamId(), o.buffKey(), o.quality(), o.strengthPercent(), day);
    }
    private List<DreamOption> options(UUID player, long day, int comfort) {
        // Local RNG: no shared random state, independent of call order or save/restore.
        long playerSeed = mix(seed ^ player.getMostSignificantBits());
        playerSeed = mix(playerSeed ^ player.getLeastSignificantBits());
        SplittableRandom rng = new SplittableRandom(mix(playerSeed ^ day));
        ArrayList<DreamDefinition> candidates = new ArrayList<>(pool);
        List<DreamOption> out = new ArrayList<>(Settings.DREAM_CHOICES);
        Quality q = settings.quality(comfort);
        for (int i = 0; i < Settings.DREAM_CHOICES; i++) {
            int pick = i + rng.nextInt(candidates.size() - i);
            Collections.swap(candidates, i, pick); DreamDefinition d = candidates.get(i);
            out.add(new DreamOption(d.id(), d.textKey(), d.buffKey(), q, settings.strength(q)));
        }
        return List.copyOf(out);
    }
    // SplitMix64 finalizer; constants are algorithmic, not gameplay settings.
    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }
    public Snapshot snapshot() { return new Snapshot(settings, seed, worldTick, definitions, homes, sources, playerHomes, sleeps); }
    public static DreamBrain restore(Snapshot s) {
        required(s); DreamBrain b = new DreamBrain(s.settings(), s.seed(), s.definitions().values());
        require(b.definitions.equals(s.definitions()), "Dream map key mismatch");
        b.worldTick = s.worldTick();
        for (String h : s.homes()) b.addHome(h);
        for (var e : s.sources().entrySet()) {
            require(e.getKey().equals(e.getValue().id()), "Source map key mismatch"); b.putSource(e.getValue());
        }
        for (var e : s.playerHomes().entrySet()) b.assignHome(e.getKey(), e.getValue());
        for (var e : s.sleeps().entrySet()) {
            SleepState state = e.getValue();
            require(state.day() == b.day() && state.comfort() <= b.settings.maxComfort(), "Invalid saved sleep");
            require(state.options().equals(b.options(e.getKey(), state.day(), state.comfort())), "Invalid saved options");
            b.sleeps.put(e.getKey(), state);
        }
        return b;
    }
    private static String id(String value) { require(value != null && !value.isBlank(), "Invalid key"); return value; }
    private static void require(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }
    private static <T> T required(T value) { require(value != null, "Missing value"); return value; }
    private static <T> List<T> list(List<T> source) { required(source); for (T v : source) required(v); return List.copyOf(source); }
    private static <T> Set<T> set(Set<T> source) { required(source); for (T v : source) required(v); return Set.copyOf(source); }
    private static <K extends Comparable<? super K>, V> Map<K,V> sorted(Map<K,V> source) {
        required(source); TreeMap<K,V> result = new TreeMap<>();
        for (var e : source.entrySet()) result.put(required(e.getKey()), required(e.getValue()));
        return Collections.unmodifiableMap(result);
    }
}
