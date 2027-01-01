package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/** Server-thread simulation. The game owns movement, combat and the terrain. */
public final class WorkBrain {
    public record Settings(int carrierBatch, int scoutBatch, double takeSeconds,
                           double putSeconds, double searchSeconds, double buildSeconds,
                           double restSeconds, double routeRetrySeconds,
                           int preemptPriorityDelta, double maxStepSeconds,
                           double maxTickSeconds) {
        public Settings {
            require(carrierBatch > 0 && scoutBatch > 0 && preemptPriorityDelta > 0,
                    "Invalid integer settings");
            positive(takeSeconds, putSeconds, searchSeconds, buildSeconds, restSeconds,
                    routeRetrySeconds, maxStepSeconds, maxTickSeconds);
            require(maxStepSeconds <= maxTickSeconds && maxTickSeconds - maxStepSeconds < maxTickSeconds,
                    "Invalid time step settings");
            // Bound the number of substeps even with custom settings.
            require(maxTickSeconds / maxStepSeconds <= Integer.MAX_VALUE, "Too many substeps");
        }
        public static Settings defaults() {
            return new Settings(8, 4, 1, 1, 6, 10, 5, 3, 3, 0.25, 3600);
        }
    }

    public interface World {
        boolean safe(Cell cell); // own land, not a guarantee against attacks
        boolean reachable(Cell from, Cell to);
    }

    public enum Profession { CARRIER, SCOUT, WEEPER }
    public enum Resource { WOOD, STONE, ORE }
    public enum Action { IDLE, WAIT, TAKE, DELIVER, BUILD, SEARCH, WEEP, RETURN, RETREAT, REST, DISABLED }
    public enum Reason {
        NO_TASK, NO_RESOURCES, RESERVED, UNSAFE, UNREACHABLE,
        MOVING, WORKING, DANGER, RESTING, DISABLED
    }

    /** Public order. WAIT may retain a destination (e.g. a cut-off route home). */
    public record Order(Action action, Cell target, String jobId, Resource resource,
                        long amount, double progressSeconds, Reason reason) {}

    /** The actual state, not just the displayed order. TAKE reserves stock and demand. */
    public record WorkerState(Profession profession, Cell cell, boolean enabled,
                              Action phase, Reason reason, String jobId, Cell weepCell,
                              Resource resource, long amount, double progressSeconds,
                              double restRemaining) {
        public WorkerState {
            required(profession, "Missing profession");
            required(cell, "Missing worker cell");
            required(phase, "Missing phase");
            required(reason, "Missing reason");
            require(amount >= 0, "Negative amount");
            require((resource == null) == (amount == 0), "Invalid resource/amount pair");
            nonnegative(progressSeconds, restRemaining);
        }
        public boolean hasCargo() { return amount > 0 && phase != Action.TAKE; }
    }

    public record BuildState(Cell cell, int priority, Map<Resource, Long> requiredResources,
                             Map<Resource, Long> delivered, double workSeconds,
                             double progressSeconds, boolean completed) {
        public BuildState {
            required(cell, "Missing construction cell");
            requiredResources = resourceMap(requiredResources);
            delivered = resourceMap(delivered);
            positive(workSeconds);
            nonnegative(progressSeconds);
            require(progressSeconds <= workSeconds, "Invalid construction progress");
            for (Resource r : Resource.values()) {
                require(quantity(delivered, r) <= quantity(requiredResources, r), "Excess delivery");
            }
            require(progressSeconds == 0 || delivered.equals(requiredResources), "Building without materials");
            require(completed == (progressSeconds == workSeconds), "Invalid completion flag");
        }
    }

    /** Search places hold a finite supply, not a generator of resources. */
    public record SearchState(Cell cell, int priority, Map<Resource, Long> remaining) {
        public SearchState {
            required(cell, "Missing search cell");
            remaining = resourceMap(remaining);
        }
    }

    public record Route(Cell from, Cell to) implements Comparable<Route> {
        public Route { required(from, "Missing route start"); required(to, "Missing route end"); }
        @Override public int compareTo(Route other) {
            int c = from.compareTo(other.from);
            return c != 0 ? c : to.compareTo(other.to);
        }
    }

    public record TickResult(List<UUID> dangerAlerts, List<String> completedBuilds) {
        public TickResult {
            dangerAlerts = immutableList(dangerAlerts);
            completedBuilds = immutableList(completedBuilds);
        }
    }

    public record Snapshot(Settings settings, Cell hall, Map<Resource, Long> warehouse,
                           Map<UUID, WorkerState> workers, Map<String, BuildState> builds,
                           Map<String, SearchState> searches, Map<Cell, Integer> weepTargets,
                           Map<Route, Double> failedRoutes, Map<Resource, Long> introduced,
                           List<UUID> pendingAlerts, List<String> pendingCompleted) {
        public Snapshot {
            required(settings, "Missing settings"); required(hall, "Missing hall");
            warehouse = resourceMap(warehouse);
            workers = immutableMap(workers); builds = immutableMap(builds);
            searches = immutableMap(searches); weepTargets = immutableMap(weepTargets);
            failedRoutes = immutableMap(failedRoutes); introduced = resourceMap(introduced);
            pendingAlerts = immutableList(pendingAlerts); pendingCompleted = immutableList(pendingCompleted);
        }
    }

