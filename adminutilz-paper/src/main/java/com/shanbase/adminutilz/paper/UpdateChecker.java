package com.shanbase.adminutilz.paper;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;

public class UpdateChecker implements Listener {
    private static final String MODRINTH_API = "https://api.modrinth.com/v2/project/";

    private final AdminUtilzPlugin plugin;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private BukkitTask task;
    private volatile boolean updateAvailable;
    private volatile String latestVersion = "";
    private volatile String latestUrl = "";
    private volatile String latestFileName = "";
    private volatile String latestFileUrl = "";
    private volatile boolean notifiedOnce;

    public UpdateChecker(AdminUtilzPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("updater.enabled", true)) {
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        long intervalTicks = Math.max(1L, cfg.getLong("updater.check-interval-hours", 6L)) * 72000L;
        task = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::check, 100L, intervalTicks);
        check();
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void check() {
        String slug = plugin.getConfig().getString("updater.project-slug", "adminutilz");
        String current = plugin.getPluginMeta().getVersion();
        String url = MODRINTH_API + slug + "/version?loaders=%5B%22paper%22%5D";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "AdminUtilz/" + current)
                .GET().build();
        http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenAccept(resp -> {
                    if (resp.statusCode() != 200) {
                        return;
                    }
                    try {
                        JsonArray versions = JsonParser.parseString(resp.body()).getAsJsonArray();
                        if (versions.isEmpty()) {
                            return;
                        }
                        JsonObject latest = versions.get(0).getAsJsonObject();
                        String version = latest.get("version_number").getAsString();
                        if (compareVersions(version, current) <= 0) {
                            updateAvailable = false;
                            return;
                        }
                        updateAvailable = true;
                        latestVersion = version;
                        latestUrl = "https://modrinth.com/plugin/" + slug + "/versions";
                        JsonArray files = latest.getAsJsonArray("files");
                        if (!files.isEmpty()) {
                            JsonObject file = files.get(0).getAsJsonObject();
                            latestFileName = file.has("filename") ? file.get("filename").getAsString()
                                    : "AdminUtilz-" + version + ".jar";
                            latestFileUrl = file.get("url").getAsString();
                        }
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            plugin.getLogger().info("Update available: AdminUtilz " + version
                                    + " (current: " + current + ")");
                            notifyOnlineStaff();
                            if (!notifiedOnce) {
                                notifiedOnce = true;
                            }
                            if (plugin.getConfig().getBoolean("updater.auto-download", false)
                                    && !latestFileUrl.isEmpty()) {
                                downloadUpdate();
                            }
                        });
                    } catch (Exception ignored) {
                    }
                })
                .exceptionally(t -> null);
    }

    private void downloadUpdate() {
        HttpRequest request = HttpRequest.newBuilder(URI.create(latestFileUrl))
                .timeout(Duration.ofSeconds(60)).GET().build();
        http.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream())
                .thenAccept(resp -> {
                    if (resp.statusCode() != 200) {
                        return;
                    }
                    try (InputStream in = resp.body()) {
                        Path dir = plugin.getDataFolder().toPath().getParent().resolve("update");
                        Files.createDirectories(dir);
                        Path target = dir.resolve(latestFileName);
                        Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Bukkit.getScheduler().runTask(plugin, () -> plugin.getLogger().info(
                                "Downloaded AdminUtilz " + latestVersion + " to plugins/update/ - restart to apply."));
                    } catch (Exception e) {
                        plugin.getLogger().warning("Auto-update download failed: " + e.getMessage());
                    }
                })
                .exceptionally(t -> null);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!updateAvailable || latestVersion.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        if (!canSee(player)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && canSee(player)) {
                player.sendMessage(reminderComponent());
            }
        }, 40L);
    }

    private void notifyOnlineStaff() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (canSee(p)) {
                p.sendMessage(reminderComponent());
            }
        }
    }

    private boolean canSee(Player player) {
        return player.hasPermission("adminutilz.admin") || player.hasPermission("adminutilz.notify");
    }

    private Component reminderComponent() {
        Component divider = Component.text("──────────────────────────────", NamedTextColor.DARK_GRAY)
                .decorate(TextDecoration.STRIKETHROUGH);
        return Component.empty()
                .append(divider).appendNewline()
                .append(Component.text("⬢ ", NamedTextColor.GOLD))
                .append(Component.text("AdminUtilz Update", NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.text(" • ", NamedTextColor.DARK_GRAY))
                .append(Component.text(latestVersion, NamedTextColor.WHITE))
                .appendNewline()
                .append(Component.text("A new version is ready for download.", NamedTextColor.GRAY))
                .appendNewline()
                .append(Component.text(latestUrl, NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.openUrl(latestUrl))
                        .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                                Component.text("Click to open Modrinth", NamedTextColor.YELLOW))))
                .appendNewline()
                .append(divider);
    }

    static int compareVersions(String a, String b) {
        String[] pa = a.replaceAll("[^0-9.]", "").split("\\.");
        String[] pb = b.replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? parseInt(pa[i]) : 0;
            int vb = i < pb.length ? parseInt(pb[i]) : 0;
            if (va != vb) {
                return Integer.compare(va, vb);
            }
        }
        return 0;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
