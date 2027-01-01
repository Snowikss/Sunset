package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.ArrayList;

/** Server-thread logic. Movement, actual hits and local scans belong to the game. */
public final class ArmyBrain {
    public record Settings(long fighterTrainingTicks, long workerTrainingTicks,
                           int maxSquadSize, int maxAreaCells) {
        public Settings {
            require(fighterTrainingTicks > 0 && workerTrainingTicks > 0,
                    "Invalid training duration");
            require(maxSquadSize > 0 && maxAreaCells > 0, "Invalid capture limits");
        }
        public static Settings defaults() { return new Settings(1200, 600, 20, 4096); }
    }

    public interface World {
        boolean reachable(Cell from, Cell to);
        /** Complete local observation of the specified cell, after a fighter arrives.
         * Absence from a scan is NOT proof that a previously seen enemy was defeated. */
        Collection<EnemySighting> scan(Cell cell);
    }

    public enum Role { WORKER, TRAINING_FIGHTER, FIGHTER, TRAINING_WORKER }
    public enum EnemyStatus { HOSTILE, DEFEATED, PACIFIED, RECRUITED }
    public enum CaptureStatus { ACTIVE, CLEARED, FAILED, CANCELLED }
    public enum Action { WORK, TRAIN, REST, IDLE, MOVE_TO_SCAN, SCAN, MOVE_TO_ENEMY, ATTACK, WAIT_ROUTE }

    public record EnemySighting(UUID id, Cell cell, double maxHealth, boolean boss) {
        public EnemySighting {
            required(id, "Missing enemy id"); required(cell, "Missing enemy cell");
            require(Double.isFinite(maxHealth) && maxHealth > 0, "Invalid maximum health");
        }
    }

    public record EnemyState(EnemySighting sighting, double health, EnemyStatus status) {
        public EnemyState {
            required(sighting, "Missing sighting"); required(status, "Missing enemy status");
            require(Double.isFinite(health) && health >= 0 && health <= sighting.maxHealth(),
                    "Invalid enemy health");
            switch (status) {
                case HOSTILE -> require(health > 0, "Hostile enemy must be alive");
                case DEFEATED -> require(health == 0, "Defeated enemy must have zero health");
                case PACIFIED, RECRUITED -> require(health == sighting.maxHealth(), "Invalid peaceful health");
            }
        }
    }

    public record ResidentState(Role role, Cell cell, long trainingTicksRemaining) {
        public ResidentState {
            required(role, "Missing role"); required(cell, "Missing resident cell");
            require(trainingTicksRemaining >= 0, "Invalid training time");
            require(isTraining(role) == (trainingTicksRemaining > 0), "Role/training mismatch");
        }
    }

    public record CaptureState(long id, CaptureStatus status, Set<Cell> area,
                               Set<Cell> scanned, Set<UUID> members, Set<UUID> foundEnemies) {
        public CaptureState {
            require(id > 0, "Invalid capture id"); required(status, "Missing capture status");
            area = sortedSet(area); scanned = sortedSet(scanned);
            members = sortedSet(members); foundEnemies = sortedSet(foundEnemies);
            require(!area.isEmpty() && area.containsAll(scanned), "Invalid sweep coverage");
            require((status == CaptureStatus.ACTIVE) == !members.isEmpty(), "Invalid squad state");
            require(status != CaptureStatus.CLEARED || area.equals(scanned), "Incomplete cleared area");
        }
    }

    /** captureId is zero for orders not associated with a capture. */
    public record Order(Action action, Cell target, UUID enemyId, long captureId) {}

    /** Newly recruited residents and the capture transition, if any, during this tick. */
    public record TickResult(List<UUID> trained, List<UUID> recruited, CaptureState finishedCapture) {
        public TickResult { trained = List.copyOf(trained); recruited = List.copyOf(recruited); }
    }

