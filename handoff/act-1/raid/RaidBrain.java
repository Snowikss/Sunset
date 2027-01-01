package com.snowikss.fadedworld.act1;

import java.math.BigInteger;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/** Pure Java, server-thread state machine. World generation, positions, detection,
 * actual exit contact, memory-site contact and ability effects belong to the game.
 * Never call mutating methods directly with unverified client packets. */
public final class RaidBrain {
    public enum Ability {
        HIDE_IN_DARKNESS, SLIP_THROUGH_LIGHT, LIGHT_PROTECTION,
        SHADOW_VISION, SHADOW_POSSESSION;
        public boolean fromMemory() {
            return this == SHADOW_VISION || this == SHADOW_POSSESSION;
        }
    }
    public enum MemorySize { SMALL, MEDIUM, LARGE }
    public enum Participant { ACTIVE, ESCAPED, CAUGHT }
    public enum LootStatus { AVAILABLE, CARRIED, EXTRACTED, LOST, ABANDONED }

    /** unlockAt: shared raid level, or completed memory sites for memory abilities. */
    public record AbilityRule(int unlockAt, long cooldownTicks, long durationTicks) {
        public AbilityRule {
            require(unlockAt > 0 && cooldownTicks > 0 && durationTicks > 0
                    && durationTicks <= cooldownTicks, "Invalid ability rule");
        }
    }

    public record Settings(int maxPartySize, int soloCapacity, double minMovementMultiplier,
                           double baseDifficulty, double territoryDifficultyBonus,
                           double maxAlarm, double alarmThreshold, double alarmDecayPerTick,
                           int smallMemoryShards, int mediumMemoryShards, int largeMemoryShards,
                           int firstLevelExperience, int levelExperienceIncrement,
                           int experiencePerWeight, Map<Ability, AbilityRule> abilities) {
        public Settings {
            require(maxPartySize >= 2 && soloCapacity > 0, "Invalid carrying settings");
            require(Double.isFinite(minMovementMultiplier) && minMovementMultiplier > 0
                    && minMovementMultiplier <= 1, "Invalid movement multiplier");
            positive(baseDifficulty, maxAlarm, alarmThreshold);
            nonnegative(territoryDifficultyBonus, alarmDecayPerTick);
            require(territoryDifficultyBonus > 0 && Double.isFinite(baseDifficulty + territoryDifficultyBonus)
                    && alarmThreshold <= maxAlarm, "Invalid difficulty or alarm");
            require(smallMemoryShards > 0 && mediumMemoryShards > smallMemoryShards
                    && largeMemoryShards > mediumMemoryShards, "Invalid memory sizes");
            require(firstLevelExperience > 0 && levelExperienceIncrement > 0
                    && experiencePerWeight > 0, "Invalid experience settings");
            abilities = abilityMap(abilities);
            require(abilities.size() == Ability.values().length, "Missing ability rules");
            require(abilities.get(Ability.HIDE_IN_DARKNESS).unlockAt()
                    < abilities.get(Ability.SLIP_THROUGH_LIGHT).unlockAt()
                    && abilities.get(Ability.SLIP_THROUGH_LIGHT).unlockAt()
                    < abilities.get(Ability.LIGHT_PROTECTION).unlockAt()
                    && abilities.get(Ability.SHADOW_VISION).unlockAt()
                    < abilities.get(Ability.SHADOW_POSSESSION).unlockAt(), "Wrong ability order");
        }
        public static Settings defaults() {
            return new Settings(2, 10, 0.6, 1, 3, 100, 60, 0.1,
                    2, 5, 9, 100, 50, 10, Map.of(
                    Ability.HIDE_IN_DARKNESS, new AbilityRule(1, 200, 60),
                    Ability.SLIP_THROUGH_LIGHT, new AbilityRule(2, 300, 40),
                    Ability.LIGHT_PROTECTION, new AbilityRule(3, 400, 60),
                    Ability.SHADOW_VISION, new AbilityRule(1, 200, 100),
                    Ability.SHADOW_POSSESSION, new AbilityRule(2, 600, 200)));
        }
        public int shardsRequired(MemorySize size) {
            return switch (required(size, "Missing memory size")) {
                case SMALL -> smallMemoryShards;
                case MEDIUM -> mediumMemoryShards;
                case LARGE -> largeMemoryShards;
            };
        }
    }

