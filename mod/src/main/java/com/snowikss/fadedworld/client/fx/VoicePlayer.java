package com.snowikss.fadedworld.client.fx;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

/** Speaks recorded lines. One voice never talks over itself, and the music steps back while anyone speaks. */
public final class VoicePlayer {
    private static final Map<String, SoundInstance> SPEAKING = new HashMap<>();

    public static void say(String voice, String id) {
        if (id.isEmpty()) return;
        var sounds = Minecraft.getInstance().getSoundManager();
        SoundInstance old = SPEAKING.remove(voice);
        if (old != null) sounds.stop(old);
        SoundInstance line = new SimpleSoundInstance(FadedWorld.id("voice.line." + id), SoundSource.VOICE, 1.0F, 1.0F,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        SPEAKING.put(voice, line);
        sounds.play(line);
    }

    static boolean speaking() {
        if (SPEAKING.isEmpty()) return false;
        var sounds = Minecraft.getInstance().getSoundManager();
        SPEAKING.values().removeIf(s -> !sounds.isActive(s));
        return !SPEAKING.isEmpty();
    }

    private VoicePlayer() {}
}