    /** Skills are included in the save so a combat death cannot be restored only halfway. */
    public record Snapshot(Settings settings, Cell hall, SkillBrain.Snapshot skills,
                           Map<UUID, ResidentState> residents, Map<UUID, EnemyState> enemies,
                           CaptureState capture, long lastCaptureId) {
        public Snapshot {
            required(settings, "Missing settings"); required(hall, "Missing hall");
            required(skills, "Missing skills"); residents = sortedMap(residents); enemies = sortedMap(enemies);
            require(lastCaptureId >= 0 && (capture == null ? lastCaptureId == 0 : capture.id() == lastCaptureId),
                    "Invalid capture counter");
            require(skills.residents().keySet().containsAll(residents.keySet()), "Unknown tracked resident");
            for (var e : residents.entrySet()) {
                ResidentState r = e.getValue();
                long max = r.role() == Role.TRAINING_FIGHTER ? settings.fighterTrainingTicks()
                        : settings.workerTrainingTicks();
                require(r.trainingTicksRemaining() <= max, "Invalid saved training time");
            }
            for (var e : enemies.entrySet()) {
                require(e.getKey().equals(e.getValue().sighting().id()), "Enemy id mismatch");
                if (skills.residents().containsKey(e.getKey()))
                    require(e.getValue().status() == EnemyStatus.RECRUITED, "Enemy/resident collision");
            }
            if (capture != null) {
                require(capture.area().size() <= settings.maxAreaCells()
                        && capture.members().size() <= settings.maxSquadSize(), "Capture exceeds settings");
                require(enemies.keySet().containsAll(capture.foundEnemies()), "Unknown discovered enemy");
                for (UUID id : capture.members()) {
                    ResidentState r = required(residents.get(id), "Unknown squad member");
                    require(r.role() == Role.FIGHTER && skills.residents().get(id).restTicksRemaining() == 0,
                            "Unavailable squad member");
                }
                if (capture.status() == CaptureStatus.CLEARED) {
                    for (UUID id : capture.foundEnemies())
                        require(enemies.get(id).status() != EnemyStatus.HOSTILE, "Cleared capture contains hostile");
                }
                if (capture.status() == CaptureStatus.ACTIVE) {
                    for (var e : enemies.entrySet())
                        if (e.getValue().status() == EnemyStatus.HOSTILE
                                && capture.area().contains(e.getValue().sighting().cell()))
                            require(capture.foundEnemies().contains(e.getKey()), "Untracked hostile in area");
                }
            }
        }
    }

    private final Settings settings;
    private final Cell hall;
    private final SkillBrain skills;
    private final TreeMap<UUID, ResidentState> residents = new TreeMap<>();
    private final TreeMap<UUID, EnemyState> enemies = new TreeMap<>();
    private CaptureState capture;
    private long lastCaptureId;

    public ArmyBrain(Cell hall) { this(Settings.defaults(), hall, new SkillBrain()); }
    public ArmyBrain(Cell hall, SkillBrain skills) { this(Settings.defaults(), hall, skills); }
    public ArmyBrain(Settings settings, Cell hall, SkillBrain skills) {
        this.settings = required(settings, "Missing settings");
        this.hall = required(hall, "Missing hall"); this.skills = required(skills, "Missing skills");
    }
    public Settings settings() { return settings; }
    public Cell hall() { return hall; }
    public SkillBrain skills() { return skills; }
    public CaptureState capture() { return capture; }
    public ResidentState residentState(UUID id) { return resident(id); }
    public EnemyState enemyState(UUID id) { return enemy(id); }
    public List<UUID> residentIds() { return List.copyOf(residents.keySet()); }
    public List<UUID> enemyIds() { return List.copyOf(enemies.keySet()); }

    /** Register an existing SkillBrain resident; no extra population slot is consumed. */
    public void registerResident(UUID id, Cell cell) {
        required(id, "Missing resident id"); required(cell, "Missing cell");
        require(skills.containsResident(id), "Resident is not in SkillBrain");
        require(!residents.containsKey(id), "Duplicate resident");
        require(!enemies.containsKey(id) || enemy(id).status() == EnemyStatus.RECRUITED, "Enemy id collision");
        residents.put(id, new ResidentState(Role.WORKER, cell, 0));
    }

