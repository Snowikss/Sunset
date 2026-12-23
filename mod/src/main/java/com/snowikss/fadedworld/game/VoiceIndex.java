package com.snowikss.fadedworld.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.snowikss.fadedworld.FadedWorld;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Which lines have a recording and how long it is. The list is written by tools/audio/voice_import.py. */
public final class VoiceIndex {
    /** @param ticks length of the recording */
    public record Recording(String id, int ticks) {}

    private record Template(String voice, Pattern pattern, Recording recording) {}

    private static final Map<String, Recording> EXACT = new HashMap<>();
    private static final List<Template> TEMPLATES = new ArrayList<>();
    private static final Pattern HOLE = Pattern.compile("\\{\\w*}");

    static {
        try (InputStream in = VoiceIndex.class.getResourceAsStream("/fadedworld_voice_index.json")) {
            if (in != null) {
                for (JsonElement el : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                    JsonObject o = el.getAsJsonObject();
                    String voice = o.get("voice").getAsString(), text = o.get("text").getAsString();
                    Recording r = new Recording(o.get("id").getAsString(), o.get("ticks").getAsInt());
                    EXACT.put(voice + "|" + text, r);
                    if (HOLE.matcher(text).find()) TEMPLATES.add(new Template(voice, pattern(text), r));
                }
            }
        } catch (Exception e) {
            FadedWorld.LOGGER.error("Bad voice index", e);
        }
        FadedWorld.LOGGER.info("Loaded {} recorded voice lines", EXACT.size());
    }

    private static Pattern pattern(String text) {
        StringBuilder b = new StringBuilder();
        int last = 0;
        var m = HOLE.matcher(text);
        while (m.find()) {
            b.append(Pattern.quote(text.substring(last, m.start()))).append(".+");
            last = m.end();
        }
        return Pattern.compile(b.append(Pattern.quote(text.substring(last))).toString());
    }

    /** The recording of a line, either as written in the files or with the names already filled in; null if there is none. */
    public static Recording find(String voice, String text) {
        Recording r = EXACT.get(voice + "|" + text);
        if (r != null) return r;
        for (Template t : TEMPLATES) {
            if (t.voice.equals(voice) && t.pattern.matcher(text).matches()) return t.recording;
        }
        return null;
    }

    private VoiceIndex() {}
}
