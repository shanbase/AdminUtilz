package com.shanbase.adminutilz.modules.utilities;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class UtilitiesListener implements Listener {
    private final UtilitiesModule module;
    private boolean announcementsEnabled = true;
    private boolean muteOnMention;

    public UtilitiesListener(UtilitiesModule module) {
        this.module = module;
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        announcementsEnabled = cfg.getBoolean("announcements.enabled", true);
        muteOnMention = cfg.getBoolean("announcements.mute-on-mention", false);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onChat(AsyncPlayerChatEvent event) {
        if (muteOnMention && module.chatMonitor() != null
                && module.chatMonitor().isMuted(event.getPlayer().getName())) {
            event.setCancelled(true);
        }
    }
}