    /** One indivisible bundle, with total weight (not weight per resource unit). */
    public record Loot(String resource, long quantity, long weight) {
        public Loot {
            validId(resource);
            require(quantity > 0 && weight > 0, "Invalid loot quantity or weight");
        }
    }
    public record LootState(Loot loot, LootStatus status, Set<UUID> carriers) {
        public LootState {
            required(loot, "Missing loot"); required(status, "Missing loot status");
            carriers = sortedSet(carriers);
            require(status == LootStatus.CARRIED ? !carriers.isEmpty() : carriers.isEmpty(),
                    "Invalid carrier state");
        }
    }
    public record Timer(long cooldownRemaining, long activeRemaining) {
        public Timer {
            require(cooldownRemaining >= 0 && activeRemaining >= 0
                    && activeRemaining <= cooldownRemaining, "Invalid timer");
        }
    }
    public record PlayerState(boolean online, Map<Ability, Timer> timers) {
        public PlayerState { timers = abilityMap(timers); }
    }
    /** Shared total, with personal attribution for the memory menu. */
    public record MemoryState(MemorySize size, Map<UUID, Integer> contributions) {
        public MemoryState {
            required(size, "Missing memory size");
            contributions = sortedMap(contributions);
            long total = 0;
            for (int count : contributions.values()) {
                require(count > 0, "Invalid shard contribution");
                total += count;
                require(total <= Integer.MAX_VALUE, "Shard count overflow");
            }
        }
        public int shards() {
            int total = 0;
            for (int count : contributions.values()) total += count;
            return total;
        }
    }
    public record Request(long id, Set<UUID> party, Set<UUID> confirmed, double capturedFraction) {
        public Request {
            require(id > 0, "Invalid request id");
            party = sortedSet(party); confirmed = sortedSet(confirmed);
            require(!party.isEmpty() && party.containsAll(confirmed), "Invalid confirmation");
            fraction(capturedFraction);
        }
    }
    public record RaidState(long id, long generationSeed, double capturedFraction,
                            double alarm, boolean lootInitialized,
                            Map<UUID, Participant> participants, Map<String, LootState> loot,
                            Set<String> discoveredSites) {
        public RaidState {
            require(id > 0, "Invalid raid id"); fraction(capturedFraction); nonnegative(alarm);
            participants = sortedMap(participants); loot = sortedMap(loot);
            discoveredSites = sortedSet(discoveredSites);
            require(!participants.isEmpty(), "Empty raid");
        }
        public boolean finished() { return !participants.containsValue(Participant.ACTIVE); }
    }
    /** Stable delivery identity: the game must credit it idempotently before acknowledging. */
    public record DeliveryKey(long raidId, String lootId) implements Comparable<DeliveryKey> {
        public DeliveryKey { require(raidId > 0, "Invalid delivery raid"); validId(lootId); }
        @Override public int compareTo(DeliveryKey other) {
            int c = Long.compare(raidId, other.raidId);
            return c != 0 ? c : lootId.compareTo(other.lootId);
        }
    }
    public record Snapshot(Settings settings, long seed, long lastRequestId, long experience,
                           Map<UUID, PlayerState> players, Map<String, MemoryState> memories,
                           Request request, RaidState raid, Map<DeliveryKey, Loot> pendingDeliveries) {
        public Snapshot {
            required(settings, "Missing settings");
            require(lastRequestId >= 0 && experience >= 0, "Invalid saved counters");
            players = sortedMap(players); memories = sortedMap(memories);
            pendingDeliveries = sortedMap(pendingDeliveries);
        }
    }

