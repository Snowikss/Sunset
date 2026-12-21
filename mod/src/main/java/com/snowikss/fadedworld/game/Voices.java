package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.SubtitlePacket;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.Collection;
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
        if ("darkness".equals(line.voice())) {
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

    public static void sayTo(ServerPlayer p, String voice, String text, int ticks) {
        VoiceIndex.Recording rec = VoiceIndex.find(voice, text);
        Net.to(p, new SubtitlePacket(voice, text, rec == null ? ticks : Math.max(ticks, rec.ticks()), rec == null ? "" : rec.id()));
        if (rec != null) return;
        SoundEvent sound = switch (voice) {
            case "core" -> ModSounds.VOICE_CORE.get();
            case "darkness" -> ModSounds.VOICE_DARKNESS.get();
            case "narrator" -> ModSounds.VOICE_NARRATOR.get();
            default -> null;
        };
        if (sound != null) {
            p.playNotifySound(sound, SoundSource.VOICE, 0.6F, 1.0F);
        }
    }

    public static String voiceName(String voice) {
        return switch (voice) {
            case "core" -> "Ядро";
            case "narrator" -> "Рассказчик";
            case "darkness" -> "Тьма";
            case "wisp" -> "Огонёк";
            default -> voice;
        };
    }

    private Voices() {}
}
