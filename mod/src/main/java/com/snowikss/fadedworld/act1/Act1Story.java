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
        Cinema.play(List.of(p), "act1_open", new BlockPos(0, 65, 0), OPENING);
        for (String[] w : WORDS) Voices.sayTo(p, w[0], w[0].equals("core") ? w[1] : broken(w[1], 0.3), 76);
    }

    static void overlook(ServerPlayer p) {
        Cinema.play(List.of(p), "act1_land", new BlockPos(0, 65, 42), 220);
    }

    private static final String[][] MEMORIES = {
            {"Здесь был колодец. К нему ходили днём и ночью.", "Днём наливали те, кто любит солнце. Ночью приходили мои.", "И никто не закрывал его крышкой."},
            {"Здесь плясали, когда сменялась очередь.", "Свет уходил спать, и я укрывала его.", "Потом он просыпался и будил меня. Мы так и жили."},
            {"А здесь он в первый раз не захотел спать.", "Он боялся, что его больше не разбудят.", "Я сказала: разбужу. Он не поверил."}};

    /** A memory that has been gathered whole: the old place from above, and her voice. */
    static void memory(List<ServerPlayer> who, int site) {
        if (who.isEmpty()) return;
        Cinema.play(who, "act1_memory", new BlockPos(Act1Map.MEMORY.x(), 65, Act1Map.MEMORY.z()), 290);
        for (String line : MEMORIES[site]) for (ServerPlayer p : who) Voices.sayTo(p, "darkness", line, 90);
    }

    /** A word from her at every quarter of the land. */
    static void land(ServerLevel level, Act1State s) {
        int part = Math.min(LAND.length, Land.taken() * LAND.length / LandPlan.GOAL);
        if (part <= s.said) return;
        String line = broken(LAND[s.said], clarity());
        s.said++;
        s.setDirty();
        Scheduler.later(30, () -> {
            for (ServerPlayer p : level.players()) Voices.sayTo(p, "darkness", line, 80);
        });
    }

    static double clarity() {
        return Math.min(1, 0.35 + 0.65 * Land.taken() / LandPlan.GOAL);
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
