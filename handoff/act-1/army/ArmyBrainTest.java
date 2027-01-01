package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.ArmyBrain.*;
import com.snowikss.fadedworld.act1.SkillBrain.Skill;
import com.snowikss.fadedworld.act1.TerritoryBrain.Cell;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class ArmyBrainTest {
    private static final Cell HALL = new Cell(0, 0);
    private static final Cell A = new Cell(1, 0), B = new Cell(2, 0), C = new Cell(3, 0);
    private static final UUID F1 = id(1), F2 = id(2), P1 = id(11), P2 = id(12), E1 = id(21), E2 = id(22);
    private int passed;

    private static final class TestWorld implements World {
        final Set<Cell> blocked = new HashSet<>();
        final Map<Cell, List<EnemySighting>> sightings = new HashMap<>();
        final List<Cell> scanned = new ArrayList<>();
        public boolean reachable(Cell from, Cell to) { return !blocked.contains(to); }
        public Collection<EnemySighting> scan(Cell cell) {
            scanned.add(cell); return sightings.getOrDefault(cell, List.of());
        }
    }

    public static void main(String[] args) {
        ArmyBrainTest t = new ArmyBrainTest();
        t.training(); t.sweep(); t.combatAndDeath(); t.recruitment(); t.snapshot(); t.validation();
        t.longSimulation();
        System.out.printf("OK total=%d passed=%d failed=0%n", t.passed, t.passed);
    }

    private static UUID id(long n) { return new UUID(0, n); }
    private static EnemySighting mob(UUID id, Cell cell) { return new EnemySighting(id, cell, 20, false); }
    private static EnemySighting boss(UUID id, Cell cell) { return new EnemySighting(id, cell, 200, true); }
    private static ArmyBrain fresh() { return new ArmyBrain(HALL); }
    private void check(String name, boolean value) {
        if (!value) throw new AssertionError(name); passed++;
    }
    private void eq(String name, Object expected, Object actual) {
        check(name + " expected=" + expected + " actual=" + actual, Objects.equals(expected, actual));
    }
    private void rejects(String name, Runnable r) {
        try { r.run(); } catch (IllegalArgumentException expected) { passed++; return; }
        throw new AssertionError("Expected rejection: " + name);
    }
    private ArmyBrain fighters(UUID... ids) {
        ArmyBrain b = fresh();
        for (UUID id : ids) {
            check("add fighter as worker", b.addResident(id, HALL));
            check("begin training", b.trainAsFighter(id));
        }
        b.tick(b.settings().fighterTrainingTicks(), new TestWorld());
        for (UUID id : ids) check("trained fighter available", b.canFight(id));
        return b;
    }

    private void training() {
        TestWorld w = new TestWorld(); SkillBrain skills = new SkillBrain();
        skills.addResident(F1); skills.addExperience(F1, Skill.WOODCUTTING, 300);
        ArmyBrain b = new ArmyBrain(HALL, skills); b.registerResident(F1, A);
        eq("registered existing resident once", 1, skills.residentCount());
        check("initially worker", b.canWork(F1)); check("worker cannot fight", !b.canFight(F1));
        eq("worker order", Action.WORK, b.order(F1, w).action());
        check("train only at hall", !b.trainAsFighter(F1)); b.setCell(F1, HALL);
        check("start training", b.trainAsFighter(F1));
        check("cannot work during training", !b.canWork(F1)); check("cannot fight during training", !b.canFight(F1));
        check("cannot restart training", !b.trainAsFighter(F1));
        eq("training order", new Order(Action.TRAIN, HALL, null, 0), b.order(F1, w));
        long duration = b.settings().fighterTrainingTicks();
        b.tick(duration - 1, w); eq("one tick remaining", 1L, b.residentState(F1).trainingTicksRemaining());
        b.setCell(F1, A); b.tick(duration, w); eq("training pauses away", 1L, b.residentState(F1).trainingTicksRemaining());
        b.setCell(F1, HALL);
        eq("training event", List.of(F1), b.tick(1, w).trained());
        check("fighter cannot work", !b.canWork(F1)); check("fighter can fight", b.canFight(F1));
        eq("fighter idle", Action.IDLE, b.order(F1, w).action());
        eq("civilian experience preserved", 300L, skills.experience(F1, Skill.WOODCUTTING));
        skills.addExperience(F1, Skill.SWORD, 170);
        long mission = b.startCapture(List.of(A), List.of(F1));
        check("assigned fighter cannot retrain", !b.trainAsWorker(F1));
        check("cancel active", b.cancelCapture(mission)); check("no second cancel", !b.cancelCapture(mission));
        check("train back", b.trainAsWorker(F1)); check("back training no combat", !b.canFight(F1));
        b.tick(b.settings().workerTrainingTicks(), w);
        check("worker again", b.canWork(F1)); eq("combat XP preserved on retraining", 170L, skills.experience(F1, Skill.SWORD));
        check("same id and slot", skills.containsResident(F1) && skills.residentCount() == 1);
    }

    private void sweep() {
        ArmyBrain b = fighters(F1, F2); TestWorld w = new TestWorld();
        w.sightings.put(A, List.of(mob(E2, A), mob(E1, A))); w.blocked.add(B);
        long m = b.startCapture(List.of(C, B, A), List.of(F2, F1));
        eq("deterministic sorted target", new Order(Action.MOVE_TO_SCAN, A, null, m), b.order(F1, w));
        b.tick(1000, w); eq("no scan before arrival", List.of(), w.scanned);
        b.setCell(F2, A); eq("scan order after arriving", Action.SCAN, b.order(F2, w).action());
        b.tick(1, w); eq("only visited A", Set.of(A), b.capture().scanned());
        eq("all enemies in cell discovered", Set.of(E1, E2), b.capture().foundEnemies());
        eq("both focus same enemy", E1, b.order(F1, w).enemyId()); eq("arrived attacks", Action.ATTACK, b.order(F2, w).action());
        check("fighter hit", b.damageByFighter(m, F2, E1, 8)); check("player hit", b.damageByPlayer(P1, E1, 12));
        eq("enemy defeated by combined damage", EnemyStatus.DEFEATED, b.enemyState(E1).status());
        check("second player can fight too", b.damageByPlayer(P2, E2, 20));
        check("duplicate damage after defeat ignored", !b.damageByPlayer(P2, E2, 20));
        eq("skip blocked B temporarily", C, b.order(F1, w).target()); b.setCell(F1, C); b.tick(1, w);
        eq("unreachable B not counted", Set.of(A, C), b.capture().scanned());
        eq("route blocked reason", Action.WAIT_ROUTE, b.order(F1, w).action());
        eq("not cleared", CaptureStatus.ACTIVE, b.capture().status());
        // A new sighting in a previously scanned cell still belongs to this mission.
        UUID late = id(23); b.observeEnemy(mob(late, A));
        check("late enemy tracked", b.capture().foundEnemies().contains(late));
        b.observeEnemy(mob(late, new Cell(8, 0))); eq("moving enemy remains tracked", late, b.order(F1, w).enemyId());
        b.damageByPlayer(P1, late, 20);
        w.blocked.clear(); b.setCell(F1, B);
        TickResult done = b.tick(1, w);
        eq("full coverage", Set.of(A, B, C), b.capture().scanned());
        eq("cleared result", CaptureStatus.CLEARED, done.finishedCapture().status());
        eq("all cells scanned exactly once", List.of(A, C, B), w.scanned);
        eq("squad released", Set.of(), b.capture().members()); eq("idle after mission", Action.IDLE, b.order(F1, w).action());
        check("old fighter hit ignored", !b.damageByFighter(m, F1, E1, 1));
        eq("no repeated completion", null, b.tick(1, w).finishedCapture());
        long next = b.startCapture(List.of(A), List.of(F1)); check("mission id grows", next > m);
        check("stale cancel cannot cancel new mission", !b.cancelCapture(m));
        b.setCell(F1, A); b.tick(1, w);
        eq("stale world sighting not resurrected", EnemyStatus.DEFEATED, b.enemyState(E1).status());
        eq("second sweep clears", CaptureStatus.CLEARED, b.capture().status());
    }

    private void combatAndDeath() {
        ArmyBrain b = fighters(F1, F2); TestWorld w = new TestWorld();
        b.observeEnemy(mob(E1, A)); b.observeEnemy(boss(E2, B));
        long m = b.startCapture(List.of(A, B), List.of(F1, F2));
        b.damageByFighter(m, F1, E1, 19); b.damageByPlayer(P1, E2, 199);
        eq("normal near death", 1.0, b.enemyState(E1).health()); eq("boss near death", 1.0, b.enemyState(E2).health());
        b.observeEnemy(mob(E1, A)); eq("scan does not heal", 1.0, b.enemyState(E1).health());
        check("repel normal", b.reportRepelled(E1)); check("repel boss", b.reportRepelled(E2));
        eq("normal full health", 20.0, b.enemyState(E1).health()); eq("boss full health", 200.0, b.enemyState(E2).health());
        eq("repelled remains hostile", EnemyStatus.HOSTILE, b.enemyState(E2).status());
        for (Skill s : Skill.values()) b.skills().addExperience(F1, s, 321);
        b.skills().addExperience(F2, Skill.SWORD, 77);
        b.setCell(F1, A); check("dispersion accepted", b.reportFallen(F1));
        eq("fighter returns hall", HALL, b.residentState(F1).cell());
        eq("still fighter", Role.FIGHTER, b.residentState(F1).role());
        eq("one full day", 24000L, b.skills().restTicksRemaining(F1));
        eq("still occupies slot", 2, b.skills().residentCount());
        for (Skill s : Skill.values()) eq("skill after death " + s, s.isCombat() ? 0L : 321L, b.skills().experience(F1, s));
        eq("other fighter unaffected", 77L, b.skills().experience(F2, Skill.SWORD));
        eq("squad continues without fallen", Set.of(F2), b.capture().members());
        eq("rest order", Action.REST, b.order(F1, w).action()); check("resting cannot hit", !b.damageByFighter(m, F1, E1, 1));
        b.tick(1, w); check("duplicate dispersion ignored", !b.reportFallen(F1));
        eq("duplicate does not reset rest", 23999L, b.skills().restTicksRemaining(F1));
        b.reportFallen(F2); eq("last death fails mission", CaptureStatus.FAILED, b.capture().status());
        rejects("resting cannot join squad", () -> b.startCapture(List.of(A), List.of(F1)));
        b.tick(23998, w); check("not ready before day", !b.canFight(F1)); b.tick(1, w);
        check("exact day ready", b.canFight(F1)); check("second fighter still resting", !b.canFight(F2));
        b.tick(1, w); check("second fighter ready", b.canFight(F2));
        long n = b.startCapture(List.of(A), List.of(F1)); check("withdraw", b.withdraw(n, F1));
        eq("last withdrawal fails", CaptureStatus.FAILED, b.capture().status());
        check("withdrawal does not forget or rest", b.canFight(F1));
    }

    private void recruitment() {
        ArmyBrain b = fresh(); TestWorld w = new TestWorld();
        for (int i = 1; i <= 6; i++) check("fill village", b.addResident(id(i), HALL));
        eq("initial limit", 6, b.skills().residentLimit()); check("cannot exceed cap", !b.addResident(id(7), HALL));
        b.observeEnemy(mob(E1, A)); b.observeEnemy(boss(E2, B));
        check("full village cannot recruit", !b.pacifyEnemy(E1));
        eq("peaceful waits", EnemyStatus.PACIFIED, b.enemyState(E1).status());
        b.damageByPlayer(P1, E2, 200); check("pacify defeated boss at full cap", !b.pacifyEnemy(E2));
        eq("pacified boss full health", 200.0, b.enemyState(E2).health());
        check("peaceful immune to hostile damage", !b.damageByPlayer(P1, E1, 1));
        eq("no recruit until slot", List.of(), b.tick(1, w).recruited());
        b.removeResident(id(1)); eq("first waiting enemy recruited", List.of(E1), b.tick(1, w).recruited());
        check("new resident civilian", b.canWork(E1)); eq("new resident hall", HALL, b.residentState(E1).cell());
        check("single recruitment", !b.pacifyEnemy(E1)); eq("cap still respected", 6, b.skills().residentCount());
        b.skills().setVillageLevel(2); eq("upgrade cap", 8, b.skills().residentLimit());
        eq("second recruited after upgrade", List.of(E2), b.tick(1, w).recruited());
        eq("recruit uses skill system", 7, b.skills().residentCount());
        for (Skill s : Skill.values()) eq("new skill starts at zero", 0L, b.skills().experience(E2, s));
        b.observeEnemy(boss(E2, B)); eq("stale observation ignored", EnemyStatus.RECRUITED, b.enemyState(E2).status());
        b.removeResident(E2); check("removed recruit cannot duplicate", !b.tryRecruit(E2));
        UUID instant = id(30); b.observeEnemy(mob(instant, C)); check("immediate recruitment if space", b.pacifyEnemy(instant));
        eq("new recruit status", EnemyStatus.RECRUITED, b.enemyState(instant).status());
    }

    private void snapshot() {
        ArmyBrain b = fighters(F1, F2); TestWorld w = new TestWorld();
        b.observeEnemy(boss(E1, B)); long m = b.startCapture(List.of(A, B), List.of(F1, F2));
        b.damageByPlayer(P1, E1, 33); b.reportFallen(F2); b.tick(17, w);
        b.addResident(id(3), HALL); b.trainAsFighter(id(3)); b.tick(20, w);
        b.setCell(F1, B); b.damageByFighter(m, F1, E1, 7);
        Snapshot saved = b.snapshot(); ArmyBrain copy = ArmyBrain.restore(saved);
        eq("exact roundtrip", saved, copy.snapshot());
        SkillBrain shared = SkillBrain.restore(saved.skills()); ArmyBrain sharedCopy = ArmyBrain.restore(saved, shared);
        check("shared SkillBrain identity", shared == sharedCopy.skills());
        eq("exact shared roundtrip", saved, sharedCopy.snapshot());
        rejects("mismatched SkillBrain restore", () -> ArmyBrain.restore(saved, new SkillBrain()));
        eq("partial boss health", 160.0, copy.enemyState(E1).health());
        eq("partial rest", 23963L, copy.skills().restTicksRemaining(F2));
        eq("partial training", 1180L, copy.residentState(id(3)).trainingTicksRemaining());
        for (ArmyBrain x : List.of(b, copy)) {
            x.damageByFighter(m, F1, E1, 160); x.setCell(F1, A); x.tick(1, w);
        }
        eq("same scanned progress", b.snapshot(), copy.snapshot());
        b.setCell(F1, B); copy.setCell(F1, B);
        eq("same completion event", b.tick(1, w), copy.tick(1, w));
        eq("same continuation", b.snapshot(), copy.snapshot());
        eq("old snapshot unchanged", saved, ArmyBrain.restore(saved).snapshot());
        try { saved.residents().clear(); throw new AssertionError("mutable residents"); }
        catch (UnsupportedOperationException expected) { passed++; }
        try { saved.capture().area().clear(); throw new AssertionError("mutable area"); }
        catch (UnsupportedOperationException expected) { passed++; }
    }

    private void validation() {
        ArmyBrain b = fighters(F1); TestWorld w = new TestWorld();
        Snapshot initial = b.snapshot();
        rejects("duplicate resident", () -> b.addResident(F1, HALL));
        rejects("unknown existing resident", () -> b.registerResident(F2, HALL));
        rejects("empty area", () -> b.startCapture(List.of(), List.of(F1)));
        rejects("duplicate area cells", () -> b.startCapture(List.of(A, A), List.of(F1)));
        rejects("empty squad", () -> b.startCapture(List.of(A), List.of()));
        rejects("duplicate fighter", () -> b.startCapture(List.of(A), List.of(F1, F1)));
        rejects("unknown fighter", () -> b.startCapture(List.of(A), List.of(F2)));
        rejects("negative tick", () -> b.tick(-1, w));
        rejects("missing world", () -> b.tick(1, null));
        rejects("enemy id collision", () -> b.observeEnemy(mob(F1, A)));
        rejects("invalid enemy health", () -> new EnemySighting(E1, A, Double.NaN, false));
        eq("zero tick no progress", new TickResult(List.of(), List.of(), null), b.tick(0, w));
        eq("invalid inputs leave state intact", initial, b.snapshot());
        long m = b.startCapture(List.of(A), List.of(F1)); b.observeEnemy(mob(E1, A));
        Snapshot fighting = b.snapshot();
        rejects("cannot overwrite active mission", () -> b.startCapture(List.of(B), List.of(F1)));
        rejects("negative damage", () -> b.damageByPlayer(P1, E1, -1));
        rejects("infinite damage", () -> b.damageByFighter(m, F1, E1, Double.POSITIVE_INFINITY));
        rejects("enemy type cannot change", () -> b.observeEnemy(boss(E1, A)));
        check("wrong mission hit ignored", !b.damageByFighter(m + 1, F1, E1, 5));
        check("outsider cannot issue fighter hit", !b.damageByFighter(m, F2, E1, 5));
        eq("invalid combat inputs unchanged", fighting, b.snapshot());
        rejects("invalid cleared snapshot", () -> new Snapshot(fighting.settings(), HALL, fighting.skills(),
                fighting.residents(), fighting.enemies(), new CaptureState(m, CaptureStatus.CLEARED,
                Set.of(A), Set.of(A), Set.of(), Set.of(E1)), m));
        ArmyBrain custom = new ArmyBrain(new Settings(2, 3, 1, 1), HALL, new SkillBrain());
        custom.addResident(F1, HALL); custom.trainAsFighter(F1); custom.tick(2, w);
        rejects("configured area maximum", () -> custom.startCapture(List.of(A, B), List.of(F1)));
        custom.startCapture(List.of(A), List.of(F1)); custom.removeResident(F1);
        eq("removal fails active squad", CaptureStatus.FAILED, custom.capture().status());
    }

    private void longSimulation() {
        ArmyBrain b = fighters(F1, F2); TestWorld w = new TestWorld();
        List<Cell> area = new ArrayList<>();
        for (int x = 1; x <= 8; x++) for (int z = -4; z < 4; z++) area.add(new Cell(x, z));
        for (int mission = 0; mission < 30; mission++) {
            w.sightings.clear(); w.scanned.clear();
            UUID enemy = id(1000 + mission); Cell cell = area.get(mission % area.size());
            w.sightings.put(cell, List.of(mob(enemy, cell)));
            long m = b.startCapture(area, List.of(F1, F2));
            int steps = 0;
            while (b.capture().status() == CaptureStatus.ACTIVE && steps++ < area.size() * 3) {
                Order o = b.order(F1, w);
                if (o.target() != null) b.setCell(F1, o.target());
                if (o.enemyId() != null) b.damageByFighter(m, F1, o.enemyId(), 20);
                b.tick(1, w);
                if (steps % 11 == 0) b = ArmyBrain.restore(b.snapshot());
            }
            eq("simulation cleared " + mission, CaptureStatus.CLEARED, b.capture().status());
            eq("simulation scan coverage " + mission, area.size(), w.scanned.size());
            eq("simulation enemy neutralized " + mission, EnemyStatus.DEFEATED, b.enemyState(enemy).status());
            eq("simulation population constant " + mission, 2, b.skills().residentCount());
        }
        System.out.println("SIMULATION captures=30 cells_per_capture=64");
    }
}