    private static final class Worker {
        final Profession profession;
        Cell cell, weepCell;
        boolean enabled = true;
        Action phase = Action.IDLE;
        Reason reason = Reason.NO_TASK;
        String jobId;
        Resource resource;
        long amount;
        double progress, rest;
        Worker(Profession profession, Cell cell) { this.profession = profession; this.cell = cell; }
        Worker(WorkerState s) {
            profession = s.profession(); cell = s.cell(); enabled = s.enabled(); phase = s.phase();
            reason = s.reason(); jobId = s.jobId(); weepCell = s.weepCell(); resource = s.resource();
            amount = s.amount(); progress = s.progressSeconds(); rest = s.restRemaining();
        }
        WorkerState state() { return new WorkerState(profession, cell, enabled, phase, reason,
                jobId, weepCell, resource, amount, progress, rest); }
        boolean cargo() { return amount > 0 && phase != Action.TAKE; }
    }

    private static final class Build {
        final Cell cell;
        final int priority;
        final Map<Resource, Long> need;
        final EnumMap<Resource, Long> delivered = new EnumMap<>(Resource.class);
        final double duration;
        double progress;
        boolean completed;
        Build(BuildState s) {
            cell = s.cell(); priority = s.priority(); need = s.requiredResources();
            delivered.putAll(s.delivered()); duration = s.workSeconds();
            progress = s.progressSeconds(); completed = s.completed();
        }
        boolean ready() { return delivered.equals(need); }
        BuildState state() { return new BuildState(cell, priority, need, delivered, duration, progress, completed); }
    }

    private static final class Search {
        final Cell cell;
        final int priority;
        final EnumMap<Resource, Long> remaining = new EnumMap<>(Resource.class);
        Search(SearchState s) { cell = s.cell(); priority = s.priority(); remaining.putAll(s.remaining()); }
        SearchState state() { return new SearchState(cell, priority, remaining); }
    }

    private record Candidate(Action phase, String id, Cell cell, int priority, Resource resource, long amount) {}
    private record Selection(Candidate candidate, Reason reason) {}

    private final Settings settings;
    private final Cell hall;
    private final EnumMap<Resource, Long> stock = new EnumMap<>(Resource.class);
    // Total physically introduced, including material in completed buildings.
    private final EnumMap<Resource, Long> introduced = new EnumMap<>(Resource.class);
    private final TreeMap<UUID, Worker> workers = new TreeMap<>();
    private final TreeMap<String, Build> builds = new TreeMap<>();
    private final TreeMap<String, Search> searches = new TreeMap<>();
    private final TreeMap<Cell, Integer> weepTargets = new TreeMap<>();
    private final TreeMap<Route, Double> failedRoutes = new TreeMap<>();
    // Successful checks are reused only within one substep; a cut road is noticed next step.
    private final HashSet<Route> reachableThisStep = new HashSet<>();
    private final TreeSet<UUID> pendingAlerts = new TreeSet<>();
    private final TreeSet<String> pendingCompleted = new TreeSet<>();

    public WorkBrain(Cell hall) { this(Settings.defaults(), hall); }
    public WorkBrain(Settings settings, Cell hall) {
        this.settings = required(settings, "Missing settings");
        this.hall = required(hall, "Missing hall");
    }
    public Settings settings() { return settings; }
    public Cell hall() { return hall; }
    public int workerCount() { return workers.size(); }
    public Map<Resource, Long> warehouse() { return resourceMap(stock); }
    public Map<Resource, Long> introducedResources() { return resourceMap(introduced); }
    public long stock(Resource resource) { return quantity(stock, required(resource, "Missing resource")); }
    public long availableStock(Resource resource) { return stock(resource) - reservedStock(resource, null); }
    public WorkerState workerState(UUID id) { return worker(id).state(); }
    public BuildState buildState(String id) { return build(id).state(); }
    public SearchState searchState(String id) { return search(id).state(); }

