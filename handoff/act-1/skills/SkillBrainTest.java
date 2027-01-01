package com.snowikss.fadedworld.act1;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.snowikss.fadedworld.act1.SkillBrain.Activity;
import com.snowikss.fadedworld.act1.SkillBrain.ResidentState;
import com.snowikss.fadedworld.act1.SkillBrain.Settings;
import com.snowikss.fadedworld.act1.SkillBrain.Skill;
import com.snowikss.fadedworld.act1.SkillBrain.SkillProgress;
import com.snowikss.fadedworld.act1.SkillBrain.Snapshot;

public final class SkillBrainTest {
    private final UUID a = new UUID(0, 1);
    private final UUID b = new UUID(0, 2);
    private final UUID missing = new UUID(0, 999);
    private int passed, failed;

    public static void main(String[] args) {
        SkillBrainTest test = new SkillBrainTest();
        try {
            test.populationRules();
            test.experienceRules();
            test.deathRules();
            test.restRules();
            test.snapshotRules();
            test.determinismRules();
            test.overflowRules();
            test.inputRules();
        } catch (Throwable t) {
            test.failed++;
            System.out.println("FAIL unexpected exception");
            t.printStackTrace(System.out);
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n",
                test.failed == 0 ? "OK" : "FAIL", test.passed + test.failed, test.passed, test.failed);
        if (test.failed != 0) System.exit(1);
    }