    /** Add a new civilian to both systems, respecting SkillBrain's real population cap. */
    public boolean addResident(UUID id, Cell cell) {
        required(id, "Missing resident id"); required(cell, "Missing cell");
        require(!residents.containsKey(id) && !skills.containsResident(id) && !enemies.containsKey(id), "Duplicate id");
        if (!skills.addResident(id)) return false;
        residents.put(id, new ResidentState(Role.WORKER, cell, 0));
        return true;
    }

    /** Permanent removal, unlike dispersion in combat. */
    public void removeResident(UUID id) {
        resident(id); removeFromSquad(id); residents.remove(id); skills.removeResident(id);
    }

    public void setCell(UUID id, Cell cell) {
        ResidentState r = resident(id);
        residents.put(id, new ResidentState(r.role(), required(cell, "Missing cell"), r.trainingTicksRemaining()));
    }

    public boolean canWork(UUID id) { return resident(id).role() == Role.WORKER; }
    public boolean canFight(UUID id) { return resident(id).role() == Role.FIGHTER && skills.canFight(id); }

    /** Start retraining at the hall. Game must release civilian tasks before calling. */
    public boolean trainAsFighter(UUID id) {
        ResidentState r = resident(id);
        if (r.role() != Role.WORKER || !r.cell().equals(hall) || skills.isResting(id)) return false;
        residents.put(id, new ResidentState(Role.TRAINING_FIGHTER, hall, settings.fighterTrainingTicks()));
        return true;
    }

    public boolean trainAsWorker(UUID id) {
        ResidentState r = resident(id);
        if (r.role() != Role.FIGHTER || !r.cell().equals(hall) || inSquad(id)) return false;
        residents.put(id, new ResidentState(Role.TRAINING_WORKER, hall, settings.workerTrainingTicks()));
        return true;
    }

    /** Explicit area cells, not a bounding box. No diagonal or unreachable cell is silently skipped. */
    public long startCapture(Collection<Cell> area, Collection<UUID> squad) {
        require(!active(), "Capture already active");
        Set<Cell> cells = uniqueSet(area); Set<UUID> members = uniqueSet(squad);
        require(!cells.isEmpty() && cells.size() <= settings.maxAreaCells(), "Invalid area size");
        require(!members.isEmpty() && members.size() <= settings.maxSquadSize(), "Invalid squad size");
        for (UUID id : members) require(canFight(id), "Resident cannot fight");
        require(lastCaptureId < Long.MAX_VALUE, "Capture id exhausted");
        TreeSet<UUID> found = new TreeSet<>();
        for (var e : enemies.entrySet())
            if (e.getValue().status() == EnemyStatus.HOSTILE && cells.contains(e.getValue().sighting().cell()))
                found.add(e.getKey());
        capture = new CaptureState(++lastCaptureId, CaptureStatus.ACTIVE, cells, Set.of(), members, found);
        return lastCaptureId;
    }

    public boolean cancelCapture(long id) {
        if (!active() || capture.id() != id) return false;
        finish(CaptureStatus.CANCELLED); return true;
    }

    /** Withdraw one fighter; if none remain the order fails, not clears. */
    public boolean withdraw(long captureId, UUID fighter) {
        required(fighter, "Missing fighter");
        if (!active() || capture.id() != captureId || !inSquad(fighter)) return false;
        removeFromSquad(fighter); return true;
    }

    /** The game reports one actual combat dispersion. The same resident returns to the hall.
     * Returns false on duplicate events during rest; the population slot is never released. */
    public boolean reportFallen(UUID fighter) {
        ResidentState r = resident(fighter);
        if (r.role() != Role.FIGHTER || skills.isResting(fighter)) return false;
        skills.recordDeath(fighter, SkillBrain.Activity.COMBAT);
        removeFromSquad(fighter);
        residents.put(fighter, new ResidentState(Role.FIGHTER, hall, 0));
        return true;
    }

