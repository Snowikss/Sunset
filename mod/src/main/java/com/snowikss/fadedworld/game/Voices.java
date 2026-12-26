package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.SubtitlePacket;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.UUID;
import java.util.List;
import java.util.Map;

/** Sends spoken lines as on-screen subtitles plus a voice cue, and keeps the journal. */
public final class Voices {

    public static String fill(String text, Map<String, String> vars) {
        String out = text;
        if (vars != null) {
            for (Map.Entry<String, String> e : vars.entrySet()) {
                out = out.replace("{" + e.getKey() + "}", e.getValue());
            }
        }
        return out;
    }

    public static void say(MinecraftServer server, Lines.Line line, Collection<ServerPlayer> to, Map<String, String> vars) {
        if (line.text().isEmpty() || "none".equals(line.voice())) return;
        String text = fill(line.text(), vars);
        for (ServerPlayer p : to) {
            sayTo(p, line.voice(), text, line.ticks());
        }
        WorldState state = WorldState.get(server);
        if ("darkness".equals(line.voice()) || "umbra".equals(line.voice())) {
            for (ServerPlayer p : to) {
                List<String> w = state.player(p.getUUID()).whispers;
                w.add(text);
                while (w.size() > 30) w.remove(0);
            }
            state.setDirty();
        } else {
            state.addJournal(voiceName(line.voice()) + ": " + text);
        }
    }

    // ---------------------------------------------------------------- one line at a time

    /** A line waiting for its turn. */
    private record Queued(String voice, String text, int ticks, long at) {}

    private static final Map<UUID, ArrayDeque<Queued>> QUEUE = new HashMap<>();
    private static final Map<UUID, Long> BUSY_UNTIL = new HashMap<>();
    private static long now;
    /** Silence between two lines. */
    private static final int GAP = 12;
    /** Small chatter (companions) that waited longer than this is dropped: it would sound out of place. */
    private static final int STALE_MINOR = 15 * 20;
    /** Any other line except the Narrator's is dropped after this long: the moment has passed. */
    private static final int STALE_ANY = 40 * 20;

    /**
     * Queues a line for one player. Lines never overlap: each waits until the previous one is over (plus a short
     * pause), so subtitles and voices go in step. Order is kept; repeated lines and stale small chatter are dropped.
     */
    public static void sayTo(ServerPlayer p, String voice, String text, int ticks) {
        ArrayDeque<Queued> q = QUEUE.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        for (Queued o : q) if (o.text.equals(text)) return;
        q.add(new Queued(voice, text, ticks, now));
        if (q.size() > 8) {
            // Too much at once: drop the oldest line that is not part of the story told by the Narrator.
            Queued drop = null;
            for (Queued o : q) if (!o.voice.equals("narrator")) { drop = o; break; }
            q.remove(drop != null ? drop : q.peekFirst());
        }
        tryPlay(p);
    }

    /** Every server tick. While the Core gathers strength before its flash, everyone keeps quiet. */
    public static void tick(MinecraftServer server) {
        now++;
        if (QUEUE.isEmpty()) return;
        WorldState state = WorldState.get(server);
        if (CoreManager.charging(state)) return;
        var it = QUEUE.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || e.getValue().isEmpty()) {
                it.remove();
                if (p == null) BUSY_UNTIL.remove(e.getKey());
                continue;
            }
            tryPlay(p);
        }
    }

    private static void tryPlay(ServerPlayer p) {
        if (now < BUSY_UNTIL.getOrDefault(p.getUUID(), 0L) || CoreManager.charging(WorldState.get(p.server))) return;
        ArrayDeque<Queued> q = QUEUE.get(p.getUUID());
        while (q != null && !q.isEmpty()) {
            Queued l = q.pollFirst();
            long waited = now - l.at;
            if (minor(l.voice) && waited > STALE_MINOR || !l.voice.equals("narrator") && waited > STALE_ANY) continue;
            int len = play(p, l.voice, l.text, l.ticks);
            BUSY_UNTIL.put(p.getUUID(), now + len + GAP);
            return;
        }
    }

    /** Somebody else is about to speak to this player: false while a line is still being said, otherwise all lines wait so long. */
    public static boolean hold(ServerPlayer p, int ticks) {
        if (now < BUSY_UNTIL.getOrDefault(p.getUUID(), 0L)) return false;
        BUSY_UNTIL.put(p.getUUID(), now + ticks + GAP);
        return true;
    }

    private static boolean minor(String voice) {
        return !voice.equals("core") && !voice.equals("mind") && !voice.equals("narrator") && !voice.equals("darkness") && !voice.equals("umbra");
    }

    /** Plays the line now; returns how long it lasts in ticks. */
    private static int play(ServerPlayer p, String voice, String text, int ticks) {
        VoiceIndex.Recording rec = VoiceIndex.find(voice, text);
        int len = rec == null ? ticks : Math.max(ticks, rec.ticks());
        Net.to(p, new SubtitlePacket(voice, text, len, rec == null ? "" : rec.id()));
        if (rec != null) return len;
        SoundEvent sound = switch (voice) {
            case "core", "mind" -> ModSounds.VOICE_CORE.get();
            case "darkness" -> ModSounds.VOICE_DARKNESS.get();
            case "narrator" -> ModSounds.VOICE_NARRATOR.get();
            default -> null;
        };
        if (sound != null) {
            p.playNotifySound(sound, SoundSource.VOICE, 0.6F, 1.0F);
        }
        return ticks;
    }

    public static String voiceName(String voice) {
        return switch (voice) {
            case "core", "mind" -> "Ядро";
            case "narrator" -> "Рассказчик";
            case "darkness", "umbra" -> "Тьма";
            case "wisp" -> "Огонёк";
            default -> voice;
        };
    }

    private Voices() {}
}