    public void addWorker(UUID id, Profession profession, Cell cell) {
        required(id, "Missing worker id"); required(profession, "Missing profession");
        required(cell, "Missing worker cell"); require(!workers.containsKey(id), "Duplicate worker");
        workers.put(id, new Worker(profession, cell));
    }
    public void setCell(UUID id, Cell cell) {
        Worker w = worker(id); required(cell, "Missing worker cell");
        if (!w.cell.equals(cell)) {
            w.cell = cell;
            w.progress = 0;
            if (w.phase == Action.REST && !cell.equals(hall)) {
                clear(w, Action.RETREAT, Reason.DANGER);
            } else if (w.phase == Action.RETREAT) {
                w.reason = Reason.DANGER;
            } else if (w.phase == Action.WEEP || w.phase == Action.BUILD || w.phase == Action.SEARCH
                    || w.phase == Action.TAKE || w.phase == Action.DELIVER || w.phase == Action.RETURN)
                w.reason = Reason.MOVING;
        }
    }
    /** Administrative removal/disable returns physical cargo to stock, never duplicates a reservation. */
    public void removeWorker(UUID id) {
        Worker w = worker(id); refundCargo(w); workers.remove(id);
    }
    public void setEnabled(UUID id, boolean enabled) {
        Worker w = worker(id);
        if (w.enabled == enabled) return;
        if (!enabled) {
            refundCargo(w); clear(w, Action.DISABLED, Reason.DISABLED);
        } else {
            if (w.rest == 0) clear(w, Action.IDLE, Reason.NO_TASK);
            else if (w.cell.equals(hall)) clear(w, Action.REST, Reason.RESTING);
            else clear(w, Action.RETREAT, Reason.DANGER);
        }
        w.enabled = enabled;
    }

    /** Only an explicit external input can introduce stock. */
    public void addStock(Resource resource, long amount) {
        required(resource, "Missing resource"); require(amount >= 0, "Negative stock input");
        registerInput(Map.of(resource, amount));
        add(stock, resource, amount);
    }
    public void addBuild(String id, Cell cell, int priority, Map<Resource, Long> resources) {
        addBuild(id, cell, priority, resources, settings.buildSeconds());
    }
    public void addBuild(String id, Cell cell, int priority, Map<Resource, Long> resources, double workSeconds) {
        validId(id); require(!builds.containsKey(id), "Duplicate construction");
        Build b = new Build(new BuildState(cell, priority, resources, Map.of(), workSeconds, 0, false));
        builds.put(id, b);
    }
    /** Cancel only unfinished construction; deposited material is refunded, in-flight cargo goes home. */
    public void cancelBuild(String id) {
        Build b = build(id); require(!b.completed, "Completed construction cannot be cancelled");
        b.delivered.forEach((r, n) -> add(stock, r, n));
        for (Worker w : workers.values()) if (isBuildPhase(w.phase) && id.equals(w.jobId)) abandon(w, Reason.NO_TASK);
        builds.remove(id);
    }
    public void addSearchPlace(String id, Cell cell, int priority, Map<Resource, Long> supply) {
        validId(id); require(!searches.containsKey(id), "Duplicate search place");
        Search s = new Search(new SearchState(cell, priority, supply));
        registerInput(s.remaining); searches.put(id, s);
    }
    public void addSearchPlace(String id, Cell cell, Map<Resource, Long> supply) {
        addSearchPlace(id, cell, 0, supply);
    }
    /** Nonempty supplies cannot silently disappear. */
    public void removeSearchPlace(String id) {
        Search s = search(id); require(s.remaining.isEmpty(), "Search place still has resources");
        for (Worker w : workers.values()) if (w.phase == Action.SEARCH && id.equals(w.jobId)) abandon(w, Reason.NO_TASK);
        searches.remove(id);
    }
    public void putWeepTarget(Cell cell, int priority) { weepTargets.put(required(cell, "Missing target"), priority); }
    public void removeWeepTarget(Cell cell) {
        required(cell, "Missing target"); weepTargets.remove(cell);
        for (Worker w : workers.values()) if (w.phase == Action.WEEP && cell.equals(w.weepCell)) abandon(w, Reason.NO_TASK);
    }

    /** External combat notification. The worker keeps physical cargo and drops any uncollected reservation. */
    public void reportDanger(UUID id) {
        Worker w = worker(id);
        if (!w.enabled) return;
        pendingAlerts.add(id);
        keepCargoAndClear(w, Action.RETREAT, Reason.DANGER);
        w.rest = settings.restSeconds();
    }

    /** Actual active auras, suitable for TerritoryBrain.putWailer(id, cell, true). */
    public Map<UUID, Cell> activeWeepers() {
        TreeMap<UUID, Cell> result = new TreeMap<>();
        workers.forEach((id, w) -> {
            if (w.enabled && w.phase == Action.WEEP && w.reason == Reason.WORKING
                    && w.cell.equals(w.weepCell)) result.put(id, w.cell);
        });
        return Collections.unmodifiableMap(result);
    }
    public Order order(UUID id) {
        Worker w = worker(id);
        Action shown = w.phase;
        if ((w.phase == Action.IDLE || w.phase == Action.RETURN || w.phase == Action.RETREAT)
                && (w.reason == Reason.UNREACHABLE || w.reason == Reason.UNSAFE
                || w.reason == Reason.NO_RESOURCES || w.reason == Reason.RESERVED)) shown = Action.WAIT;
        double progress = w.phase == Action.BUILD ? build(w.jobId).progress : w.progress;
        return new Order(shown, target(w), w.jobId, w.resource, w.amount, progress, w.reason);
    }
    public Map<UUID, Order> orders() {
        TreeMap<UUID, Order> result = new TreeMap<>();
        workers.keySet().forEach(id -> result.put(id, order(id)));
        return Collections.unmodifiableMap(result);
    }

