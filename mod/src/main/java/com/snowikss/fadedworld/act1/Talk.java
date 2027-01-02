package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.act1.Act1Map.Spot;
import com.snowikss.fadedworld.act1.DialogueBrain.Fact;
import com.snowikss.fadedworld.act1.DialogueBrain.FactKind;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.TalkPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Conversations of act 1: who can be talked to, what is asked for and what comes of it. What may be said when is decided by {@link DialogueBrain}. */
public final class Talk {
    static final String DARKNESS = "darkness", RAY = "ray", LIGHT = "light";
    /** Where the Ray comes down to, and how much land it takes until he looks at us at all. */
    static final Spot PERCH = HomeLand.PERCH;
    private static final int SEEN_FROM = 4;
    private static final Spot AT = new Spot(0, HomeLand.FLAT, -1);
    private static final double NEAR = 6;
    /** Flags that describe the moment and are not kept. */
    private static final int RESTED = 20 * 60 * 5, PULL = 20 * 60 * 10;

    private static DialogueBrain brain;
    private static ShadeHelper lady;
    private static OldRay ray;
    private static boolean loud;
    private static final Map<String, Long> SESSION = new HashMap<>();
    private static final Map<UUID, Long> RESTS = new HashMap<>(), PULLED = new HashMap<>();
    private static final Map<UUID, Boolean> LAMP = new HashMap<>(), HAUL = new HashMap<>();
    private static final java.util.Set<UUID> MIRROR = new java.util.HashSet<>();
    private static int speaks;

    static void clear() {
        brain = null;
        lady = null;
        HerDay.clear();
        ray = null;
        loud = false;
        SESSION.clear();
        RESTS.clear();
        PULLED.clear();
        LAMP.clear();
        HAUL.clear();
        MIRROR.clear();
        speaks = 0;
    }

    static void discard() {
        if (lady != null) lady.discard();
        if (ray != null) ray.discard();
    }

    static void ready(Act1State state) {
        brain = new DialogueBrain(List.of(TalkScript.read(DARKNESS, text(DARKNESS)), TalkScript.read(RAY, text(RAY)), TalkScript.read(LIGHT, text(LIGHT))));
        for (String id : state.talk.getAllKeys()) {
            CompoundTag t = state.talk.getCompound(id);
            UUID p = UUID.fromString(id);
            for (String npc : brain.trees().keySet()) brain.adjustRelation(npc, p, t.getInt("rel_" + npc));
            for (String f : t.getString("flags").split(" ")) if (!f.isEmpty()) brain.setPlayerFlag(p, f, true);
        }
    }

