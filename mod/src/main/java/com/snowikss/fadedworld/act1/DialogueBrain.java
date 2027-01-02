package com.snowikss.fadedworld.act1;

import java.util.*;

/** Pure Java dialogue state machine. Call on the authoritative server thread.
 * Tree data, localization, NPC presence, actual acts and memory unlocks are supplied by the game.
 * Do not expose fact/relationship mutators to untrusted client packets. */
public final class DialogueBrain {
    public record Settings(int minRelation, int initialRelation, int maxRelation) {
        public static final int MAX_REPLIES = 3; // Per role, a structural UI limit.
        public Settings {
            require(minRelation <= initialRelation && initialRelation <= maxRelation
                    && minRelation < maxRelation, "Invalid relation range");
        }
        public static Settings defaults() { return new Settings(-100, 0, 100); }
    }

    public enum Scope { ACTOR, SHARED }
    public enum FactKind { FLAG, ACT, MEMORY }
    public record Fact(FactKind kind, String key) {
        public Fact { required(kind); key = id(key); }
    }
    public sealed interface Condition permits FactCondition, RelationCondition {}
    public record FactCondition(Scope scope, Fact fact, boolean expected) implements Condition {
        public FactCondition { required(scope); required(fact); }
    }
    /** Inclusive interval, evaluated for the player whose answer is being considered. */
    public record RelationCondition(int min, int max) implements Condition {
        public RelationCondition { require(min <= max, "Invalid relation condition"); }
    }
    public record FlagChange(Scope scope, String key, boolean value) {
        public FlagChange { required(scope); key = id(key); }
    }
    /** Effects are committed only for the answer the initiator accepts. */
    public record Effect(int relationDelta, List<FlagChange> flags) {
        public Effect { flags = list(flags); }
        public static Effect none() { return new Effect(0, List.of()); }
    }
    public record Reply(String id, String textKey, String nextNode,
                        List<Condition> conditions, Effect effect) {
        public Reply {
            id = DialogueBrain.id(id); textKey = DialogueBrain.id(textKey);
            if (nextNode != null) nextNode = DialogueBrain.id(nextNode);
            conditions = list(conditions); required(effect);
        }
    }
    /** First matching variant wins; the default line is used otherwise. */
    public record LineVariant(String textKey, List<Condition> conditions) {
        public LineVariant { textKey = id(textKey); conditions = list(conditions); }
    }
    public record Node(String id, String sayKey, List<LineVariant> variants,
                       List<Reply> initiatorReplies, List<Reply> partnerReplies) {
        public Node {
            id = DialogueBrain.id(id); sayKey = DialogueBrain.id(sayKey);
            variants = list(variants); initiatorReplies = list(initiatorReplies);
            partnerReplies = list(partnerReplies);
            validateReplies(initiatorReplies); validateReplies(partnerReplies);
        }
        public Node(String id, String sayKey, List<Reply> initiatorReplies, List<Reply> partnerReplies) {
            this(id, sayKey, List.of(), initiatorReplies, partnerReplies);
        }
    }
    public record Tree(String id, String npcId, String entryNode, Map<String, Node> nodes) {
        public Tree {
            id = DialogueBrain.id(id); npcId = DialogueBrain.id(npcId);
            entryNode = DialogueBrain.id(entryNode); nodes = sorted(nodes);
            require(nodes.containsKey(entryNode), "Missing entry node");
            for (var e : nodes.entrySet()) {
                require(e.getKey().equals(e.getValue().id()), "Node key mismatch");
                for (Reply r : e.getValue().initiatorReplies()) validateTarget(nodes, r);
                for (Reply r : e.getValue().partnerReplies()) validateTarget(nodes, r);
            }
        }
    }
    public enum Role { INITIATOR, PARTNER }
    public record ChoiceKey(String treeId, String nodeId, Role role, String replyId) {
        public ChoiceKey { treeId = id(treeId); nodeId = id(nodeId); required(role); replyId = id(replyId); }
    }
    public record MemoryKey(String npcId, UUID player) implements Comparable<MemoryKey> {
        public MemoryKey { npcId = id(npcId); required(player); }
        @Override public int compareTo(MemoryKey other) {
            int c = npcId.compareTo(other.npcId);
            return c != 0 ? c : player.compareTo(other.player);
        }
    }
    public record PersonMemory(int relation, Set<ChoiceKey> spoken, Set<ChoiceKey> accepted) {
        public PersonMemory {
            spoken = set(spoken); accepted = set(accepted);
            require(spoken.containsAll(accepted), "Accepted answer was not spoken");
        }
    }
    /** revision changes even when a dialogue loops back to the same node. */
    public record Session(long id, long revision, String treeId, String nodeId,
                          UUID initiator, UUID partner, String proposedReply) {
        public Session {
            require(id > 0 && revision >= 0, "Invalid session token");
            treeId = DialogueBrain.id(treeId); nodeId = DialogueBrain.id(nodeId);
            required(initiator);
            require(!initiator.equals(partner), "Partner equals initiator");
            if (proposedReply != null) {
                DialogueBrain.id(proposedReply);
                require(partner != null, "Proposal without partner");
            }
        }
    }
    public record Option(String id, String textKey) {}
    public record View(Session session, String npcId, String sayKey, List<Option> initiatorReplies,
                       List<Option> partnerReplies, Option proposal, boolean proposalAvailable) {
        public View { initiatorReplies = list(initiatorReplies); partnerReplies = list(partnerReplies); }
    }
    public record Decision(UUID speaker, ChoiceKey choice, String nextNode, boolean ended) {}
    public record Snapshot(Settings settings, Map<String, Tree> trees, Set<Fact> sharedFacts,
                           Map<UUID, Set<Fact>> playerFacts, Map<MemoryKey, PersonMemory> memories,
                           Map<Long, Session> sessions, long lastSessionId) {
        public Snapshot {
            required(settings); trees = sorted(trees); sharedFacts = set(sharedFacts);
            required(playerFacts);
            TreeMap<UUID, Set<Fact>> copy = new TreeMap<>();
            for (var e : playerFacts.entrySet()) copy.put(required(e.getKey()), set(e.getValue()));
            playerFacts = Collections.unmodifiableMap(copy);
            memories = sorted(memories); sessions = sorted(sessions);
            require(lastSessionId >= 0, "Invalid session counter");
        }
    }