    /** Positions are supplied by the game via setCell; no simulated teleportation. */
    public TickResult tick(double dt, World world) {
        nonnegative(dt); required(world, "Missing world");
        require(dt <= settings.maxTickSeconds(), "Tick too large");
        if (dt == 0) return new TickResult(List.of(), List.of());
        double remaining = dt;
        while (remaining > settings.maxStepSeconds()) {
            step(settings.maxStepSeconds(), world); remaining -= settings.maxStepSeconds();
        }
        if (remaining > 0) step(remaining, world);
        TickResult r = new TickResult(new ArrayList<>(pendingAlerts), new ArrayList<>(pendingCompleted));
        pendingAlerts.clear(); pendingCompleted.clear();
        return r;
    }
    public TickResult tick(World world, double dt) { return tick(dt, world); }

    private void step(double dt, World world) {
        reachableThisStep.clear();
        failedRoutes.replaceAll((route, seconds) -> countdown(seconds, dt, settings.routeRetrySeconds()));
        failedRoutes.values().removeIf(seconds -> seconds == 0);
        // TreeMap UUID order is the tie breaker for simultaneous reservations.
        for (Worker w : workers.values()) {
            if (!w.enabled) continue;
            if (w.phase == Action.REST) {
                if (!world.safe(hall)) {
                    clear(w, Action.RETREAT, Reason.UNSAFE);
                } else {
                    w.rest = countdown(w.rest, dt, settings.restSeconds());
                    if (w.rest == 0) clear(w, Action.IDLE, Reason.NO_TASK);
                }
                continue;
            }
            if (w.phase == Action.RETURN || w.phase == Action.RETREAT) {
                goHome(w, dt, world); continue;
            }
            if (w.phase != Action.IDLE) {
                Reason invalid = invalidAssignment(w, world);
                if (invalid != null) {
                    abandon(w, invalid);
                    if (w.phase == Action.RETURN) continue;
                    // Do not instantly reassign the same failed target; selection sees the same cache.
                }
            }
            if (w.phase == Action.IDLE) {
                Selection s = select(w, world);
                if (s.candidate() == null) { w.reason = s.reason(); continue; }
                assign(w, s.candidate());
            } else if (!w.cargo()) {
                Selection s = select(w, world);
                Candidate c = s.candidate();
                if (c != null && !sameJob(w, c)
                        && (long) c.priority() - priority(w) >= settings.preemptPriorityDelta()) assign(w, c);
            }
            perform(w, dt);
        }
    }

    private void goHome(Worker w, double dt, World world) {
        if (!world.safe(hall)) { w.reason = Reason.UNSAFE; w.progress = 0; return; }
        if (!path(world, w.cell, hall)) { w.reason = Reason.UNREACHABLE; w.progress = 0; return; }
        boolean retreat = w.phase == Action.RETREAT;
        if (!w.cell.equals(hall)) {
            w.reason = retreat ? Reason.DANGER : Reason.MOVING; w.progress = 0; return;
        }
        w.reason = Reason.WORKING;
        if (w.cargo()) {
            if (!advance(w, dt, settings.putSeconds())) return;
            refundCargo(w);
        }
        clear(w, retreat ? Action.REST : Action.IDLE, retreat ? Reason.RESTING : Reason.NO_TASK);
    }

    private Reason invalidAssignment(Worker w, World world) {
        switch (w.phase) {
            case TAKE, DELIVER, BUILD -> {
                Build b = builds.get(w.jobId);
                if (b == null || b.completed) return Reason.NO_TASK;
                if (!world.safe(b.cell) || (w.phase == Action.TAKE && !world.safe(hall))) return Reason.UNSAFE;
                if (w.phase == Action.TAKE && (!path(world, w.cell, hall) || !path(world, hall, b.cell))) return Reason.UNREACHABLE;
                if (w.phase != Action.TAKE && !path(world, w.cell, b.cell)) return Reason.UNREACHABLE;
            }
            case SEARCH -> {
                Search s = searches.get(w.jobId);
                if (s == null || s.remaining.isEmpty()) return Reason.NO_TASK;
                if (!path(world, w.cell, s.cell) || !path(world, s.cell, hall)) return Reason.UNREACHABLE;
            }
            case WEEP -> {
                if (!weepTargets.containsKey(w.weepCell)) return Reason.NO_TASK;
                if (!world.safe(w.weepCell)) return Reason.UNSAFE;
                if (!path(world, w.cell, w.weepCell)) return Reason.UNREACHABLE;
            }
            default -> throw new IllegalStateException("Not a job: " + w.phase);
        }
        return null;
    }

