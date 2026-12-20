package com.shanbase.adminutilz.modules.utilities;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

public class CommandWatch implements Listener {
    private final UtilitiesModule module;
    private final Set<String> watchedCommands = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> rateLimits = new ConcurrentHashMap<>();
    private long rateLimitMillis = 500L;

    public CommandWatch(UtilitiesModule module, YamlConfiguration cfg) {
        this.module = module;
        watchedCommands.addAll(cfg.getStringList("command-watch.commands"));
        if (watchedCommands.isEmpty()) {
            watchedCommands.addAll(List.of("op", "deop", "ban", "tempban", "pardon", "stop", "rl", "reload"));
        }
        rateLimitMillis = cfg.getLong("command-watch.rate-limit-ms", 500L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (!message.startsWith("/")) {
            return;
        }
        String command = message.substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        String base = command.contains(":") ? command.substring(command.indexOf(':') + 1) : command;
        if (!watchedCommands.contains(base) && !watchedCommands.contains(command)) {
            return;
        }
        Player player = event.getPlayer();
        module.alert("command-watch", player.getName() + " ran /" + command + " "
                + message.substring(command.length() + 2).trim());
        module.ctx().storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                System.currentTimeMillis(), player.getUniqueId(), player.getName(),
                "command-watch", "/" + message.substring(1), null));
        long now = System.currentTimeMillis();
        String key = player.getUniqueId() + ":" + base;
        Long last = rateLimits.get(key);
        if (last != null && now - last < rateLimitMillis) {
            event.setCancelled(true);
            player.sendMessage(module.ctx().i18n().msg("utilities.command-rate-limited"));
        } else {
            rateLimits.put(key, now);
        }
    }
}
