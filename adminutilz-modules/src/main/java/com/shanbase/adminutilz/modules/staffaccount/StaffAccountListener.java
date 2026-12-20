package com.shanbase.adminutilz.modules.staffaccount;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public class StaffAccountListener implements Listener {
    private final StaffAccountModule module;
    private final StaffAccountManager manager;
    private Set<String> staffOnlyCommands = Set.of();
    private boolean staffOnlyEnabled;

    public StaffAccountListener(StaffAccountModule module, StaffAccountManager manager) {
        this.module = module;
        this.manager = manager;
    }

    public void configure(org.bukkit.configuration.file.YamlConfiguration cfg) {
        staffOnlyEnabled = cfg.getBoolean("staff-only-commands.enabled", false);
        staffOnlyCommands = new HashSet<>(cfg.getStringList("staff-only-commands.commands"));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        manager.loadPlayer(player);
        manager.onViewerJoin(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.unloadPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!manager.staffGodmode() || !manager.isStaffMode(player.getUniqueId())) {
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.VOID
                || event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        manager.recordTeleport(event.getPlayer(), event.getTo());
        if (manager.isStaffMode(event.getPlayer().getUniqueId())) {
            manager.refreshGhosting(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || !manager.isStaffMode(event.getPlayer().getUniqueId())) {
            return;
        }
        double dx = event.getTo().getX() - event.getFrom().getX();
        double dy = event.getTo().getY() - event.getFrom().getY();
        double dz = event.getTo().getZ() - event.getFrom().getZ();
        if (dx * dx + dy * dy + dz * dz > 0.0001) {
            manager.refreshGhosting(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        manager.recordDeath(event.getEntity(), event.getEntity().getLocation());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!staffOnlyEnabled) {
            return;
        }
        Player player = event.getPlayer();
        String message = event.getMessage();
        if (!message.startsWith("/")) {
            return;
        }
        String command = message.substring(1).split(" ")[0].toLowerCase();
        if (!staffOnlyCommands.contains(command)) {
            return;
        }
        if (manager.isStaffMode(player.getUniqueId()) || manager.isExempt(player, command)) {
            return;
        }
        event.setCancelled(true);
        player.sendMessage(module.i18n().msg("staff.command-restricted",
                com.shanbase.adminutilz.core.I18nImpl.placeholder("command", command)));
    }
}