    /** New sighting or position update. Existing health/status cannot be reset by observation. */
    public void observeEnemy(EnemySighting sighting) {
        validateSighting(sighting);
        EnemyState old = enemies.get(sighting.id());
        if (old == null) {
            enemies.put(sighting.id(), new EnemyState(sighting, sighting.maxHealth(), EnemyStatus.HOSTILE));
        } else if (old.status() == EnemyStatus.HOSTILE) {
            enemies.put(sighting.id(), new EnemyState(sighting, old.health(), old.status()));
        } else return; // Stale scans cannot resurrect a defeated or recruited enemy.
        if (active() && capture.area().contains(sighting.cell()) && !capture.foundEnemies().contains(sighting.id())) {
            TreeSet<UUID> found = new TreeSet<>(capture.foundEnemies()); found.add(sighting.id());
            updateCapture(capture.scanned(), capture.members(), found);
        }
    }

    private void validateSighting(EnemySighting s) {
        required(s, "Missing sighting"); EnemyState old = enemies.get(s.id());
        if (old == null) require(!skills.containsResident(s.id()), "Enemy/resident id collision");
        else require(old.sighting().maxHealth() == s.maxHealth() && old.sighting().boss() == s.boss(),
                "Enemy identity changed");
    }

    /** Damage is a server-validated hit, not a command to simulate a weapon attack.
     * Players can fight alongside the squad or independently. */
    public boolean damageByPlayer(UUID player, UUID enemyId, double amount) {
        required(player, "Missing player"); positiveDamage(amount);
        return applyDamage(enemyId, amount);
    }

    /** The game validates range, line of sight and hit uniqueness. */
    public boolean damageByFighter(long captureId, UUID fighter, UUID enemyId, double amount) {
        required(fighter, "Missing fighter"); required(enemyId, "Missing enemy"); positiveDamage(amount);
        if (!active() || capture.id() != captureId || !inSquad(fighter) || !canFight(fighter)
                || !capture.foundEnemies().contains(enemyId)) return false;
        return applyDamage(enemyId, amount);
    }

    private boolean applyDamage(UUID id, double amount) {
        EnemyState e = enemy(id);
        if (e.status() != EnemyStatus.HOSTILE) return false;
        double hp = Math.max(0, e.health() - amount);
        enemies.put(id, new EnemyState(e.sighting(), hp, hp == 0 ? EnemyStatus.DEFEATED : EnemyStatus.HOSTILE));
        return true;
    }

    /** A repelled enemy remains hostile and heals fully, including a boss.
     * Repelling is not a kill, pacification or capture completion. */
    public boolean reportRepelled(UUID id) {
        EnemyState e = enemy(id);
        if (e.status() != EnemyStatus.HOSTILE) return false;
        enemies.put(id, new EnemyState(e.sighting(), e.sighting().maxHealth(), e.status()));
        return true;
    }

    /** Game has verified successful pacification (by combat or another valid mechanic).
     * If full, the peaceful enemy waits for a slot. Returns true only on new recruitment. */
    public boolean pacifyEnemy(UUID id) {
        EnemyState e = enemy(id);
        if (e.status() == EnemyStatus.RECRUITED) return false;
        if (e.status() != EnemyStatus.PACIFIED)
            enemies.put(id, new EnemyState(e.sighting(), e.sighting().maxHealth(), EnemyStatus.PACIFIED));
        return tryRecruit(id);
    }

    public boolean tryRecruit(UUID id) {
        EnemyState e = enemy(id);
        if (e.status() != EnemyStatus.PACIFIED || !skills.canAddResident()) return false;
        require(!skills.containsResident(id) && !residents.containsKey(id), "Recruit id collision");
        if (!skills.addResident(id)) return false;
        residents.put(id, new ResidentState(Role.WORKER, hall, 0));
        enemies.put(id, new EnemyState(e.sighting(), e.sighting().maxHealth(), EnemyStatus.RECRUITED));
        return true;
    }

