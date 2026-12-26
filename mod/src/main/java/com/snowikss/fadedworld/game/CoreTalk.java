package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.SubtitlePacket;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * SPOILERS. The Core and its neighbours. It notices them once at each step of their return, and now and then some of them sit down
 * around it and the two sides talk in the neighbours' own language. The words always mean the same, so a patient Keeper can learn them.
 */
public final class CoreTalk {
    /** The voice of the Core in their language: drawn over the Core (client/Speech), not among the subtitles. */
    public static final String VOICE = "core_folk";
    private static final double HEARD = 32;
    private static final int REMARK_GAP = 240, FIRST_REMARK = 14, GATHER = 14, MOST = 4;
    private static final Random RANDOM = new Random();

    private static final List<Warmling> CIRCLE = new ArrayList<>();
    /** Seconds: until the next talk may begin, until the next remark, how long they have been gathering. */
    private static int untilTalk = 90, untilRemark = FIRST_REMARK, gathering;
    /** Game time when the present talk is over; the number of the talk, so that an old one falls silent. */
    private static long speakingUntil;
    private static int talk, saidCore, saidFolk, mostSeated;
    private static boolean forced;

    static void clear() {
        CIRCLE.clear();
        untilTalk = 90;
        untilRemark = FIRST_REMARK;
        gathering = 0;
        speakingUntil = 0;
        talk++;
        forced = false;
    }

    static boolean speaking(ServerLevel level) {
        return level.getGameTime() < speakingUntil;
    }

    static void everySecond(ServerLevel level, WorldState s, boolean calm, boolean evening) {
        boolean quiet = s.phase == Phase.IGNITING || NightEvents.isActive();
        if (untilRemark > 0) untilRemark--;
        else if (!quiet) remark(level, s, evening);

        if (quiet || !forced && !calm && !evening) {
            if (!CIRCLE.isEmpty()) stop();
            return;
        }
        if (speaking(level)) {
            hold(s);
            return;
        }
        if (!CIRCLE.isEmpty()) {
            gather(level, s);
            return;
        }
        if (untilTalk > 0) untilTalk--;
        if (untilTalk > 0 || Settlers.nearestTo(level, s.corePos, 24) == null) return;
        if (evening) {
            // They sit there already: a few words before the song.
            for (Warmling w : Settlers.ALIVE) if (w != null && !w.isRemoved() && w.mood() == Warmling.SIT && w.errand == 0 && w.distanceToSqr(Vec3.atCenterOf(s.corePos)) < 49) CIRCLE.add(w);
            if (CIRCLE.size() >= 2) begin(level, s);
            else CIRCLE.clear();
        } else call(s);
    }

    /** The nearest idle ones come and sit down. */
    private static void call(WorldState s) {
        Vec3 core = Vec3.atCenterOf(s.corePos);
        List<Warmling> free = new ArrayList<>();
        for (Warmling w : Settlers.ALIVE) if (Friends.free(w) && w.icon().isEmpty() && w.distanceToSqr(core) < 26 * 26) free.add(w);
        if (free.isEmpty()) {
            untilTalk = 20;
            return;
        }
        free.sort((a, b) -> Double.compare(a.distanceToSqr(core), b.distanceToSqr(core)));
        CIRCLE.addAll(free.subList(0, Math.min(MOST, free.size())));
        gathering = 0;
        hold(s);
    }

    private static void hold(WorldState s) {
        CIRCLE.removeIf(w -> w.isRemoved() || w.sulk > 0 || w.isArmed() || w.homeward > 0);
        for (Warmling w : CIRCLE) {
            w.errand = 2;
            Settlers.sitAround(w, s.corePos, 3.4, w.kind());
        }
    }

    private static void gather(ServerLevel level, WorldState s) {
        hold(s);
        int seated = 0;
        for (Warmling w : CIRCLE) if (w.mood() == Warmling.SIT) seated++;
        if (CIRCLE.isEmpty()) stop();
        else if (seated == CIRCLE.size() || ++gathering > GATHER && seated > 0) begin(level, s);
        else if (gathering > GATHER * 2) stop();
    }

    private static void stop() {
        CIRCLE.clear();
        talk++;
        speakingUntil = 0;
        gathering = 0;
        forced = false;
        untilTalk = 300 + RANDOM.nextInt(240);
    }