    private static final class Raid {
        final long id, generationSeed;
        final double capturedFraction;
        double alarm;
        boolean lootInitialized;
        final TreeMap<UUID, Participant> participants = new TreeMap<>();
        final TreeMap<String, LootState> loot = new TreeMap<>();
        final TreeSet<String> discoveredSites = new TreeSet<>();
        Raid(Request request, long seed) {
            id = request.id(); generationSeed = generationSeed(seed, id);
            capturedFraction = request.capturedFraction();
            for (UUID id : request.party()) participants.put(id, Participant.ACTIVE);
        }
        Raid(RaidState s) {
            id = s.id(); generationSeed = s.generationSeed(); capturedFraction = s.capturedFraction();
            alarm = s.alarm(); lootInitialized = s.lootInitialized();
            participants.putAll(s.participants()); loot.putAll(s.loot());
            discoveredSites.addAll(s.discoveredSites());
        }
        boolean finished() { return !participants.containsValue(Participant.ACTIVE); }
        RaidState snapshot() {
            return new RaidState(id, generationSeed, capturedFraction, alarm, lootInitialized,
                    participants, loot, discoveredSites);
        }
    }

    private final Settings settings;
    private final long seed;
    private long lastRequestId, experience;
    private final TreeMap<UUID, PlayerState> players = new TreeMap<>();
    private final TreeMap<String, MemoryState> memories = new TreeMap<>();
    private final TreeMap<DeliveryKey, Loot> pendingDeliveries = new TreeMap<>();
    private Request request;
    private Raid raid;

    public RaidBrain(long seed) { this(Settings.defaults(), seed); }
    public RaidBrain(Settings settings, long seed) {
        this.settings = required(settings, "Missing settings"); this.seed = seed;
    }
    public Settings settings() { return settings; }
    public Request request() { return request; }
    /** Latest raid, including its final results until the next raid starts; null initially. */
    public RaidState raid() { return raid == null ? null : raid.snapshot(); }
    public boolean raidActive() { return raid != null && !raid.finished(); }
    public long experience() { return experience; }
    public Map<String, MemoryState> memories() { return sortedMap(memories); }
    public Map<DeliveryKey, Loot> pendingDeliveries() { return sortedMap(pendingDeliveries); }
    public PlayerState playerState(UUID id) { return player(id); }

    public void addPlayer(UUID id) {
        required(id, "Missing player");
        require(!players.containsKey(id), "Duplicate player");
        players.put(id, new PlayerState(false, Map.of()));
    }
    /** Disconnecting suspends that player's timers and preserves cargo. A pending
     * invitation involving that player is cancelled; an active raid is not. */
    public void setOnline(UUID id, boolean online) {
        PlayerState p = player(id);
        if (p.online() == online) return;
        players.put(id, new PlayerState(online, p.timers()));
        if (!online && request != null && request.party().contains(id)) request = null;
    }
    public boolean worldRunning() {
        for (PlayerState p : players.values()) if (p.online()) return true;
        return false;
    }
    public boolean villageRunning() {
        for (var e : players.entrySet())
            if (e.getValue().online() && !inRaid(e.getKey())) return true;
        return false;
    }
    public boolean inRaid(UUID id) {
        player(id);
        return raid != null && raid.participants.get(id) == Participant.ACTIVE;
    }

