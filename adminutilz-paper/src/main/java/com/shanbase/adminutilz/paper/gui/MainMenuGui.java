package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class MainMenuGui {
    private static final int SIZE = 54;

    private MainMenuGui() {
    }

    public static void open(GuiEngine gui, Player viewer) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        StaffModeQuery staffQuery = gui.core().integration(StaffModeQuery.class);
        boolean inStaff = staffQuery != null && staffQuery.isStaffMode(viewer.getUniqueId());
        double tps = Bukkit.getTPS().length > 0 ? Bukkit.getTPS()[0] : 20.0;

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(4, gui.head(viewer, viewer.getName() + (inStaff ? " (Staff)" : ""),
                "Profile: " + (inStaff ? "staff" : "player"),
                "Ping: " + viewer.getPing() + "ms",
                "Online: " + Bukkit.getOnlinePlayers().size()
                        + " | TPS: " + String.format(java.util.Locale.ROOT, "%.1f", tps)));
        if (inStaff) {
            gui.glow(items.get(4));
        }

        gui.putHeader(items, 9, "Categories");
        items.put(11, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Players",
                "Browse online players, search,",
                "and run actions",
                "Left-click head = actions",
                "Right-click = teleport"));
        actions.put(11, p -> PlayersGui.open(gui, p, 0));

        items.put(13, gui.item(Material.REDSTONE, NamedTextColor.YELLOW, "Server Management",
                "Panic mode, announcements,",
                "clear drops, storage, modules,",
                "and reload"));
        actions.put(13, p -> ServerMenuGui.open(gui, p));

        items.put(15, gui.item(Material.NETHER_STAR, NamedTextColor.GREEN, "Staff Panel",
                "Staff mode, vanish, spectate,",
                "and quick staff controls"));
        actions.put(15, p -> StaffPanelGui.open(gui, p));

        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(17, gui.item(Material.SKELETON_SKULL, NamedTextColor.YELLOW, "Graves",
                    "Browse all player graves,",
                    "teleport, claim, and restore"));
            actions.put(17, p -> GravesGui.open(gui, p, 0));
        }

        gui.putHeader(items, 18, "Quick Actions");
        items.put(20, gui.item(Material.COMPASS, NamedTextColor.AQUA, "Random Spectate",
                "Spectate a random online player"));
        actions.put(20, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });
        items.put(22, gui.item(Material.PLAYER_HEAD, NamedTextColor.AQUA, "Player Lookup",
                "Look up a player or IP",
                "for history and alts"));
        actions.put(22, p -> gui.openInput(p, "Lookup Player", "player name or IP",
                q -> {
                    if (gui.core().commands().get("lookup") != null) {
                        gui.core().commands().dispatch(p, new String[]{"lookup", q});
                    }
                }));
        items.put(24, gui.item(Material.WRITABLE_BOOK, NamedTextColor.YELLOW, "Quick Announce",
                "Guided announcement broadcast",
                "Pick type, duration, and text"));
        actions.put(24, p -> AnnounceWizardGui.open(gui, p, q -> MainMenuGui.open(gui, q)));

        gui.putHeader(items, 27, "Your Status");
        boolean vanished = false;
        var suite = gui.plugin().module("staff-suite")
                instanceof com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule s ? s : null;
        if (suite != null && suite.vanish() != null) {
            vanished = suite.vanish().isVanished(viewer.getUniqueId());
        }
        items.put(29, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? NamedTextColor.GREEN : NamedTextColor.GRAY, "Staff Mode",
                inStaff ? "Active - you are on your staff profile" : "Inactive"));
        items.put(31, gui.item(Material.ENDER_EYE,
                vanished ? NamedTextColor.GREEN : NamedTextColor.GRAY, "Vanish",
                vanished ? "Active - you are hidden" : "Inactive"));
        boolean spectating = gui.plugin().spectate().isSpectating(viewer.getUniqueId());
        items.put(33, gui.item(Material.SPYGLASS,
                spectating ? NamedTextColor.GREEN : NamedTextColor.GRAY, "Spectating",
                spectating ? "Active" : "Inactive"));

        items.put(48, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this menu"));
        actions.put(48, p -> open(gui, p));
        items.put(50, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(50, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 48, 50);
        gui.open(viewer, "AdminUtilz - Main Menu", SIZE, items, actions);
    }
}
