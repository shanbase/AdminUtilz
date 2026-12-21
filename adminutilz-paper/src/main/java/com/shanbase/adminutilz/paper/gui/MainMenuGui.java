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
    private static final GuiTheme THEME = GuiTheme.MAIN;
    private static final int SIZE = GuiLayout.HUB_SIZE;

    private MainMenuGui() {
    }

    public static void open(GuiEngine gui, Player viewer) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        StaffModeQuery staffQuery = gui.core().integration(StaffModeQuery.class);
        boolean inStaff = staffQuery != null && staffQuery.isStaffMode(viewer.getUniqueId());
        double tps = Bukkit.getTPS().length > 0 ? Bukkit.getTPS()[0] : 20.0;

        gui.border(items, THEME, SIZE);

        // Header - player profile
        items.put(GuiLayout.HUB_HEADER_SLOT, gui.head(viewer, viewer.getName() + (inStaff ? " (Staff)" : ""),
                "Profile: " + (inStaff ? "staff" : "player"),
                "Ping: " + viewer.getPing() + "ms",
                "Online: " + Bukkit.getOnlinePlayers().size()
                        + " | TPS: " + String.format(java.util.Locale.ROOT, "%.1f", tps)));
        if (inStaff) {
            gui.glow(items.get(GuiLayout.HUB_HEADER_SLOT));
        }

        // Categories section
        gui.putHeader(items, THEME, GuiLayout.HUB_CATEGORY_ROW, "Categories");
        items.put(GuiLayout.HUB_CATEGORY_1, gui.primaryItem(THEME, Material.ENDER_PEARL, "Players",
                "Browse online players, search,",
                "and run actions",
                "Left-click head = actions",
                "Right-click = teleport"));
        actions.put(GuiLayout.HUB_CATEGORY_1, p -> PlayersGui.open(gui, p, 0));

        items.put(GuiLayout.HUB_CATEGORY_2, gui.primaryItem(THEME, Material.COMMAND_BLOCK, "Server Management",
                "Panic mode, announcements,",
                "clear drops, storage, modules,",
                "and reload"));
        actions.put(GuiLayout.HUB_CATEGORY_2, p -> ServerMenuGui.open(gui, p));

        items.put(GuiLayout.HUB_CATEGORY_3, gui.primaryItem(THEME, Material.NETHER_STAR, "Staff Panel",
                "Staff mode, vanish, spectate,",
                "and quick staff controls"));
        actions.put(GuiLayout.HUB_CATEGORY_3, p -> StaffPanelGui.open(gui, p));

        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(GuiLayout.HUB_CATEGORY_4, gui.primaryItem(THEME, Material.SKELETON_SKULL, "Graves",
                    "Browse all player graves,",
                    "teleport, claim, and restore"));
            actions.put(GuiLayout.HUB_CATEGORY_4, p -> GravesGui.open(gui, p, 0));
        }

        // Quick actions section
        gui.putHeader(items, THEME, GuiLayout.HUB_QUICK_ROW, "Quick Actions");
        items.put(GuiLayout.HUB_QUICK_1, gui.primaryItem(THEME, Material.COMPASS, "Random Spectate",
                "Spectate a random online player"));
        actions.put(GuiLayout.HUB_QUICK_1, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });
        items.put(GuiLayout.HUB_QUICK_2, gui.primaryItem(THEME, Material.NAME_TAG, "Player Lookup",
                "Look up a player or IP,",
                "for history and alts"));
        actions.put(GuiLayout.HUB_QUICK_2, p -> gui.openInput(p, "Lookup Player", "player name or IP",
                q -> {
                    if (gui.core().commands().get("lookup") != null) {
                        gui.core().commands().dispatch(p, new String[]{"lookup", q});
                    }
                }));
        items.put(GuiLayout.HUB_QUICK_3, gui.primaryItem(THEME, Material.WRITABLE_BOOK, "Quick Announce",
                "Guided announcement broadcast",
                "Pick type, duration, and text"));
        actions.put(GuiLayout.HUB_QUICK_3, p -> AnnounceWizardGui.open(gui, p, q -> MainMenuGui.open(gui, q)));

        // Status section
        gui.putHeader(items, THEME, GuiLayout.HUB_STATUS_ROW, "Your Status");
        boolean vanished = false;
        var suite = gui.plugin().module("staff-suite")
                instanceof com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule s ? s : null;
        if (suite != null && suite.vanish() != null) {
            vanished = suite.vanish().isVanished(viewer.getUniqueId());
        }
        items.put(GuiLayout.HUB_STATUS_1, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? NamedTextColor.GREEN : NamedTextColor.GRAY, "Staff Mode",
                inStaff ? "Active - you are on your staff profile" : "Inactive"));
        items.put(GuiLayout.HUB_STATUS_2, gui.item(Material.ENDER_EYE,
                vanished ? NamedTextColor.GREEN : NamedTextColor.GRAY, "Vanish",
                vanished ? "Active - you are hidden" : "Inactive"));
        boolean spectating = gui.plugin().spectate().isSpectating(viewer.getUniqueId());
        items.put(GuiLayout.HUB_STATUS_3, gui.item(Material.SPYGLASS,
                spectating ? NamedTextColor.GREEN : NamedTextColor.GRAY, "Spectating",
                spectating ? "Active" : "Inactive"));

        // Navigation bar (theme-aware)
        gui.navBar(items, actions, THEME, SIZE,
                p -> open(gui, p),
                p -> open(gui, p));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_54, GuiLayout.NAV_REFRESH_54, GuiLayout.NAV_CLOSE_54);
        gui.open(viewer, "AdminUtilz - Main Menu", SIZE, items, actions);
    }
}