    /** The game supplies TerritoryBrain.capturedFraction() at invitation time.
     * The difficulty and generation seed remain fixed for this raid. */
    public long requestRaid(UUID requester, Set<UUID> party, double capturedFraction) {
        player(requester); fraction(capturedFraction);
        Set<UUID> copy = sortedSet(party);
        require(request == null && !raidActive(), "Another raid or request is active");
        require(copy.contains(requester) && copy.size() <= settings.maxPartySize(), "Invalid party");
        for (UUID id : copy) require(player(id).online(), "Party member offline");
        long id = add(lastRequestId, 1);
        Request next = new Request(id, copy, Set.of(), capturedFraction);
        lastRequestId = id; request = next;
        return id;
    }
    /** Returns true only when the last confirmation starts the raid. */
    public boolean confirmRaid(long requestId, UUID id) {
        Request r = requireRequest(requestId, id);
        require(player(id).online(), "Player offline");
        TreeSet<UUID> confirmed = new TreeSet<>(r.confirmed()); confirmed.add(id);
        if (!confirmed.equals(r.party())) {
            request = new Request(r.id(), r.party(), confirmed, r.capturedFraction());
            return false;
        }
        raid = new Raid(r, seed); request = null;
        return true;
    }
    public void cancelRequest(long requestId, UUID id) {
        requireRequest(requestId, id); request = null;
    }
    private Request requireRequest(long requestId, UUID id) {
        player(id);
        require(request != null && request.id() == requestId && request.party().contains(id), "Stale or foreign request");
        return request;
    }
    public double difficultyAt(double capturedFraction) {
        fraction(capturedFraction);
        return settings.baseDifficulty() + settings.territoryDifficultyBonus() * capturedFraction;
    }
    public double difficulty(long raidId) { return difficultyAt(requireRaid(raidId).capturedFraction); }

    /** Called once after the game generates a fresh layout from generationSeed.
     * Replaying initialization or reusing an id in the same manifest is not allowed. */
    public void initializeLoot(long raidId, Map<String, Loot> manifest) {
        Raid r = activeRaid(raidId);
        require(!r.lootInitialized, "Loot already initialized");
        Map<String, Loot> copy = sortedMap(manifest);
        TreeMap<String, LootState> prepared = new TreeMap<>();
        for (var e : copy.entrySet()) {
            validId(e.getKey()); validateLoot(e.getValue());
            prepared.put(e.getKey(), new LootState(e.getValue(), LootStatus.AVAILABLE, Set.of()));
        }
        r.loot.putAll(prepared); r.lootInitialized = true;
    }
    public boolean isHeavy(Loot loot) {
        return required(loot, "Missing loot").weight() > settings.soloCapacity();
    }
    public long load(UUID id) {
        player(id);
        if (raid == null) return 0;
        long load = 0;
        for (LootState s : raid.loot.values()) load = add(load, share(s.loot(), s.carriers(), id));
        return load;
    }
    public double movementMultiplier(UUID id) {
        return 1 - (1 - settings.minMovementMultiplier()) * ((double) load(id) / settings.soloCapacity());
    }
    /** Light bundles need one player, heavy bundles exactly two. For odd weight,
     * the first UUID in natural order carries the extra unit. No mutation on failure. */
    public boolean pickUp(long raidId, String lootId, Set<UUID> carriers) {
        Raid r = activeRaid(raidId);
        LootState s = loot(r, lootId);
        Set<UUID> ids = sortedSet(carriers);
        for (UUID id : ids) requireActiveOnline(r, id);
        if (s.status() != LootStatus.AVAILABLE || ids.size() != (isHeavy(s.loot()) ? 2 : 1)) return false;
        for (UUID id : ids) if (load(id) + share(s.loot(), ids, id) > settings.soloCapacity()) return false;
        r.loot.put(lootId, new LootState(s.loot(), LootStatus.CARRIED, ids));
        return true;
    }
    /** Dropping one end of a heavy bundle puts the entire bundle back in the world. */
    public boolean drop(long raidId, String lootId, UUID id) {
        Raid r = activeRaid(raidId); requireActiveOnline(r, id);
        LootState s = loot(r, lootId);
        if (!s.carriers().contains(id)) return false;
        r.loot.put(lootId, terminal(s, LootStatus.AVAILABLE));
        return true;
    }
    /** The game must verify that every listed player is at the exit in the same
     * transaction. A heavy bundle cannot be extracted by only one of its carriers.
     * Experience and the persistent delivery outbox are committed exactly once. */
    public boolean exit(long raidId, Set<UUID> exiting) {
        Raid r = requireRaid(raidId);
        Set<UUID> ids = sortedSet(exiting);
        require(!ids.isEmpty(), "Empty exit group");
        for (UUID id : ids) {
            player(id);
            if (r.participants.get(id) != Participant.ACTIVE || !player(id).online()) return false;
        }
        TreeMap<String, LootState> extracted = new TreeMap<>();
        long nextExperience = experience;
        for (var e : r.loot.entrySet()) {
            LootState s = e.getValue();
            if (Collections.disjoint(s.carriers(), ids)) continue;
            if (!ids.containsAll(s.carriers())) return false;
            DeliveryKey key = new DeliveryKey(raidId, e.getKey());
            require(!pendingDeliveries.containsKey(key), "Duplicate delivery");
            nextExperience = add(nextExperience, multiply(s.loot().weight(), settings.experiencePerWeight()));
            extracted.put(e.getKey(), terminal(s, LootStatus.EXTRACTED));
        }
        for (var e : extracted.entrySet()) {
            r.loot.put(e.getKey(), e.getValue());
            pendingDeliveries.put(new DeliveryKey(raidId, e.getKey()), e.getValue().loot());
        }
        experience = nextExperience;
        for (UUID id : ids) { r.participants.put(id, Participant.ESCAPED); stopRaidEffects(id); }
        finishIfDone(r);
        return true;
    }
    /** Server-confirmed capture (or explicit abandonment of a disconnected player).
     * Shared cargo involving that player is lost, but the partner's solo cargo survives. */
    public boolean caught(long raidId, UUID id) {
        Raid r = requireRaid(raidId); player(id);
        if (r.participants.get(id) != Participant.ACTIVE) return false;
        for (var e : r.loot.entrySet())
            if (e.getValue().carriers().contains(id)) e.setValue(terminal(e.getValue(), LootStatus.LOST));
        r.participants.put(id, Participant.CAUGHT); stopRaidEffects(id);
        finishIfDone(r);
        return true;
    }
    /** Acknowledgement is idempotent. The consumer must persist its own deduplication
     * key together with the stock credit before calling this method. */
    public boolean acknowledgeDelivery(DeliveryKey key) {
        return pendingDeliveries.remove(required(key, "Missing delivery key")) != null;
    }
    private void finishIfDone(Raid r) {
        if (!r.finished()) return;
        for (var e : r.loot.entrySet())
            if (e.getValue().status() == LootStatus.AVAILABLE)
                e.setValue(terminal(e.getValue(), LootStatus.ABANDONED));
    }

