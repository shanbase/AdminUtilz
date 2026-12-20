package com.shanbase.adminutilz.modules.staffsuite;

import com.shanbase.adminutilz.api.AdminContext;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class FreezeManager {
    public static final String FLAG = "freeze";

    private final AdminContext ctx;
    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
    private final Map<UUID, LocationSnapshot> snapshots = new ConcurrentHashMap<>();

    private record LocationSnapshot(String world, double x, double y, double z,
                                    float yaw, float pitch) {
    }

    public FreezeManager(AdminContext ctx) {
        this.ctx = ctx;
    }

    public boolean isFrozen(UUID uuid) {
        return frozen.contains(uuid);
    }

    public void loadPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        ctx.storage().flags(uuid).thenAccept(flags -> {
            if ("1".equals(flags.get(FLAG)) || "true".equals(flags.get(FLAG))) {
                Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                    Player online = Bukkit.getPlayer(uuid);
                    if (online != null && online.isOnline()) {
                        frozen.add(uuid);
                        capture(online);
                    }
                });
            }
        });
    }

    public void unloadPlayer(Player player) {
        frozen.remove(player.getUniqueId());
        snapshots.remove(player.getUniqueId());
    }

    private void capture(Player player) {
        var loc = player.getLocation();
        snapshots.put(player.getUniqueId(), new LocationSnapshot(
                loc.getWorld() == null ? null : loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch()));
    }

    public void toggle(Player player) {
        if (isFrozen(player.getUniqueId())) {
            unfreeze(player);
        } else {
            freeze(player);
        }
    }

    public void freeze(Player player) {
        UUID uuid = player.getUniqueId();
        if (!frozen.add(uuid)) {
            return;
        }
        ctx.storage().putFlags(uuid, Map.of(FLAG, "1"));
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            capture(player);
            player.setInvulnerable(true);
            player.sendMessage(ctx.i18n().msg("freeze.frozen-self"));
        });
    }

    public void unfreeze(Player player) {
        UUID uuid = player.getUniqueId();
        if (!frozen.remove(uuid)) {
            return;
        }
        ctx.storage().removeFlag(uuid, FLAG);
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            player.setInvulnerable(false);
            LocationSnapshot snap = snapshots.remove(uuid);
            if (snap != null && snap.world() != null) {
                var world = Bukkit.getWorld(snap.world());
                if (world != null) {
                    player.teleport(new org.bukkit.Location(world, snap.x(), snap.y(), snap.z(),
                            snap.yaw(), snap.pitch()));
                }
            }
            player.sendMessage(ctx.i18n().msg("freeze.unfrozen-self"));
        });
    }

    public void enforcePosition(Player player) {
        UUID uuid = player.getUniqueId();
        LocationSnapshot snap = snapshots.get(uuid);
        if (snap == null || snap.world() == null) {
            return;
        }
        var world = Bukkit.getWorld(snap.world());
        if (world == null) {
            return;
        }
        var loc = player.getLocation();
        if (loc.getWorld() == null || !loc.getWorld().getName().equals(snap.world())
                || Math.abs(loc.getX() - snap.x()) > 0.01 || Math.abs(loc.getY() - snap.y()) > 0.01
                || Math.abs(loc.getZ() - snap.z()) > 0.01 || Math.abs(loc.getYaw() - snap.yaw()) > 0.01f) {
            player.teleport(new org.bukkit.Location(world, snap.x(), snap.y(), snap.z(),
                    snap.yaw(), snap.pitch()));
        }
    }
}
