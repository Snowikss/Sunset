package com.snowikss.fadedworld.act1;

import com.snowikss.fadedworld.game.Cinema;
import com.snowikss.fadedworld.game.Scheduler;
import com.snowikss.fadedworld.game.Voices;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Random;

/** What is said in act 1. Her voice breaks off at first and grows clearer with the land. */
final class Act1Story {
    static final int OPENING = 400;
    private static final String[][] WORDS = {
            {"darkness", "Ты прошёл весь путь и выбрал свет."},
            {"darkness", "А давай я покажу, что было на самом деле?"},
            {"core", "Нет! Не позволю!"},
            {"darkness", "Там тепло и всего много. Мне туда нельзя."},
            {"darkness", "А тебе можно. Принеси, что сможешь. Я подожду здесь."}};
    private static final String[] LAND = {"Трава. Я снова чувствую траву.", "Здесь кто-то жил. Давно, при мне.", "Ты не боишься меня. Спасибо.", "Слышишь? Я больше не сбиваюсь."};

    static void opening(ServerPlayer p) {
        Cinema.play(List.of(p), "act1_open", new BlockPos(0, 73, 0), OPENING);
        for (String[] w : WORDS) Voices.sayTo(p, w[0], w[0].equals("core") ? w[1] : broken(w[1], 0.3), 76);
    }

    private static final String[][] MEMORIES = {
            {"Здесь был колодец. К нему ходили днём и ночью.", "Днём наливали те, кто любит солнце. Ночью приходили мои.", "И никто не закрывал его крышкой."},
            {"Здесь плясали, когда сменялась очередь.", "Свет уходил спать, и я укрывала его.", "Потом он просыпался и будил меня. Мы так и жили."},
            {"А здесь он в первый раз не захотел спать.", "Он боялся, что его больше не разбудят.", "Я сказала: разбужу. Он не поверил."}};

    /** A memory that has been gathered whole: the old place from above, and her voice. */
    static void memory(List<ServerPlayer> who, int site) {
        if (who.isEmpty()) return;
        Cinema.play(who, "act1_memory", new BlockPos(21, 65 + Home.land().height(21, 35), 35), 290);
        for (String line : MEMORIES[site]) for (ServerPlayer p : who) Voices.sayTo(p, "darkness", line, 90);
    }

    private static final String[][] ENDS = {
            {"Он спит. Впервые за столько лет.", "Выспится, и я постучу. Я ведь обещала.", "А ты оставайся. Здесь теперь и твой дом."},
            {"Стало совсем темно. Даже мне.", "Я хотела только, чтобы он поспал.", "Ничего. Ты рядом. Научимся жить и так."}};

    /** Back home after the last choice: the whole land from above, and what she has to say about it. */
    static void ending(List<ServerPlayer> who, int how) {
        List<ServerPlayer> here = who.stream().filter(p -> !p.hasDisconnected() && Act1.isHere(p.level())).toList();
        if (here.isEmpty()) return;
        Cinema.play(here, "act1_land", new BlockPos(0, 64 + HomeLand.FLAT, 0), 320);
        for (ServerPlayer p : here) {
            for (String line : ENDS[how - 1]) Voices.sayTo(p, "darkness", line, 95);
            Scheduler.later(330, () -> Act1.say(p, how == 1 ? "Акт 1 пройден. Свет спит, и налётов больше не будет." : "Акт 1 пройден. Его свет в твоём клинке, он бьёт вдвое сильнее.", net.minecraft.ChatFormatting.GOLD));
        }
    }

    /** A word from her at the first parts of the land. */
    static void land(ServerLevel level, Act1State s) {
        int part = Math.min(LAND.length, Home.taken(s));
        if (part <= s.said) return;
        String line = broken(LAND[s.said], clarity(s));
        s.said++;
        s.setDirty();
        Scheduler.later(30, () -> {
            for (ServerPlayer p : level.players()) Voices.sayTo(p, "darkness", line, 80);
        });
    }

    static double clarity(Act1State s) {
        return Math.min(1, 0.4 + 0.15 * Home.taken(s));
    }

    /** The same words with holes in them; the same every time. */
    static String broken(String text, double clarity) {
        Random r = new Random(text.hashCode());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean middle = i > 0 && Character.isLetter(c) && Character.isLetter(text.charAt(i - 1));
            boolean hole = middle && r.nextDouble() < 0.22 && r.nextDouble() > clarity;
            if (!hole) out.append(c);
            else if (out.charAt(out.length() - 1) != '…') out.append('…');
        }
        return out.toString();
    }

    private Act1Story() {}
}
