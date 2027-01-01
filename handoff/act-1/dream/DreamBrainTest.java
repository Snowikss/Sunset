package com.snowikss.fadedworld.act1;

import java.util.*;
import static com.snowikss.fadedworld.act1.DreamBrain.*;

public final class DreamBrainTest {
    private static final UUID A=new UUID(0,1), B=new UUID(0,2), C=new UUID(0,3);
    private int passed, failed;
    public static void main(String[] args) {
        DreamBrainTest t=new DreamBrainTest();
        for(Runnable test:List.<Runnable>of(t::comfort,t::sleep,t::time,t::determinism,t::snapshot,t::inputs,t::simulation)) {
            try {test.run();} catch(Throwable e) {t.failed++;e.printStackTrace(System.out);}
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n",t.failed==0?"OK":"FAIL",t.passed+t.failed,t.passed,t.failed);
        if(t.failed!=0)System.exit(1);
    }
    private void check(String name,boolean ok){if(ok)passed++;else{failed++;System.out.println("FAIL "+name);}}
    private void eq(String name,Object a,Object b){check(name+" actual="+a+" expected="+b,Objects.equals(a,b));}
    private void rejects(String name,Runnable r){try{r.run();check(name,false);}catch(IllegalArgumentException e){check(name,true);}}
    private void immutable(String name,Runnable r){try{r.run();check(name,false);}catch(UnsupportedOperationException e){check(name,true);}}
    private static DreamDefinition def(int i){return new DreamDefinition("dream."+i,"text."+i,"buff."+i);}
    private static List<DreamDefinition> defs(){return List.of(def(1),def(2),def(3),def(4),def(5),def(6));}
    private static DreamBrain brain(long seed){return brain(seed,defs());}
    private static DreamBrain brain(long seed,Collection<DreamDefinition> data){
        DreamBrain b=new DreamBrain(seed,data);b.addHome("a");b.addHome("b");b.assignHome(A,"a");b.assignHome(B,"b");return b;
    }
    private static ComfortSource source(String id,String home,SourceKind kind,int units){return new ComfortSource(id,home,kind,units);}
    private static String first(SleepState s){return s.options().get(0).dreamId();}
    private static List<String> ids(SleepState s){return s.options().stream().map(DreamOption::dreamId).toList();}
    private void comfort(){
        DreamBrain b=brain(1);eq("empty comfort",b.comfort("a"),0);eq("empty quality",b.quality("a"),Quality.LOW);
        b.putSource(source("chair","a",SourceKind.ITEM,4));b.putSource(source("house","a",SourceKind.BUILDING,4));
        eq("item and building combined",b.comfort("a"),24);eq("below medium",b.quality("a"),Quality.LOW);
        b.putSource(source("chair","a",SourceKind.ITEM,5));eq("upsert no double count",b.comfort("a"),25);eq("medium boundary",b.quality("a"),Quality.MEDIUM);
        b.putSource(source("house","a",SourceKind.BUILDING,11));eq("high boundary",b.comfort("a"),60);eq("high quality",b.quality("a"),Quality.HIGH);
        b.putSource(source("chair","b",SourceKind.ITEM,5));eq("moving removes old contribution",b.comfort("a"),55);eq("moving adds new contribution",b.comfort("b"),5);
        b.removeSource("house");eq("removed source",b.comfort("a"),0);b.removeSource("house");eq("idempotent remove",b.comfort("a"),0);
        b.putSource(source("huge","a",SourceKind.BUILDING,Integer.MAX_VALUE));eq("clamped comfort",b.comfort("a"),100);
        DreamBrain c=new DreamBrain(new Settings(100,2,7,50,10,20,80,120,170),1,defs());c.addHome("h");c.assignHome(A,"h");
        c.putSource(source("i","h",SourceKind.ITEM,2));c.putSource(source("b","h",SourceKind.BUILDING,1));
        eq("custom weights",c.comfort("h"),11);eq("custom quality",c.quality("h"),Quality.MEDIUM);
        eq("custom strength",c.completeSleep(A).options().get(0).strengthPercent(),120);
    }
    private void sleep(){
        DreamBrain b=brain(2);b.advanceTo(24000);b.putSource(source("house","b",SourceKind.BUILDING,12));
        SleepState a=b.completeSleep(A),other=b.completeSleep(B);
        eq("three options",a.options().size(),3);eq("unique options",new HashSet<>(ids(a)).size(),3);
        eq("no buff before choosing",b.activeBuff(A),Optional.empty());
        for(DreamOption o:a.options()){eq("low quality",o.quality(),Quality.LOW);eq("low strength",o.strengthPercent(),100);}
        for(DreamOption o:other.options()){eq("high quality",o.quality(),Quality.HIGH);eq("high strength",o.strengthPercent(),150);}
        b.putSource(source("late","a",SourceKind.BUILDING,100));eq("offer frozen after comfort changes",b.completeSleep(A),a);
        b.assignHome(A,"b");eq("moving does not reroll",b.completeSleep(A),a);
        Snapshot before=b.snapshot();rejects("unknown dream",()->b.choose(A,1,"missing"));rejects("wrong day",()->b.choose(A,0,first(a)));
        rejects("player without offer",()->b.choose(C,1,first(a)));eq("invalid choices unchanged",b.snapshot(),before);
        Buff chosen=b.choose(A,1,first(a));eq("active buff",b.activeBuff(A).orElseThrow(),chosen);eq("selected strength frozen",chosen.strengthPercent(),100);
        eq("partner no automatic buff",b.activeBuff(B),Optional.empty());Buff second=b.choose(B,1,first(other));eq("partner own buff",second.strengthPercent(),150);
        rejects("cannot choose twice",()->b.choose(A,1,a.options().get(1).dreamId()));
        eq("repeat sleep chosen state",b.completeSleep(A).selectedDream(),first(a));eq("buff not stacked",b.activeBuff(A).orElseThrow(),chosen);
        b.unassignHome(A);eq("moving out does not cancel earned buff",b.activeBuff(A).orElseThrow(),chosen);
        b.assignHome(C,"b");eq("shared home same comfort",b.completeSleep(C).comfort(),60);
    }
    private void time(){
        DreamBrain b=brain(5);b.advanceTo(24000);SleepState a=b.completeSleep(A);b.choose(A,1,first(a));b.completeSleep(B);
        b.advanceTo(47999);check("buff through last tick",b.activeBuff(A).isPresent());check("pending through last tick",b.sleepState(B).isPresent());
        b.advanceTo(48000);eq("buff expired next dawn",b.activeBuff(A),Optional.empty());eq("pending expired",b.sleepState(B),Optional.empty());
        SleepState next=b.completeSleep(A);eq("new day",next.day(),2L);rejects("stale packet",()->b.choose(A,1,first(a)));
        b.choose(A,2,first(next));b.advanceTo(240000);eq("jump expires buff",b.activeBuff(A),Optional.empty());eq("jump day",b.day(),10L);
        Snapshot snap=b.snapshot();b.advanceTo(240000);eq("same time unchanged",b.snapshot(),snap);rejects("backward time",()->b.advanceTo(1));
        b.advanceTo(Long.MAX_VALUE);check("max clock safe",b.day()>10);eq("max clock no buff",b.activeBuff(A),Optional.empty());
    }
    private void determinism(){
        ArrayList<DreamDefinition> reverse=new ArrayList<>(defs());Collections.reverse(reverse);
        DreamBrain a=brain(99),b=brain(99,reverse);a.advanceTo(72000);b.advanceTo(72000);
        SleepState x=a.completeSleep(A),y=a.completeSleep(B);eq("order independent B",b.completeSleep(B),y);eq("order independent A",b.completeSleep(A),x);eq("same snapshot",a.snapshot(),b.snapshot());
        DreamBrain other=brain(100);boolean seedChanges=false, dayChanges=false, playerChanges=false;List<String> prior=List.of();
        for(int i=0;i<30;i++){
            long tick=i*24000L+96000;a.advanceTo(tick);other.advanceTo(tick);
            List<String> aa=ids(a.completeSleep(A));List<String> bb=ids(a.completeSleep(B));
            seedChanges|=!aa.equals(ids(other.completeSleep(A)));playerChanges|=!aa.equals(bb);dayChanges|=!prior.isEmpty()&&!prior.equals(aa);prior=aa;
        }
        check("seed influences selection",seedChanges);check("day influences selection",dayChanges);check("player influences selection",playerChanges);
        DreamBrain only=brain(1,List.of(def(1),def(2),def(3)));eq("exactly three definitions all offered",new HashSet<>(ids(only.completeSleep(A))),Set.of("dream.1","dream.2","dream.3"));
    }
    private void snapshot(){
        DreamBrain b=brain(10);b.advanceTo(48001);b.putSource(source("home","a",SourceKind.BUILDING,12));
        SleepState a=b.completeSleep(A),pending=b.completeSleep(B);b.choose(A,2,first(a));b.removeSource("home");b.unassignHome(A);b.removeHome("a");
        Snapshot save=b.snapshot();DreamBrain r=DreamBrain.restore(save);eq("roundtrip",r.snapshot(),save);eq("buff restored",r.activeBuff(A),b.activeBuff(A));eq("pending restored",r.sleepState(B).orElseThrow(),pending);
        immutable("sources immutable",()->save.sources().clear());immutable("homes immutable",()->save.homes().clear());immutable("options immutable",()->save.sleeps().get(B).options().clear());
        eq("same choice",r.choose(B,2,first(pending)),b.choose(B,2,first(pending)));eq("same after choice",r.snapshot(),b.snapshot());
        r.advanceTo(72000);b.advanceTo(72000);eq("same future offer",r.completeSleep(B),b.completeSleep(B));eq("same future snapshot",r.snapshot(),b.snapshot());
        eq("old snapshot detached",DreamBrain.restore(save).snapshot(),save);
        rejects("wrong saved day",()->DreamBrain.restore(new Snapshot(save.settings(),save.seed(),72000,save.definitions(),save.homes(),save.sources(),save.playerHomes(),save.sleeps())));
        Map<UUID,SleepState> invalid=new HashMap<>(save.sleeps());List<DreamOption> opts=new ArrayList<>(pending.options());DreamOption first=opts.get(0);
        opts.set(0,new DreamOption(first.dreamId(),first.textKey(),first.buffKey(),first.quality(),999));invalid.put(B,new SleepState(2,pending.homeId(),pending.comfort(),opts,null));
        rejects("tampered saved options",()->DreamBrain.restore(new Snapshot(save.settings(),save.seed(),save.worldTick(),save.definitions(),save.homes(),save.sources(),save.playerHomes(),invalid)));
    }
    private void inputs(){
        DreamBrain b=brain(1);Snapshot before=b.snapshot();
        rejects("duplicate home",()->b.addHome("a"));rejects("blank home",()->b.addHome(" "));rejects("unknown home",()->b.assignHome(A,"missing"));
        rejects("null player",()->b.assignHome(null,"a"));rejects("unassigned sleep",()->b.completeSleep(C));rejects("assigned home removal",()->b.removeHome("a"));
        rejects("unknown source home",()->b.putSource(source("s","missing",SourceKind.ITEM,1)));rejects("zero units",()->source("s","a",SourceKind.ITEM,0));
        rejects("null kind",()->source("s","a",null,1));rejects("negative time",()->b.advanceTo(-1));rejects("missing definitions",()->new DreamBrain(1,List.of(def(1),def(2))));
        rejects("duplicate ids",()->new DreamBrain(1,List.of(def(1),def(1),def(2),def(3))));
        rejects("duplicate buffs",()->new DreamBrain(1,List.of(def(1),def(2),new DreamDefinition("x","y","buff.1"))));
        rejects("bad thresholds",()->new Settings(1,1,1,10,8,7,100,125,150));rejects("bad day ticks",()->new Settings(0,1,1,10,2,5,100,125,150));
        rejects("null snapshot",()->DreamBrain.restore(null));eq("invalid calls no mutation",b.snapshot(),before);
        b.addHome("empty");b.putSource(source("s","empty",SourceKind.ITEM,1));rejects("home with sources cannot remove",()->b.removeHome("empty"));
        b.removeSource("s");b.removeHome("empty");rejects("removed home not available",()->b.comfort("empty"));
    }
    private void simulation(){
        DreamBrain b=brain(123);long dt=b.settings().dayTicks();
        for(int day=1;day<=200;day++){
            b.advanceTo(day*dt);b.putSource(source("house","a",SourceKind.BUILDING,day%20+1));
            SleepState a=b.completeSleep(A),other=b.completeSleep(B);
            eq("simulation three "+day,new HashSet<>(ids(a)).size(),3);eq("simulation quality "+day,a.options().get(0).quality(),b.quality("a"));
            b.choose(A,day,first(a));b.choose(B,day,first(other));
            check("simulation both active "+day,b.activeBuff(A).isPresent()&&b.activeBuff(B).isPresent());
            if(day%10==0){Snapshot save=b.snapshot();b=DreamBrain.restore(save);eq("simulation restore "+day,b.snapshot(),save);}
        }
        b.advanceTo(201*dt);eq("simulation expired all",b.snapshot().sleeps().size(),0);
    }
}
