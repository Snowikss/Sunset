package com.snowikss.fadedmarks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Talks to OBS on this computer through its built-in WebSocket server (protocol 5): starts and stops the recording,
 * asks for the exact time inside the video, listens to the microphone level. Never blocks the game.
 */
public final class Obs implements WebSocket.Listener {
    private static final int EVENTS = 1 << 6 | 1 << 16; // outputs, volume meters
    private static final int LOUDEST = 5; // of the 20 measurements in a second: a quarter of a second of sound, longer than a key click

    private final HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).connectTimeout(Duration.ofSeconds(3)).build();
    private final StringBuilder text = new StringBuilder();
    private final Set<String> microphones = ConcurrentHashMap.newKeySet();
    private final float[] levels = new float[64];
    private int measured;

    private volatile WebSocket socket;
    private volatile boolean connecting;
    private volatile String password = "";

    /** Why there is no connection, for the player. */
    public volatile String problem = "";
    public volatile boolean ready;
    public volatile boolean recording;
    public volatile double fps = 60;
    /** The file of the last finished recording. */
    public volatile String savedAs;
    private volatile boolean paused;
    private volatile long videoMs, askedAt;
    private int silentAnswers;

    public void connect() {
        if (socket != null || connecting) return;
        int port = Config.PORT.get();
        password = Config.PASSWORD.get();
        try {
            Path own = settings();
            if (Files.isRegularFile(own)) {
                JsonObject o = JsonParser.parseString(Files.readString(own)).getAsJsonObject();
                if (port == 0 && o.has("server_port")) port = o.get("server_port").getAsInt();
                if (password.isEmpty() && o.has("server_password")) password = o.get("server_password").getAsString();
                if (o.has("server_enabled") && !o.get("server_enabled").getAsBoolean()) {
                    problem = "включи в OBS: Сервис → Настройки сервера WebSocket";
                }
            }
        } catch (Exception e) {
            FadedMarks.LOG.warn("Could not read the settings of OBS: {}", e.toString());
        }
        connecting = true;
        if (problem.isEmpty()) problem = "OBS не запущен или в нём выключен сервер WebSocket";
        http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(3)).subprotocols("obswebsocket.json")
                .buildAsync(URI.create("ws://127.0.0.1:" + (port == 0 ? 4455 : port)), this)
                .whenComplete((s, error) -> {
                    if (error == null) socket = s;
                    connecting = false;
                });
    }

    private static Path settings() {
        String os = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT), home = System.getProperty("user.home");
        String appData = System.getenv("APPDATA");
        Path base = os.contains("win") && appData != null ? Path.of(appData) : os.contains("mac") ? Path.of(home, "Library", "Application Support") : Path.of(home, ".config");
        return base.resolve("obs-studio/plugin_config/obs-websocket/config.json");
    }

    public void startRecording() {
        savedAs = null;
        request("StartRecord");
    }

    public void stopRecording() {
        request("StopRecord");
    }

    /** Every couple of seconds: keeps our clock equal to the clock of the video, also after a pause. */
    public void sync() {
        if (ready) request("GetRecordStatus");
    }

    /** Milliseconds from the first frame of the video. */
    public long videoTime() {
        return paused ? videoMs : videoMs + (System.nanoTime() - askedAt) / 1_000_000;
    }

    public boolean paused() {
        return paused;
    }

    /** Loudness of the microphones since the last call, dB. */
    public float takeMic() {
        synchronized (levels) {
            float out = Sample.NO_SOUND;
            if (measured > 0) {
                Arrays.sort(levels, 0, measured);
                out = levels[Math.max(0, measured - LOUDEST)];
            }
            measured = 0;
            return out;
        }
    }

    private void request(String type) {
        WebSocket s = socket;
        if (s == null || !ready) return;
        send(s, 6, "{\"requestType\":\"" + type + "\",\"requestId\":\"" + type + "\"}");
    }

    /** Requests of the game and of the listener come from different threads, and a socket accepts one message at a time. */
    private final Object order = new Object();
    private CompletionStage<?> sending = java.util.concurrent.CompletableFuture.completedFuture(null);

    private void send(WebSocket s, int op, String data) {
        synchronized (order) {
            sending = sending.handle((ok, error) -> null).thenCompose(x -> s.sendText("{\"op\":" + op + ",\"d\":" + data + "}", true));
        }
    }

    @Override
    public CompletionStage<?> onText(WebSocket s, CharSequence data, boolean last) {
        text.append(data);
        if (last) {
            String whole = text.toString();
            text.setLength(0);
            try {
                JsonObject o = JsonParser.parseString(whole).getAsJsonObject();
                message(s, o.get("op").getAsInt(), o.getAsJsonObject("d"));
            } catch (Exception e) {
                FadedMarks.LOG.warn("Unexpected message from OBS", e);
            }
        }
        s.request(1);
        return null;
    }

    private void message(WebSocket s, int op, JsonObject d) throws Exception {
        switch (op) {
            case 0 -> {
                JsonObject hello = new JsonObject();
                hello.addProperty("rpcVersion", 1);
                hello.addProperty("eventSubscriptions", EVENTS);
                if (d.has("authentication")) {
                    JsonObject a = d.getAsJsonObject("authentication");
                    hello.addProperty("authentication", hash(hash(password + a.get("salt").getAsString()) + a.get("challenge").getAsString()));
                }
                send(s, 1, hello.toString());
            }
            case 2 -> {
                socket = s;
                ready = true;
                problem = "";
                FadedMarks.LOG.info("Connected to OBS");
                request("GetSpecialInputs");
                request("GetInputList");
                request("GetVideoSettings");
                request("GetRecordStatus");
            }
            case 5 -> event(d.get("eventType").getAsString(), d.has("eventData") ? d.getAsJsonObject("eventData") : new JsonObject());
            case 7 -> {
                String type = d.get("requestType").getAsString();
                if (!d.getAsJsonObject("requestStatus").get("result").getAsBoolean()) {
                    FadedMarks.LOG.warn("OBS refused {}: {}", type, d.get("requestStatus"));
                } else if (d.has("responseData") && d.get("responseData").isJsonObject()) {
                    answer(type, d.getAsJsonObject("responseData"));
                }
            }
            default -> {
            }
        }
    }

    private void event(String type, JsonObject d) {
        if (type.equals("InputVolumeMeters")) {
            float loudest = Sample.NO_SOUND;
            for (JsonElement e : d.getAsJsonArray("inputs")) {
                JsonObject input = e.getAsJsonObject();
                if (!microphones.contains(input.get("inputName").getAsString())) continue;
                for (JsonElement channel : input.getAsJsonArray("inputLevelsMul")) {
                    double level = channel.getAsJsonArray().get(1).getAsDouble();
                    if (level > 0) loudest = Math.max(loudest, (float) (20 * Math.log10(level)));
                }
            }
            synchronized (levels) {
                if (measured < levels.length) levels[measured++] = loudest;
            }
        } else if (type.equals("RecordStateChanged")) {
            switch (d.get("outputState").getAsString()) {
                case "OBS_WEBSOCKET_OUTPUT_STARTED" -> request("GetRecordStatus");
                case "OBS_WEBSOCKET_OUTPUT_PAUSED", "OBS_WEBSOCKET_OUTPUT_RESUMED" -> request("GetRecordStatus");
                case "OBS_WEBSOCKET_OUTPUT_STOPPED" -> {
                    JsonElement path = d.get("outputPath");
                    savedAs = path == null || path.isJsonNull() ? null : path.getAsString();
                    recording = false;
                }
                default -> {
                }
            }
        }
    }

    private void answer(String type, JsonObject d) {
        switch (type) {
            case "GetSpecialInputs" -> {
                for (int i = 1; i <= 4; i++) {
                    JsonElement name = d.get("mic" + i);
                    if (name != null && !name.isJsonNull()) microphones.add(name.getAsString());
                }
            }
            case "GetInputList" -> {
                // A microphone may also be added to the scene by hand.
                JsonArray inputs = d.getAsJsonArray("inputs");
                for (JsonElement e : inputs) {
                    JsonObject o = e.getAsJsonObject();
                    if (o.get("inputKind").getAsString().contains("input_capture") && !o.get("inputKind").getAsString().contains("output")) {
                        microphones.add(o.get("inputName").getAsString());
                    }
                }
            }
            case "GetVideoSettings" -> fps = d.get("fpsNumerator").getAsDouble() / d.get("fpsDenominator").getAsDouble();
            case "GetRecordStatus" -> {
                boolean active = d.get("outputActive").getAsBoolean();
                if (active) {
                    silentAnswers = 0;
                    if (!recording) savedAs = null;
                    videoMs = d.get("outputDuration").getAsLong();
                    askedAt = System.nanoTime();
                    paused = d.get("outputPaused").getAsBoolean();
                    recording = true;
                } else if (recording && ++silentAnswers > 2) {
                    // Normally the STOPPED event comes first and brings the name of the file.
                    recording = false;
                }
            }
            default -> {
            }
        }
    }

    private static String hash(String s) throws Exception {
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public CompletionStage<?> onClose(WebSocket s, int code, String reason) {
        lost(code == 4009 ? "OBS не принял пароль, впиши его в config/fadedmarks-client.toml" : "");
        return null;
    }

    @Override
    public void onError(WebSocket s, Throwable error) {
        lost("");
    }

    private void lost(String why) {
        FadedMarks.LOG.info("Disconnected from OBS {}", why);
        problem = why;
        ready = false;
        recording = false;
        socket = null;
        text.setLength(0);
    }
}
