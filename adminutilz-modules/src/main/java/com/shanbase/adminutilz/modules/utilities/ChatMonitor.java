package com.shanbase.adminutilz.modules.utilities;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class ChatMonitor implements Listener {
    private final UtilitiesModule module;
    private final List<Pattern> mentionPatterns = new java.util.ArrayList<>();
    private final Map<String, Integer> strikeCounts = new ConcurrentHashMap<>();
    private boolean smartMentions = true;
    private int mentionThreshold = 3;
    private boolean autoMute = true;
    private int muteMinutes = 10;
    private final Set<String> mutedPlayers = ConcurrentHashMap.newKeySet();

    public ChatMonitor(UtilitiesModule module, YamlConfiguration cfg) {
        this.module = module;
        smartMentions = cfg.getBoolean("smart-chat-monitor.smart-mentions.enabled", true);
        mentionThreshold = cfg.getInt("smart-chat-monitor.smart-mentions.threshold", 3);
        autoMute = cfg.getBoolean("smart-chat-monitor.automute.enabled", true);
        muteMinutes = cfg.getInt("smart-chat-monitor.automute.minutes", 10);
        List<String> patterns = cfg.getStringList("smart-chat-monitor.mention-patterns");
        for (String p : patterns) {
            try {
                mentionPatterns.add(Pattern.compile(p, Pattern.CASE_INSENSITIVE));
            } catch (Exception ignored) {
            }
        }
    }

    public void unmute(String name) {
        mutedPlayers.remove(name.toLowerCase(java.util.Locale.ROOT));
    }

    public boolean isMuted(String name) {
        return mutedPlayers.contains(name.toLowerCase(java.util.Locale.ROOT));
    }

    public void mute(String name, int minutes) {
        String key = name.toLowerCase(java.util.Locale.ROOT);
        mutedPlayers.add(key);
        org.bukkit.Bukkit.getScheduler().runTaskLater(module.ctx().plugin(),
                () -> mutedPlayers.remove(key), minutes * 60L * 20L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String name = player.getName().toLowerCase(java.util.Locale.ROOT);
        if (isMuted(name)) {
            event.setCancelled(true);
            player.sendMessage(module.ctx().i18n().msg("utilities.chat-muted"));
            return;
        }
        String message = event.getMessage();
        int mentions = 0;
        for (Player online : org.bukkit.Bukkit.getOnlinePlayers()) {
            if (online.equals(player)) {
                continue;
            }
            String other = online.getName();
            if (message.contains("@" + other) || message.toLowerCase(java.util.Locale.ROOT).contains(other.toLowerCase(java.util.Locale.ROOT))) {
                mentions++;
            }
        }
        for (Pattern p : mentionPatterns) {
            if (p.matcher(message).find()) {
                mentions += 2;
            }
        }
        if (mentions >= mentionThreshold) {
            int strikes = strikeCounts.merge(name, 1, Integer::sum);
            module.ctx().storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                    System.currentTimeMillis(), player.getUniqueId(), player.getName(),
                    "chat-strike", null, "strikes=" + strikes + " mentions=" + mentions));
            if (autoMute && strikes >= 2) {
                mute(name, muteMinutes);
                strikeCounts.remove(name);
                module.alert("chat-monitor", "Auto-muted " + player.getName() + " for spam (" + mentions + " mentions)");
            }
            if (smartMentions) {
                event.setCancelled(true);
                player.sendMessage(module.ctx().i18n().msg("utilities.chat-blocked"));
            }
        } else {
            strikeCounts.remove(name);
        }
    }
}
