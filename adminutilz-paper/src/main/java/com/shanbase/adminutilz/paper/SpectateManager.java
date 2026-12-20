package com.shanbase.adminutilz.paper;

import com.shanbase.adminutilz.core.AdminUtilzCore;
import com.shanbase.adminutilz.core.I18nImpl;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

public class SpectateManager implements Listener {
    private final AdminUtilzPlugin plugin;
    private final AdminUtilzCore core;
    private final Map<UUID, SpectateSession> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> reserved = ConcurrentHashMap.newKeySet();
    private BukkitTask followTask;

    private record SpectateSession(UUID target, LocationSnapshot origin, GameMode gameMode, boolean invulnerable) {
    }

    private record LocationSnapshot(org.bukkit.World world, double x, double y, double z, float yaw, float pitch) {
        org.bukkit.Location toLocation() {
            return new org.bukkit.Location(world, x, y, z, yaw, pitch);
        }
    }

    public SpectateManager(AdminUtilzPlugin plugin, AdminUtilzCore core) {
        this.plugin = plugin;
        this.core = core;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        followTask = Bukkit.getScheduler().runTaskTimer(plugin, this::follow, 20L, 10L);
    }

    public void shutdown() {
        if (followTask != null) {
            followTask.cancel();
            followTask = null;
        }
        for (UUID uuid : List.copyOf(sessions.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                stop(player);
            }
        }
    }

    public boolean isSpectating(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    public UUID spectateTarget(UUID uuid) {
        SpectateSession s = sessions.get(uuid);
        return s == null ? null : s.target();
    }

    public boolean start(Player player, Player target) {
        if (player.equals(target)) {
            player.sendMessage(Component.text("You cannot spectate yourself.").color(NamedTextColor.RED));
            return false;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            stop(player);
        }
        LocationSnapshot origin = new LocationSnapshot(player.getWorld(), player.getX(), player.getY(),
                player.getZ(), player.getYaw(), player.getPitch());
        sessions.put(player.getUniqueId(), new SpectateSession(target.getUniqueId(), origin,
                player.getGameMode(), player.isInvulnerable()));
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(target.getLocation());
        player.sendMessage(core.i18n().msg("utilities.spectating",
                I18nImpl.placeholder("player", target.getName())));
        target.sendMessage(core.i18n().msg("utilities.being-spectated",
                I18nImpl.placeholder("player", player.getName())));
        return true;
    }

    public void random(Player player) {
        List<Player> candidates = Bukkit.getOnlinePlayers().stream()
                .filter(p -> !p.equals(player) && !isSpectating(p.getUniqueId()))
                .filter(p -> reserved.add(p.getUniqueId()))
                .map(p -> (Player) p)
                .toList();
        if (candidates.isEmpty()) {
            player.sendMessage(Component.text("No players available to spectate.").color(NamedTextColor.RED));
            return;
        }
        Player chosen = candidates.get((int) (Math.random() * candidates.size()));
        start(player, chosen);
    }

    public void stop(Player player) {
        SpectateSession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            return;
        }
        reserved.remove(session.target());
        player.teleport(session.origin().toLocation());
        player.setGameMode(session.gameMode());
        player.setInvulnerable(session.invulnerable());
        player.sendMessage(core.i18n().msg("utilities.spectate-stopped"));
        Player target = Bukkit.getPlayer(session.target());
        if (target != null) {
            target.sendMessage(core.i18n().msg("utilities.no-longer-spectated",
                    I18nImpl.placeholder("player", player.getName())));
        }
    }

    private void follow() {
        for (var entry : sessions.entrySet()) {
            Player spectator = Bukkit.getPlayer(entry.getKey());
            SpectateSession session = entry.getValue();
            Player target = Bukkit.getPlayer(session.target());
            if (spectator == null || !spectator.isOnline()) {
                sessions.remove(entry.getKey());
                reserved.remove(session.target());
                continue;
            }
            if (target == null || !target.isOnline() || spectator.getGameMode() != GameMode.SPECTATOR) {
                spectator.sendMessage(core.i18n().msg("utilities.spectate-target-gone"));
                sessions.remove(entry.getKey());
                reserved.remove(session.target());
                spectator.setGameMode(session.gameMode());
                spectator.teleport(session.origin().toLocation());
                continue;
            }
            if (spectator.getLocation().distanceSquared(target.getLocation()) > 4) {
                spectator.teleport(target.getLocation());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        SpectateSession session = sessions.get(uuid);
        if (session != null && event.getCause() != PlayerTeleportEvent.TeleportCause.SPECTATE
                && event.getCause() != PlayerTeleportEvent.TeleportCause.UNKNOWN) {
            Player player = event.getPlayer();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (sessions.containsKey(uuid)) {
                    stop(player);
                }
            });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        SpectateSession session = sessions.remove(event.getPlayer().getUniqueId());
        if (session != null) {
            reserved.remove(session.target());
        }
    }
}
