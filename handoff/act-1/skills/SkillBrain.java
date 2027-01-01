package com.snowikss.fadedworld.act1;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class SkillBrain {
    public record Settings(
            int initialVillageLevel, int initialResidentLimit,
            int residentLimitPerVillageLevel, int maxResidentLimit,
            int firstLevelExperience, int levelExperienceIncrement,
            long restDurationTicks) {

        public Settings {
            require(initialVillageLevel > 0, "Invalid initial village level");
            require(initialResidentLimit > 0 && maxResidentLimit >= initialResidentLimit,
                    "Invalid resident limits");
            require(residentLimitPerVillageLevel > 0, "Invalid resident limit increment");
            require(firstLevelExperience > 0 && levelExperienceIncrement > 0,
                    "Invalid experience curve");
            require(restDurationTicks > 0, "Invalid rest duration");
        }

        public static Settings defaults() {
            return new Settings(1, 6, 2, 20, 100, 50, 24000);
        }
    }

    public enum Skill {
        WOODCUTTING, STONEWORK, SMITHING, SWORD, BOW, COMBAT_HEALTH;

        public boolean isCombat() {
            return this == SWORD || this == BOW || this == COMBAT_HEALTH;
        }
    }

    // The caller reports what the resident was doing at the moment of death,
    // not what killed the resident. OTHER has no associated skill.
    public enum Activity { WOODCUTTING, STONEWORK, SMITHING, COMBAT, OTHER }

    public record SkillProgress(long level, long totalExperience,
                                long experienceIntoLevel, long nextLevelCost) {
        public long experienceToNextLevel() { return nextLevelCost - experienceIntoLevel; }
    }

    public record ResidentState(Map<Skill, Long> experience, long restTicksRemaining) {
        public ResidentState {
            required(experience, "Missing experience map");
            require(restTicksRemaining >= 0, "Negative rest time");
            require(experience.size() == Skill.values().length, "Wrong skill count");
            EnumMap<Skill, Long> copy = new EnumMap<>(Skill.class);
            for (Skill skill : Skill.values()) {
                Long value = required(experience.get(skill), "Missing skill experience");
                require(value >= 0, "Negative saved experience");
                copy.put(skill, value);
            }
            experience = Collections.unmodifiableMap(copy);
        }
    }

    public record Snapshot(Settings settings, int villageLevel,
                           Map<UUID, ResidentState> residents) {
        public Snapshot {
            required(settings, "Missing settings");
            required(residents, "Missing residents");
            require(villageLevel >= settings.initialVillageLevel(), "Invalid village level");
            require(residents.size() <= capacity(settings, villageLevel), "Population exceeds limit");
            TreeMap<UUID, ResidentState> copy = new TreeMap<>();
            for (var entry : residents.entrySet()) {
                UUID id = required(entry.getKey(), "Missing resident id");
                ResidentState state = required(entry.getValue(), "Missing resident state");
                require(state.restTicksRemaining() <= settings.restDurationTicks(), "Invalid saved rest time");
                copy.put(id, state);
            }
            residents = Collections.unmodifiableMap(copy);
        }
    }

    private static final class Resident {
        private final EnumMap<Skill, Long> experience = new EnumMap<>(Skill.class);
        private long restTicksRemaining;

        private Resident() {
            for (Skill skill : Skill.values()) experience.put(skill, 0L);
        }

        private Resident(ResidentState state) {
            experience.putAll(state.experience());
            restTicksRemaining = state.restTicksRemaining();
        }

        private ResidentState snapshot() { return new ResidentState(experience, restTicksRemaining); }
    }

    private final Settings settings;
    private final TreeMap<UUID, Resident> residents = new TreeMap<>();
    private int villageLevel;

    public SkillBrain() { this(Settings.defaults()); }

    public SkillBrain(Settings settings) {
        this.settings = required(settings, "Missing settings");
        villageLevel = settings.initialVillageLevel();
    }

    public Settings settings() { return settings; }
    public int villageLevel() { return villageLevel; }
    public int residentCount() { return residents.size(); }
    public int residentLimit() { return capacity(settings, villageLevel); }
    public int availableResidentSlots() { return residentLimit() - residentCount(); }
    public boolean canAddResident() { return availableResidentSlots() > 0; }
    public List<UUID> residentIds() { return List.copyOf(residents.keySet()); }

    public int residentLimitAtLevel(int level) {
        require(level >= settings.initialVillageLevel(), "Invalid village level");
        return capacity(settings, level);
    }

    // Village upgrades are permanent; repeating the same level is harmless.
    public void setVillageLevel(int level) {
        require(level >= villageLevel, "Village level cannot decrease");
        villageLevel = level;
    }

    public boolean containsResident(UUID id) {
        return residents.containsKey(required(id, "Missing resident id"));
    }

    // A full village is a normal gameplay outcome, not an exception.
    public boolean addResident(UUID id) {
        required(id, "Missing resident id");
        require(!residents.containsKey(id), "Duplicate resident id");
        if (!canAddResident()) return false;
        residents.put(id, new Resident());
        return true;
    }

    // Permanent removal is distinct from death; it frees a population slot.
    public boolean removeResident(UUID id) {
        return residents.remove(required(id, "Missing resident id")) != null;
    }

    public ResidentState residentState(UUID id) { return resident(id).snapshot(); }
    public long restTicksRemaining(UUID id) { return resident(id).restTicksRemaining; }
    public boolean isResting(UUID id) { return restTicksRemaining(id) > 0; }
    public boolean canFight(UUID id) { return !isResting(id); }

    public long experience(UUID id, Skill skill) {
        return resident(id).experience.get(required(skill, "Missing skill"));
    }

    public long level(UUID id, Skill skill) { return levelForExperience(experience(id, skill)); }

    public SkillProgress progress(UUID id, Skill skill) {
        long xp = experience(id, skill);
        long level = levelForExperience(xp);
        return new SkillProgress(level, xp, xp - threshold(level), nextLevelCost(level));
    }

    // XP is awarded by the game for completed actions. No XP is generated by tick().
    // Rest blocks combat XP, but does not impose an additional ban on civilian work.
    public void addExperience(UUID id, Skill skill, long amount) {
        Resident r = resident(id);
        required(skill, "Missing skill");
        require(amount >= 0, "Negative experience award");
        if (amount == 0) return;
        if (skill.isCombat() && r.restTicksRemaining > 0)
            throw new IllegalStateException("Resting resident cannot gain combat experience");
        long old = r.experience.get(skill);
        require(amount <= Long.MAX_VALUE - old, "Experience overflow");
        r.experience.put(skill, old + amount);
    }

    // Death forgets all XP of the relevant skill(s), including partial progress.
    // The resident keeps their UUID, other skills and population slot.
    // A further death restarts the full rest period.
    public void recordDeath(UUID id, Activity activity) {
        Resident r = resident(id);
        required(activity, "Missing death activity");
        switch (activity) {
            case WOODCUTTING -> r.experience.put(Skill.WOODCUTTING, 0L);
            case STONEWORK -> r.experience.put(Skill.STONEWORK, 0L);
            case SMITHING -> r.experience.put(Skill.SMITHING, 0L);
            case COMBAT -> {
                for (Skill skill : Skill.values())
                    if (skill.isCombat()) r.experience.put(skill, 0L);
            }
            case OTHER -> { }
        }
        r.restTicksRemaining = settings.restDurationTicks();
    }

    // Advance by elapsed game ticks, not by wall-clock time or time of day.
    // Call once per shared world update, not once per connected player.
    public void tick(long elapsedGameTicks) {
        require(elapsedGameTicks >= 0, "Negative elapsed game ticks");
        if (elapsedGameTicks == 0) return;
        for (Resident r : residents.values()) {
            if (r.restTicksRemaining > 0)
                r.restTicksRemaining = Math.max(0L, r.restTicksRemaining - elapsedGameTicks);
        }
    }

    public Snapshot snapshot() {
        TreeMap<UUID, ResidentState> states = new TreeMap<>();
        for (var entry : residents.entrySet()) states.put(entry.getKey(), entry.getValue().snapshot());
        return new Snapshot(settings, villageLevel, states);
    }

    public static SkillBrain restore(Snapshot snapshot) {
        Snapshot s = required(snapshot, "Missing snapshot");
        SkillBrain brain = new SkillBrain(s.settings());
        brain.villageLevel = s.villageLevel();
        for (var entry : s.residents().entrySet())
            brain.residents.put(entry.getKey(), new Resident(entry.getValue()));
        return brain;
    }

    private Resident resident(UUID id) {
        required(id, "Missing resident id");
        return required(residents.get(id), "Unknown resident id");
    }

    private static int capacity(Settings settings, int level) {
        long upgrades = (long) level - settings.initialVillageLevel();
        long limit = settings.initialResidentLimit() + upgrades * settings.residentLimitPerVillageLevel();
        return (int) Math.min(settings.maxResidentLimit(), limit);
    }

    // Cost from level L to L+1 = base + increment * L.
    // Total cost to reach L = base * L + increment * L * (L-1) / 2.
    // Binary search is exact and logarithmic even for a very large XP award.
    private long levelForExperience(long xp) {
        long low = 0, high = xp / settings.firstLevelExperience();
        while (low < high) {
            long span = high - low;
            long mid = low + span / 2 + span % 2;
            if (thresholdFits(mid, xp)) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    // Compare before multiplying to avoid overflow, even with Long.MAX_VALUE XP.
    private boolean thresholdFits(long level, long xp) {
        if (level == 0) return true;
        int base = settings.firstLevelExperience();
        if (level > xp / base) return false;
        long remaining = (xp - level * base) / settings.levelExperienceIncrement();
        long a = level, b = level - 1;
        if (a % 2 == 0) a /= 2;
        else b /= 2;
        return b == 0 || a <= remaining / b;
    }

    // Called only for a level whose threshold is known to fit in stored XP.
    private long threshold(long level) {
        if (level == 0) return 0;
        long a = level, b = level - 1;
        if (a % 2 == 0) a /= 2;
        else b /= 2;
        return level * settings.firstLevelExperience() + a * b * settings.levelExperienceIncrement();
    }

    private long nextLevelCost(long level) {
        return settings.firstLevelExperience() + level * settings.levelExperienceIncrement();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private static <T> T required(T value, String message) {
        require(value != null, message);
        return value;
    }
}
