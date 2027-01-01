package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;
import com.snowikss.fadedworld.act1.WorkBrain.*;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

public final class WorkBrainTest {
    private static final Cell H = new Cell(0, 0);
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);
    private int passed, failed;

    private static final class TestWorld implements World {
        final Set<Cell> unsafe = new HashSet<>();
        final Set<Route> blocked = new HashSet<>();
        final Map<Route, Integer> calls = new TreeMap<>();
        @Override public boolean safe(Cell cell) { return !unsafe.contains(cell); }
        @Override public boolean reachable(Cell from, Cell to) {
            Route r = new Route(from, to); calls.merge(r, 1, Integer::sum);
            return !blocked.contains(r);
        }
        void block(Cell from, Cell to) { blocked.add(new Route(from, to)); }
        void open(Cell from, Cell to) { blocked.remove(new Route(from, to)); }
        int calls(Cell from, Cell to) { return calls.getOrDefault(new Route(from, to), 0); }
    }

    public static void main(String[] args) {
        WorkBrainTest t = new WorkBrainTest();
        try {
            t.defaultsAndMovement(); t.deliveryAndBuild(); t.reservations(); t.priority();
            t.scouting(); t.weeping(); t.dangerAndReturn(); t.blockedRoutes(); t.cancellation();
            t.snapshots(); t.validation(); t.simulation();
        } catch (Throwable ex) {
            t.failed++; System.out.println("FAIL unexpected exception"); ex.printStackTrace(System.out);
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n", t.failed == 0 ? "OK" : "FAIL",
                t.passed + t.failed, t.passed, t.failed);
        if (t.failed != 0) System.exit(1);
    }

    private void equal(String name, Object actual, Object expected) {
        boolean ok = java.util.Objects.equals(actual, expected);
        if (ok) passed++; else failed++;
        System.out.printf("%s %s: actual=%s expected=%s%n", ok ? "OK" : "FAIL", name, actual, expected);
    }
    private void yes(String name, boolean value) { equal(name, value, true); }
    private void near(String name, double actual, double expected) {
        boolean ok = Double.isFinite(actual) && Math.abs(actual - expected) <= 1e-9;
        if (ok) passed++; else failed++;
        System.out.printf(Locale.ROOT, "%s %s: actual=%.12f expected=%.12f%n", ok ? "OK" : "FAIL", name, actual, expected);
    }
    private void rejects(String name, Runnable action) {
        try { action.run(); yes(name, false); } catch (IllegalArgumentException expected) { yes(name, true); }
    }
    private static Cell c(int x) { return new Cell(x, 0); }
    private static Map<Resource, Long> wood(long n) { return Map.of(Resource.WOOD, n); }
    private static Map<Resource, Long> stone(long n) { return Map.of(Resource.STONE, n); }
    private static long quantity(Map<Resource, Long> map, Resource r) { return map.getOrDefault(r, 0L); }
    private void action(String name, WorkBrain b, UUID id, Action expected) { equal(name, b.order(id).action(), expected); }
    private void reason(String name, WorkBrain b, UUID id, Reason expected) { equal(name, b.order(id).reason(), expected); }
    private void conserved(String name, WorkBrain b) { equal(name, b.totalResources(), b.introducedResources()); }
    private WorkBrain carrier(Cell cell) {
        WorkBrain b = new WorkBrain(H); b.addWorker(A, Profession.CARRIER, cell); return b;
    }
    private void defaultsAndMovement() {
        WorkBrain b = carrier(c(-8)); TestWorld w = new TestWorld(); Settings s = b.settings();
        equal("carrier batch", s.carrierBatch(), 8); equal("scout batch", s.scoutBatch(), 4);
        near("take seconds", s.takeSeconds(), 1); near("put seconds", s.putSeconds(), 1);
        near("search seconds", s.searchSeconds(), 6); near("rest seconds", s.restSeconds(), 5);
        near("retry seconds", s.routeRetrySeconds(), 3); equal("priority delta", s.preemptPriorityDelta(), 3);
        b.tick(1, w); action("no work idle", b, A, Action.IDLE); reason("no task", b, A, Reason.NO_TASK);
        b.addBuild("a", c(3), 1, wood(3)); b.tick(1, w);
        action("missing stock wait", b, A, Action.WAIT); reason("missing stock reason", b, A, Reason.NO_RESOURCES);
        b.addStock(Resource.WOOD, 5); b.tick(20, w);
        action("take assigned", b, A, Action.TAKE); equal("walk to hall", b.order(A).target(), H);
        reason("walk not work", b, A, Reason.MOVING); equal("no teleport", b.workerState(A).cell(), c(-8));
        equal("no taking from distance", b.stock(Resource.WOOD), 5L); near("no remote progress", b.order(A).progressSeconds(), 0);
        b.setCell(A, H); b.tick(.75, w); near("take progress at hall", b.order(A).progressSeconds(), .75);
        b.setCell(A, c(-1)); b.tick(.25, w); near("interrupted take resets", b.order(A).progressSeconds(), 0);
        b.setCell(A, H); b.tick(1, w); action("take completes at hall", b, A, Action.DELIVER);
        equal("exact requested cargo", b.order(A).amount(), 3L); equal("warehouse remainder", b.stock(Resource.WOOD), 2L);
        conserved("movement conservation", b);
    }
    private void deliveryAndBuild() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(H);
        b.addStock(Resource.WOOD, 20); b.addStock(Resource.STONE, 3);
        b.addBuild("hut", c(2), 1, Map.of(Resource.WOOD, 11L, Resource.STONE, 2L), 2);
        b.tick(1, w); equal("batch capped", b.order(A).amount(), 8L);
        b.tick(10, w); equal("no remote delivery", b.buildState("hut").delivered(), Map.of());
        b.setCell(A, c(2)); b.tick(.75, w); equal("partial put not yet deposited", b.buildState("hut").delivered(), Map.of());
        b.tick(.25, w); equal("first deposit", b.buildState("hut").delivered(), wood(8));
        b.tick(.25, w); action("second batch assigned", b, A, Action.TAKE); equal("no excess batch", b.order(A).amount(), 3L);
        b.setCell(A, H); b.tick(1, w); b.setCell(A, c(2)); b.tick(1, w);
        equal("wood delivered exactly", b.buildState("hut").delivered(), wood(11));
        b.tick(.25, w); equal("next resource stone", b.order(A).resource(), Resource.STONE);
        b.setCell(A, H); b.tick(1, w); b.setCell(A, c(2)); b.tick(1, w);
        equal("all materials", b.buildState("hut").delivered(), Map.of(Resource.WOOD, 11L, Resource.STONE, 2L));
        b.tick(1, w); action("build assigned", b, A, Action.BUILD); near("build partial", b.buildState("hut").progressSeconds(), 1);
        b.setCell(A, c(3)); b.tick(3, w); near("build stops away from site", b.buildState("hut").progressSeconds(), 1);
        b.setCell(A, c(2)); equal("build event once", b.tick(1, w).completedBuilds(), java.util.List.of("hut"));
        yes("completed flag", b.buildState("hut").completed()); equal("no repeat event", b.tick(20, w).completedBuilds(), java.util.List.of());
        equal("unused wood", b.stock(Resource.WOOD), 9L); equal("unused stone", b.stock(Resource.STONE), 1L);
        conserved("completed materials counted", b); rejects("completed cancellation rejected", () -> b.cancelBuild("hut"));
    }
    private void reservations() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(c(-1));
        b.addWorker(B, Profession.CARRIER, c(-1)); b.addWorker(C, Profession.CARRIER, c(-1));
        b.addStock(Resource.WOOD, 10); b.addBuild("a", c(1), 2, wood(10)); b.addBuild("b", c(2), 1, wood(10));
        b.tick(.25, w); equal("first uuid gets 8", b.order(A).amount(), 8L); equal("second uuid gets 2", b.order(B).amount(), 2L);
        equal("reserved physical stock unchanged", b.stock(Resource.WOOD), 10L); equal("available stock zero", b.availableStock(Resource.WOOD), 0L);
        reason("third lacks free stock", b, C, Reason.NO_RESOURCES); conserved("reservation not counted as cargo", b);
        b.setEnabled(A, false); equal("uncollected reservation released", b.availableStock(Resource.WOOD), 8L);
        b.tick(.25, w); equal("third takes released need", b.order(C).amount(), 8L); equal("third targets priority a", b.order(C).jobId(), "a");
        b.setCell(C, H); b.setCell(B, H); b.tick(1, w);
        equal("physical stock now zero", b.stock(Resource.WOOD), 0L); conserved("concurrent cargo conserved", b);
        b.setCell(C, c(1)); b.setCell(B, c(1)); b.tick(1, w);
        equal("no overdelivery", b.buildState("a").delivered(), wood(10));
        b.tick(.25, w); action("first enabled builder", b, B, Action.BUILD);
        yes("only one builder", b.order(C).action() != Action.BUILD);
        b.setEnabled(B, false); b.tick(.25, w); action("builder takeover", b, C, Action.BUILD); near("build retains progress", b.buildState("a").progressSeconds(), .5);
        conserved("reservation sequence conserved", b);
    }
    private void priority() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(c(-1)); b.addStock(Resource.WOOD, 50);
        b.addBuild("far", c(12), 10, wood(5)); b.addBuild("near", c(1), 9, wood(5)); b.tick(.25, w);
        equal("priority before distance", b.order(A).jobId(), "far");
        b.addBuild("new-low", c(2), 12, wood(5)); b.tick(.25, w); equal("delta two does not interrupt", b.order(A).jobId(), "far");
        b.addBuild("new-high", c(3), 13, wood(5)); b.tick(.25, w); equal("delta three preempts", b.order(A).jobId(), "new-high");
        equal("preemption releases reservation", b.availableStock(Resource.WOOD), 45L);
        b.setCell(A, H); b.tick(1, w); b.addBuild("urgent", c(4), 100, wood(5)); b.tick(.25, w);
        equal("cargo never diverted by priority", b.order(A).jobId(), "new-high");
        WorkBrain tie = carrier(H); tie.addStock(Resource.WOOD, 20);
        tie.addBuild("a-far", c(5), 1, wood(2)); tie.addBuild("z-near", c(-2), 1, wood(2)); tie.addBuild("b-near", c(2), 1, wood(2));
        tie.tick(.25, w); equal("distance then lexical id", tie.order(A).jobId(), "b-near");
        WorkBrain extreme = carrier(new Cell(Integer.MIN_VALUE, Integer.MIN_VALUE));
        extreme.addBuild("far", new Cell(Integer.MAX_VALUE, Integer.MAX_VALUE), 1, Map.of());
        extreme.addBuild("near", new Cell(Integer.MIN_VALUE + 1, Integer.MIN_VALUE), 1, Map.of());
        extreme.tick(.25, w); equal("distance without int overflow", extreme.order(A).jobId(), "near");
    }
    private void scouting() {
        TestWorld w = new TestWorld(); WorkBrain b = new WorkBrain(H); b.addWorker(A, Profession.SCOUT, H); b.addWorker(B, Profession.SCOUT, H);
        b.addSearchPlace("z", c(2), wood(6)); b.addSearchPlace("a", c(-2), stone(3)); w.unsafe.add(c(-2));
        b.tick(.25, w); equal("scout distance/id tie", b.order(A).jobId(), "a"); equal("exclusive site", b.order(B).jobId(), "z");
        b.tick(10, w); near("no remote search", b.order(A).progressSeconds(), 0);
        b.setCell(A, c(-2)); b.setCell(B, c(2)); b.tick(5.75, w);
        equal("supply untouched before six seconds", b.searchState("a").remaining(), stone(3));
        b.tick(.25, w); action("scout returns", b, A, Action.RETURN); equal("scout small batch", b.order(A).amount(), 3L);
        equal("scout max four", b.order(B).amount(), 4L); equal("remaining supply", b.searchState("z").remaining(), wood(2));
        equal("nothing added remotely", b.warehouse(), Map.of()); conserved("search cargo moved from finite supply", b);
        b.setCell(A, H); b.setCell(B, H); b.tick(1, w);
        equal("scout deposits at hall", b.warehouse(), Map.of(Resource.STONE, 3L, Resource.WOOD, 4L));
        b.tick(.25, w); equal("remaining search assigned", b.order(A).jobId(), "z"); reason("second scout reservation", b, B, Reason.RESERVED);
        b.setCell(A, c(2)); b.tick(6, w); equal("last batch exact", b.order(A).amount(), 2L);
        b.setCell(A, H); b.tick(1, w); b.tick(30, w); action("exhausted search idle", b, A, Action.IDLE);
        equal("finite supply no infinite production", b.stock(Resource.WOOD), 6L); b.removeSearchPlace("z"); conserved("empty site removal", b);
    }
    private void weeping() {
        TestWorld w = new TestWorld(); WorkBrain b = new WorkBrain(H);
        b.addWorker(A, Profession.WEEPER, H); b.addWorker(B, Profession.WEEPER, H);
        b.tick(.25, w); equal("no spontaneous aura", b.activeWeepers(), Map.of());
        b.putWeepTarget(c(1), 5); b.tick(.25, w); action("wailer walks to target", b, A, Action.WEEP); reason("target reserved", b, B, Reason.RESERVED);
        equal("moving not active", b.activeWeepers(), Map.of());
        b.setCell(A, c(1)); b.tick(.25, w); equal("only actual wailer active", b.activeWeepers(), Map.of(A, c(1)));
        b.putWeepTarget(c(3), 10); b.tick(.25, w); equal("higher priority preempts", b.order(A).target(), c(3));
        equal("released target reassigned", b.order(B).target(), c(1)); equal("no remote aura after preempt", b.activeWeepers(), Map.of());
        b.setCell(A, c(3)); b.setCell(B, c(1)); b.tick(.25, w); equal("both auras", b.activeWeepers(), Map.of(A, c(3), B, c(1)));
        // Exercise integration with the real TerritoryBrain API, not a second mock.
        TerritoryBrain territory = new TerritoryBrain(15, 15, H);
        b.activeWeepers().forEach((id, cell) -> territory.putWailer(id, cell, true)); territory.addPower(10); territory.tick(.25);
        yes("real territory receives wailer growth", territory.darkness(c(3)) > 0);
        w.unsafe.add(c(3)); b.tick(.25, w); equal("lost land stops aura", b.activeWeepers(), Map.of(B, c(1)));
        b.removeWeepTarget(c(1)); equal("removed target stops aura immediately", b.activeWeepers(), Map.of());
        b.tick(.25, w); reason("unsafe weep reason", b, A, Reason.UNSAFE);
        w.unsafe.clear(); b.tick(.25, w); equal("recovered land resumes work", b.activeWeepers(), Map.of(A, c(3)));
        b.setCell(A, c(2)); equal("displacement stops aura immediately", b.activeWeepers(), Map.of());
        b.setEnabled(A, false); action("disabled wailer", b, A, Action.DISABLED);
    }
    private void dangerAndReturn() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(H); b.addStock(Resource.WOOD, 8); b.addBuild("a", c(4), 1, wood(8));
        b.tick(1, w); b.setCell(A, c(2)); b.reportDanger(A); action("danger switches to retreat", b, A, Action.RETREAT);
        equal("retreat cargo kept", b.order(A).amount(), 8L); equal("retreat target hall", b.order(A).target(), H);
        equal("zero tick no alert drain", b.tick(0, w).dangerAlerts(), java.util.List.of());
        equal("alert delivered", b.tick(20, w).dangerAlerts(), java.util.List.of(A)); action("rest not started before home", b, A, Action.RETREAT);
        near("full rest still pending", b.workerState(A).restRemaining(), 5);
        b.setCell(A, H); b.tick(.75, w); action("cargo unloading before rest", b, A, Action.RETREAT);
        b.tick(.25, w); action("rest after unloading", b, A, Action.REST); equal("retreat refunds cargo", b.stock(Resource.WOOD), 8L);
        b.tick(4.75, w); action("still resting", b, A, Action.REST); near("quarter rest remains", b.workerState(A).restRemaining(), .25);
        b.tick(.25, w); action("rest ends at five seconds", b, A, Action.IDLE); b.tick(.25, w); action("resumes job", b, A, Action.TAKE);
        b.reportDanger(A); equal("uncollected reservation discarded", b.availableStock(Resource.WOOD), 8L);
        b.tick(.25, w); action("empty retreat rests at hall", b, A, Action.REST); conserved("danger conservation", b);
        b.setEnabled(A, false); b.tick(20, w); b.setEnabled(A, true); action("disabled preserves rest", b, A, Action.REST);
        b.tick(5, w); action("enabled rest expires", b, A, Action.IDLE);
        b.setCell(A, c(2)); b.reportDanger(A); b.setEnabled(A, false); b.setEnabled(A, true);
        action("reenable interrupted retreat away from hall", b, A, Action.RETREAT);
        b.setCell(A, H); b.tick(.25, w); b.tick(2, w); b.setCell(A, c(2));
        action("displaced resting worker returns", b, A, Action.RETREAT);
        b.tick(5, w); near("remaining rest preserved away from hall", b.workerState(A).restRemaining(), 3);
        b.setCell(A, H); b.tick(.25, w); b.tick(3, w); action("remaining rest finishes at hall", b, A, Action.IDLE);
        WorkBrain scout = new WorkBrain(H); scout.addWorker(A, Profession.SCOUT, c(1)); scout.addSearchPlace("a", c(1), wood(4));
        scout.tick(6, w); scout.reportDanger(A); scout.setCell(A, H); scout.tick(1, w); equal("scout retreat saves cargo", scout.stock(Resource.WOOD), 4L);
        conserved("scout danger conservation", scout);
    }
    private void blockedRoutes() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(H); b.addStock(Resource.WOOD, 8); b.addBuild("a", c(3), 1, wood(8));
        w.block(H, c(3)); b.tick(.25, w); reason("unreachable reason", b, A, Reason.UNREACHABLE); equal("failed path queried once", w.calls(H, c(3)), 1);
        w.open(H, c(3)); b.tick(2.75, w); action("wait until three seconds", b, A, Action.WAIT); equal("no premature retry", w.calls(H, c(3)), 1);
        b.tick(.25, w); action("retry succeeds", b, A, Action.TAKE); equal("retry query count", w.calls(H, c(3)), 2);
        b.tick(.75, w); action("loaded", b, A, Action.DELIVER); b.setCell(A, c(1)); w.block(c(1), c(3)); w.block(c(1), H);
        b.tick(.25, w); equal("failed delivery retains physical cargo", b.workerState(A).amount(), 8L); equal("abandon delivery", b.workerState(A).phase(), Action.RETURN);
        b.tick(.25, w); action("return road cut wait", b, A, Action.WAIT); reason("return road cut reason", b, A, Reason.UNREACHABLE);
        int checks = w.calls(c(1), H); b.tick(2.75, w); equal("cut home route cached", w.calls(c(1), H), checks);
        w.open(c(1), H); b.tick(.25, w); action("home route recovered", b, A, Action.RETURN); equal("retry home", w.calls(c(1), H), checks + 1);
        b.setCell(A, H); b.tick(1, w); equal("cargo returned", b.stock(Resource.WOOD), 8L); conserved("blocked delivery conserved", b);
        WorkBrain t = carrier(H); t.addStock(Resource.WOOD, 4); t.addBuild("b", c(2), 1, wood(4)); t.tick(1, w); w.unsafe.add(c(2)); t.tick(.25, w);
        equal("unsafe destination abandons cargo", t.workerState(A).phase(), Action.RETURN); t.tick(1, w); equal("unsafe destination refund", t.stock(Resource.WOOD), 4L);
        t.tick(.25, w); reason("unsafe site reason", t, A, Reason.UNSAFE);
        t.reportDanger(A); w.unsafe.add(H); t.tick(10, w); action("unsafe home waits", t, A, Action.WAIT);
        near("rest not spent at unsafe hall", t.workerState(A).restRemaining(), 5);
    }
    private void cancellation() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(H); b.addWorker(B, Profession.CARRIER, H);
        b.addStock(Resource.WOOD, 16); b.addBuild("a", c(1), 1, wood(16)); b.tick(1, w);
        b.setCell(A, c(1)); b.tick(1, w); equal("eight delivered", b.buildState("a").delivered(), wood(8));
        b.cancelBuild("a"); equal("deposited refunded immediately", b.stock(Resource.WOOD), 8L); equal("second carries home", b.workerState(B).phase(), Action.RETURN);
        b.tick(1, w); equal("all materials recovered", b.stock(Resource.WOOD), 16L); conserved("cancelled material conservation", b);
        b.addBuild("b", c(2), 1, wood(16)); b.tick(1, w); b.setEnabled(A, false);
        // A was away from hall and had only reserved. B is carrying physical stock.
        equal("disable releases reservation", b.availableStock(Resource.WOOD), 8L);
        b.removeWorker(B); equal("remove refunds physical cargo", b.stock(Resource.WOOD), 16L); conserved("removal conserved", b);
        b.addWorker(C, Profession.CARRIER, H); b.tick(1, w); b.setEnabled(C, false); equal("disable refunds cargo", b.stock(Resource.WOOD), 16L);
        b.setEnabled(C, true); b.tick(.25, w); b.cancelBuild("b"); equal("cancel before take no duplication", b.stock(Resource.WOOD), 16L);
        conserved("all cancellations conserved", b);
    }
    private void snapshots() {
        TestWorld w = new TestWorld(); WorkBrain b = carrier(H); b.addWorker(B, Profession.SCOUT, c(-1)); b.addWorker(C, Profession.WEEPER, c(2));
        b.addStock(Resource.WOOD, 12); b.addBuild("a", c(3), 2, wood(12)); b.addSearchPlace("s", c(-1), stone(8)); b.putWeepTarget(c(2), 1);
        b.tick(.75, w); Snapshot partial = b.snapshot(); WorkBrain copy = WorkBrain.restore(partial);
        equal("partial snapshot restore", copy.snapshot(), partial); equal("partial orders restored", copy.orders(), b.orders()); equal("active weepers restored", copy.activeWeepers(), b.activeWeepers());
        b.tick(.25, w); b.setCell(A, c(1)); w.block(c(1), c(3)); w.block(c(1), H); b.tick(.5, w); b.reportDanger(C);
        Snapshot pending = b.snapshot(); WorkBrain restored = WorkBrain.restore(pending); equal("cargo/cache/alert restored", restored.snapshot(), pending);
        TestWorld other = new TestWorld(); other.blocked.addAll(w.blocked); other.unsafe.addAll(w.unsafe);
        for (int i = 0; i < 40; i++) {
            if (i == 3) { w.open(c(1), H); other.open(c(1), H); }
            if (i == 12) { b.setCell(A, H); restored.setCell(A, H); b.setCell(C, H); restored.setCell(C, H); }
            if (i == 25) { b.setCell(B, H); restored.setCell(B, H); }
            TickResult x = b.tick(.25, w), y = restored.tick(.25, other);
            if (!x.equals(y) || !b.snapshot().equals(restored.snapshot())) throw new AssertionError("Divergent restore at " + i);
            if (i == 0) equal("pending alert survived save", y.dangerAlerts(), java.util.List.of(C));
        }
        yes("40 matching restored steps", true); equal("snapshot remains unchanged", WorkBrain.restore(partial).snapshot(), partial);
        try { partial.workers().clear(); yes("worker map immutable", false); } catch (UnsupportedOperationException ex) { yes("worker map immutable", true); }
        try { partial.builds().get("a").requiredResources().clear(); yes("nested resource map immutable", false); } catch (UnsupportedOperationException ex) { yes("nested resource map immutable", true); }
        // Insertion order and fixed-step batching.
        WorkBrain x = new WorkBrain(H), y = new WorkBrain(H);
        x.addWorker(A, Profession.CARRIER, H); x.addWorker(B, Profession.CARRIER, H);
        y.addWorker(B, Profession.CARRIER, H); y.addWorker(A, Profession.CARRIER, H);
        for (WorkBrain brain : java.util.List.of(x, y)) { brain.addStock(Resource.WOOD, 9); brain.addBuild("a", c(1), 1, wood(9)); }
        x.tick(1, new TestWorld()); for (int i = 0; i < 4; i++) y.tick(.25, new TestWorld());
        equal("insertion order and equal substeps", x.snapshot(), y.snapshot());
    }
    private void validation() {
        WorkBrain b = carrier(H); TestWorld w = new TestWorld(); b.addStock(Resource.WOOD, 1); b.addBuild("a", c(1), 1, wood(1));
        b.addSearchPlace("s", c(2), stone(1)); Snapshot before = b.snapshot();
        rejects("negative dt", () -> b.tick(-1, w)); rejects("NaN dt", () -> b.tick(Double.NaN, w));
        rejects("infinite dt", () -> b.tick(Double.POSITIVE_INFINITY, w)); rejects("too large dt", () -> b.tick(3601, w));
        rejects("missing world", () -> b.tick(.25, null)); rejects("duplicate worker", () -> b.addWorker(A, Profession.SCOUT, H));
        rejects("null cell", () -> b.setCell(A, null)); rejects("unknown worker", () -> b.removeWorker(B));
        rejects("negative stock", () -> b.addStock(Resource.WOOD, -1)); rejects("null resource", () -> b.addStock(null, 1));
        rejects("duplicate build", () -> b.addBuild("a", H, 1, Map.of())); rejects("negative materials", () -> b.addBuild("b", H, 1, wood(-1)));
        rejects("invalid build duration", () -> b.addBuild("b", H, 1, Map.of(), 0)); rejects("blank id", () -> b.addBuild(" ", H, 1, Map.of()));
        rejects("duplicate search", () -> b.addSearchPlace("s", H, wood(1))); rejects("nonempty search removal", () -> b.removeSearchPlace("s"));
        rejects("null weep target", () -> b.putWeepTarget(null, 0)); rejects("invalid settings", () -> new Settings(0, 4, 1, 1, 6, 10, 5, 3, 3, .25, 3600));
        rejects("null snapshot", () -> WorkBrain.restore(null)); equal("invalid calls preserve state", b.snapshot(), before);
        Snapshot wrong = new Snapshot(before.settings(), H, wood(2), before.workers(), before.builds(), before.searches(), before.weepTargets(), before.failedRoutes(), before.introduced(), before.pendingAlerts(), before.pendingCompleted());
        rejects("invalid resource ledger", () -> WorkBrain.restore(wrong));
        WorkBrain huge = new WorkBrain(H); huge.addStock(Resource.WOOD, Long.MAX_VALUE); Snapshot h = huge.snapshot();
        rejects("input total overflow", () -> huge.addStock(Resource.WOOD, 1));
        rejects("multi-resource input overflow atomic", () -> huge.addSearchPlace("s", H, Map.of(Resource.WOOD, 1L, Resource.STONE, 1L)));
        equal("overflow leaves state unchanged", huge.snapshot(), h); conserved("max long stock", huge);
        // Test configurable batch/timing values instead of magic constants in implementation.
        Settings s = new Settings(2, 1, .5, .5, 1, 2, 1, 1, 1, .125, 60);
        WorkBrain custom = new WorkBrain(s, H); custom.addWorker(A, Profession.CARRIER, H); custom.addStock(Resource.WOOD, 3); custom.addBuild("x", H, 1, wood(3));
        custom.tick(.5, w); equal("custom take/batch", custom.order(A).amount(), 2L); custom.tick(.5, w);
        equal("custom deposit", custom.buildState("x").delivered(), wood(2));
    }
    private void simulation() {
        TestWorld w = new TestWorld(); WorkBrain b = new WorkBrain(H);
        for (int i = 0; i < 20; i++) b.addWorker(new UUID(1, i), i < 10 ? Profession.CARRIER : i < 16 ? Profession.SCOUT : Profession.WEEPER, H);
        b.addStock(Resource.WOOD, 30); b.addStock(Resource.STONE, 30);
        for (int i = 0; i < 10; i++) {
            b.addBuild("build" + i, new Cell(i + 1, 1), i % 3, Map.of(Resource.WOOD, 13L, Resource.STONE, 7L), 2);
            b.addSearchPlace("search" + i, new Cell(i + 1, -1), Map.of(Resource.WOOD, 20L, Resource.STONE, 8L));
            b.putWeepTarget(new Cell(i + 1, 2), i % 3);
        }
        long elapsed = 0; int steps = 2400; int violations = 0;
        for (int i = 0; i < steps; i++) {
            // The fake game reports one cell of actual movement per step, never alters cargo.
            for (var e : b.orders().entrySet()) {
                Order order = e.getValue(); if (order.target() == null || order.action() == Action.WAIT) continue;
                Cell from = b.workerState(e.getKey()).cell(), to = order.target();
                if (!from.equals(to)) b.setCell(e.getKey(), new Cell(from.x() + Integer.compare(to.x(), from.x()), from.z() + (from.x() == to.x() ? Integer.compare(to.z(), from.z()) : 0)));
            }
            if (i % 137 == 0) b.reportDanger(new UUID(1, i % 20));
            if (i == 100) w.unsafe.add(new Cell(1, 1)); if (i == 200) w.unsafe.clear();
            if (i == 300) w.block(H, new Cell(2, 1)); if (i == 400) w.blocked.clear();
            long start = System.nanoTime(); b.tick(.25, w); elapsed += System.nanoTime() - start;
            if (!b.totalResources().equals(b.introducedResources())) violations++;
            if (i % 173 == 0) b = WorkBrain.restore(b.snapshot());
        }
        equal("long simulation resource violations", violations, 0);
        long completed = b.snapshot().builds().values().stream().filter(BuildState::completed).count();
        equal("all ten constructions completed", completed, 10L);
        equal("four weepers working", b.activeWeepers().size(), 4);
        conserved("simulation final resources", b);
        System.out.printf(Locale.ROOT, "BENCHMARK workers=20 builds=10 searches=10 steps=%d mean_ms=%.6f completed=%d%n", steps, elapsed / 1e6 / steps, completed);
    }
}