    private final Settings settings;
    private final Map<String, Tree> trees;
    private final Set<String> npcs = new HashSet<>();
    private final Set<Fact> sharedFacts = new HashSet<>();
    private final TreeMap<UUID, Set<Fact>> playerFacts = new TreeMap<>();
    private final TreeMap<MemoryKey, PersonMemory> memories = new TreeMap<>();
    private final TreeMap<Long, Session> sessions = new TreeMap<>();
    private long lastSessionId;

    public DialogueBrain(Collection<Tree> trees) { this(Settings.defaults(), trees); }
    public DialogueBrain(Settings settings, Collection<Tree> trees) {
        this.settings = required(settings);
        TreeMap<String, Tree> data = new TreeMap<>();
        for (Tree t : required(trees)) {
            required(t); require(!data.containsKey(t.id()), "Duplicate tree id");
            data.put(t.id(), t); npcs.add(t.npcId());
        }
        this.trees = Collections.unmodifiableMap(data);
    }
    public Settings settings() { return settings; }
    public Map<String, Tree> trees() { return trees; }

    public boolean hasSharedFact(Fact fact) { return sharedFacts.contains(required(fact)); }
    public boolean hasPlayerFact(UUID player, Fact fact) {
        return playerFacts.getOrDefault(required(player), Set.of()).contains(required(fact));
    }
    public void setSharedFlag(String key, boolean value) { change(null, new Fact(FactKind.FLAG, key), value); }
    public void setPlayerFlag(UUID player, String key, boolean value) { change(required(player), new Fact(FactKind.FLAG, key), value); }
    public void recordSharedAct(String key) { change(null, new Fact(FactKind.ACT, key), true); }
    public void recordAct(UUID player, String key) { change(required(player), new Fact(FactKind.ACT, key), true); }
    public void unlockSharedMemory(String key) { change(null, new Fact(FactKind.MEMORY, key), true); }
    public void unlockMemory(UUID player, String key) { change(required(player), new Fact(FactKind.MEMORY, key), true); }
    private void change(UUID player, Fact fact, boolean value) {
        if (player == null) { if (value) sharedFacts.add(fact); else sharedFacts.remove(fact); return; }
        if (value) playerFacts.computeIfAbsent(player, ignored -> new HashSet<>()).add(fact);
        else {
            Set<Fact> facts = playerFacts.get(player);
            if (facts != null) { facts.remove(fact); if (facts.isEmpty()) playerFacts.remove(player); }
        }
    }
    public PersonMemory memory(String npcId, UUID player) {
        require(npcs.contains(id(npcId)), "Unknown NPC");
        return memories.getOrDefault(new MemoryKey(npcId, player),
                new PersonMemory(settings.initialRelation(), Set.of(), Set.of()));
    }
    public int relation(String npcId, UUID player) { return memory(npcId, player).relation(); }
    public void adjustRelation(String npcId, UUID player, int delta) {
        PersonMemory m = memory(npcId, player);
        saveMemory(new MemoryKey(npcId, player), new PersonMemory(clamp((long) m.relation() + delta), m.spoken(), m.accepted()));
    }
    private int clamp(long value) { return (int) Math.max(settings.minRelation(), Math.min(settings.maxRelation(), value)); }
    private void saveMemory(MemoryKey key, PersonMemory m) {
        if (m.relation() == settings.initialRelation() && m.spoken().isEmpty()) memories.remove(key);
        else memories.put(key, m);
    }

