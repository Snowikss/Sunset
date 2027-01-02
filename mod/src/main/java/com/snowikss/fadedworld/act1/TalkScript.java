package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.DialogueBrain.Condition;
import com.snowikss.fadedworld.act1.DialogueBrain.Effect;
import com.snowikss.fadedworld.act1.DialogueBrain.Fact;
import com.snowikss.fadedworld.act1.DialogueBrain.FactCondition;
import com.snowikss.fadedworld.act1.DialogueBrain.FactKind;
import com.snowikss.fadedworld.act1.DialogueBrain.FlagChange;
import com.snowikss.fadedworld.act1.DialogueBrain.LineVariant;
import com.snowikss.fadedworld.act1.DialogueBrain.Node;
import com.snowikss.fadedworld.act1.DialogueBrain.RelationCondition;
import com.snowikss.fadedworld.act1.DialogueBrain.Reply;
import com.snowikss.fadedworld.act1.DialogueBrain.Scope;
import com.snowikss.fadedworld.act1.DialogueBrain.Tree;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads a conversation from a plain text (resources/fadedworld_talk, the format is told at the top of each file). The words themselves are the keys. */
public final class TalkScript {
    public static Tree read(String npc, String text) {
        Map<String, Node> nodes = new LinkedHashMap<>();
        String id = null, say = null, entry = null;
        List<LineVariant> variants = new ArrayList<>();
        List<Reply> ours = new ArrayList<>(), partners = new ArrayList<>();
        int n = 0;
        for (String raw : (text + "\n@ end | end").split("\n")) {
            n++;
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.substring(1).split("\\|", -1);
            for (int i = 0; i < p.length; i++) p[i] = p[i].strip();
            switch (line.charAt(0)) {
                case '@' -> {
                    if (id != null) nodes.put(id, new Node(id, say, variants, ours, partners));
                    if (entry == null) entry = p[0];
                    id = p[0];
                    say = p[1];
                    variants = new ArrayList<>();
                    ours = new ArrayList<>();
                    partners = new ArrayList<>();
                }
                case '?' -> variants.add(new LineVariant(p[1], conditions(p[0])));
                case '>', '~' -> (line.charAt(0) == '>' ? ours : partners).add(new Reply(p[0], p[1], p[2].equals("-") ? null : p[2], conditions(p[3]), effect(p.length > 4 ? p[4] : "")));
                default -> throw new IllegalArgumentException(npc + ", line " + n + ": " + line);
            }
        }
        return new Tree(npc, npc, entry, nodes);
    }

    private static List<Condition> conditions(String s) {
        List<Condition> out = new ArrayList<>();
        for (String c : s.split(" ")) {
            if (c.isEmpty()) continue;
            if (c.startsWith("rel>=")) out.add(new RelationCondition(Integer.parseInt(c.substring(5)), 100));
            else if (c.startsWith("rel<")) out.add(new RelationCondition(-100, Integer.parseInt(c.substring(4)) - 1));
            else {
                boolean no = c.startsWith("!");
                out.add(new FactCondition(Scope.ACTOR, new Fact(FactKind.FLAG, no ? c.substring(1) : c), !no));
            }
        }
        return out;
    }

    private static Effect effect(String s) {
        int relation = 0;
        List<FlagChange> flags = new ArrayList<>();
        for (String c : s.split(" ")) {
            if (c.isEmpty()) continue;
            if (c.startsWith("set:")) flags.add(new FlagChange(Scope.ACTOR, c.substring(4), true));
            else relation += Integer.parseInt(c.startsWith("+") ? c.substring(1) : c);
        }
        return new Effect(relation, flags);
    }

    private TalkScript() {}
}
