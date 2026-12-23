package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

/**
 * The Darkness learns from habits. Each habit fills a counter; past a threshold the Darkness finds an answer
 * to it. Counters slowly fade, so changing tactics makes an answer go away again. Every change is told aloud.
 */
public final class DarknessMind {
    public static final double LEARN = 300, FORGET = 120;

    /** habit -> what the Darkness says when it learns / forgets. */
    private static final Map<String, String[]> LINES = Map.of(
            "light", new String[]{"Опять этот свет в руке. Мы научились смотреть сквозь него.", "Свет снова режет глаза. Мы отвыкли."},
            "pair", new String[]{"Всегда вдвоём. Тогда и нас будет больше.", "Вы разошлись. Нам больше не нужно столько глаз."},
            "trap", new String[]{"Ловушки пахнут железом. Мы обходим их стороной.", "Железо снова пахнет едой. Мы забыли, почему боялись."},
            "blade", new String[]{"Клинок из нашей же плоти. Мы отрастили кожу толще.", "Клинок молчит. Кожа больше не нужна."},
            "fall", new String[]{"Вы падаете в одних и тех же местах. Мы ждём там.", "Вы перестали падать. Ждать стало скучно."});

    public static void add(WorldState state, String habit, double v) {
        state.habits.merge(habit, v, Double::sum);
        state.setDirty();
    }

    public static boolean knows(WorldState state, String habit) {
        return state.adapted.contains(habit);
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        List<ServerPlayer> ps = server.getPlayerList().getPlayers();
        if (ps.isEmpty()) return; // it learns only from what it sees
        // Habits seen this second.
        for (ServerPlayer p : ps) {
            if (p.isSpectator()) continue;
            boolean outside = Border.distToCenter(state, p.position()) > CoreManager.safeRadius(state, state.radius);
            if (!outside) continue;
            if (LightItems.holdsLight(p)) add(state, "light", 0.5);
            for (ServerPlayer o : ps) {
                if (o != p && o.distanceToSqr(p) < 10 * 10) {
                    add(state, "pair", 0.25);
                    break;
                }
            }
        }
        // Slow forgetting: about 1% a minute.
        state.habits.replaceAll((k, v) -> v * 0.99983);
        for (var e : state.habits.entrySet()) {
            String h = e.getKey();
            String[] lines = LINES.get(h);
            if (lines == null) continue;
            if (!state.adapted.contains(h) && e.getValue() >= LEARN) {
                state.adapted.add(h);
                tell(server, state, lines[0], "Тьма чему-то научилась.");
            } else if (state.adapted.contains(h) && e.getValue() < FORGET) {
                state.adapted.remove(h);
                tell(server, state, lines[1], "Тьма что-то забыла.");
            }
        }
    }

    private static void tell(MinecraftServer server, WorldState state, String line, String journal) {
        state.setDirty();
        state.addJournal("Тьма: " + line);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Voices.sayTo(p, "darkness", line, 120);
        if (com.snowikss.fadedworld.Config.DISCORD_IGNITION.get()) Discord.send("🌑 " + journal);
    }

    private DarknessMind() {}
}
