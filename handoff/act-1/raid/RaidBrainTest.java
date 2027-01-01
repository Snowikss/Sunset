package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.RaidBrain.*;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Run with java com.snowikss.fadedworld.act1.RaidBrainTest; no -ea or libraries needed. */
public final class RaidBrainTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);
    private static final long SEED = 88172645463325252L;
    private int passed, failed;

    public static void main(String[] args) {
        RaidBrainTest t = new RaidBrainTest();
        try {
            t.requestRules();
            t.carryRules();
            t.captureRules();
            t.memoryRules();
            t.levelAndAbilityRules();
            t.alarmAndOfflineRules();
            t.snapshotRules();
            t.inputRules();
            t.customSettingsRules();
            t.repeatSimulation();
        } catch (Throwable ex) {
            t.failed++;
            System.out.println("FAIL unexpected exception");
            ex.printStackTrace(System.out);
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n", t.failed == 0 ? "OK" : "FAIL",
                t.passed + t.failed, t.passed, t.failed);
        if (t.failed != 0) System.exit(1);
    }
    private void check(String name, boolean ok) {
        if (ok) passed++;
        else { failed++; System.out.println("FAIL " + name); }
    }
    private void yes(String name, boolean actual) { check(name, actual); }
    private void no(String name, boolean actual) { check(name, !actual); }
    private void eq(String name, Object actual, Object expected) {
        boolean ok = java.util.Objects.equals(actual, expected);
        check(name, ok);
        if (!ok) System.out.println("  actual=" + actual + " expected=" + expected);
    }
    private void near(String name, double actual, double expected) {
        boolean ok = Double.isFinite(actual) && Math.abs(actual - expected) <= 1e-8;
        check(name, ok);
        if (!ok) System.out.println("  actual=" + actual + " expected=" + expected);
    }
    private void rejects(String name, Runnable action) {
        try { action.run(); no(name, true); }
        catch (IllegalArgumentException expected) { yes(name, true); }
    }
    private void immutable(String name, Runnable action) {
        try { action.run(); no(name, true); }
        catch (UnsupportedOperationException expected) { yes(name, true); }
    }
    private RaidBrain brain() {
        RaidBrain b = new RaidBrain(SEED);
        b.addPlayer(A); b.addPlayer(B); b.addPlayer(C);
        b.setOnline(A, true); b.setOnline(B, true);
        return b;
    }
    private long start(RaidBrain b, Set<UUID> party, double territory, Map<String, Loot> loot) {
        long id = b.requestRaid(A, party, territory);
        for (UUID player : new java.util.TreeSet<>(party)) b.confirmRaid(id, player);
        b.initializeLoot(id, loot);
        return id;
    }
    private static Loot item(long weight) { return new Loot("wood", 3, weight); }
    private static LootStatus status(RaidBrain b, String id) { return b.raid().loot().get(id).status(); }
    private static DeliveryKey key(long raid, String loot) { return new DeliveryKey(raid, loot); }

    private void requestRules() {
        RaidBrain b = brain();
        yes("initial world running", b.worldRunning()); yes("initial village running", b.villageRunning());
        no("no initial raid", b.raidActive()); eq("no initial raid record", b.raid(), null);
        near("zero territory difficulty", b.difficultyAt(0), 1);
        near("half territory difficulty", b.difficultyAt(0.5), 2.5);
        near("full territory difficulty", b.difficultyAt(1), 4);
        long id = b.requestRaid(A, Set.of(A, B), 0.5);
        yes("request does not start raid", b.villageRunning()); no("must confirm", b.raidActive());
        no("first confirmation waits", b.confirmRaid(id, A));
        no("duplicate confirmation waits", b.confirmRaid(id, A));
        eq("only one confirmation", b.request().confirmed(), Set.of(A));
        Snapshot pending = b.snapshot();
        rejects("cannot start second request", () -> b.requestRaid(A, Set.of(A), 0));
        rejects("foreign confirmation", () -> b.confirmRaid(id, C));
        eq("invalid requests preserve state", b.snapshot(), pending);
        RaidBrain copy = RaidBrain.restore(pending);
        yes("last confirmation starts", b.confirmRaid(id, B));
        yes("restored confirmation starts", copy.confirmRaid(id, B));
        eq("deterministic request restore", copy.snapshot(), b.snapshot());
        yes("active raid", b.raidActive()); no("no one home", b.villageRunning());
        near("frozen difficulty", b.difficulty(id), 2.5);
        long seed = b.raid().generationSeed();
        b.setOnline(C, true); yes("third player stays home", b.villageRunning());
        b.setOnline(C, false); no("no online at home", b.villageRunning());
        b.initializeLoot(id, Map.of());
        yes("first exits", b.exit(id, Set.of(A))); yes("one home runs village", b.villageRunning());
        yes("partner still active", b.raidActive());
        yes("second exits", b.exit(id, Set.of(B))); no("finished raid", b.raidActive());
        eq("escaped state", b.raid().participants().get(A), Participant.ESCAPED);
        long cancelled = b.requestRaid(A, Set.of(A, B), 1);
        b.confirmRaid(cancelled, A); b.setOnline(B, false);
        eq("disconnect cancels invitation", b.request(), null);
        b.setOnline(B, true);
        long cancelled2 = b.requestRaid(A, Set.of(A, B), 1);
        b.cancelRequest(cancelled2, B); eq("partner may cancel", b.request(), null);
        long next = start(b, Set.of(A), 1, Map.of());
        yes("request ids never reused", next > cancelled2);
        yes("fresh seed", b.raid().generationSeed() != seed);
        rejects("stale confirm rejected", () -> b.confirmRaid(cancelled2, A));
        rejects("stale exit rejected", () -> b.exit(id, Set.of(A)));
        yes("solo raid leaves partner home", b.villageRunning());
    }
    private void carryRules() {
        RaidBrain b = brain();
        long r = start(b, Set.of(A, B), 0, Map.of("a", item(4), "b", item(6),
                "heavy", item(11), "max", item(20), "other", item(1)));
        Snapshot before = b.snapshot();
        no("heavy cannot be solo", b.pickUp(r, "heavy", Set.of(A)));
        no("light cannot use two", b.pickUp(r, "a", Set.of(A, B)));
        no("empty carrier set", b.pickUp(r, "a", Set.of()));
        eq("rejected pickup unchanged", b.snapshot(), before);
        yes("pick up first light", b.pickUp(r, "a", Set.of(A)));
        yes("pick up second light", b.pickUp(r, "b", Set.of(A)));
        eq("full load", b.load(A), 10L); near("full pack slows", b.movementMultiplier(A), 0.6);
        no("cannot overload", b.pickUp(r, "other", Set.of(A)));
        no("cannot steal carried bundle", b.pickUp(r, "a", Set.of(B)));
        no("heavy needs spare capacity from both", b.pickUp(r, "heavy", Set.of(A, B)));
        no("other player cannot drop", b.drop(r, "a", B));
        yes("drop first", b.drop(r, "a", A)); yes("drop second", b.drop(r, "b", A));
        yes("heavy picked up jointly", b.pickUp(r, "heavy", Set.of(B, A)));
        eq("odd weight first share", b.load(A), 6L); eq("odd weight second share", b.load(B), 5L);
        near("partly loaded movement", b.movementMultiplier(B), 0.8);
        yes("extra light fits", b.pickUp(r, "a", Set.of(A)));
        no("additional heavy cannot fit", b.pickUp(r, "max", Set.of(A, B)));
        Snapshot loaded = b.snapshot();
        no("one end cannot exit", b.exit(r, Set.of(A)));
        eq("failed exit transactional", b.snapshot(), loaded);
        yes("one end drops whole", b.drop(r, "heavy", B));
        eq("heavy returned to world", status(b, "heavy"), LootStatus.AVAILABLE);
        eq("other solo stays", b.load(A), 4L); eq("second load cleared", b.load(B), 0L);
        yes("repick heavy", b.pickUp(r, "heavy", Set.of(A, B)));
        eq("no XP for pickup", b.experience(), 0L); eq("no warehouse delivery on pickup", b.pendingDeliveries(), Map.of());
        yes("simultaneous exit", b.exit(r, Set.of(B, A)));
        eq("heavy extracted", status(b, "heavy"), LootStatus.EXTRACTED);
        eq("solo extracted", status(b, "a"), LootStatus.EXTRACTED);
        eq("uncollected abandoned", status(b, "max"), LootStatus.ABANDONED);
        eq("XP counted once per bundle", b.experience(), 150L);
        eq("exact deliveries", b.pendingDeliveries(), Map.of(key(r,"a"), item(4), key(r,"heavy"), item(11)));
        eq("loads clear after exit", b.load(A) + b.load(B), 0L);
        no("duplicate exit", b.exit(r, Set.of(A, B)));
        eq("duplicate no XP", b.experience(), 150L);
        yes("ack heavy", b.acknowledgeDelivery(key(r,"heavy")));
        no("duplicate ack no effect", b.acknowledgeDelivery(key(r,"heavy")));
        eq("other delivery remains", b.pendingDeliveries(), Map.of(key(r,"a"), item(4)));
        long next = start(b, Set.of(A,B), 0, Map.of("max", item(20)));
        yes("maximum heavy fits exactly", b.pickUp(next,"max",Set.of(A,B)));
        eq("max weight each", List.of(b.load(A),b.load(B)), List.of(10L,10L));
        yes("max extraction", b.exit(next,Set.of(A,B)));
        eq("pending previous raid survives new raid", b.pendingDeliveries().size(),2);
    }
    private void captureRules() {
        RaidBrain b = brain(); b.addMemorySite("place", MemorySize.SMALL);
        long r = start(b, Set.of(A,B),0,Map.of("a", item(4),"b",item(5),"heavy",item(11),"left",item(1)));
        b.pickUp(r,"a",Set.of(A)); b.pickUp(r,"b",Set.of(B)); b.pickUp(r,"heavy",Set.of(A,B));
        b.collectMemory(r,A,"place");
        yes("capture accepted", b.caught(r,A)); no("duplicate capture", b.caught(r,A));
        eq("caught solo lost",status(b,"a"),LootStatus.LOST);
        eq("joint bundle lost",status(b,"heavy"),LootStatus.LOST);
        eq("partner solo survives",status(b,"b"),LootStatus.CARRIED);
        eq("partner load preserved", b.load(B),5L); eq("caught load empty",b.load(A),0L);
        eq("capture no XP",b.experience(),0L); eq("memory survives capture",b.memory("place").shards(),1);
        no("lost cargo cannot be picked up",b.pickUp(r,"heavy",Set.of(B)));
        no("caught cannot exit",b.exit(r,Set.of(A)));
        rejects("caught cannot pick up",()->b.pickUp(r,"left",Set.of(A)));
        rejects("caught cannot collect memory",()->b.collectMemory(r,A,"place"));
        yes("partner extracts",b.exit(r,Set.of(B)));
        eq("only surviving loot credited",b.pendingDeliveries(),Map.of(key(r,"b"),item(5)));
        eq("only surviving loot XP",b.experience(),50L);
        eq("left behind abandoned",status(b,"left"),LootStatus.ABANDONED);
        long next = start(b,Set.of(A,B),0,Map.of("a",item(1),"b",item(2)));
        b.pickUp(next,"a",Set.of(A)); b.pickUp(next,"b",Set.of(B));
        yes("first extracts before second caught",b.exit(next,Set.of(A)));
        b.caught(next,B);
        eq("previously extracted unaffected",status(b,"a"),LootStatus.EXTRACTED);
        eq("second caught lost",status(b,"b"),LootStatus.LOST);
        eq("earlier successful XP safe",b.experience(),60L);
    }
    private void memoryRules() {
        RaidBrain b = brain();
        b.addMemorySite("small",MemorySize.SMALL); b.addMemorySite("medium",MemorySize.MEDIUM);
        b.addMemorySite("large",MemorySize.LARGE);
        eq("small requirement",b.settings().shardsRequired(MemorySize.SMALL),2);
        eq("medium requirement",b.settings().shardsRequired(MemorySize.MEDIUM),5);
        eq("large requirement",b.settings().shardsRequired(MemorySize.LARGE),9);
        for(int i=1;i<=11;i++) {
            long r = start(b,Set.of(A,B),0,Map.of());
            UUID first = i%2==1?A:B, second = first.equals(A)?B:A;
            for (String site : List.of("small","medium","large")) {
                int cap = b.settings().shardsRequired(b.memory(site).size());
                eq("first discovery "+i+site,b.collectMemory(r,first,site),i<=cap);
                no("same player duplicate "+i+site,b.collectMemory(r,first,site));
                no("partner duplicate "+i+site,b.collectMemory(r,second,site));
                eq("shared count "+i+site,b.memory(site).shards(),Math.min(i,cap));
                eq("completion "+i+site,b.memoryComplete(site),i>=cap);
            }
            b = RaidBrain.restore(b.snapshot());
            b.caught(r,first); b.caught(r,second);
            eq("shared memory survives losing both "+i,b.memory("large").shards(),Math.min(i,9));
            eq("memory vision unlock "+i,b.unlocked(Ability.SHADOW_VISION),i>=2);
            eq("memory possession unlock "+i,b.unlocked(Ability.SHADOW_POSSESSION),i>=5);
        }
        eq("all three scenes complete",b.completedMemories(),3);
        eq("personal attribution",b.memory("large").contributions(),Map.of(A,5,B,4));
        eq("memory does not add loot XP",b.experience(),0L);
        no("raid power remains locked",b.unlocked(Ability.HIDE_IN_DARKNESS));
        yes("memory ability usable at home",b.useAbility(A,Ability.SHADOW_VISION));
        no("memory cooldown enforced",b.useAbility(A,Ability.SHADOW_VISION));
        yes("partner has independent cooldown",b.useAbility(B,Ability.SHADOW_VISION));
    }
    private void levelAndAbilityRules() {
        RaidBrain b = brain();
        eq("initial level zero",b.level(),0L); eq("initial cost",b.nextLevelCost(),BigInteger.valueOf(100));
        for(Ability a: Ability.values()) no("initial locked "+a,b.unlocked(a));
        long r = start(b,Set.of(A),0,Map.of("a",item(10)));
        no("locked cannot activate",b.useAbility(A,Ability.HIDE_IN_DARKNESS));
        b.pickUp(r,"a",Set.of(A)); b.exit(r,Set.of(A));
        eq("level one",b.level(),1L); eq("second cost",b.nextLevelCost(),BigInteger.valueOf(150));
        yes("first ability unlocked",b.unlocked(Ability.HIDE_IN_DARKNESS));
        no("second not yet",b.unlocked(Ability.SLIP_THROUGH_LIGHT));
        no("raid ability not at home",b.useAbility(A,Ability.HIDE_IN_DARKNESS));
        r = start(b,Set.of(A,B),0,Map.of("a",item(15)));
        yes("first activation",b.useAbility(A,Ability.HIDE_IN_DARKNESS));
        no("no spam",b.useAbility(A,Ability.HIDE_IN_DARKNESS));
        eq("default cooldown",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(200,60));
        yes("partner shared unlock",b.useAbility(B,Ability.HIDE_IN_DARKNESS));
        b.tick(59); eq("one tick active",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(141,1));
        b.tick(1); eq("effect expired cooldown persists",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(140,0));
        b.tick(139); no("one tick cooldown",b.canUse(A,Ability.HIDE_IN_DARKNESS));
        b.tick(1); yes("cooldown ready",b.canUse(A,Ability.HIDE_IN_DARKNESS));
        yes("activate again",b.useAbility(A,Ability.HIDE_IN_DARKNESS));
        b.pickUp(r,"a",Set.of(A,B)); b.exit(r,Set.of(A,B));
        eq("exit stops active effect retains cooldown",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(200,0));
        eq("shared level two",b.level(),2L); eq("third cost",b.nextLevelCost(),BigInteger.valueOf(200));
        yes("second unlocked",b.unlocked(Ability.SLIP_THROUGH_LIGHT)); no("third still locked",b.unlocked(Ability.LIGHT_PROTECTION));
        r=start(b,Set.of(A,B),0,Map.of("a",item(20)));
        yes("second activation",b.useAbility(B,Ability.SLIP_THROUGH_LIGHT));
        b.pickUp(r,"a",Set.of(A,B)); b.exit(r,Set.of(A,B));
        eq("level three",b.level(),3L); yes("third unlock",b.unlocked(Ability.LIGHT_PROTECTION));
        r=start(b,Set.of(A),0,Map.of("a",item(2)));
        yes("protection active",b.useAbility(A,Ability.LIGHT_PROTECTION));
        b.pickUp(r,"a",Set.of(A)); b.exit(r,Set.of(A));
        eq("XP leftover preserved",b.experienceIntoLevel(),20L); eq("next cost",b.nextLevelCost(),BigInteger.valueOf(250));
        b.tick(Long.MAX_VALUE); eq("large tick saturates cooldown",b.timer(A,Ability.LIGHT_PROTECTION),new Timer(0,0));
    }
    private void alarmAndOfflineRules() {
        RaidBrain b=brain(); long r=start(b,Set.of(A,B),0.5,Map.of("a",item(10)));
        b.addAlarm(r,A,20); near("scaled alarm",b.alarm(r),50); no("below threshold",b.alarmActive(r));
        b.addAlarm(r,B,4); near("exact threshold",b.alarm(r),60); yes("threshold inclusive",b.alarmActive(r));
        b.tick(1); near("decay per tick",b.alarm(r),59.9); no("alarm cleared below threshold",b.alarmActive(r));
        b.addAlarm(r,A,Double.MAX_VALUE); near("alarm clamps",b.alarm(r),100);
        b.pickUp(r,"a",Set.of(A)); b.setOnline(A,false); b.setOnline(B,false);
        no("offline pauses world",b.worldRunning()); no("offline village stopped",b.villageRunning());
        Snapshot paused=b.snapshot(); b.tick(100000); eq("offline entire snapshot unchanged",b.snapshot(),paused);
        no("offline player cannot exit",b.exit(r,Set.of(A))); eq("offline cargo retained",b.load(A),10L);
        b.setOnline(C,true); yes("home player runs village",b.villageRunning()); b.tick(100);
        near("raid alarm paused with only home online",b.alarm(r),100);
        b.setOnline(A,true); b.tick(100); near("raid alarm resumes",b.alarm(r),90);
        yes("alarm does not block exit",b.exit(r,Set.of(A))); yes("offline player can be explicitly abandoned",b.caught(r,B));
        no("finished alarm not active",b.alarmActive(r));
        r=start(b,Set.of(A),0,Map.of()); b.useAbility(A,Ability.HIDE_IN_DARKNESS);
        b.setOnline(A,false); b.tick(1000); eq("offline player cooldown suspended even with home online",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(200,60));
        b.setOnline(A,true); b.tick(1); eq("personal timer resumes",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(199,59));
        b.caught(r,A); eq("capture stops raid effect",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(199,0));
    }
    private void snapshotRules() {
        RaidBrain b=brain(); b.addMemorySite("x",MemorySize.SMALL);
        long first=start(b,Set.of(A),0,Map.of("a",item(10)));
        b.pickUp(first,"a",Set.of(A)); b.collectMemory(first,A,"x"); b.exit(first,Set.of(A));
        long r=start(b,Set.of(A,B),0.75,Map.of("heavy",item(11),"a",item(4),"b",item(5)));
        b.pickUp(r,"heavy",Set.of(A,B)); b.pickUp(r,"a",Set.of(A)); b.collectMemory(r,B,"x");
        b.useAbility(A,Ability.HIDE_IN_DARKNESS); b.useAbility(B,Ability.SHADOW_VISION); b.addAlarm(r,A,23); b.tick(17);
        b.setOnline(B,false);
        Snapshot s=b.snapshot(); RaidBrain copy=RaidBrain.restore(s);
        eq("full active snapshot roundtrip",copy.snapshot(),s);
        immutable("snapshot players immutable",()->s.players().clear());
        immutable("snapshot timers immutable",()->s.players().get(A).timers().clear());
        immutable("snapshot memory immutable",()->s.memories().get("x").contributions().clear());
        immutable("snapshot cargo immutable",()->s.raid().loot().get("heavy").carriers().clear());
        immutable("snapshot discoveries immutable",()->s.raid().discoveredSites().clear());
        immutable("snapshot pending deliveries immutable",()->s.pendingDeliveries().clear());
        immutable("settings immutable",()->s.settings().abilities().clear());
        for(RaidBrain x:List.of(b,copy)) {
            x.tick(3); x.setOnline(B,true); x.tick(24);
            no("restored discovery cannot repeat",x.collectMemory(r,A,"x"));
            x.pickUp(r,"b",Set.of(B)); x.caught(r,A); x.exit(r,Set.of(B));
            x.acknowledgeDelivery(key(first,"a"));
        }
        eq("continuation deterministic",b.snapshot(),copy.snapshot());
        eq("old snapshot unchanged",RaidBrain.restore(s).snapshot(),s);
        long next1=start(b,Set.of(A,B),1,Map.of()),next2=start(copy,Set.of(A,B),1,Map.of());
        eq("next ids deterministic",next1,next2); eq("next seed deterministic",b.raid().generationSeed(),copy.raid().generationSeed());
        eq("next raid entire state deterministic",b.snapshot(),copy.snapshot());
    }
    private void inputRules() {
        RaidBrain b=brain(); Snapshot initial=b.snapshot();
        rejects("duplicate player",()->b.addPlayer(A)); rejects("unknown player",()->b.setOnline(new UUID(8,8),true));
        rejects("empty party",()->b.requestRaid(A,Set.of(),0)); rejects("requester absent",()->b.requestRaid(A,Set.of(B),0));
        rejects("offline party member",()->b.requestRaid(A,Set.of(A,C),0));
        rejects("too large party",()->b.requestRaid(A,Set.of(A,B,C),0));
        rejects("negative fraction",()->b.requestRaid(A,Set.of(A),-0.1));
        rejects("NaN fraction",()->b.requestRaid(A,Set.of(A),Double.NaN));
        rejects("overfull fraction",()->b.requestRaid(A,Set.of(A),1.01));
        rejects("negative ticks",()->b.tick(-1)); rejects("blank site",()->b.addMemorySite(" ",MemorySize.SMALL));
        eq("invalid calls leave initial state",b.snapshot(),initial);
        long r=b.requestRaid(A,Set.of(A,B),0); b.confirmRaid(r,A); b.confirmRaid(r,B);
        Snapshot uninitialized=b.snapshot();
        rejects("invalid manifest atomic",()->b.initializeLoot(r,Map.of("good",item(1),"overweight",item(21))));
        rejects("empty manifest id",()->b.initializeLoot(r,Map.of("",item(1))));
        eq("invalid manifests unchanged",b.snapshot(),uninitialized);
        b.initializeLoot(r,Map.of("a",item(4),"b",item(9))); b.addMemorySite("x",MemorySize.SMALL);
        b.pickUp(r,"a",Set.of(A)); Snapshot s=b.snapshot();
        rejects("second manifest rejected",()->b.initializeLoot(r,Map.of()));
        rejects("unknown loot",()->b.pickUp(r,"missing",Set.of(A)));
        rejects("nonparticipant pickup",()->b.pickUp(r,"b",Set.of(C)));
        rejects("negative alarm",()->b.addAlarm(r,A,-1)); rejects("NaN alarm",()->b.addAlarm(r,A,Double.NaN));
        rejects("infinite alarm",()->b.addAlarm(r,A,Double.POSITIVE_INFINITY));
        rejects("unknown memory",()->b.collectMemory(r,A,"missing"));
        rejects("duplicate memory site",()->b.addMemorySite("x",MemorySize.LARGE));
        rejects("zero quantity",()->new Loot("wood",0,1)); rejects("zero weight",()->item(0));
        rejects("empty resource",()->new Loot("",1,1)); rejects("null restore",()->RaidBrain.restore(null));
        eq("invalid active calls unchanged",b.snapshot(),s);
        Map<String,LootState> overload=new TreeMap<>(s.raid().loot());
        overload.put("b",new LootState(item(9),LootStatus.CARRIED,Set.of(A)));
        rejects("saved overload rejected",()->RaidBrain.restore(withRaid(s,withLoot(s.raid(),overload))));
        Map<String,LootState> wrong=new TreeMap<>(s.raid().loot());
        wrong.put("a",new LootState(item(4),LootStatus.CARRIED,Set.of(A,B)));
        rejects("saved light with two carriers rejected",()->RaidBrain.restore(withRaid(s,withLoot(s.raid(),wrong))));
        Map<String,LootState> foreign=new TreeMap<>(s.raid().loot());
        foreign.put("a",new LootState(item(4),LootStatus.CARRIED,Set.of(C)));
        rejects("saved foreign carrier rejected",()->RaidBrain.restore(withRaid(s,withLoot(s.raid(),foreign))));
        Snapshot phantom=new Snapshot(s.settings(),s.seed(),s.lastRequestId(),100,s.players(),s.memories(),s.request(),s.raid(),Map.of(key(r,"a"),item(4)));
        rejects("unextracted saved delivery rejected",()->RaidBrain.restore(phantom));
        Snapshot fullXp=new Snapshot(s.settings(),s.seed(),s.lastRequestId(),Long.MAX_VALUE,s.players(),s.memories(),s.request(),s.raid(),s.pendingDeliveries());
        RaidBrain huge=RaidBrain.restore(fullXp);
        yes("huge XP level finite",huge.level()>0); yes("huge next cost positive",huge.nextLevelCost().signum()>0);
        Snapshot hugeBefore=huge.snapshot();
        rejects("XP overflow rejects extraction atomically",()->huge.exit(r,Set.of(A)));
        eq("overflow cannot move loot or XP",huge.snapshot(),hugeBefore);
    }
    private static RaidState withLoot(RaidState r,Map<String,LootState> loot) {
        return new RaidState(r.id(),r.generationSeed(),r.capturedFraction(),r.alarm(),r.lootInitialized(),r.participants(),loot,r.discoveredSites());
    }
    private static Snapshot withRaid(Snapshot s,RaidState r) {
        return new Snapshot(s.settings(),s.seed(),s.lastRequestId(),s.experience(),s.players(),s.memories(),s.request(),r,s.pendingDeliveries());
    }
    private void customSettingsRules() {
        Map<Ability,AbilityRule> rules=new HashMap<>(Settings.defaults().abilities());
        rules.put(Ability.HIDE_IN_DARKNESS,new AbilityRule(1,4,2));
        Settings custom=new Settings(3,6,0.5,2,6,40,20,2,1,3,4,12,3,2,rules);
        RaidBrain b=new RaidBrain(custom,SEED); b.addPlayer(A); b.addPlayer(B); b.addPlayer(C);
        b.setOnline(A,true); b.setOnline(B,true); b.setOnline(C,true); b.addMemorySite("s",MemorySize.SMALL);
        long r=start(b,Set.of(A,B,C),0.5,Map.of("a",item(6),"heavy",item(12)));
        near("custom difficulty",b.difficulty(r),5); b.addAlarm(r,A,4); yes("custom threshold",b.alarmActive(r));
        b.tick(1); near("custom alarm decay",b.alarm(r),18);
        yes("custom capacity",b.pickUp(r,"a",Set.of(C))); near("custom load speed",b.movementMultiplier(C),0.5);
        yes("custom heavy capacity",b.pickUp(r,"heavy",Set.of(A,B)));
        b.collectMemory(r,A,"s"); yes("custom small cap",b.memoryComplete("s"));
        b.exit(r,Set.of(A,B,C)); eq("custom XP",b.experience(),36L); eq("custom level",b.level(),2L);
        eq("custom level remainder",b.experienceIntoLevel(),9L); eq("custom next cost",b.nextLevelCost(),BigInteger.valueOf(18));
        r=start(b,Set.of(A),0,Map.of()); yes("custom ability",b.useAbility(A,Ability.HIDE_IN_DARKNESS));
        eq("custom timers",b.timer(A,Ability.HIDE_IN_DARKNESS),new Timer(4,2));
        b.tick(4); yes("custom cooldown",b.canUse(A,Ability.HIDE_IN_DARKNESS));
        eq("custom snapshot",RaidBrain.restore(b.snapshot()).snapshot(),b.snapshot());
        rejects("invalid ability order",()->new Settings(2,6,0.5,2,6,40,20,2,1,3,4,12,3,2,
                Map.of(Ability.HIDE_IN_DARKNESS,new AbilityRule(1,4,2))));
    }
    private void repeatSimulation() {
        RaidBrain b=brain(); long expectedXp=0;
        java.util.HashSet<Long> seeds=new java.util.HashSet<>();
        final int raids=240;
        for(int i=0;i<raids;i++) {
            Map<String,Loot> manifest=Map.of("a",item(4),"b",item(5),"heavy",item(11),"unused",item(3));
            long r=start(b,Set.of(A,B),i/(double)raids,manifest);
            yes("unique seed "+i,seeds.add(b.raid().generationSeed()));
            b.pickUp(r,"a",Set.of(A)); b.pickUp(r,"b",Set.of(B)); b.pickUp(r,"heavy",Set.of(A,B));
            if(i%3==0) { b.caught(r,A); b.exit(r,Set.of(B)); expectedXp+=50; }
            else if(i%3==1) { b.drop(r,"heavy",B); b.exit(r,Set.of(A)); b.caught(r,B); expectedXp+=40; }
            else { b.exit(r,Set.of(A,B)); expectedXp+=200; }
            eq("stress XP "+i,b.experience(),expectedXp);
            long extracted=0,lost=0,abandoned=0;
            for(var e:b.raid().loot().entrySet()) {
                LootState state=e.getValue(); long qty=state.loot().quantity();
                switch(state.status()) {
                    case EXTRACTED -> { extracted+=qty; eq("outbox matches "+i+e.getKey(),b.pendingDeliveries().get(key(r,e.getKey())),state.loot()); }
                    case LOST -> lost+=qty;
                    case ABANDONED -> abandoned+=qty;
                    default -> no("finished raid has live cargo "+i,true);
                }
            }
            eq("manifest quantity conserved "+i,extracted+lost+abandoned,12L);
            for(DeliveryKey k:b.pendingDeliveries().keySet()) b.acknowledgeDelivery(k);
            eq("delivery queue cleared "+i,b.pendingDeliveries().size(),0);
            if(i%10==0) b=RaidBrain.restore(b.snapshot());
        }
        System.out.printf("SIMULATION raids=%d unique_seeds=%d final_xp=%d final_level=%d%n",raids,seeds.size(),b.experience(),b.level());
    }
}
