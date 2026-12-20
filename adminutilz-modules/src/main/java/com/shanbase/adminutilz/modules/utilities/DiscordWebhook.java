package com.shanbase.adminutilz.modules.utilities;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.bukkit.configuration.file.YamlConfiguration;

public class DiscordWebhook {
    public static final DiscordWebhook DISABLED = new DiscordWebhook("");
    private final String url;
    private final HttpClient http;
    private final ExecutorService executor;

    public DiscordWebhook(String url) {
        this.url = url == null ? "" : url.trim();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "adminutilz-webhook");
            t.setDaemon(true);
            return t;
        });
    }

    public boolean enabled() {
        return !url.isEmpty() && url.startsWith("http");
    }

    public void send(String kind, String message) {
        if (!enabled()) {
            return;
        }
        String json = "{\"embeds\":[{\"title\":\"AdminUtilz - " + escape(kind)
                + "\",\"description\":\"" + escape(message) + "\",\"color\":15158332}]}";
        executor.submit(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build();
                http.send(request, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {
            }
        });
    }

    public void sendConfig(YamlConfiguration cfg) {
        if (!enabled()) {
            return;
        }
        send("Config", "utilities.yml reloaded");
    }

    private String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    public void close() {
        executor.shutdown();
        http.shutdownNow();
    }
}
