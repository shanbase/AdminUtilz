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
    private static final GuiTheme THEME = GuiTheme.SERVER;
    private static final int SIZE = GuiLayout.HUB_SIZE;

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

        gui.border(items, THEME, SIZE);

        // Header - server info
        items.put(GuiLayout.HUB_HEADER_SLOT, gui.item(THEME, Material.ANVIL, NamedTextColor.YELLOW, "Server",
                "Online: " + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers(),
                "TPS: " + String.format(java.util.Locale.ROOT, "%.1f", tps),
                "Worlds: " + Bukkit.getWorlds().size(),
                "Uptime: " + uptimeMin + "m"));

        // Moderation & Safety section
        gui.putHeader(items, THEME, GuiLayout.HUB_CATEGORY_ROW, "Moderation & Safety");
        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            boolean active = panic.manager() != null && panic.manager().isActive();
            items.put(GuiLayout.HUB_CATEGORY_1, gui.item(THEME, Material.TNT,
                    active ? NamedTextColor.RED : NamedTextColor.GRAY, "Panic Mode",
                    active ? "ACTIVE - click to end lockdown" : "Start a server lockdown",
                    "Blocks joins, chat, commands, interactions"));
            if (active) {
                gui.glow(items.get(GuiLayout.HUB_CATEGORY_1));
            }
            actions.put(GuiLayout.HUB_CATEGORY_1, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        }
        items.put(GuiLayout.HUB_CATEGORY_2, gui.warningItem(THEME, Material.HOPPER, "Clear Drops",
                "Remove every dropped item on the server",
                "Respects per-world exclusions in config"));
        actions.put(GuiLayout.HUB_CATEGORY_2, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });

        // Communication section
        gui.putHeader(items, THEME, GuiLayout.HUB_QUICK_ROW, "Communication");
        if (util != null) {
            boolean muted = util.isMuted(viewer.getUniqueId());
            items.put(GuiLayout.HUB_QUICK_1, gui.primaryItem(THEME, Material.WRITABLE_BOOK, "New Announcement",
                    "Type a message and broadcast it to everyone",
                    "Supports MiniMessage formatting"));
            actions.put(GuiLayout.HUB_QUICK_1, p -> AnnounceWizardGui.open(gui, p));

            items.put(GuiLayout.HUB_QUICK_2, gui.item(THEME, muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW, "Announcement Mute",
                    muted ? "Unmute announcement messages" : "Mute announcement messages for yourself"));
            actions.put(GuiLayout.HUB_QUICK_2, p -> {
                util.toggleMuted(p.getUniqueId());
                open(gui, p);
            });

            boolean enabled = util.announcementsEnabled();
            items.put(GuiLayout.HUB_QUICK_3, gui.item(THEME, enabled ? Material.LIME_DYE : Material.RED_DYE,
                    enabled ? NamedTextColor.GREEN : NamedTextColor.RED, "Announcements",
                    enabled ? "Global announcements: ON" : "Global announcements: OFF",
                    "Click to toggle"));
            actions.put(GuiLayout.HUB_QUICK_3, p -> {
                util.setAnnouncementsEnabled(!util.announcementsEnabled());
                p.sendMessage(Component.text("Announcements "
                        + (util.announcementsEnabled() ? "enabled" : "disabled") + ".",
                        NamedTextColor.GREEN));
                open(gui, p);
            });
        }

        // System section
        gui.putHeader(items, THEME, GuiLayout.HUB_STATUS_ROW, "System");
        items.put(GuiLayout.HUB_STATUS_1, gui.primaryItem(THEME, Material.REDSTONE, "Module Status",
                "Show enabled/disabled modules in chat"));
        actions.put(GuiLayout.HUB_STATUS_1, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });
        items.put(31, gui.primaryItem(THEME, Material.ENDER_CHEST, "Storage Status",
                "Show storage backend and migration info"));
        actions.put(31, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"storage", "status"});
        });
        items.put(33, gui.dangerItem(THEME, Material.BARRIER, "Reload",
                "Reload all module configs",
                "Use with care - may reset temporary state"));
        actions.put(33, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"reload"});
        });

        // Data section
        gui.putHeader(items, THEME, 36, "Data");
        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(38, gui.primaryItem(THEME, Material.SKELETON_SKULL, "Graves",
                    "Browse, teleport to, claim, and restore graves"));
            actions.put(38, p -> GravesGui.open(gui, p, 0));
        }
        items.put(40, gui.primaryItem(THEME, Material.PLAYER_HEAD, "Player Lookup",
                "Look up a player or IP for history and alts"));
        actions.put(40, p -> gui.openInput(p, "Lookup Player", "player name or IP",
                q -> {
                    if (gui.core().commands().get("lookup") != null) {
                        gui.core().commands().dispatch(p, new String[]{"lookup", q});
                    }
                }));

        // Navigation bar (theme-aware)
        gui.navBar(items, actions, THEME, SIZE,
                p -> MainMenuGui.open(gui, p),
                p -> open(gui, p));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_54, GuiLayout.NAV_REFRESH_54, GuiLayout.NAV_CLOSE_54);
        gui.open(viewer, "Server Management", SIZE, items, actions);
    }
}