    /** Compute an order without changing state. All fighters focus the same reachable target.
     * No teleportation: the game must report positions with setCell(). */
    public Order order(UUID id, World world) {
        ResidentState r = resident(id); required(world, "Missing world");
        if (isTraining(r.role())) return new Order(Action.TRAIN, hall, null, 0);
        if (r.role() == Role.WORKER) return new Order(Action.WORK, null, null, 0);
        if (skills.isResting(id)) return new Order(Action.REST, hall, null, 0);
        if (!inSquad(id)) return new Order(Action.IDLE, null, null, 0);
        Target target = selectTarget(world);
        if (target == null) return new Order(Action.IDLE, null, null, capture.id());
        if (!canReach(world, r.cell(), target.cell()))
            return new Order(Action.WAIT_ROUTE, target.cell(), target.enemy(), capture.id());
        boolean arrived = r.cell().equals(target.cell());
        Action action = target.enemy() == null ? (arrived ? Action.SCAN : Action.MOVE_TO_SCAN)
                : (arrived ? Action.ATTACK : Action.MOVE_TO_ENEMY);
        return new Order(action, target.cell(), target.enemy(), capture.id());
    }

    private record Target(Cell cell, UUID enemy) {}
    private Target selectTarget(World world) {
        Target blocked = null;
        for (UUID id : capture.foundEnemies()) {
            EnemyState e = enemy(id);
            if (e.status() != EnemyStatus.HOSTILE) continue;
            Target t = new Target(e.sighting().cell(), id);
            if (anyReach(world, t.cell())) return t;
            if (blocked == null) blocked = t;
        }
        for (Cell cell : capture.area()) {
            if (capture.scanned().contains(cell)) continue;
            Target t = new Target(cell, null);
            if (anyReach(world, cell)) return t;
            if (blocked == null) blocked = t;
        }
        return blocked;
    }
    private boolean anyReach(World world, Cell target) {
        for (UUID id : capture.members())
            if (canFight(id) && canReach(world, resident(id).cell(), target)) return true;
        return false;
    }
    private static boolean canReach(World world, Cell from, Cell to) {
        return from.equals(to) || world.reachable(from, to);
    }

    /** The sole shared SkillBrain clock: do NOT also call skills.tick for these same ticks.
     * Call only for elapsed simulation time (not offline wall-clock time). One cell scan at
     * most per positive update; elapsed ticks do not simulate unreported movement. */
    public TickResult tick(long elapsedGameTicks, World world) {
        require(elapsedGameTicks >= 0, "Negative elapsed ticks"); required(world, "Missing world");
        if (elapsedGameTicks == 0) return new TickResult(List.of(), List.of(), null);
        CaptureState before = capture;
        // Remove externally resting fighters before advancing the shared clock.
        if (active()) for (UUID id : capture.members()) if (!canFight(id)) removeFromSquad(id);
        skills.tick(elapsedGameTicks);
        List<UUID> trained = new ArrayList<>(), recruited = new ArrayList<>();
        for (var e : residents.entrySet()) {
            ResidentState r = e.getValue();
            if (!isTraining(r.role()) || !r.cell().equals(hall)) continue;
            long left = Math.max(0, r.trainingTicksRemaining() - elapsedGameTicks);
            Role role = left > 0 ? r.role() : r.role() == Role.TRAINING_FIGHTER ? Role.FIGHTER : Role.WORKER;
            e.setValue(new ResidentState(role, r.cell(), left));
            if (left == 0) trained.add(e.getKey());
        }
        for (UUID id : enemies.keySet()) {
            if (!skills.canAddResident()) break;
            if (tryRecruit(id)) recruited.add(id);
        }
        if (active()) {
            Target t = selectTarget(world);
            if (t != null && t.enemy() == null) {
                boolean arrived = false;
                for (UUID id : capture.members())
                    if (canFight(id) && resident(id).cell().equals(t.cell())) { arrived = true; break; }
                if (arrived) scan(world, t.cell());
            }
            if (capture.scanned().equals(capture.area()) && !hasHostile()) finish(CaptureStatus.CLEARED);
        }
        CaptureState finished = before != null && before.status() == CaptureStatus.ACTIVE && !active() ? capture : null;
        return new TickResult(trained, recruited, finished);
    }