    private Selection select(Worker w, World world) {
        ArrayList<Candidate> candidates = new ArrayList<>();
        Reason reason = Reason.NO_TASK;
        if (w.profession == Profession.CARRIER) {
            for (var e : builds.entrySet()) {
                String id = e.getKey(); Build b = e.getValue();
                if (b.completed) continue;
                if (!world.safe(b.cell)) { reason = mergeReason(reason, Reason.UNSAFE); continue; }
                if (b.ready()) {
                    if (occupied(Action.BUILD, id, null, w)) { reason = mergeReason(reason, Reason.RESERVED); continue; }
                    if (!path(world, w.cell, b.cell)) { reason = mergeReason(reason, Reason.UNREACHABLE); continue; }
                    candidates.add(new Candidate(Action.BUILD, id, b.cell, b.priority, null, 0));
                    continue;
                }
                Resource chosen = null; long amount = 0;
                for (Resource r : Resource.values()) {
                    long missing = quantity(b.need, r) - quantity(b.delivered, r);
                    if (missing == 0) continue;
                    long unreserved = missing - incoming(id, r, w);
                    if (unreserved == 0) { reason = mergeReason(reason, Reason.RESERVED); continue; }
                    long available = quantity(stock, r) - reservedStock(r, w);
                    if (available == 0) { reason = mergeReason(reason, Reason.NO_RESOURCES); continue; }
                    chosen = r; amount = Math.min(settings.carrierBatch(), Math.min(unreserved, available)); break;
                }
                if (chosen == null) continue;
                if (!world.safe(hall)) { reason = mergeReason(reason, Reason.UNSAFE); continue; }
                if (!path(world, w.cell, hall) || !path(world, hall, b.cell)) {
                    reason = mergeReason(reason, Reason.UNREACHABLE); continue;
                }
                candidates.add(new Candidate(Action.TAKE, id, b.cell, b.priority, chosen, amount));
            }
        } else if (w.profession == Profession.SCOUT) {
            for (var e : searches.entrySet()) {
                Search s = e.getValue(); String id = e.getKey();
                if (s.remaining.isEmpty()) continue;
                if (occupied(Action.SEARCH, id, null, w)) { reason = mergeReason(reason, Reason.RESERVED); continue; }
                if (!path(world, w.cell, s.cell) || !path(world, s.cell, hall)) {
                    reason = mergeReason(reason, Reason.UNREACHABLE); continue;
                }
                candidates.add(new Candidate(Action.SEARCH, id, s.cell, s.priority, null, 0));
            }
        } else {
            for (var e : weepTargets.entrySet()) {
                Cell cell = e.getKey();
                if (occupied(Action.WEEP, null, cell, w)) { reason = mergeReason(reason, Reason.RESERVED); continue; }
                if (!world.safe(cell)) { reason = mergeReason(reason, Reason.UNSAFE); continue; }
                if (!path(world, w.cell, cell)) { reason = mergeReason(reason, Reason.UNREACHABLE); continue; }
                candidates.add(new Candidate(Action.WEEP, null, cell, e.getValue(), null, 0));
            }
        }
        Comparator<Candidate> cmp = Comparator.comparingInt(Candidate::priority).reversed()
                .thenComparingLong(c -> distance(w.cell, c.cell()))
                .thenComparing(Candidate::id, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Candidate::cell);
        return new Selection(candidates.stream().min(cmp).orElse(null), reason);
    }

    private static Reason mergeReason(Reason a, Reason b) {
        // Prefer danger to missing paths, then stock shortage, then reservations.
        return reasonRank(a) >= reasonRank(b) ? a : b;
    }
    private static int reasonRank(Reason reason) {
        return switch (reason) {
            case UNSAFE -> 4; case UNREACHABLE -> 3; case NO_RESOURCES -> 2; case RESERVED -> 1; default -> 0;
        };
    }
    private boolean occupied(Action phase, String id, Cell cell, Worker except) {
        for (Worker w : workers.values()) if (w != except && w.phase == phase
                && (id != null ? id.equals(w.jobId) : cell.equals(w.weepCell))) return true;
        return false;
    }
    private long reservedStock(Resource r, Worker except) {
        long n = 0;
        for (Worker w : workers.values()) if (w != except && w.phase == Action.TAKE && w.resource == r) n = Math.addExact(n, w.amount);
        return n;
    }
    private long incoming(String id, Resource r, Worker except) {
        long n = 0;
        for (Worker w : workers.values()) if (w != except && (w.phase == Action.TAKE || w.phase == Action.DELIVER)
                && id.equals(w.jobId) && w.resource == r) n = Math.addExact(n, w.amount);
        return n;
    }
    private int priority(Worker w) {
        return switch (w.phase) {
            case TAKE, DELIVER, BUILD -> build(w.jobId).priority;
            case SEARCH -> search(w.jobId).priority;
            case WEEP -> weepTargets.get(w.weepCell);
            default -> throw new IllegalStateException("No job priority");
        };
    }
    private static boolean sameJob(Worker w, Candidate c) {
        return w.phase == c.phase() && (c.id() != null ? c.id().equals(w.jobId) : c.cell().equals(w.weepCell));
    }
    private void assign(Worker w, Candidate c) {
        clear(w, c.phase(), Reason.MOVING);
        w.jobId = c.id(); w.weepCell = c.phase() == Action.WEEP ? c.cell() : null;
        w.resource = c.resource(); w.amount = c.amount();
    }

