package com.shanbase.adminutilz.modules.staffsuite;

import com.shanbase.adminutilz.api.AdminContext;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class VanishManager {
    public static final String FLAG = "vanish";

    private final AdminContext ctx;
    private final Map<UUID, String> vanished = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> flightBefore = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> invisibleBefore = new ConcurrentHashMap<>();

    private boolean silentContainers = true;
    private boolean stealthPickup = true;
    private boolean alwaysFly = true;
    private List<String> containerSounds = List.of("block.chest", "block.barrel", "block.shulker_box");

    public VanishManager(AdminContext ctx) {
        this.ctx = ctx;
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        silentContainers = cfg.getBoolean("silent-containers.enabled", true);
        stealthPickup = cfg.getBoolean("stealth-pickup.enabled", true);
        alwaysFly = cfg.getBoolean("vanish-safety.always-fly", true);
        containerSounds = cfg.getStringList("silent-containers.sounds");
        if (containerSounds.isEmpty()) {
            containerSounds = List.of("block.chest", "block.barrel", "block.shulker_box");
        }
    }

    public boolean silentContainers() {
        return silentContainers;
    }

    public boolean stealthPickup() {
        return stealthPickup;
    }

    public List<String> containerSounds() {
        return containerSounds;
    }

    public boolean isVanished(UUID uuid) {
        return vanished.containsKey(uuid);
    }

    public String mode(UUID uuid) {
        return vanished.get(uuid);
    }

    public void loadPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        ctx.storage().flags(uuid).thenAccept(flags -> {
            String mode = flags.get(FLAG);
            if (mode != null && !mode.isEmpty() && !"0".equals(mode)) {
                Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                    Player online = Bukkit.getPlayer(uuid);
                    if (online != null && online.isOnline()) {
                        applyVanished(online, mode, false);
                    }
                });
            }
        });
    }

    public void unloadPlayer(Player player) {
        vanished.remove(player.getUniqueId());
        flightBefore.remove(player.getUniqueId());
        invisibleBefore.remove(player.getUniqueId());
    }

    public void toggle(Player player) {
        if (isVanished(player.getUniqueId())) {
            unvanish(player);
        } else {
            vanish(player, "invisible");
        }
    }

    public void vanish(Player player, String mode) {
        UUID uuid = player.getUniqueId();
        if (vanished.containsKey(uuid)) {
            return;
        }
        String effective = "leave".equalsIgnoreCase(mode) ? "leave" : "invisible";
        vanished.put(uuid, effective);
        ctx.storage().putFlags(uuid, Map.of(FLAG, effective));
        flightBefore.put(uuid, player.getAllowFlight());
        invisibleBefore.put(uuid, player.isInvisible());
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> applyVanished(player, effective, true));
    }

    private void applyVanished(Player player, String mode, boolean announce) {
        UUID uuid = player.getUniqueId();
        if (alwaysFly) {
            player.setAllowFlight(true);
        }
        player.setInvisible(true);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player)) {
                continue;
            }
            if ("leave".equals(mode)) {
                other.hidePlayer(ctx.plugin(), player);
                ctx.packets().hideFromTab(uuid);
            } else {
                other.hidePlayer(ctx.plugin(), player);
            }
        }
        if ("leave".equals(mode) && announce) {
            String name = player.getName();
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(player)) {
                    other.sendMessage(ctx.i18n().msg("vanish.leave-message",
                            com.shanbase.adminutilz.core.I18nImpl.placeholder("player", name)));
                }
            }
        }
        player.sendMessage(ctx.i18n().msg("vanish.enabled",
                com.shanbase.adminutilz.core.I18nImpl.placeholder("mode", mode)));
    }

    public void unvanish(Player player) {
        UUID uuid = player.getUniqueId();
        String mode = vanished.remove(uuid);
        if (mode == null) {
            return;
        }
        ctx.storage().removeFlag(uuid, FLAG);
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (other.equals(player)) {
                    continue;
                }
                other.showPlayer(ctx.plugin(), player);
            }
            if ("leave".equals(mode)) {
                ctx.packets().showInTab(uuid);
                String name = player.getName();
                for (Player other : Bukkit.getOnlinePlayers()) {
                    if (!other.equals(player)) {
                        other.sendMessage(ctx.i18n().msg("vanish.reappear-message",
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("player", name)));
                    }
                }
            }
            player.setInvisible(invisibleBefore.getOrDefault(uuid, false));
            player.setAllowFlight(flightBefore.getOrDefault(uuid, false));
            invisibleBefore.remove(uuid);
            flightBefore.remove(uuid);
            player.sendMessage(ctx.i18n().msg("vanish.disabled"));
        });
    }

    public void suppressContainerSounds(Player player) {
        if (!silentContainers || !ctx.packets().isActive()) {
            return;
        }
        for (String sound : containerSounds) {
            ctx.packets().suppressSound(player, sound);
        }
        Bukkit.getScheduler().runTaskLater(ctx.plugin(), () -> {
            for (String sound : containerSounds) {
                ctx.packets().unsuppressSound(player, sound);
            }
        }, 20L);
    }
}