    private void check(String name, boolean ok, String details) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "OK " : "FAIL ") + name + details);
    }
    private void equal(String name, long actual, long expected) {
        check(name, actual == expected, ": actual=" + actual + " expected=" + expected);
    }
    private void equal(String name, Object actual, Object expected) {
        boolean ok = expected.equals(actual);
        check(name, ok, ok ? "" : ": actual=" + actual + " expected=" + expected);
    }
    private void yes(String name, boolean actual) { check(name, actual, ""); }
    private void no(String name, boolean actual) { yes(name, !actual); }
    private void rejects(String name, Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
            no(name + " (no exception)", true);
        } catch (RuntimeException e) {
            check(name, type.isInstance(e), ": actual=" + e.getClass().getSimpleName()
                    + " expected=" + type.getSimpleName());
        }
    }
    private void rejects(String name, Runnable action) {
        rejects(name, IllegalArgumentException.class, action);
    }
    private SkillBrain oneResident() {
        SkillBrain t = new SkillBrain();
        if (!t.addResident(a)) throw new AssertionError("Fixture full");
        return t;
    }
    private SkillBrain trainedResident() {
        SkillBrain t = oneResident();
        for (Skill s : Skill.values()) t.addExperience(a, s, 275 + 10L * s.ordinal());
        return t;
    }

    private void populationRules() {
        SkillBrain t = new SkillBrain();
        equal("initial village level", t.villageLevel(), 1);
        equal("initial population", t.residentCount(), 0);
        equal("initial limit", t.residentLimit(), 6);
        equal("initial free slots", t.availableResidentSlots(), 6);
        for (int i = 1; i <= 6; i++) yes("admit initial resident " + i, t.addResident(new UUID(0, i)));
        equal("population exactly at limit", t.residentCount(), 6);
        equal("no available slots", t.availableResidentSlots(), 0);
        no("village is full", t.canAddResident());
        Snapshot full = t.snapshot();
        no("seventh resident rejected", t.addResident(new UUID(0, 7)));
        equal("full village unchanged", t.snapshot(), full);
        rejects("duplicate resident rejected even when full", () -> t.addResident(a));
        t.recordDeath(a, Activity.OTHER);
        equal("death does not free a slot", t.residentCount(), 6);
        yes("dead resident retains identity", t.containsResident(a));
        yes("permanent removal succeeds", t.removeResident(a));
        no("second removal is harmless", t.removeResident(a));
        no("removed resident absent", t.containsResident(a));
        equal("removal frees slot", t.availableResidentSlots(), 1);
        yes("can refill slot", t.addResident(a));
        no("newly admitted resident not resting", t.isResting(a));
        for (int level = 1; level <= 10; level++) {
            t.setVillageLevel(level);
            equal("limit at village level " + level, t.residentLimit(), Math.min(20, 6 + 2 * (level - 1)));
        }
        for (int i = 7; i <= 20; i++) yes("admit upgraded resident " + i, t.addResident(new UUID(0, i)));
        no("twenty first resident rejected", t.addResident(new UUID(0, 21)));
        equal("maximum resident count", t.residentCount(), 20);
        t.setVillageLevel(Integer.MAX_VALUE);
        equal("limit saturates at twenty", t.residentLimit(), 20);
        equal("query limit at earlier level", t.residentLimitAtLevel(2), 8);
        equal("query does not change level", t.villageLevel(), Integer.MAX_VALUE);
        rejects("village cannot downgrade", () -> t.setVillageLevel(8));
        SkillBrain custom = new SkillBrain(new Settings(3, 2, 3, 9, 20, 10, 80));
        equal("custom start level", custom.villageLevel(), 3);
        equal("custom start limit", custom.residentLimit(), 2);
        custom.setVillageLevel(4);
        equal("custom capacity increment", custom.residentLimit(), 5);
        custom.setVillageLevel(6);
        equal("custom limit clamps", custom.residentLimit(), 9);
        rejects("cannot query below configured initial level", () -> custom.residentLimitAtLevel(2));
        SkillBrain extreme = new SkillBrain(new Settings(1, 1, Integer.MAX_VALUE,
                Integer.MAX_VALUE, 1, 1, 1));
        extreme.setVillageLevel(Integer.MAX_VALUE);
        equal("capacity calculation cannot overflow int", extreme.residentLimit(), Integer.MAX_VALUE);
    }

    private void experienceRules() {
        SkillBrain t = oneResident();
        for (Skill skill : Skill.values()) {
            equal("new resident zero XP " + skill, t.experience(a, skill), 0);
            equal("new resident zero level " + skill, t.level(a, skill), 0);
            equal("first level cost " + skill, t.progress(a, skill).nextLevelCost(), 100);
        }
        t.addExperience(a, Skill.WOODCUTTING, 99);
        equal("one XP before threshold", t.progress(a, Skill.WOODCUTTING), new SkillProgress(0, 99, 99, 100));
        equal("one XP remaining", t.progress(a, Skill.WOODCUTTING).experienceToNextLevel(), 1);
        t.addExperience(a, Skill.WOODCUTTING, 1);
        equal("first threshold exact", t.progress(a, Skill.WOODCUTTING), new SkillProgress(1, 100, 0, 150));
        t.addExperience(a, Skill.WOODCUTTING, 149);
        equal("second threshold not yet reached", t.level(a, Skill.WOODCUTTING), 1);
        t.addExperience(a, Skill.WOODCUTTING, 1);
        equal("second threshold exact", t.progress(a, Skill.WOODCUTTING), new SkillProgress(2, 250, 0, 200));
        t.addExperience(a, Skill.WOODCUTTING, 475);
        equal("large award crosses multiple levels", t.progress(a, Skill.WOODCUTTING), new SkillProgress(4, 725, 25, 300));
        equal("remaining XP to next level", t.progress(a, Skill.WOODCUTTING).experienceToNextLevel(), 275);
        for (Skill skill : Skill.values()) {
            if (skill == Skill.WOODCUTTING) continue;
            equal("unrelated skill unchanged " + skill, t.experience(a, skill), 0);
            t.addExperience(a, skill, 250);
            equal("independent skill level " + skill, t.level(a, skill), 2);
        }
        yes("second resident admitted", t.addResident(b));
        t.addExperience(b, Skill.WOODCUTTING, 15);
        equal("second resident independent XP", t.experience(b, Skill.WOODCUTTING), 15);
        equal("first resident XP preserved", t.experience(a, Skill.WOODCUTTING), 725);
        Snapshot before = t.snapshot();
        t.addExperience(a, Skill.WOODCUTTING, 0);
        t.tick(24000);
        equal("zero award and elapsed time grant no XP", t.snapshot(), before);
        SkillBrain custom = new SkillBrain(new Settings(1, 6, 2, 20, 10, 7, 20));
        custom.addResident(a);
        custom.addExperience(a, Skill.SMITHING, 51);
        equal("custom third threshold", custom.progress(a, Skill.SMITHING), new SkillProgress(3, 51, 0, 31));
    }

    private void deathRules() {
        for (Activity activity : Activity.values()) {
            SkillBrain t = trainedResident();
            t.addResident(b);
            t.addExperience(b, Skill.SWORD, 450);
            ResidentState before = t.residentState(a), other = t.residentState(b);
            t.recordDeath(a, activity);
            for (Skill skill : Skill.values()) {
                boolean forgotten = switch (activity) {
                    case WOODCUTTING -> skill == Skill.WOODCUTTING;
                    case STONEWORK -> skill == Skill.STONEWORK;
                    case SMITHING -> skill == Skill.SMITHING;
                    case COMBAT -> skill == Skill.SWORD || skill == Skill.BOW || skill == Skill.COMBAT_HEALTH;
                    case OTHER -> false;
                };
                equal(activity + " death XP " + skill, t.experience(a, skill),
                        forgotten ? 0L : before.experience().get(skill).longValue());
                if (forgotten) {
                    equal(activity + " forgotten level " + skill, t.level(a, skill), 0);
                    equal(activity + " forgotten partial XP " + skill, t.progress(a, skill).experienceIntoLevel(), 0);
                }
            }
            equal(activity + " rest begins", t.restTicksRemaining(a), 24000);
            no(activity + " cannot fight", t.canFight(a));
            equal(activity + " other resident unchanged", t.residentState(b), other);
            equal(activity + " population unchanged", t.residentCount(), 2);
        }
        SkillBrain t = trainedResident();
        t.recordDeath(a, Activity.WOODCUTTING);
        t.addExperience(a, Skill.WOODCUTTING, 100);
        equal("forgotten skill can be learned again", t.level(a, Skill.WOODCUTTING), 1);
        t.recordDeath(a, Activity.WOODCUTTING);
        equal("repeated work death resets relearned skill", t.level(a, Skill.WOODCUTTING), 0);
        t.recordDeath(a, Activity.COMBAT);
        equal("combat death during rest still forgets combat", t.level(a, Skill.SWORD), 0);
    }

    private void restRules() {
        SkillBrain t = trainedResident();
        t.addResident(b);
        yes("healthy resident can fight", t.canFight(a));
        t.recordDeath(a, Activity.OTHER);
        yes("death starts rest", t.isResting(a));
        yes("other resident can fight", t.canFight(b));
        Snapshot before = t.snapshot();
        for (Skill skill : Skill.values()) if (skill.isCombat())
            rejects("combat XP blocked during rest " + skill, IllegalStateException.class,
                    () -> t.addExperience(a, skill, 1));
        t.addExperience(a, Skill.SWORD, 0);
        t.tick(0);
        equal("blocked actions and zero tick preserve state", t.snapshot(), before);
        t.addExperience(a, Skill.SMITHING, 10);
        equal("civilian XP allowed during rest", t.experience(a, Skill.SMITHING),
                before.residents().get(a).experience().get(Skill.SMITHING).longValue() + 10);
        t.tick(23999);
        equal("one tick of rest remains", t.restTicksRemaining(a), 1);
        no("cannot fight one tick before recovery", t.canFight(a));
        t.tick(1);
        equal("exact day completes rest", t.restTicksRemaining(a), 0);
        no("no longer resting", t.isResting(a));
        yes("combat allowed immediately after rest", t.canFight(a));
        t.addExperience(a, Skill.BOW, 1);
        equal("combat XP allowed after rest", t.experience(a, Skill.BOW),
                before.residents().get(a).experience().get(Skill.BOW).longValue() + 1);
        t.recordDeath(a, Activity.OTHER);
        t.tick(10000);
        t.recordDeath(b, Activity.OTHER);
        t.tick(5000);
        equal("first resident independent rest", t.restTicksRemaining(a), 9000);
        equal("second resident independent rest", t.restTicksRemaining(b), 19000);
        t.recordDeath(a, Activity.OTHER);
        equal("another death resets full day", t.restTicksRemaining(a), 24000);
        equal("another death leaves other timer", t.restTicksRemaining(b), 19000);
        t.tick(Long.MAX_VALUE);
        equal("large tick clamps first timer", t.restTicksRemaining(a), 0);
        equal("large tick clamps second timer", t.restTicksRemaining(b), 0);
        SkillBrain custom = new SkillBrain(new Settings(1, 6, 2, 20, 100, 50, 3));
        custom.addResident(a);
        custom.recordDeath(a, Activity.OTHER);
        custom.tick(2);
        no("custom rest not finished early", custom.canFight(a));
        custom.tick(1);
        yes("custom rest ends exactly", custom.canFight(a));
    }

    private void snapshotRules() {
        SkillBrain original = trainedResident();
        original.setVillageLevel(4);
        original.addResident(b);
        original.addExperience(b, Skill.BOW, 249);
        original.recordDeath(a, Activity.SMITHING);
        original.tick(12345);
        Snapshot save = original.snapshot();
        SkillBrain restored = SkillBrain.restore(save);
        equal("snapshot round trip", restored.snapshot(), save);
        equal("restored village level", restored.villageLevel(), 4);
        equal("restored population limit", restored.residentLimit(), 12);
        equal("restored remaining rest", restored.restTicksRemaining(a), 11655);
        equal("restored partial skill", restored.progress(b, Skill.BOW), new SkillProgress(1, 249, 149, 150));
        no("restored combat ban", restored.canFight(a));
        for (SkillBrain t : List.of(original, restored)) {
            t.tick(11655);
            t.addExperience(a, Skill.SWORD, 1000);
            t.addExperience(b, Skill.BOW, 1);
            t.recordDeath(b, Activity.COMBAT);
            t.setVillageLevel(5);
            t.addResident(new UUID(0, 3));
            t.tick(27);
        }
        equal("identical continuation after restore", original.snapshot(), restored.snapshot());
        equal("original save remains unchanged", SkillBrain.restore(save).snapshot(), save);
        restored.removeResident(a);
        yes("restore and original independent", original.containsResident(a));
        rejects("snapshot resident map immutable", UnsupportedOperationException.class,
                () -> save.residents().clear());
        rejects("snapshot skill map immutable", UnsupportedOperationException.class,
                () -> save.residents().get(a).experience().put(Skill.BOW, 0L));
        rejects("resident ID list immutable", UnsupportedOperationException.class,
                () -> original.residentIds().clear());
        EnumMap<Skill, Long> xp = new EnumMap<>(Skill.class);
        xp.putAll(save.residents().get(a).experience());
        ResidentState external = new ResidentState(xp, 42);
        xp.put(Skill.WOODCUTTING, 999L);
        equal("resident state defensive copy", external.experience().get(Skill.WOODCUTTING).longValue(),
                save.residents().get(a).experience().get(Skill.WOODCUTTING).longValue());
        Map<UUID, ResidentState> externalMap = new HashMap<>();
        externalMap.put(a, external);
        Snapshot externalSave = new Snapshot(save.settings(), save.villageLevel(), externalMap);
        externalMap.clear();
        equal("snapshot defensive copy", externalSave.residents().size(), 1);
        SkillBrain custom = new SkillBrain(new Settings(2, 3, 1, 7, 9, 8, 44));
        custom.addResident(a);
        custom.recordDeath(a, Activity.OTHER);
        custom.tick(4);
        SkillBrain customRestored = SkillBrain.restore(custom.snapshot());
        equal("custom settings restored", customRestored.settings(), custom.settings());
        equal("custom rest restored", customRestored.restTicksRemaining(a), 40);
        equal("empty snapshot round trip", SkillBrain.restore(new SkillBrain().snapshot()).snapshot(),
                new SkillBrain().snapshot());
    }

    private void determinismRules() {
        SkillBrain left = new SkillBrain(), right = new SkillBrain();
        left.addResident(a); left.addResident(b);
        right.addResident(b); right.addResident(a);
        for (Skill s : Skill.values()) {
            left.addExperience(a, s, 900);
            right.addExperience(a, s, 300);
            right.addExperience(a, s, 600);
        }
        left.recordDeath(a, Activity.SMITHING);
        right.recordDeath(a, Activity.SMITHING);
        left.tick(24000);
        for (int i = 0; i < 24000; i++) right.tick(1);
        equal("award grouping, insertion order and tick partition independent", left.snapshot(), right.snapshot());
        equal("stable UUID order", right.residentIds(), List.of(a, b));
        equal("stable snapshot UUID order", new ArrayList<>(right.snapshot().residents().keySet()), List.of(a, b));
    }

    // Independent arbitrary-precision reference for boundary cases.
    private static BigInteger threshold(Settings s, long level) {
        BigInteger l = BigInteger.valueOf(level);
        return l.multiply(BigInteger.valueOf(s.firstLevelExperience())).add(l.multiply(l.subtract(BigInteger.ONE))
                .divide(BigInteger.TWO).multiply(BigInteger.valueOf(s.levelExperienceIncrement())));
    }

    private void overflowRules() {
        for (Settings s : List.of(Settings.defaults(), new Settings(1, 1, 1, 1, 1, 1, 1),
                new Settings(1, 1, 1, 1, Integer.MAX_VALUE, Integer.MAX_VALUE, Long.MAX_VALUE),
                new Settings(1, 1, 1, 1, 1, Integer.MAX_VALUE, 1))) {
            SkillBrain t = new SkillBrain(s);
            t.addResident(a);
            t.addExperience(a, Skill.STONEWORK, Long.MAX_VALUE);
            SkillProgress p = t.progress(a, Skill.STONEWORK);
            BigInteger xp = BigInteger.valueOf(Long.MAX_VALUE);
            BigInteger lower = threshold(s, p.level()), upper = threshold(s, p.level() + 1);
            yes("large XP lower threshold fits " + s.firstLevelExperience() + "/" + s.levelExperienceIncrement(), lower.compareTo(xp) <= 0);
            yes("large XP next threshold exceeds total " + s.firstLevelExperience() + "/" + s.levelExperienceIncrement(), upper.compareTo(xp) > 0);
            equal("large XP exact partial progress", p.experienceIntoLevel(), xp.subtract(lower).longValueExact());
            equal("large XP exact next cost", p.nextLevelCost(), upper.subtract(lower).longValueExact());
            equal("large XP exact remaining", p.experienceToNextLevel(), upper.subtract(xp).longValueExact());
            Snapshot before = t.snapshot();
            rejects("XP overflow rejected", () -> t.addExperience(a, Skill.STONEWORK, 1));
            equal("XP overflow preserves state", t.snapshot(), before);
            equal("maximum XP snapshot survives", SkillBrain.restore(before).snapshot(), before);
            t.recordDeath(a, Activity.STONEWORK);
            equal("maximum XP can be forgotten", t.experience(a, Skill.STONEWORK), 0);
            t.tick(Long.MAX_VALUE);
            yes("maximum elapsed ticks completes rest", t.canFight(a));
        }
    }

    private void inputRules() {
        SkillBrain t = trainedResident();
        Snapshot before = t.snapshot();
        rejects("null settings", () -> new SkillBrain(null));
        rejects("null restore", () -> SkillBrain.restore(null));
        rejects("null resident add", () -> t.addResident(null));
        rejects("duplicate resident", () -> t.addResident(a));
        rejects("null resident removal", () -> t.removeResident(null));
        rejects("null contains", () -> t.containsResident(null));
        rejects("unknown resident state", () -> t.residentState(missing));
        rejects("unknown resident rest", () -> t.restTicksRemaining(missing));
        rejects("unknown resident combat query", () -> t.canFight(missing));
        rejects("unknown resident XP", () -> t.addExperience(missing, Skill.BOW, 1));
        rejects("unknown resident death", () -> t.recordDeath(missing, Activity.COMBAT));
        rejects("null skill read", () -> t.experience(a, null));
        rejects("null skill award", () -> t.addExperience(a, null, 1));
        rejects("negative award", () -> t.addExperience(a, Skill.BOW, -1));
        rejects("null activity", () -> t.recordDeath(a, null));
        rejects("negative elapsed ticks", () -> t.tick(-1));
        rejects("invalid village level", () -> t.setVillageLevel(0));
        rejects("invalid level query", () -> t.residentLimitAtLevel(0));
        rejects("invalid initial village level", () -> new Settings(0, 6, 2, 20, 100, 50, 24000));
        rejects("invalid initial population limit", () -> new Settings(1, 0, 2, 20, 100, 50, 24000));
        rejects("maximum below initial", () -> new Settings(1, 6, 2, 5, 100, 50, 24000));
        rejects("nonpositive cap growth", () -> new Settings(1, 6, 0, 20, 100, 50, 24000));
        rejects("zero first level cost", () -> new Settings(1, 6, 2, 20, 0, 50, 24000));
        rejects("nonincreasing XP cost", () -> new Settings(1, 6, 2, 20, 100, 0, 24000));
        rejects("zero rest duration", () -> new Settings(1, 6, 2, 20, 100, 50, 0));
        rejects("null saved experience", () -> new ResidentState(null, 0));
        rejects("missing saved skills", () -> new ResidentState(Map.of(), 0));
        ResidentState state = t.residentState(a);
        rejects("negative saved rest", () -> new ResidentState(state.experience(), -1));
        EnumMap<Skill, Long> badXp = new EnumMap<>(Skill.class);
        badXp.putAll(state.experience());
        badXp.put(Skill.BOW, -1L);
        rejects("negative saved XP", () -> new ResidentState(badXp, 0));
        badXp.put(Skill.BOW, null);
        rejects("null saved XP", () -> new ResidentState(badXp, 0));
        rejects("invalid saved rest duration", () -> new Snapshot(t.settings(), 1,
                Map.of(a, new ResidentState(state.experience(), 24001))));
        rejects("invalid saved village level", () -> new Snapshot(t.settings(), 0, Map.of()));
        rejects("null saved residents", () -> new Snapshot(t.settings(), 1, null));
        rejects("null saved settings", () -> new Snapshot(null, 1, Map.of()));
        Map<UUID, ResidentState> invalid = new HashMap<>();
        invalid.put(null, state);
        rejects("null saved resident ID", () -> new Snapshot(t.settings(), 1, invalid));
        invalid.clear(); invalid.put(a, null);
        rejects("null saved resident state", () -> new Snapshot(t.settings(), 1, invalid));
        invalid.clear();
        for (int i = 0; i < 7; i++) invalid.put(new UUID(0, i), state);
        rejects("saved population over capacity", () -> new Snapshot(t.settings(), 1, invalid));
        equal("all invalid operations preserve state", t.snapshot(), before);
    }
}