    private static String text(String npc) {
        try (InputStream in = Talk.class.getResourceAsStream("/fadedworld_talk/" + npc + ".txt")) {
            if (in == null) throw new IOException("no words for " + npc);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void save(Act1State state) {
        CompoundTag all = new CompoundTag();
        brain.snapshot().playerFacts().forEach((p, facts) -> {
            CompoundTag t = new CompoundTag();
            StringBuilder flags = new StringBuilder();
            for (Fact f : facts) if (f.kind() == FactKind.FLAG && !f.key().startsWith("has_") && !f.key().startsWith("saw_") && !f.key().equals("rested") && !f.key().equals("ride_now") && !f.key().equals("finished")) flags.append(f.key()).append(' ');
            t.putString("flags", flags.toString());
            for (String npc : brain.trees().keySet()) t.putInt("rel_" + npc, brain.relation(npc, p));
            all.put(p.toString(), t);
        });
        state.talk = all;
        state.setDirty();
    }

    static boolean flag(UUID p, String key) {
        return brain != null && brain.hasPlayerFact(p, new Fact(FactKind.FLAG, key));
    }

    static int closeness(UUID p) {
        return brain == null ? 0 : brain.relation(DARKNESS, p);
    }

    // ------------------------------------------------------------------ time

    /** She has a body once the house has a first floor of its own. */
    static boolean home(Act1State s) {
        return s.stage >= 1;
    }

    static void tick(ServerLevel level, Act1State state) {
        if (home(state) && (lady == null || lady.isRemoved() || lady.level() != level)) {
            lady = ModEntities.SHAWLED.get().create(level);
            Vec3 v = Act1.feet(AT);
            lady.moveTo(v.x, v.y, v.z, 200, 0);
            lady.setYHeadRot(200);
            lady.setYBodyRot(200);
            level.addFreshEntity(lady);
        }
        if (Home.taken(state) >= SEEN_FROM && (ray == null || ray.isRemoved() || ray.level() != level)) {
            ray = ModEntities.OLD_RAY.get().create(level);
            ray.moveTo(40, 64 + 34, 20, 90, 0);
            level.addFreshEntity(ray);
        }
        // whoever waits at the stone is noticed from above
        if (ray != null) {
            boolean wanted = SESSION.containsKey(RAY) || level.getNearestPlayer(PERCH.x() + 0.5, 64 + PERCH.y(), PERCH.z() + 0.5, 9, q -> !q.isSpectator()) != null;
            ray.wanted(wanted);
            // the far side of his circle may lie where the world stands still: called, he comes out of the near sky
            if (wanted && Math.hypot(ray.getX() - PERCH.x(), ray.getZ() - PERCH.z()) > 48) ray.moveTo(PERCH.x() + 36, 64 + 32, PERCH.z() + 12, 90, 0);
        }
        for (var e : new ArrayList<>(SESSION.entrySet())) {
            long id = e.getValue();
            if (!brain.isActive(id)) {
                SESSION.remove(e.getKey());
                continue;
            }
            var s = brain.view(id).session();
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(s.initiator());
            Mob who = body(e.getKey());
            if (p == null || who == null || p.level() != level || p.distanceTo(who) > (who == lady ? NEAR + 3 : who == ray ? 16 : 34)) end(level.getServer(), e.getKey(), id, s.initiator(), s.partner());
        }
        if (lady == null) return;
        if (speaks > 0) speaks -= 4;
        boolean busy = SESSION.containsKey(DARKNESS);
        lady.show(speaks > 0, busy && speaks <= 0);
        ServerPlayer near = level.getNearestPlayer(lady.getX(), lady.getY(), lady.getZ(), 7, q -> !q.isSpectator()) instanceof ServerPlayer p ? p : null;
        HerDay.tick(level, lady, busy);
        if (busy && near != null) {
            if (HerDay.idle()) Crew.face(lady, near.getEyePosition());
            else lady.getLookControl().setLookAt(near, 20, 20);
        }
    }

    private static Mob body(String npc) {
        return npc.equals(LIGHT) ? Giant.body() : npc.equals(RAY) ? ray : lady;
    }

    private static void end(MinecraftServer server, String npc, long id, UUID... to) {
        if (brain.isActive(id)) brain.abort(id);
        SESSION.remove(npc);
        for (UUID u : to) if (u != null && server.getPlayerList().getPlayer(u) != null) Net.to(server.getPlayerList().getPlayer(u), TalkPacket.closed());
    }

    /** The talk with the Light breaks off. */
    static void hush(MinecraftServer server) {
        Long id = SESSION.get(LIGHT);
        if (id == null) return;
        var s = brain.view(id).session();
        end(server, LIGHT, id, s.initiator(), s.partner());
    }

    // ------------------------------------------------------------------ the conversation

    static void click(ServerPlayer p, Mob h) {
        if (brain == null || h == null || h != lady && h != ray && (h != Giant.body() || !Giant.listens())) return;
        String npc = h == ray ? RAY : h == lady ? DARKNESS : LIGHT;
        Long open = SESSION.get(npc);
        if (open != null && brain.isActive(open)) {
            var s = brain.view(open).session();
            if (p.getUUID().equals(s.initiator()) || p.getUUID().equals(s.partner())) send(p.server, npc);
            else Act1.say(p, "Сейчас идёт разговор с другим.", ChatFormatting.GRAY);
            return;
        }
        ServerPlayer other = null;
        for (ServerPlayer o : p.serverLevel().players()) if (o != p && !o.isSpectator() && o.distanceTo(h) < (h == lady ? NEAR : h == ray ? 12 : 34)) other = o;
        moment(p);
        if (other != null) moment(other);
        if (h == ray) brain.setPlayerFlag(p.getUUID(), "ray_met", true);
        SESSION.put(npc, brain.start(npc, p.getUUID(), other == null ? null : other.getUUID()));
        send(p.server, npc);
    }

    /** What is true right now. */
    private static void moment(ServerPlayer p) {
        UUID id = p.getUUID();
        long now = p.level().getGameTime();
        brain.setPlayerFlag(id, "has_flower", Crew.shield(p) > 0);
        brain.setPlayerFlag(id, "has_lamp", flag(id, "want_lamp") && LAMP.getOrDefault(id, false));
        brain.setPlayerFlag(id, "has_haul", flag(id, "want_haul") && HAUL.getOrDefault(id, false));
        brain.setPlayerFlag(id, "has_mirror", flag(id, "want_mirror") && MIRROR.contains(id));
        brain.setPlayerFlag(id, "rested", RESTS.getOrDefault(id, Long.MIN_VALUE) > now);
        brain.setPlayerFlag(id, "has_promise", RaidPlan.site(Act1State.get(p.server).shards) >= RaidPlan.SHARDS.length);
        brain.setPlayerFlag(id, "saw_alarm", loud);
        brain.setPlayerFlag(id, "saw_all", Act1State.get(p.server).found == 7);
        brain.setPlayerFlag(id, "finished", Hall.finished(Act1State.get(p.server)));
    }

    public static void answer(ServerPlayer p, long id, long revision, int kind, String reply) {
        if (brain == null || !Act1.isHere(p.level())) return;
        String npc = SESSION.entrySet().stream().filter(e -> e.getValue() == id).map(Map.Entry::getKey).findFirst().orElse(null);
        if (npc == null || !brain.isActive(id)) {
            Net.to(p, TalkPacket.closed());
            return;
        }
        var s = brain.view(id).session();
        try {
            switch (kind) {
                case TalkPacket.PROPOSE -> brain.propose(id, revision, p.getUUID(), reply);
                case TalkPacket.CLOSE -> {
                    if (p.getUUID().equals(s.initiator())) end(p.server, npc, id, s.initiator(), s.partner());
                    return;
                }
                default -> {
                    var d = kind == TalkPacket.ACCEPT ? brain.acceptPartner(id, revision, p.getUUID()) : brain.chooseOwn(id, revision, p.getUUID(), reply);
                    came(p.server, d.speaker());
                    save(Act1State.get(p.server));
                    if (d.ended()) {
                        end(p.server, npc, id, s.initiator(), s.partner());
                        return;
                    }
                }
            }
        } catch (IllegalArgumentException stale) {
            // two clicks at once, or the window was a moment behind: the present state is sent again
        }
        send(p.server, npc);
    }

    /** What an answer has changed outside the talk. */
    private static void came(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p == null) return;
        if (flag(id, "q_flower") && flag(id, "has_flower")) {
            Crew.forget(id);
            brain.setPlayerFlag(id, "has_flower", false);
        }
        if (flag(id, "q_lamp") && flag(id, "has_lamp")) {
            brain.setPlayerFlag(id, "has_lamp", false);
            Act1.say(p, "Теперь ноша почти не замедляет тебя.", ChatFormatting.LIGHT_PURPLE);
        }
        if (flag(id, "q_mirror") && MIRROR.remove(id)) {
            brain.setPlayerFlag(id, "has_mirror", false);
            Act1.say(p, "Старый Скат теперь носит тебя к границе.", ChatFormatting.LIGHT_PURPLE);
        }
        if (Giant.listens()) {
            if (flag(id, "end_sleep")) Giant.end(1);
            else if (flag(id, "end_eat")) Giant.end(2);
            else if (flag(id, "light_wait")) {
                brain.setPlayerFlag(id, "light_wait", false);
                brain.setPlayerFlag(id, "light_met", true);
                Giant.part();
            }
        }
        if (flag(id, "ride_now")) {
            brain.setPlayerFlag(id, "ride_now", false);
            fly(p);
        }
        if (flag(id, "q_haul") && flag(id, "has_haul")) {
            brain.setPlayerFlag(id, "has_haul", false);
            Act1.say(p, "Раз в десять минут она вытащит тебя из рук жителей вместе с ношей.", ChatFormatting.LIGHT_PURPLE);
        }
        if (flag(id, "rested") && RESTS.getOrDefault(id, Long.MIN_VALUE) <= p.level().getGameTime()) RESTS.put(id, p.level().getGameTime() + RESTED);
    }

    private static void send(MinecraftServer server, String npc) {
        long id = SESSION.get(npc);
        var v = brain.view(id);
        var s = v.session();
        Mob who = body(npc);
        ServerPlayer a = server.getPlayerList().getPlayer(s.initiator()), b = s.partner() == null ? null : server.getPlayerList().getPlayer(s.partner());
        String line = npc.equals(DARKNESS) ? Act1Story.broken(v.sayKey(), Act1Story.clarity(Act1State.get(server)) + 0.25) : v.sayKey();
        if (who == lady) speaks = 30 + line.length();
        who.level().playSound(null, who.blockPosition(), who == lady ? com.snowikss.fadedworld.registry.ModSounds.act1("lady") : who != ray ? SoundEvents.BEACON_AMBIENT : com.snowikss.fadedworld.registry.ModSounds.RAY_SONG.get(), SoundSource.NEUTRAL, who == lady ? 0.8F : who == ray ? 0.5F : 1.5F, who == lady ? 1 : who == ray ? 0.8F : 0.5F);
        String partner = b == null ? "" : b.getGameProfile().getName(), said = v.proposal() == null ? "" : v.proposal().textKey();
        if (a != null) Net.to(a, new TalkPacket(id, s.revision(), who.getId(), line, false, v.initiatorReplies().stream().map(o -> new TalkPacket.Answer(o.id(), o.textKey())).toList(),
                partner, v.proposalAvailable() ? said : "", brain.relation(npc, a.getUUID())));
        if (b != null) Net.to(b, new TalkPacket(id, s.revision(), who.getId(), line, true, v.proposal() != null ? List.of() : v.partnerReplies().stream().map(o -> new TalkPacket.Answer(o.id(), o.textKey())).toList(),
                a == null ? "" : a.getGameProfile().getName(), said, brain.relation(npc, b.getUUID())));
    }

    // ------------------------------------------------------------------ what she asked for and what she gives

    /** A lantern out in the land was put out. */
    static void lampOut(ServerPlayer p) {
        if (flag(p.getUUID(), "want_lamp")) LAMP.put(p.getUUID(), true);
    }

    /** So many things were laid down at once. */
    static void brought(ServerPlayer p, int things, int most) {
        if (things >= most && flag(p.getUUID(), "want_haul")) HAUL.put(p.getUUID(), true);
    }

    /** A small mirror was carried out of one of their houses. */
    static void mirror(ServerPlayer p) {
        if (flag(p.getUUID(), "want_mirror")) MIRROR.add(p.getUUID());
    }

    /** On his wing to the last of our land before the next beacon. */
    private static void fly(ServerPlayer p) {
        Act1State s = Act1State.get(p.server);
        int next = Home.nextBeacon(s);
        Spot b = Home.land().beacons.get(next < 0 ? 8 : next), to = null;
        for (double k = 0.97; k > 0.2 && to == null; k -= 0.02) {
            int x = (int) Math.round(b.x() * k), z = (int) Math.round(b.z() * k);
            if (Home.ours(s, Home.land().part(x, z)) && Home.land().free(x, z) && Home.land().height(x, z) >= HomeLand.WATER) to = Home.land().on(x, z);
        }
        if (to == null) return;
        Vec3 v = Act1.feet(to);
        p.serverLevel().playSound(null, p.blockPosition(), com.snowikss.fadedworld.registry.ModSounds.RAY_SONG.get(), SoundSource.NEUTRAL, 1, 1.1F);
        Net.to(p, new com.snowikss.fadedworld.network.FadePacket(1, 10));
        com.snowikss.fadedworld.game.Scheduler.later(24, () -> {
            if (!Act1.isHere(p.level()) || Act1.away()) return;
            p.fallDistance = 0;
            p.teleportTo(p.serverLevel(), v.x, v.y, v.z, (float) Math.toDegrees(Math.atan2(-(b.x() - v.x), b.z() - v.z)), 0);
            Net.to(p, new com.snowikss.fadedworld.network.FadePacket(0, 25));
            p.serverLevel().sendParticles(com.snowikss.fadedworld.registry.ModParticles.DARK_WISP.get(), v.x, v.y + 1, v.z, 30, 0.6, 0.8, 0.6, 0.03);
        });
    }

    static void alarm() {
        loud = true;
    }

    static OldRay ray() {
        return ray;
    }

    static double weight(UUID p) {
        if (Works.level(Act1State.get(net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer()), WorksPlan.SHOP) >= 2) return 0;
        return flag(p, "q_lamp") ? 0.015 : 0.045;
    }

    /** @return whether she pulls the caught one out, load and all */
    static boolean pulls(ServerPlayer p) {
        long now = p.level().getGameTime();
        if (!flag(p.getUUID(), "q_haul") || PULLED.getOrDefault(p.getUUID(), Long.MIN_VALUE) > now) return false;
        PULLED.put(p.getUUID(), now + PULL);
        return true;
    }

    /** For the panel: she waits, or something she asked for can be brought to her. */
    static String calls(ServerPlayer p, Act1State s) {
        UUID id = p.getUUID();
        if (!home(s) || lady == null) return "";
        if (!flag(id, "met")) return "У дома кто-то ждёт. Поговори";
        if (ray != null && brain.relation(RAY, id) == 0 && !flag(id, "ray_met")) return "Кто-то кружит над домом. Встань у камня";
        moment(p);
        if (flag(id, "want_flower") && !flag(id, "q_flower") && flag(id, "has_flower")) return "Отнеси ей цветок";
        if (!flag(id, "q_lamp") && flag(id, "has_lamp") || !flag(id, "q_haul") && flag(id, "has_haul")) return "Она ждёт, загляни";
        if (!flag(id, "q_mirror") && flag(id, "has_mirror")) return "Отнеси зеркальце Скату";
        return "";
    }

    /** Where the panel should point while it calls. */
    static Vec3 at(String calls) {
        return Act1.feet((calls.startsWith("Кто-то кружит") || calls.endsWith("Скату")) ? PERCH : AT);
    }

    static ShadeHelper lady() {
        return lady;
    }

    private Talk() {}
}
