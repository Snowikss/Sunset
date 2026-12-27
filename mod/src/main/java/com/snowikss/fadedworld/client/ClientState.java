package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.client.fx.VoicePlayer;
import com.snowikss.fadedworld.network.FadePacket;
import com.snowikss.fadedworld.network.StatePacket;
import com.snowikss.fadedworld.network.SubtitlePacket;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@OnlyIn(Dist.CLIENT)
public final class ClientState {
    public static final class Sub {
        public final String voice;
        public final String text;
        public final int ticks;
        public int age;
        public final float rx, ry;

        Sub(String voice, String text, int ticks, Random r) {
            this.voice = voice;
            this.text = text;
            this.ticks = ticks;
            this.rx = 0.15F + r.nextFloat() * 0.5F;
            this.ry = 0.15F + r.nextFloat() * 0.5F;
        }
    }

    public static final List<Sub> SUBS = new ArrayList<>();
    public static final List<String> JOURNAL = new ArrayList<>();
    private static final Random RANDOM = new Random();

    public static float fade, fadeFrom, fadeTarget;
    public static int fadeTicks, fadeAge;

    public static boolean hasCore;
    /** The small light: level (0 = none yet), progress to the next level in %, what it has learned. */
    /** The class whose tree the small light stands in, "" for none. */
    public static String wispKind = "";
    public static int wispLevel, wispProgress, wispSparks, wispWear, wispStrength;
    /** The one behind: 0 nobody, 1 walks along, 2 sent away. */
    public static int echo;
    public static List<String> wispNodes = List.of(), wispFree = List.of(), wispOres = List.of();
    public static java.util.Map<String, Float> wispUses = java.util.Map.of();
    public static int stage;
    public static BlockPos core = BlockPos.ZERO;
    public static float radius = 18, shownRadius = 18, safe = 10;
    public static boolean igniting;
    public static List<String> label = List.of();

    public static void onSubtitle(SubtitlePacket p) {
        if (p.voice().equals(com.snowikss.fadedworld.game.CoreTalk.VOICE)) {
            Speech.fromCore(p.text(), p.ticks());
            return;
        }
        VoicePlayer.say(p.voice(), p.recording());
        // The Core speaks inside the head: the world around goes silent for as long as it lasts.
        if (p.voice().equals("mind")) com.snowikss.fadedworld.client.fx.Soundscape.hush(p.ticks());
        SUBS.removeIf(s -> s.voice.equals(p.voice()));
        SUBS.add(new Sub(p.voice(), p.text(), Math.max(20, p.ticks()), RANDOM));
        JOURNAL.add(p.voice() + ": " + p.text());
        while (JOURNAL.size() > 100) JOURNAL.remove(0);
    }

    public static void onFade(FadePacket p) {
        fadeFrom = fade;
        fadeTarget = p.target();
        fadeTicks = Math.max(1, p.ticks());
        fadeAge = 0;
    }

    public static void onState(StatePacket p) {
        hasCore = p.hasCore();
        core = p.core();
        radius = p.radius();
        safe = p.safe();
        if (Math.abs(shownRadius - radius) > 40) shownRadius = radius;
        igniting = p.igniting();
        stage = p.stage();
        label = p.label();
    }

    public static void tick() {
        for (Sub s : SUBS) s.age++;
        SUBS.removeIf(s -> s.age > s.ticks + 20);
        if (fadeAge < fadeTicks) {
            fadeAge++;
            fade = fadeFrom + (fadeTarget - fadeFrom) * (fadeAge / (float) fadeTicks);
        } else {
            fade = fadeTarget;
        }
        shownRadius += (radius * com.snowikss.fadedworld.client.fx.IgnitionFx.squeeze() - shownRadius) * 0.2F;
    }

    public static void reset() {
        SUBS.clear();
        fade = fadeFrom = fadeTarget = 0;
        hasCore = false;
        wispLevel = wispProgress = wispSparks = wispWear = echo = 0;
        wispNodes = wispFree = wispOres = List.of();
        wispUses = java.util.Map.of();
        wispKind = "";
        WispGuard.reset();
        label = List.of();
    }

    private ClientState() {}
}