    /** Partner is optional; the game verifies consent and proximity. One live dialogue per NPC/player. */
    public long start(String treeId, UUID initiator, UUID partner) {
        Tree t = tree(treeId); required(initiator);
        require(!initiator.equals(partner), "Partner equals initiator");
        requireFree(t.npcId(), initiator, partner);
        require(lastSessionId < Long.MAX_VALUE, "Session counter exhausted");
        long next = lastSessionId + 1;
        Session s = new Session(next, 0, t.id(), t.entryNode(), initiator, partner, null);
        sessions.put(next, s); lastSessionId = next;
        return next;
    }
    private void requireFree(String npc, UUID a, UUID b) {
        for (Session s : sessions.values()) {
            require(!tree(s.treeId()).npcId().equals(npc), "NPC already in dialogue");
            require(!participates(s, a) && (b == null || !participates(s, b)), "Player already in dialogue");
        }
    }
    private static boolean participates(Session s, UUID p) { return p.equals(s.initiator()) || p.equals(s.partner()); }
    public boolean isActive(long sessionId) { return sessions.containsKey(sessionId); }
    private Session session(long sid) { return required(sessions.get(sid)); }
    private Tree tree(String key) { return required(trees.get(id(key))); }
    private Node node(Session s) { return tree(s.treeId()).nodes().get(s.nodeId()); }
    private Session current(long sid, long revision) {
        Session s = session(sid); require(s.revision() == revision, "Stale dialogue revision"); return s;
    }
    private boolean matches(List<Condition> conditions, String npc, UUID actor) {
        for (Condition c : conditions) {
            if (c instanceof FactCondition f) {
                boolean actual = f.scope() == Scope.SHARED ? hasSharedFact(f.fact()) : hasPlayerFact(actor, f.fact());
                if (actual != f.expected()) return false;
            } else if (c instanceof RelationCondition r) {
                int v = relation(npc, actor); if (v < r.min() || v > r.max()) return false;
            }
        }
        return true;
    }
    private List<Option> options(List<Reply> replies, String npc, UUID actor) {
        List<Option> result = new ArrayList<>();
        for (Reply r : replies) if (matches(r.conditions(), npc, actor)) result.add(option(r));
        return List.copyOf(result);
    }
    private static Option option(Reply r) { return new Option(r.id(), r.textKey()); }
    public View view(long sid) {
        Session s = session(sid); Node n = node(s); String npc = tree(s.treeId()).npcId();
        String line = n.sayKey();
        for (LineVariant v : n.variants()) if (matches(v.conditions(), npc, s.initiator())) { line = v.textKey(); break; }
        Reply p = s.proposedReply() == null ? null : find(n.partnerReplies(), s.proposedReply());
        return new View(s, npc, line, options(n.initiatorReplies(), npc, s.initiator()),
                s.partner() == null ? List.of() : options(n.partnerReplies(), npc, s.partner()),
                p == null ? null : option(p), p != null && matches(p.conditions(), npc, s.partner()));
    }
    private static Reply find(List<Reply> replies, String key) {
        id(key); for (Reply r : replies) if (r.id().equals(key)) return r;
        throw new IllegalArgumentException("Unknown reply");
    }
    private Reply available(Session s, Role role, String key) {
        UUID actor = role == Role.INITIATOR ? s.initiator() : required(s.partner());
        Reply r = find(role == Role.INITIATOR ? node(s).initiatorReplies() : node(s).partnerReplies(), key);
        require(matches(r.conditions(), tree(s.treeId()).npcId(), actor), "Reply conditions not met");
        return r;
    }
    private static ChoiceKey choice(Session s, Role role, Reply r) { return new ChoiceKey(s.treeId(), s.nodeId(), role, r.id()); }
    private void record(Session s, Role role, Reply r, boolean accepted) {
        UUID actor = role == Role.INITIATOR ? s.initiator() : s.partner();
        String npc = tree(s.treeId()).npcId(); PersonMemory old = memory(npc, actor);
        ChoiceKey key = choice(s, role, r);
        Set<ChoiceKey> spoken = new HashSet<>(old.spoken()); spoken.add(key);
        Set<ChoiceKey> chosen = new HashSet<>(old.accepted()); if (accepted) chosen.add(key);
        int relation = accepted ? clamp((long) old.relation() + r.effect().relationDelta()) : old.relation();
        saveMemory(new MemoryKey(npc, actor), new PersonMemory(relation, spoken, chosen));
        if (accepted) for (FlagChange f : r.effect().flags())
            change(f.scope() == Scope.SHARED ? null : actor, new Fact(FactKind.FLAG, f.key()), f.value());
    }
    /** Proposal is spoken and remembered, but does not branch or apply effects. One per node visit. */
    public void propose(long sid, long revision, UUID actor, String replyId) {
        Session s = current(sid, revision);
        require(required(actor).equals(s.partner()), "Only partner may propose");
        require(s.proposedReply() == null, "Partner already spoke at this node");
        Reply r = available(s, Role.PARTNER, replyId);
        require(s.revision() < Long.MAX_VALUE, "Revision exhausted");
        record(s, Role.PARTNER, r, false);
        sessions.put(sid, new Session(sid, s.revision() + 1, s.treeId(), s.nodeId(), s.initiator(), s.partner(), r.id()));
    }
    public Decision chooseOwn(long sid, long revision, UUID actor, String replyId) {
        Session s = current(sid, revision); require(required(actor).equals(s.initiator()), "Only initiator decides");
        return commit(s, Role.INITIATOR, available(s, Role.INITIATOR, replyId));
    }
    public Decision acceptPartner(long sid, long revision, UUID actor) {
        Session s = current(sid, revision); require(required(actor).equals(s.initiator()), "Only initiator decides");
        require(s.proposedReply() != null, "No partner proposal");
        return commit(s, Role.PARTNER, available(s, Role.PARTNER, s.proposedReply()));
    }
    private Decision commit(Session s, Role role, Reply r) {
        if (r.nextNode() != null) require(s.revision() < Long.MAX_VALUE, "Revision exhausted");
        record(s, role, r, true);
        boolean ended = r.nextNode() == null;
        if (ended) sessions.remove(s.id());
        else sessions.put(s.id(), new Session(s.id(), s.revision() + 1, s.treeId(), r.nextNode(), s.initiator(), s.partner(), null));
        return new Decision(role == Role.INITIATOR ? s.initiator() : s.partner(), choice(s, role, r), r.nextNode(), ended);
    }
    /** Also closes terminal nodes with no answers. Only the initiator may cancel through UI. */
    public void close(long sid, long revision, UUID actor) {
        Session s = current(sid, revision); require(required(actor).equals(s.initiator()), "Only initiator closes");
        sessions.remove(sid);
    }
    /** Trusted server cleanup for disconnect, NPC removal, or invalid proximity. */
    public void abort(long sid) { sessions.remove(sid); }
    public Snapshot snapshot() { return new Snapshot(settings, trees, sharedFacts, playerFacts, memories, sessions, lastSessionId); }
    public static DialogueBrain restore(Snapshot s) {
        required(s); DialogueBrain b = new DialogueBrain(s.settings(), s.trees().values());
        require(b.trees.equals(s.trees()), "Tree map key mismatch");
        b.sharedFacts.addAll(s.sharedFacts());
        for (var e : s.playerFacts().entrySet()) {
            require(!e.getValue().isEmpty(), "Empty saved personal facts");
            b.playerFacts.put(e.getKey(), new HashSet<>(e.getValue()));
        }
        for (var e : s.memories().entrySet()) {
            MemoryKey k = e.getKey(); PersonMemory m = e.getValue();
            require(b.npcs.contains(k.npcId()) && b.clamp(m.relation()) == m.relation(), "Invalid saved memory");
            require(m.relation() != b.settings.initialRelation() || !m.spoken().isEmpty(), "Redundant saved memory");
            for (ChoiceKey c : m.spoken()) {
                Tree t = b.tree(c.treeId()); require(t.npcId().equals(k.npcId()), "Wrong NPC in history");
                Node n = required(t.nodes().get(c.nodeId()));
                find(c.role() == Role.INITIATOR ? n.initiatorReplies() : n.partnerReplies(), c.replyId());
            }
            b.memories.put(k, m);
        }
        for (var e : s.sessions().entrySet()) {
            Session v = e.getValue(); Tree t = b.tree(v.treeId()); Node n = required(t.nodes().get(v.nodeId()));
            require(e.getKey() == v.id() && v.id() <= s.lastSessionId(), "Invalid saved session id");
            b.requireFree(t.npcId(), v.initiator(), v.partner());
            if (v.proposedReply() != null) {
                require(v.revision() > 0, "Proposal without revision");
                Reply r = find(n.partnerReplies(), v.proposedReply());
                require(b.memory(t.npcId(), v.partner()).spoken().contains(choice(v, Role.PARTNER, r)), "Missing proposal history");
            }
            b.sessions.put(v.id(), v);
        }
        b.lastSessionId = s.lastSessionId(); return b;
    }
    private static void validateReplies(List<Reply> replies) {
        require(replies.size() <= Settings.MAX_REPLIES, "Too many replies");
        Set<String> ids = new HashSet<>();
        for (Reply r : replies) require(ids.add(r.id()), "Duplicate reply id");
    }
    private static void validateTarget(Map<String, Node> nodes, Reply r) {
        require(r.nextNode() == null || nodes.containsKey(r.nextNode()), "Missing reply target");
    }
    private static String id(String value) { require(value != null && !value.isBlank(), "Invalid key"); return value; }
    private static void require(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }
    private static <T> T required(T value) { require(value != null, "Missing value"); return value; }
    private static <T> List<T> list(List<T> source) { required(source); for (T v : source) required(v); return List.copyOf(source); }
    private static <T> Set<T> set(Set<T> source) { required(source); for (T v : source) required(v); return Set.copyOf(source); }
    private static <K extends Comparable<? super K>, V> Map<K,V> sorted(Map<K,V> source) {
        required(source); TreeMap<K,V> result = new TreeMap<>();
        for (var e : source.entrySet()) result.put(required(e.getKey()), required(e.getValue()));
        return Collections.unmodifiableMap(result);
    }
}
