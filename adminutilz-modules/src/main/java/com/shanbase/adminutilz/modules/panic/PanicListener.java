package com.shanbase.adminutilz.modules.panic;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public class PanicListener implements Listener {
    private final PanicManager manager;

    public PanicListener(PanicManager manager) {
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (event.getPlayer() instanceof Player player && !manager.canChat(player)) {
            event.setCancelled(true);
            player.sendMessage(net.kyori.adventure.text.Component.text("Chat is disabled during lockdown."));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        if (!manager.canJoin(event.getPlayer())) {
            event.getPlayer().kick(net.kyori.adventure.text.Component.text("Server is in lockdown."));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (!message.startsWith("/")) {
            return;
        }
        String command = message.substring(1).split(" ")[0];
        if (!manager.canCommand(event.getPlayer(), command)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!manager.canInteract(event.getPlayer())) {
            event.setCancelled(true);
        }
    }
}
