package com.snowikss.fadedworld.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Voice lines from data/fadedworld/fadedworld_voice/*.json.
 * Each file is an object: key -> array of lines. For keys starting with "scene." the array is played in order;
 * for every other key the array holds variants and one of them is picked (the one heard longest ago).
 */
public class Lines extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    public static final Lines INSTANCE = new Lines();

    public record Line(String voice, String text, int ticks, String event, String to) {}

    private final Map<String, List<Line>> lines = new HashMap<>();
    private final Map<String, Integer> cursor = new HashMap<>();
    private final Random random = new Random();

    private Lines() {
        super(GSON, "fadedworld_voice");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        lines.clear();
        cursor.clear();
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            try {
                JsonObject obj = e.getValue().getAsJsonObject();
                for (String key : obj.keySet()) {
                    JsonArray arr = obj.getAsJsonArray(key);
                    List<Line> list = new ArrayList<>();
                    for (JsonElement el : arr) {
                        JsonObject o = el.getAsJsonObject();
                        String text = GsonHelper.getAsString(o, "text", "");
                        String voice = GsonHelper.getAsString(o, "voice", "none");
                        VoiceIndex.Recording rec = VoiceIndex.find(voice, text);
                        list.add(new Line(
                                voice,
                                text,
                                // a recorded line is never cut off by the next one
                                Math.max(GsonHelper.getAsInt(o, "ticks", defaultTicks(text)), rec == null ? 0 : rec.ticks() + 4),
                                GsonHelper.getAsString(o, "event", ""),
                                GsonHelper.getAsString(o, "to", "")));
                    }
                    lines.put(key, list);
                }
            } catch (Exception ex) {
                FadedWorld.LOGGER.error("Bad voice file {}", e.getKey(), ex);
            }
        }
        FadedWorld.LOGGER.info("Loaded {} voice line groups", lines.size());
    }

    /** About 14 characters per second of speech plus a pause. */
    public static int defaultTicks(String text) {
        return Math.max(40, 30 + text.length() * 20 / 14);
    }

    public List<Line> sequence(String key) {
        return lines.getOrDefault(key, Collections.emptyList());
    }

    public Line pick(String key) {
        List<Line> list = lines.get(key);
        if (list == null || list.isEmpty()) {
            return new Line("core", "...", 40, "", "");
        }
        int i = cursor.computeIfAbsent(key, k -> random.nextInt(list.size()));
        cursor.put(key, (i + 1) % list.size());
        return list.get(i % list.size());
    }

    public boolean has(String key) {
        return lines.containsKey(key);
    }
}