    private void perform(Worker w, double dt) {
        if (!w.cell.equals(target(w))) { w.reason = Reason.MOVING; w.progress = 0; return; }
        w.reason = Reason.WORKING;
        switch (w.phase) {
            case TAKE -> {
                if (advance(w, dt, settings.takeSeconds())) {
                    subtract(stock, w.resource, w.amount);
                    w.phase = Action.DELIVER; w.progress = 0; w.reason = Reason.MOVING;
                }
            }
            case DELIVER -> {
                if (advance(w, dt, settings.putSeconds())) {
                    add(build(w.jobId).delivered, w.resource, w.amount);
                    clear(w, Action.IDLE, Reason.NO_TASK);
                }
            }
            case BUILD -> {
                Build b = build(w.jobId);
                b.progress = advance(b.progress, dt, b.duration);
                if (b.progress == b.duration) {
                    b.completed = true; pendingCompleted.add(w.jobId);
                    clear(w, Action.IDLE, Reason.NO_TASK);
                }
            }
            case SEARCH -> {
                if (advance(w, dt, settings.searchSeconds())) {
                    Search s = search(w.jobId);
                    for (Resource r : Resource.values()) {
                        long amount = Math.min(settings.scoutBatch(), quantity(s.remaining, r));
                        if (amount == 0) continue;
                        subtract(s.remaining, r, amount);
                        clear(w, Action.RETURN, Reason.MOVING);
                        w.resource = r; w.amount = amount; break;
                    }
                }
            }
            case WEEP -> { /* TerritoryBrain applies the actual growth and spends power. */ }
            default -> throw new IllegalStateException("Not a job");
        }
    }

    private static double advance(double progress, double dt, double limit) {
        double next = Math.min(limit, progress + dt);
        // Avoid a phantom extra step at an exact decimal time boundary.
        return limit - next <= timeRounding(limit) ? limit : next;
    }
    private static double countdown(double remaining, double dt, double limit) {
        double next = Math.max(0, remaining - dt);
        return next <= timeRounding(limit) ? 0 : next;
    }
    private static double timeRounding(double limit) {
        return Math.min(32 * Math.ulp(limit), limit * 1e-12);
    }
    private static boolean advance(Worker w, double dt, double limit) {
        w.progress = advance(w.progress, dt, limit); return w.progress == limit;
    }
    private Cell target(Worker w) {
        return switch (w.phase) {
            case TAKE, RETURN, RETREAT -> hall;
            case DELIVER, BUILD -> build(w.jobId).cell;
            case SEARCH -> search(w.jobId).cell;
            case WEEP -> w.weepCell;
            default -> null;
        };
    }
    private boolean path(World world, Cell from, Cell to) {
        if (from.equals(to)) return true;
        Route route = new Route(from, to);
        if (failedRoutes.containsKey(route)) return false;
        if (reachableThisStep.contains(route)) return true;
        if (world.reachable(from, to)) { reachableThisStep.add(route); return true; }
        failedRoutes.put(route, settings.routeRetrySeconds()); return false;
    }
    private static long distance(Cell a, Cell b) {
        return Math.abs((long) a.x() - b.x()) + Math.abs((long) a.z() - b.z());
    }
    private static boolean isBuildPhase(Action a) { return a == Action.TAKE || a == Action.DELIVER || a == Action.BUILD; }
    private static void clear(Worker w, Action phase, Reason reason) {
        w.phase = phase; w.reason = reason; w.jobId = null; w.weepCell = null;
        w.resource = null; w.amount = 0; w.progress = 0;
    }
    private static void keepCargoAndClear(Worker w, Action phase, Reason reason) {
        boolean cargo = w.cargo(); Resource r = w.resource; long n = w.amount;
        clear(w, phase, reason);
        if (cargo) { w.resource = r; w.amount = n; }
    }
    private static void abandon(Worker w, Reason reason) {
        keepCargoAndClear(w, w.cargo() ? Action.RETURN : Action.IDLE, reason);
    }
    private void refundCargo(Worker w) {
        if (w.cargo()) add(stock, w.resource, w.amount);
        w.resource = null; w.amount = 0;
    }
    private void registerInput(Map<Resource, Long> supply) {
        for (var e : supply.entrySet()) require(e.getValue() <= Long.MAX_VALUE - quantity(introduced, e.getKey()), "Resource total overflow");
        supply.forEach((r, n) -> add(introduced, r, n));
    }