    /** The game reports detection increments; this class scales them by difficulty.
     * Alarm does not teleport, capture, or automatically end the raid. */
    public void addAlarm(long raidId, UUID id, double amount) {
        Raid r = activeRaid(raidId); requireActiveOnline(r, id); nonnegative(amount);
        r.alarm = Math.min(settings.maxAlarm(), r.alarm + amount * difficultyAt(r.capturedFraction));
    }
    public double alarm(long raidId) { return requireRaid(raidId).alarm; }
    public boolean alarmActive(long raidId) {
        Raid r = requireRaid(raidId);
        return !r.finished() && r.alarm >= settings.alarmThreshold();
    }

    public void addMemorySite(String siteId, MemorySize size) {
        validId(siteId); required(size, "Missing memory size");
        require(!memories.containsKey(siteId), "Duplicate memory site");
        memories.put(siteId, new MemoryState(size, Map.of()));
    }
    public MemoryState memory(String siteId) {
        validId(siteId); return required(memories.get(siteId), "Unknown memory site");
    }
    public boolean memoryComplete(String siteId) {
        MemoryState m = memory(siteId); return m.shards() == settings.shardsRequired(m.size());
    }
    public int completedMemories() {
        int count = 0;
        for (MemoryState m : memories.values()) if (m.shards() == settings.shardsRequired(m.size())) count++;
        return count;
    }
    /** At most one shared shard per site per raid, regardless of who visits first.
     * Credited immediately, not cargo; capture cannot erase it. */
    public boolean collectMemory(long raidId, UUID id, String siteId) {
        Raid r = activeRaid(raidId); requireActiveOnline(r, id);
        MemoryState m = memory(siteId);
        if (r.discoveredSites.contains(siteId) || memoryComplete(siteId)) return false;
        TreeMap<UUID, Integer> next = new TreeMap<>(m.contributions());
        next.merge(id, 1, Integer::sum);
        memories.put(siteId, new MemoryState(m.size(), next)); r.discoveredSites.add(siteId);
        return true;
    }