    private void scan(World world, Cell cell) {
        Collection<EnemySighting> observations = required(world.scan(cell), "Missing scan result");
        TreeMap<UUID, EnemySighting> unique = new TreeMap<>();
        for (EnemySighting s : observations) {
            validateSighting(s); require(s.cell().equals(cell), "Scan sighting outside cell");
            require(unique.putIfAbsent(s.id(), s) == null, "Duplicate sighting");
        }
        for (EnemySighting s : unique.values()) observeEnemy(s);
        TreeSet<Cell> scanned = new TreeSet<>(capture.scanned()); scanned.add(cell);
        updateCapture(scanned, capture.members(), capture.foundEnemies());
    }
    private boolean hasHostile() {
        for (UUID id : capture.foundEnemies()) if (enemy(id).status() == EnemyStatus.HOSTILE) return true;
        return false;
    }
    private boolean active() { return capture != null && capture.status() == CaptureStatus.ACTIVE; }
    private boolean inSquad(UUID id) { return active() && capture.members().contains(id); }
    private void removeFromSquad(UUID id) {
        if (!inSquad(id)) return;
        TreeSet<UUID> members = new TreeSet<>(capture.members()); members.remove(id);
        if (members.isEmpty()) finish(CaptureStatus.FAILED);
        else updateCapture(capture.scanned(), members, capture.foundEnemies());
    }
    private void updateCapture(Set<Cell> scanned, Set<UUID> members, Set<UUID> found) {
        capture = new CaptureState(capture.id(), CaptureStatus.ACTIVE, capture.area(), scanned, members, found);
    }
    private void finish(CaptureStatus status) {
        capture = new CaptureState(capture.id(), status, capture.area(), capture.scanned(), Set.of(), capture.foundEnemies());
    }

    public Snapshot snapshot() {
        return new Snapshot(settings, hall, skills.snapshot(), residents, enemies, capture, lastCaptureId);
    }
    public static ArmyBrain restore(Snapshot snapshot) {
        Snapshot s = required(snapshot, "Missing snapshot");
        return restore(s, SkillBrain.restore(s.skills()));
    }
    /** Reuse a separately restored shared SkillBrain rather than creating a second village. */
    public static ArmyBrain restore(Snapshot snapshot, SkillBrain sharedSkills) {
        Snapshot s = required(snapshot, "Missing snapshot"); required(sharedSkills, "Missing skills");
        require(s.skills().equals(sharedSkills.snapshot()), "Shared skill snapshot mismatch");
        ArmyBrain brain = new ArmyBrain(s.settings(), s.hall(), sharedSkills);
        brain.residents.putAll(s.residents()); brain.enemies.putAll(s.enemies());
        brain.capture = s.capture(); brain.lastCaptureId = s.lastCaptureId(); return brain;
    }

    private ResidentState resident(UUID id) {
        required(id, "Missing resident id"); return required(residents.get(id), "Unknown army resident");
    }
    private EnemyState enemy(UUID id) {
        required(id, "Missing enemy id"); return required(enemies.get(id), "Unknown enemy");
    }
    private static boolean isTraining(Role r) { return r == Role.TRAINING_FIGHTER || r == Role.TRAINING_WORKER; }
    private static void positiveDamage(double amount) { require(Double.isFinite(amount) && amount > 0, "Invalid damage"); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalArgumentException(message); }
    private static <T> T required(T value, String message) { require(value != null, message); return value; }
    private static <T extends Comparable<? super T>> Set<T> sortedSet(Collection<T> source) {
        required(source, "Missing set"); TreeSet<T> copy = new TreeSet<>();
        for (T item : source) copy.add(required(item, "Null set item"));
        return Collections.unmodifiableSet(copy);
    }
    private static <T extends Comparable<? super T>> Set<T> uniqueSet(Collection<T> source) {
        Set<T> result = sortedSet(source); require(result.size() == source.size(), "Duplicate input"); return result;
    }
    private static <K extends Comparable<? super K>, V> Map<K, V> sortedMap(Map<K, V> source) {
        required(source, "Missing map"); TreeMap<K, V> copy = new TreeMap<>();
        for (var e : source.entrySet()) copy.put(required(e.getKey(), "Null key"), required(e.getValue(), "Null value"));
        return Collections.unmodifiableMap(copy);
    }
}
