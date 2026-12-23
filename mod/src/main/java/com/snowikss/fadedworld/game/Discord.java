package com.snowikss.fadedworld.game;

import com.google.gson.JsonObject;
import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Posts short, spoiler-free notices to a Discord channel through a webhook set in the server config. */
public final class Discord {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public static void send(String text) {
        String url = Config.DISCORD_WEBHOOK.get();
        if (url == null || url.isBlank() || !url.startsWith("https://")) return;
        JsonObject body = new JsonObject();
        body.addProperty("username", "Ядро мира");
        body.addProperty("content", text);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        CLIENT.sendAsync(req, HttpResponse.BodyHandlers.discarding()).exceptionally(e -> {
            FadedWorld.LOGGER.warn("Discord webhook failed: {}", e.toString());
            return null;
        });
    }

    private Discord() {}
}