    /** Level starts at zero; cost of L -> L+1 = base + increment * L.
     * Exact integer arithmetic, logarithmic even for very large XP. */
    public long level() {
        long lo = 0, hi = experience / settings.firstLevelExperience();
        BigInteger xp = BigInteger.valueOf(experience);
        while (lo < hi) {
            long diff = hi - lo, mid = lo + diff / 2 + diff % 2;
            if (threshold(mid).compareTo(xp) <= 0) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }
    public long experienceIntoLevel() { return experience - threshold(level()).longValueExact(); }
    public BigInteger nextLevelCost() {
        return BigInteger.valueOf(settings.firstLevelExperience()).add(
                BigInteger.valueOf(settings.levelExperienceIncrement()).multiply(BigInteger.valueOf(level())));
    }
    private BigInteger threshold(long level) {
        BigInteger l = BigInteger.valueOf(level);
        return l.multiply(BigInteger.valueOf(settings.firstLevelExperience())).add(
                l.multiply(l.subtract(BigInteger.ONE)).shiftRight(1)
                        .multiply(BigInteger.valueOf(settings.levelExperienceIncrement())));
    }
    public boolean unlocked(Ability ability) {
        AbilityRule rule = settings.abilities().get(required(ability, "Missing ability"));
        return (ability.fromMemory() ? completedMemories() : level()) >= rule.unlockAt();
    }
    public Timer timer(UUID id, Ability ability) {
        required(ability, "Missing ability");
        return player(id).timers().getOrDefault(ability, new Timer(0, 0));
    }
    public boolean canUse(UUID id, Ability ability) {
        PlayerState p = player(id); required(ability, "Missing ability");
        return p.online() && (ability.fromMemory() || inRaid(id)) && unlocked(ability)
                && timer(id, ability).cooldownRemaining() == 0;
    }
    /** Called only after the game validates ability-specific prerequisites/target.
     * The actual effect is implemented in the game layer. */
    public boolean useAbility(UUID id, Ability ability) {
        if (!canUse(id, ability)) return false;
        PlayerState p = player(id);
        EnumMap<Ability, Timer> timers = new EnumMap<>(Ability.class); timers.putAll(p.timers());
        AbilityRule rule = settings.abilities().get(ability);
        timers.put(ability, new Timer(rule.cooldownTicks(), rule.durationTicks()));
        players.put(id, new PlayerState(p.online(), timers));
        return true;
    }
    private void stopRaidEffects(UUID id) {
        PlayerState p = player(id);
        EnumMap<Ability, Timer> timers = new EnumMap<>(Ability.class); timers.putAll(p.timers());
        for (var e : timers.entrySet()) if (!e.getKey().fromMemory())
            e.setValue(new Timer(e.getValue().cooldownRemaining(), 0));
        players.put(id, new PlayerState(p.online(), timers));
    }
    /** Game ticks, not wall-clock time. Online players' ability timers run at home
     * or in a raid; alarm decays only while somebody in that raid is online. */
    public void tick(long ticks) {
        require(ticks >= 0, "Negative ticks");
        if (ticks == 0 || !worldRunning()) return;
        for (var e : players.entrySet()) {
            PlayerState p = e.getValue();
            if (!p.online() || p.timers().isEmpty()) continue;
            EnumMap<Ability, Timer> timers = new EnumMap<>(Ability.class);
            for (var t : p.timers().entrySet()) {
                long cooldown = subtractFloor(t.getValue().cooldownRemaining(), ticks);
                long active = subtractFloor(t.getValue().activeRemaining(), ticks);
                if (cooldown > 0) timers.put(t.getKey(), new Timer(cooldown, active));
            }
            e.setValue(new PlayerState(true, timers));
        }
        if (raidActive()) for (var e : raid.participants.entrySet()) {
            if (e.getValue() == Participant.ACTIVE && player(e.getKey()).online()) {
                raid.alarm = Math.max(0, raid.alarm - settings.alarmDecayPerTick() * ticks);
                break;
            }
        }
    }

    public Snapshot snapshot() {
        return new Snapshot(settings, seed, lastRequestId, experience, players, memories, request,
                raid(), pendingDeliveries);
    }
    public static RaidBrain restore(Snapshot snapshot) {
        Snapshot s = required(snapshot, "Missing snapshot");
        RaidBrain b = new RaidBrain(s.settings(), s.seed());
        b.lastRequestId = s.lastRequestId(); b.experience = s.experience();
        b.players.putAll(s.players()); b.memories.putAll(s.memories());
        b.request = s.request(); b.raid = s.raid() == null ? null : new Raid(s.raid());
        b.pendingDeliveries.putAll(s.pendingDeliveries());
        b.validateRestored();
        return b;
    }
    private void validateRestored() {
        for (var e : memories.entrySet()) {
            validId(e.getKey()); MemoryState m = e.getValue();
            require(m.shards() <= settings.shardsRequired(m.size())
                    && players.keySet().containsAll(m.contributions().keySet()), "Invalid saved memory");
        }
        if (request != null) {
            require(!raidActive() && request.id() == lastRequestId
                    && (raid == null || raid.id < request.id())
                    && request.party().size() <= settings.maxPartySize()
                    && !request.party().equals(request.confirmed()), "Invalid saved request");
            for (UUID id : request.party()) require(player(id).online(), "Offline invited player");
        }
        if (raid != null) {
            require(raid.id <= lastRequestId && raid.generationSeed == generationSeed(seed, raid.id)
                    && raid.alarm <= settings.maxAlarm()
                    && raid.participants.size() <= settings.maxPartySize()
                    && players.keySet().containsAll(raid.participants.keySet())
                    && (raid.lootInitialized || raid.loot.isEmpty()), "Invalid saved raid");
            for (String site : raid.discoveredSites) require(memory(site).shards() > 0, "Invalid saved discovery");
            long extractedXp = 0;
            for (var e : raid.loot.entrySet()) {
                validId(e.getKey()); LootState l = e.getValue(); validateLoot(l.loot());
                if (l.status() == LootStatus.CARRIED) {
                    require(l.carriers().size() == (isHeavy(l.loot()) ? 2 : 1), "Wrong carrier count");
                    for (UUID id : l.carriers()) require(raid.participants.get(id) == Participant.ACTIVE, "Inactive carrier");
                }
                require(raid.finished() ? l.status() != LootStatus.AVAILABLE && l.status() != LootStatus.CARRIED
                        : l.status() != LootStatus.ABANDONED, "Invalid saved loot status");
                if (l.status() == LootStatus.EXTRACTED)
                    extractedXp = add(extractedXp, multiply(l.loot().weight(), settings.experiencePerWeight()));
            }
            require(extractedXp <= experience, "Missing extracted experience");
            for (UUID id : raid.participants.keySet()) require(load(id) <= settings.soloCapacity(), "Saved overload");
        }
        for (var e : players.entrySet()) for (var t : e.getValue().timers().entrySet()) {
            AbilityRule rule = settings.abilities().get(t.getKey()); Timer timer = t.getValue();
            require(timer.cooldownRemaining() > 0 && timer.cooldownRemaining() <= rule.cooldownTicks()
                    && timer.activeRemaining() <= rule.durationTicks() && unlocked(t.getKey())
                    && (t.getKey().fromMemory() || timer.activeRemaining() == 0 || inRaid(e.getKey())), "Invalid saved ability timer");
        }
        long pendingXp = 0;
        for (var e : pendingDeliveries.entrySet()) {
            DeliveryKey k = e.getKey(); validateLoot(e.getValue());
            require(raid != null && k.raidId() <= raid.id, "Future delivery");
            if (k.raidId() == raid.id) {
                LootState l = loot(raid, k.lootId());
                require(l.status() == LootStatus.EXTRACTED && l.loot().equals(e.getValue()), "Invalid saved delivery");
            }
            pendingXp = add(pendingXp, multiply(e.getValue().weight(), settings.experiencePerWeight()));
        }
        require(pendingXp <= experience, "Missing delivery experience");
    }

    private PlayerState player(UUID id) {
        required(id, "Missing player"); return required(players.get(id), "Unknown player");
    }
    private Raid requireRaid(long id) {
        require(raid != null && raid.id == id, "Stale or unknown raid"); return raid;
    }
    private Raid activeRaid(long id) {
        Raid r = requireRaid(id); require(!r.finished(), "Raid finished"); return r;
    }
    private void requireActiveOnline(Raid r, UUID id) {
        require(player(id).online() && r.participants.get(id) == Participant.ACTIVE, "Player not active online");
    }
    private static LootState loot(Raid r, String id) {
        validId(id); return required(r.loot.get(id), "Unknown loot");
    }
    private void validateLoot(Loot loot) {
        required(loot, "Missing loot");
        require(loot.weight() <= 2L * settings.soloCapacity(), "Loot exceeds two-player capacity");
    }
    private static LootState terminal(LootState s, LootStatus status) {
        return new LootState(s.loot(), status, Set.of());
    }
    private static long share(Loot loot, Set<UUID> carriers, UUID id) {
        if (!carriers.contains(id)) return 0;
        if (carriers.size() == 1) return loot.weight();
        UUID first = Collections.min(carriers);
        return loot.weight() / 2 + (first.equals(id) ? loot.weight() % 2 : 0);
    }
    // Bijective 64-bit mixing: distinct request ids have distinct generation seeds.
    // The constants are algorithm constants, not balance settings. No random state.
    private static long generationSeed(long seed, long id) {
        long z = seed ^ id;
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }
    private static long subtractFloor(long value, long ticks) { return ticks >= value ? 0 : value - ticks; }
    private static long add(long a, long b) {
        require(a >= 0 && b >= 0 && a <= Long.MAX_VALUE - b, "Counter overflow"); return a + b;
    }
    private static long multiply(long a, long b) {
        require(a >= 0 && b > 0 && a <= Long.MAX_VALUE / b, "Counter overflow"); return a * b;
    }
    private static void fraction(double value) {
        require(Double.isFinite(value) && value >= 0 && value <= 1, "Invalid captured fraction");
    }
    private static void positive(double... values) {
        for (double v : values) require(Double.isFinite(v) && v > 0, "Expected positive finite number");
    }
    private static void nonnegative(double... values) {
        for (double v : values) require(Double.isFinite(v) && v >= 0, "Expected nonnegative finite number");
    }
    private static void validId(String id) { require(id != null && !id.isBlank(), "Invalid id"); }
    private static void require(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }
    private static <T> T required(T value, String message) { require(value != null, message); return value; }
    private static <T extends Comparable<? super T>> Set<T> sortedSet(Set<T> source) {
        required(source, "Missing set"); TreeSet<T> copy = new TreeSet<>();
        for (T t : source) copy.add(required(t, "Null set value")); return Collections.unmodifiableSet(copy);
    }
    private static <K extends Comparable<? super K>, V> Map<K, V> sortedMap(Map<K, V> source) {
        required(source, "Missing map"); TreeMap<K, V> copy = new TreeMap<>();
        for (var e : source.entrySet()) copy.put(required(e.getKey(), "Null key"), required(e.getValue(), "Null value"));
        return Collections.unmodifiableMap(copy);
    }
    private static <V> Map<Ability, V> abilityMap(Map<Ability, V> source) {
        required(source, "Missing ability map"); EnumMap<Ability, V> copy = new EnumMap<>(Ability.class);
        for (var e : source.entrySet()) copy.put(required(e.getKey(), "Null ability"), required(e.getValue(), "Null ability value"));
        return Collections.unmodifiableMap(copy);
    }
}
