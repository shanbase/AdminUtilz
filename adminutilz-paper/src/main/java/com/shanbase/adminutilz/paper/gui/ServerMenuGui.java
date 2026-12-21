package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ServerMenuGui {
    private static final int SIZE = 54;

    private ServerMenuGui() {
    }

    private static UtilitiesModule utilities(GuiEngine gui) {
        return gui.plugin().module("utilities") instanceof UtilitiesModule m ? m : null;
    }

    public static void open(GuiEngine gui, Player viewer) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        UtilitiesModule util = utilities(gui);
        double tps = Bukkit.getTPS().length > 0 ? Bukkit.getTPS()[0] : 20.0;
        long uptimeMin = java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() / 60000L;

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(4, gui.item(Material.CRAFTING_TABLE, NamedTextColor.YELLOW, "Server",
                "Online: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                "TPS: " + String.format(java.util.Locale.ROOT, "%.1f", tps),
                "Worlds: " + Bukkit.getWorlds().size(),
                "Uptime: " + uptimeMin + "m"));

        gui.putHeader(items, 9, "Moderation & Safety");
        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            boolean active = panic.manager() != null && panic.manager().isActive();
            items.put(11, gui.item(Material.TNT,
                    active ? NamedTextColor.RED : NamedTextColor.GRAY, "Panic Mode",
                    active ? "ACTIVE - click to end lockdown" : "Start a server lockdown",
                    "Blocks joins, chat, commands, interactions"));
            if (active) {
                gui.glow(items.get(11));
            }
            actions.put(11, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        }
        items.put(13, gui.item(Material.HOPPER, NamedTextColor.YELLOW, "Clear Drops",
                "Remove every dropped item on the server",
                "Respects per-world exclusions in config"));
        actions.put(13, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });

        gui.putHeader(items, 18, "Communication");
        if (util != null) {
            boolean muted = util.isMuted(viewer.getUniqueId());
            items.put(20, gui.item(Material.WRITABLE_BOOK, NamedTextColor.AQUA, "New Announcement",
                    "Type a message and broadcast it to everyone",
                    "Supports MiniMessage formatting"));
            actions.put(20, p -> AnnounceWizardGui.open(gui, p));

            items.put(22, gui.item(muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW, "Announcement Mute",
                    muted ? "Unmute announcement messages" : "Mute announcement messages for yourself"));
            actions.put(22, p -> {
                util.toggleMuted(p.getUniqueId());
                open(gui, p);
            });

            boolean enabled = util.announcementsEnabled();
            items.put(24, gui.item(enabled ? Material.LIME_DYE : Material.RED_DYE,
                    enabled ? NamedTextColor.GREEN : NamedTextColor.RED, "Announcements",
                    enabled ? "Global announcements: ON" : "Global announcements: OFF",
                    "Click to toggle"));
            actions.put(24, p -> {
                util.setAnnouncementsEnabled(!util.announcementsEnabled());
                p.sendMessage(Component.text("Announcements "
                        + (util.announcementsEnabled() ? "enabled" : "disabled") + ".",
                        NamedTextColor.GREEN));
                open(gui, p);
            });
        }

        gui.putHeader(items, 27, "System");
        items.put(29, gui.item(Material.REDSTONE, NamedTextColor.YELLOW, "Module Status",
                "Show enabled/disabled modules in chat"));
        actions.put(29, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });
        items.put(31, gui.item(Material.CHEST, NamedTextColor.YELLOW, "Storage Status",
                "Show storage backend and migration info"));
        actions.put(31, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"storage", "status"});
        });
        items.put(33, gui.item(Material.BARRIER, NamedTextColor.RED, "Reload",
                "Reload all module configs",
                "Use with care - may reset temporary state"));
        actions.put(33, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"reload"});
        });

        gui.putHeader(items, 36, "Data");
        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(38, gui.item(Material.SKELETON_SKULL, NamedTextColor.YELLOW, "Graves",
                    "Browse, teleport to, claim, and restore graves"));
            actions.put(38, p -> GravesGui.open(gui, p, 0));
        }
        items.put(40, gui.item(Material.PLAYER_HEAD, NamedTextColor.AQUA, "Player Lookup",
                "Look up a player or IP for history and alts"));
        actions.put(40, p -> gui.openInput(p, "Lookup Player", "player name or IP",
                q -> {
                    if (gui.core().commands().get("lookup") != null) {
                        gui.core().commands().dispatch(p, new String[]{"lookup", q});
                    }
                }));

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to main menu"));
        actions.put(45, p -> MainMenuGui.open(gui, p));
        items.put(48, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this menu"));
        actions.put(48, p -> open(gui, p));
        items.put(50, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(50, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 45, 48, 50);
        gui.open(viewer, "Server Management", SIZE, items, actions);
    }
}
