package com.snowikss.fadedworld.act1;

import java.nio.file.*;
import java.util.*;

/** Walks every conversation with every mix of flags that can come up: nobody may be left without an answer, no line may be too long for the window. */
public final class TalkTest {
    public static void main(String[] a) throws Exception {
        boolean ok = true;
        for (String npc : a) {
            var tree = TalkScript.read(npc, Files.readString(Path.of("mod/src/main/resources/fadedworld_talk/" + npc + ".txt")));
            Set<String> flags = new TreeSet<>(), reached = new TreeSet<>();
            for (var n : tree.nodes().values()) { for (var r : n.initiatorReplies()) collect(r.conditions(), flags); for (var v : n.variants()) collect(v.conditions(), flags);
                if (n.sayKey().length() > 190) { ok = false; System.out.println("too long: " + n.sayKey()); } }
            Random r = new Random(5); List<String> all = new ArrayList<>(flags); UUID p = new UUID(0, 7);
            int best = -100;
            for (int game = 0; game < 400; game++) {
                DialogueBrain b = new DialogueBrain(List.of(tree));
                for (int talk = 0; talk < 60; talk++) {
                    for (String f : all) if (f.startsWith("has_") || f.equals("rested") || f.equals("finished") || f.startsWith("saw_")) b.setPlayerFlag(p, f, r.nextBoolean());
                    long s = b.start(npc, p, null);
                    for (int step = 0; b.isActive(s) && step < 30; step++) { var v = b.view(s); reached.add(v.session().nodeId());
                        if (v.initiatorReplies().isEmpty()) { if (!v.session().nodeId().equals("need")) { ok = false; System.out.println("no answer at " + v.session().nodeId()); } b.abort(s); break; }
                        b.chooseOwn(s, v.session().revision(), p, v.initiatorReplies().get(r.nextInt(v.initiatorReplies().size())).id()); }
                    if (b.isActive(s)) b.abort(s);
                }
                best = Math.max(best, b.relation(npc, p));
            }
            if (reached.size() != tree.nodes().size()) { ok = false; var miss = new TreeSet<>(tree.nodes().keySet()); miss.removeAll(reached); System.out.println("never reached: " + miss); }
            System.out.println("talk " + npc + ": " + tree.nodes().size() + " places, closeness up to " + best);
        }
        System.out.println(ok ? "TALK OK" : "TALK BAD"); if (!ok) System.exit(1);
    }
    static void collect(List<DialogueBrain.Condition> c, Set<String> out) { for (var x : c) if (x instanceof DialogueBrain.FactCondition f) out.add(f.fact().key()); }
}