    private static void begin(ServerLevel level, WorldState s) {
        CIRCLE.removeIf(w -> w.mood() != Warmling.SIT);
        mostSeated = Math.max(mostSeated, CIRCLE.size());
        int n = 0;
        while (Lines.INSTANCE.has("folk.core." + n)) n++;
        if (n == 0 || CIRCLE.isEmpty()) {
            stop();
            return;
        }
        CompoundTag d = memory(s);
        int which = d.getInt("talk") % n, mine = ++talk, delay = 10;
        d.putInt("talk", which + 1);
        s.setDirty();
        List<Warmling> who = List.copyOf(CIRCLE);
        int turn = RANDOM.nextInt(who.size());
        for (Lines.Line l : Lines.INSTANCE.sequence("folk.core." + which)) {
            boolean core = VOICE.equals(l.voice()), all = "all".equals(l.to());
            Warmling one = who.get(turn % who.size());
            // The same one goes on after the Core's answer; the next one joins in now and then.
            if (!core && RANDOM.nextInt(3) == 0) turn++;
            Scheduler.later(delay, () -> {
                if (talk != mine) return;
                if (core) answer(level, s, l);
                else for (Warmling w : all ? who : List.of(one)) if (!w.isRemoved() && w.sulk == 0) {
                    Settlers.speak(w, l.text(), l.ticks());
                    saidFolk++;
                }
            });
            delay += l.ticks() + 10;
        }
        speakingUntil = level.getGameTime() + delay;
        Scheduler.later(delay + 20, () -> {
            if (talk != mine) return;
            Warmling w = who.get(RANDOM.nextInt(who.size()));
            boolean explain = d.getInt("talk") > 1 && RANDOM.nextInt(5) < 3;
            stop();
            // One of them explains a word to the Keeper who has been listening.
            ServerPlayer p = w.isRemoved() ? null : Settlers.nearestTo(level, w.blockPosition(), 12);
            if (explain && p != null && w.sulk == 0) {
                w.lookFor(p.getEyePosition(), 100);
                Settlers.say(w, "folk.core.word", 2, p);
            }
        });
    }

    private static void answer(ServerLevel level, WorldState s, Lines.Line l) {
        saidCore++;
        Vec3 at = Vec3.atBottomCenterOf(s.corePos).add(0, 1.2 + Math.min(s.stage, 4) * 0.8, 0);
        VoiceIndex.Recording rec = VoiceIndex.find(VOICE, l.text());
        SubtitlePacket words = new SubtitlePacket(VOICE, l.text(), l.ticks(), rec == null ? "" : rec.id());
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(at) < HEARD * HEARD) Net.to(p, words);
        if (l.text().startsWith("...")) return;      // it only keeps silent
        SettlerSounds.coreTalk(level, at, rec != null);
        // A little of its warmth drifts to each of the listeners.
        for (Warmling w : CIRCLE) {
            Vec3 way = w.getEyePosition().subtract(at);
            for (int k = 1; k <= 5; k++) {
                Vec3 q = at.add(way.scale(k / 5.0));
                Scheduler.later(k * 3, () -> level.sendParticles(ModParticles.LIGHT_MOTE.get(), q.x, q.y, q.z, 2, 0.08, 0.08, 0.08, 0.005));
            }
        }
    }

    // ------------------------------------------------------------------ what it says aloud to the Keepers

    private static CompoundTag memory(WorldState s) {
        if (!s.settlers.contains("core")) s.settlers.put("core", new CompoundTag());
        return s.settlers.getCompound("core");
    }

    private static void remark(ServerLevel level, WorldState s, boolean evening) {
        int n = Settlers.count(s);
        if (n == 0) {
            untilRemark = FIRST_REMARK;     // the first one deserves a look before the Core speaks
            return;
        }
        if (once(level, s, "first")) return;
        if (n >= 2 && once(level, s, "more")) return;
        if (n >= Settlers.KINDS && once(level, s, "all")) return;
        if (evening && !speaking(level) && once(level, s, "song")) return;
        if (memory(s).getInt("talk") >= 3 && !speaking(level)) once(level, s, "names");
    }

    private static boolean once(ServerLevel level, WorldState s, String what) {
        if (memory(s).getBoolean(what)) return false;
        List<ServerPlayer> near = near(level, s);
        if (near.isEmpty()) return false;
        memory(s).putBoolean(what, true);
        s.setDirty();
        for (Lines.Line l : Lines.INSTANCE.sequence("core.folk." + what)) Voices.say(level.getServer(), l, near, null);
        untilRemark = REMARK_GAP;
        return true;
    }

    /** Somebody was struck: the Core puts in a word, once a day at most. */
    static void onHit(ServerLevel level, WorldState s) {
        long day = level.getDayTime() / 24000 + 1;
        if (memory(s).getLong("hit") == day || !memory(s).getBoolean("first")) return;
        List<ServerPlayer> near = near(level, s);
        if (near.isEmpty()) return;
        memory(s).putLong("hit", day);
        s.setDirty();
        Voices.say(level.getServer(), Lines.INSTANCE.pick("core.folk.hit"), near, null);
    }

    private static List<ServerPlayer> near(ServerLevel level, WorldState s) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(s.corePos)) < 28 * 28) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------ test

    static String test(WorldState s) {
        stop();
        forced = true;
        saidCore = saidFolk = mostSeated = 0;
        call(s);
        return "Core talk: called " + CIRCLE.size();
    }

    public static String testReport() {
        List<String> missing = new ArrayList<>();
        for (String k : List.of("first", "more", "all", "song", "names", "hit")) if (!Lines.INSTANCE.has("core.folk." + k)) missing.add(k);
        if (!Lines.INSTANCE.has("folk.core.word")) missing.add("word");
        return "Core talk: seated " + mostSeated + ", folk said " + saidFolk + ", core said " + saidCore + ", missing " + missing;
    }

    private CoreTalk() {}
}