    /** Includes remaining search supplies, physical cargo, stock and all deposited construction materials. */
    public Map<Resource, Long> totalResources() {
        EnumMap<Resource, Long> total = new EnumMap<>(Resource.class); total.putAll(stock);
        for (Worker w : workers.values()) if (w.cargo()) add(total, w.resource, w.amount);
        for (Build b : builds.values()) b.delivered.forEach((r, n) -> add(total, r, n));
        for (Search s : searches.values()) s.remaining.forEach((r, n) -> add(total, r, n));
        return resourceMap(total);
    }

    public Snapshot snapshot() {
        TreeMap<UUID, WorkerState> ws = new TreeMap<>(); workers.forEach((id, w) -> ws.put(id, w.state()));
        TreeMap<String, BuildState> bs = new TreeMap<>(); builds.forEach((id, b) -> bs.put(id, b.state()));
        TreeMap<String, SearchState> ss = new TreeMap<>(); searches.forEach((id, s) -> ss.put(id, s.state()));
        return new Snapshot(settings, hall, stock, ws, bs, ss, weepTargets, failedRoutes, introduced,
                new ArrayList<>(pendingAlerts), new ArrayList<>(pendingCompleted));
    }
    public static WorkBrain restore(Snapshot snapshot) {
        Snapshot s = required(snapshot, "Missing snapshot");
        WorkBrain b = new WorkBrain(s.settings(), s.hall());
        b.stock.putAll(s.warehouse()); b.introduced.putAll(s.introduced());
        s.builds().forEach((id, state) -> { validId(id); b.builds.put(id, new Build(state)); });
        s.searches().forEach((id, state) -> { validId(id); b.searches.put(id, new Search(state)); });
        b.weepTargets.putAll(s.weepTargets());
        s.failedRoutes().forEach((route, seconds) -> {
            positive(seconds); require(!route.from().equals(route.to()) && seconds <= b.settings.routeRetrySeconds(), "Invalid route cache");
            b.failedRoutes.put(route, seconds);
        });
        s.workers().forEach((id, state) -> b.workers.put(id, new Worker(state)));
        b.validateWorkers();
        try {
            require(b.totalResources().equals(b.introducedResources()), "Resource conservation violated");
        } catch (ArithmeticException ex) { throw new IllegalArgumentException("Saved resource total overflow", ex); }
        b.pendingAlerts.addAll(s.pendingAlerts());
        b.pendingCompleted.addAll(s.pendingCompleted());
        require(b.pendingAlerts.size() == s.pendingAlerts().size() && b.pendingCompleted.size() == s.pendingCompleted().size(), "Duplicate event");
        for (String id : b.pendingCompleted) require(b.builds.containsKey(id) && b.builds.get(id).completed, "Invalid completion event");
        return b;
    }
    private void validateWorkers() {
        for (Worker w : workers.values()) {
            require(w.enabled == (w.phase != Action.DISABLED) && w.phase != Action.WAIT, "Invalid enabled/phase");
            require(w.rest <= settings.restSeconds(), "Invalid rest timer");
            require(w.phase == Action.REST || w.phase == Action.RETREAT || w.phase == Action.DISABLED || w.rest == 0, "Unexpected rest timer");
            require((w.phase != Action.REST && w.phase != Action.RETREAT) || w.rest > 0, "Missing rest timer");
            require((w.jobId != null) == (isBuildPhase(w.phase) || w.phase == Action.SEARCH), "Invalid job id");
            require((w.weepCell != null) == (w.phase == Action.WEEP), "Invalid weep target");
            double limit = 0;
            switch (w.phase) {
                case TAKE, DELIVER -> {
                    require(w.profession == Profession.CARRIER && w.amount > 0 && w.amount <= settings.carrierBatch(), "Invalid delivery");
                    Build b = build(w.jobId); require(!b.completed && quantity(b.need, w.resource) > 0, "Invalid construction assignment");
                    limit = w.phase == Action.TAKE ? settings.takeSeconds() : settings.putSeconds();
                }
                case BUILD -> {
                    Build b = build(w.jobId);
                    require(w.profession == Profession.CARRIER && b.ready() && !b.completed && w.amount == 0
                            && !occupied(Action.BUILD, w.jobId, null, w), "Invalid builder");
                }
                case SEARCH -> {
                    require(w.profession == Profession.SCOUT && w.amount == 0 && !search(w.jobId).remaining.isEmpty()
                            && !occupied(Action.SEARCH, w.jobId, null, w), "Invalid scout");
                    limit = settings.searchSeconds();
                }
                case WEEP -> require(w.profession == Profession.WEEPER && w.amount == 0 && weepTargets.containsKey(w.weepCell)
                        && !occupied(Action.WEEP, null, w.weepCell, w), "Invalid weeper");
                case RETURN, RETREAT -> {
                    require(w.amount <= (w.profession == Profession.CARRIER ? settings.carrierBatch() :
                            w.profession == Profession.SCOUT ? settings.scoutBatch() : 0), "Invalid return cargo");
                    require(w.phase != Action.RETURN || w.cargo(), "Empty return");
                    limit = settings.putSeconds();
                }
                default -> require(w.amount == 0, "Unexpected cargo");
            }
            require(limit == 0 ? w.progress == 0 : w.progress < limit, "Invalid worker progress");
            require(w.progress == 0 || (w.cell.equals(target(w)) && w.reason == Reason.WORKING), "Work progress away from target");
            require(w.phase != Action.WEEP || w.reason != Reason.WORKING || w.cell.equals(w.weepCell), "Active weeper away from target");
            require(w.phase != Action.REST || w.cell.equals(hall), "Rest away from hall");
            boolean validReason = switch (w.phase) {
                case IDLE -> w.reason == Reason.NO_TASK || w.reason == Reason.NO_RESOURCES || w.reason == Reason.RESERVED
                        || w.reason == Reason.UNSAFE || w.reason == Reason.UNREACHABLE;
                case TAKE, DELIVER, BUILD, SEARCH, WEEP -> w.reason == Reason.MOVING || w.reason == Reason.WORKING;
                case RETURN -> w.reason == Reason.MOVING || w.reason == Reason.WORKING || w.reason == Reason.NO_TASK
                        || w.reason == Reason.UNSAFE || w.reason == Reason.UNREACHABLE;
                case RETREAT -> w.reason == Reason.DANGER || w.reason == Reason.WORKING
                        || w.reason == Reason.UNSAFE || w.reason == Reason.UNREACHABLE;
                case REST -> w.reason == Reason.RESTING;
                case DISABLED -> w.reason == Reason.DISABLED;
                case WAIT -> false;
            };
            require(validReason, "Invalid reason for worker phase");
        }
        try {
            for (Resource r : Resource.values()) {
                require(reservedStock(r, null) <= quantity(stock, r), "Stock over-reserved");
                for (var e : builds.entrySet()) {
                    Build b = e.getValue();
                    require(incoming(e.getKey(), r, null) <= quantity(b.need, r) - quantity(b.delivered, r), "Construction over-reserved");
                }
            }
        } catch (ArithmeticException ex) { throw new IllegalArgumentException("Saved reservation overflow", ex); }
    }

