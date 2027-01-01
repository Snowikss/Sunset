package com.snowikss.fadedworld.act1;

import java.util.*;
import static com.snowikss.fadedworld.act1.DialogueBrain.*;

public final class DialogueBrainTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);
    private static final String NPC = "npc.test", TREE = "tree.test";
    private int passed, failed;
    public static void main(String[] args) {
        DialogueBrainTest t = new DialogueBrainTest();
        for (Runnable test : List.<Runnable>of(t::conditions, t::partner, t::memory, t::sessions,
                t::snapshot, t::inputs, t::simulation)) {
            try { test.run(); } catch (Throwable e) { t.failed++; e.printStackTrace(System.out); }
        }
        System.out.printf("%s total=%d passed=%d failed=%d%n", t.failed == 0 ? "OK" : "FAIL", t.passed+t.failed,t.passed,t.failed);
        if (t.failed != 0) System.exit(1);
    }
    private void check(String name, boolean ok) { if (ok) passed++; else { failed++; System.out.println("FAIL " + name); } }
    private void eq(String name, Object a, Object b) { check(name + " actual=" + a + " expected=" + b, Objects.equals(a,b)); }
    private void rejects(String name, Runnable r) {
        try { r.run(); check(name,false); } catch (IllegalArgumentException e) { check(name,true); }
    }
    private void immutable(String name, Runnable r) {
        try { r.run(); check(name,false); } catch (UnsupportedOperationException e) { check(name,true); }
    }
    private static FactCondition fact(Scope scope, FactKind kind, String key, boolean expected) {
        return new FactCondition(scope,new Fact(kind,key),expected);
    }
    private static Reply reply(String id, String next, int delta, List<Condition> conditions, FlagChange... flags) {
        return new Reply(id,"reply."+id,next,conditions,new Effect(delta,List.of(flags)));
    }
    private static Tree fixture(String tree, String npc) {
        Node start = new Node("start","line.normal",List.of(new LineVariant("line.cold",List.of(new RelationCondition(-100,-1)))),
                List.of(reply("plain","end",-10,List.of(),new FlagChange(Scope.ACTOR,"plain",true)),
                        reply("gated","end",20,List.of(fact(Scope.ACTOR,FactKind.FLAG,"flag",true),
                                fact(Scope.ACTOR,FactKind.ACT,"act",true),fact(Scope.SHARED,FactKind.MEMORY,"memory",true))),
                        reply("loop","start",0,List.of(fact(Scope.SHARED,FactKind.FLAG,"blocked",false)))),
                List.of(reply("partner","end",30,List.of(fact(Scope.ACTOR,FactKind.ACT,"act",true),
                        fact(Scope.ACTOR,FactKind.MEMORY,"personal",true)),new FlagChange(Scope.ACTOR,"chosen",true),
                        new FlagChange(Scope.SHARED,"agreed",true)),
                        reply("other",null,-5,List.of(),new FlagChange(Scope.SHARED,"other",true))));
        Node end = new Node("end","line.end",List.of(reply("finish",null,0,List.of())),List.of());
        return new Tree(tree,npc,"start",Map.of("start",start,"end",end));
    }
    private static DialogueBrain brain() { return new DialogueBrain(List.of(fixture(TREE,NPC),fixture("tree.second","npc.second"))); }
    private static List<String> ids(List<Option> opts) { return opts.stream().map(Option::id).toList(); }
    private void conditions() {
        DialogueBrain d = brain(); long s=d.start(TREE,A,B);
        eq("initial own options",ids(d.view(s).initiatorReplies()),List.of("plain","loop"));
        eq("initial partner options",ids(d.view(s).partnerReplies()),List.of("other"));
        d.setPlayerFlag(B,"flag",true); d.recordAct(B,"act"); d.unlockMemory(B,"personal");
        eq("partner uses own facts",ids(d.view(s).partnerReplies()),List.of("partner","other"));
        eq("partner facts not leaked",ids(d.view(s).initiatorReplies()),List.of("plain","loop"));
        d.setPlayerFlag(A,"flag",true); d.recordAct(A,"act"); d.unlockMemory(A,"memory");
        eq("personal not shared memory",ids(d.view(s).initiatorReplies()),List.of("plain","loop"));
        d.unlockSharedMemory("memory");
        eq("all conjunctive conditions",ids(d.view(s).initiatorReplies()),List.of("plain","gated","loop"));
        d.setSharedFlag("blocked",true); eq("negated condition",ids(d.view(s).initiatorReplies()),List.of("plain","gated"));
        d.setPlayerFlag(A,"flag",false); Snapshot before=d.snapshot();
        rejects("conditions checked at selection",()->d.chooseOwn(s,0,A,"gated")); eq("rejected unchanged",d.snapshot(),before);
        d.setPlayerFlag(A,"flag",true); d.chooseOwn(s,0,A,"gated"); eq("conditional branch",d.view(s).sayKey(),"line.end");
        eq("accepted delta",d.relation(NPC,A),20); eq("partner unchanged",d.relation(NPC,B),0);
        check("terminal reply closes",d.chooseOwn(s,1,A,"finish").ended()); check("not active",!d.isActive(s));
    }
    private void partner() {
        DialogueBrain d=brain(); d.recordAct(B,"act"); d.unlockMemory(B,"personal"); long s=d.start(TREE,A,B);
        Snapshot before=d.snapshot(); rejects("uninvited cannot speak",()->d.propose(s,0,C,"partner"));
        rejects("initiator cannot impersonate partner",()->d.propose(s,0,A,"partner"));
        rejects("partner cannot decide",()->d.chooseOwn(s,0,B,"plain"));
        rejects("no proposal",()->d.acceptPartner(s,0,A)); eq("invalid calls no mutation",d.snapshot(),before);
        d.propose(s,0,B,"partner"); View v=d.view(s);
        eq("proposal doesn't advance",v.session().nodeId(),"start"); eq("proposal key",v.proposal().textKey(),"reply.partner");
        check("proposal available",v.proposalAvailable()); eq("proposal no relationship effect",d.relation(NPC,B),0);
        check("proposal no flags",!d.hasSharedFact(new Fact(FactKind.FLAG,"agreed")));
        ChoiceKey key=new ChoiceKey(TREE,"start",Role.PARTNER,"partner");
        check("spoken remembered",d.memory(NPC,B).spoken().contains(key)); check("not yet accepted",!d.memory(NPC,B).accepted().contains(key));
        rejects("old revision",()->d.chooseOwn(s,0,A,"plain")); rejects("second proposal",()->d.propose(s,1,B,"other"));
        rejects("partner cannot accept",()->d.acceptPartner(s,1,B));
        Decision chosen=d.acceptPartner(s,1,A); eq("speaker",chosen.speaker(),B); eq("choice",chosen.choice(),key);
        eq("partner delta",d.relation(NPC,B),30); eq("initiator delta none",d.relation(NPC,A),0);
        check("partner flag",d.hasPlayerFact(B,new Fact(FactKind.FLAG,"chosen")));
        check("not initiator flag",!d.hasPlayerFact(A,new Fact(FactKind.FLAG,"chosen")));
        check("shared effect",d.hasSharedFact(new Fact(FactKind.FLAG,"agreed")));
        check("accepted remembered",d.memory(NPC,B).accepted().contains(key)); eq("new proposal cleared",d.view(s).proposal(),null);
        rejects("duplicate accepted",()->d.acceptPartner(s,1,A)); d.close(s,2,A);
        long t=d.start(TREE,A,B); d.propose(t,0,B,"other"); d.chooseOwn(t,1,A,"plain");
        check("rejected spoken remembered",d.memory(NPC,B).spoken().contains(new ChoiceKey(TREE,"start",Role.PARTNER,"other")));
        check("rejected no effect",!d.hasSharedFact(new Fact(FactKind.FLAG,"other"))); eq("partner not penalized by rejection",d.relation(NPC,B),30);
        eq("own accepted",d.relation(NPC,A),-10);
    }
    private void memory() {
        DialogueBrain d=brain(); long s=d.start(TREE,A,null); eq("solo partner replies empty",d.view(s).partnerReplies(),List.of());
        d.chooseOwn(s,0,A,"plain"); d.close(s,1,A); s=d.start(TREE,A,B);
        eq("cold line next conversation",d.view(s).sayKey(),"line.cold"); d.close(s,0,A);
        s=d.start(TREE,B,A); eq("other player's normal line",d.view(s).sayKey(),"line.normal"); d.close(s,0,B);
        d.adjustRelation(NPC,A,Integer.MIN_VALUE); eq("lower bound",d.relation(NPC,A),-100);
        d.adjustRelation(NPC,A,Integer.MAX_VALUE); eq("upper bound",d.relation(NPC,A),100);
        eq("NPC isolation",d.relation("npc.second",A),0); eq("player isolation",d.relation(NPC,B),0);
        check("own spoken history",d.memory(NPC,A).spoken().contains(new ChoiceKey(TREE,"start",Role.INITIATOR,"plain")));
        DialogueBrain custom=new DialogueBrain(new Settings(-3,1,4),List.of(fixture(TREE,NPC)));
        eq("custom initial",custom.relation(NPC,A),1); custom.adjustRelation(NPC,A,100); eq("custom cap",custom.relation(NPC,A),4);
    }
    private void sessions() {
        DialogueBrain d=brain(); long s=d.start(TREE,A,B);
        rejects("busy NPC",()->d.start(TREE,C,null)); rejects("busy initiator",()->d.start("tree.second",A,C));
        rejects("busy partner",()->d.start("tree.second",C,B));
        long second=d.start("tree.second",C,null); check("independent sessions",d.isActive(second));
        d.chooseOwn(s,0,A,"loop"); eq("loop same node",d.view(s).session().nodeId(),"start"); eq("loop revision",d.view(s).session().revision(),1L);
        rejects("old loop packet",()->d.chooseOwn(s,0,A,"loop")); rejects("partner cannot close",()->d.close(s,1,B));
        d.abort(s); check("abort",!d.isActive(s)); d.close(second,0,C);
        long next=d.start(TREE,A,null); check("new session token",next>second);
        // A proposal whose condition is revoked between speech and decision is not accepted.
        Node n=new Node("n","line.n",List.of(reply("own",null,0,List.of())),List.of(reply("p",null,1,
                List.of(fact(Scope.ACTOR,FactKind.FLAG,"ok",true)))));
        DialogueBrain x=new DialogueBrain(List.of(new Tree("t","n","n",Map.of("n",n))));
        x.setPlayerFlag(B,"ok",true); long z=x.start("t",A,B); x.propose(z,0,B,"p"); x.setPlayerFlag(B,"ok",false);
        check("revoked proposal flagged",!x.view(z).proposalAvailable()); rejects("revoked proposal rejected",()->x.acceptPartner(z,1,A));
        x.chooseOwn(z,1,A,"own"); check("can still resolve",!x.isActive(z));
        Node terminal=new Node("n","line.end",List.of(),List.of());
        DialogueBrain y=new DialogueBrain(List.of(new Tree("t","n","n",Map.of("n",terminal))));
        long e=y.start("t",A,null); eq("terminal line shown",y.view(e).sayKey(),"line.end"); y.close(e,0,A);
        check("terminal closes",!y.isActive(e));
    }
    private void snapshot() {
        DialogueBrain d=brain(); d.recordAct(B,"act"); d.unlockMemory(B,"personal"); d.recordSharedAct("done");
        d.setSharedFlag("blocked",true); d.adjustRelation(NPC,A,-5); long s=d.start(TREE,A,B); d.propose(s,0,B,"partner");
        Snapshot save=d.snapshot(); DialogueBrain r=DialogueBrain.restore(save);
        eq("roundtrip",r.snapshot(),save); eq("restored view",r.view(s),d.view(s));
        immutable("trees immutable",()->save.trees().clear()); immutable("nested facts immutable",()->save.playerFacts().get(B).clear());
        immutable("history immutable",()->save.memories().get(new MemoryKey(NPC,B)).spoken().clear());
        eq("same decision",r.acceptPartner(s,1,A),d.acceptPartner(s,1,A)); eq("same continuation",r.snapshot(),d.snapshot());
        r.close(s,2,A); d.close(s,2,A); eq("same future id",r.start(TREE,B,null),d.start(TREE,B,null)); eq("same future state",r.snapshot(),d.snapshot());
        eq("save detached",DialogueBrain.restore(save).snapshot(),save);
        rejects("bad saved counter",()->DialogueBrain.restore(new Snapshot(save.settings(),save.trees(),save.sharedFacts(),save.playerFacts(),save.memories(),save.sessions(),0)));
        rejects("missing history in saved proposal",()->DialogueBrain.restore(new Snapshot(save.settings(),save.trees(),save.sharedFacts(),save.playerFacts(),Map.of(),save.sessions(),save.lastSessionId())));
    }
    private void inputs() {
        DialogueBrain d=brain(); Snapshot before=d.snapshot();
        rejects("unknown tree",()->d.start("missing",A,null)); rejects("same partner",()->d.start(TREE,A,A));
        rejects("null player",()->d.start(TREE,null,B)); rejects("unknown npc",()->d.adjustRelation("missing",A,1));
        rejects("blank fact",()->d.setSharedFlag(" ",true)); rejects("bad settings",()->new Settings(0,10,1));
        rejects("duplicate trees",()->new DialogueBrain(List.of(fixture(TREE,NPC),fixture(TREE,NPC))));
        Reply r=reply("r",null,0,List.of());
        rejects("duplicate replies",()->new Node("n","line.n",List.of(r,r),List.of()));
        rejects("over three options",()->new Node("n","line.n",List.of(r,reply("b",null,0,List.of()),reply("c",null,0,List.of()),reply("d",null,0,List.of())),List.of()));
        rejects("dangling target",()->new Tree("t","n","n",Map.of("n",new Node("n","line.n",List.of(reply("a","missing",0,List.of())),List.of()))));
        rejects("missing entry",()->new Tree("t","n","missing",Map.of()));
        rejects("null snapshot",()->DialogueBrain.restore(null)); eq("all invalid unchanged",d.snapshot(),before);
        ArrayList<Reply> replies=new ArrayList<>(List.of(r)); Node node=new Node("n","line.n",replies,List.of()); replies.clear();
        eq("node copies input",node.initiatorReplies().size(),1);
    }
    private void simulation() {
        DialogueBrain d=brain(); d.recordAct(B,"act"); d.unlockMemory(B,"personal");
        for(int i=0;i<200;i++) {
            long s=d.start(TREE,A,B); d.propose(s,0,B,"partner");
            if(i%2==0) d.acceptPartner(s,1,A); else d.chooseOwn(s,1,A,"plain");
            d.close(s,2,A);
            if(i%10==0) { Snapshot save=d.snapshot(); d=DialogueBrain.restore(save); eq("simulation restore "+i,d.snapshot(),save); }
        }
        eq("bounded relation A",d.relation(NPC,A),-100); eq("bounded relation B",d.relation(NPC,B),100);
        eq("no active sessions",d.snapshot().sessions().size(),0);
        eq("history compact A",d.memory(NPC,A).spoken().size(),1); eq("history compact B",d.memory(NPC,B).spoken().size(),1);
    }
}