    private Worker worker(UUID id) { return required(workers.get(required(id, "Missing worker id")), "Unknown worker"); }
    private Build build(String id) { validId(id); return required(builds.get(id), "Unknown construction"); }
    private Search search(String id) { validId(id); return required(searches.get(id), "Unknown search place"); }
    private static long quantity(Map<Resource, Long> map, Resource r) { return map.getOrDefault(r, 0L); }
    private static void add(Map<Resource, Long> map, Resource r, long n) {
        if (n != 0) map.put(r, Math.addExact(quantity(map, r), n));
    }
    private static void subtract(Map<Resource, Long> map, Resource r, long n) {
        long left = quantity(map, r) - n;
        if (left < 0) throw new IllegalStateException("Resource underflow");
        if (left == 0) map.remove(r); else map.put(r, left);
    }
    private static Map<Resource, Long> resourceMap(Map<Resource, Long> source) {
        required(source, "Missing resources"); EnumMap<Resource, Long> copy = new EnumMap<>(Resource.class);
        source.forEach((r, n) -> {
            required(r, "Missing resource"); required(n, "Missing quantity"); require(n >= 0, "Negative resource quantity");
            if (n > 0) copy.put(r, n);
        });
        return Collections.unmodifiableMap(copy);
    }
    private static void validId(String id) { require(id != null && !id.isBlank(), "Invalid job id"); }
    private static void positive(double... values) { for (double v : values) require(Double.isFinite(v) && v > 0, "Expected positive finite value"); }
    private static void nonnegative(double... values) { for (double v : values) require(Double.isFinite(v) && v >= 0, "Expected nonnegative finite value"); }
    private static void require(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }
    private static <T> T required(T value, String message) { require(value != null, message); return value; }
    private static <T> List<T> immutableList(List<T> list) {
        required(list, "Missing list"); for (T v : list) required(v, "Null list value"); return List.copyOf(list);
    }
    private static <K extends Comparable<? super K>, V> Map<K, V> immutableMap(Map<K, V> map) {
        required(map, "Missing map"); TreeMap<K, V> copy = new TreeMap<>();
        map.forEach((k, v) -> copy.put(required(k, "Null key"), required(v, "Null value")));
        return Collections.unmodifiableMap(copy);
    }
}
