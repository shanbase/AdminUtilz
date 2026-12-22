package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.staffaccount.StaffAccountManager;
import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StaffPanelGui {
    private static final GuiTheme THEME = GuiTheme.STAFF;
    private static final int SIZE = GuiLayout.HUB_SIZE;

    private StaffPanelGui() {
    }

    public static void open(GuiEngine gui, Player viewer) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        StaffModeQuery staffQuery = gui.core().integration(StaffModeQuery.class);
        boolean inStaff = staffQuery != null && staffQuery.isStaffMode(viewer.getUniqueId());
        UtilitiesModule util = gui.plugin().module("utilities") instanceof UtilitiesModule m ? m : null;
        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        StaffAccountManager accountManager = gui.plugin().module("staff-account") instanceof StaffAccountManager m ? m : null;

        gui.border(items, THEME, SIZE);

        double tps = Bukkit.getTPS().length > 0 ? Bukkit.getTPS()[0] : 20.0;
        items.put(GuiLayout.HUB_HEADER_SLOT, gui.head(viewer, viewer.getName() + (inStaff ? " (Staff)" : ""),
                "Profile: " + (inStaff ? "staff" : "player"),
                "Ping: " + viewer.getPing() + "ms",
                "Server: " + Bukkit.getOnlinePlayers().size() + " online | TPS: "
                        + String.format(java.util.Locale.ROOT, "%.1f", tps)));
        if (inStaff) {
            gui.glow(items.get(GuiLayout.HUB_HEADER_SLOT));
        }

        // Self section - always shows core toggles
        gui.putHeader(items, THEME, GuiLayout.HUB_CATEGORY_ROW, "Self");
        
        // Staff mode toggle - always present
        items.put(GuiLayout.HUB_CATEGORY_1, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                inStaff ? "Exit Staff Mode" : "Enter Staff Mode",
                inStaff ? "Return to your player profile" : "Swap to your staff profile"));
        actions.put(GuiLayout.HUB_CATEGORY_1, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"staff"});
        });

        // Vanish toggle - shows if staff-suite enabled
        if (suite != null && gui.core().moduleEnabled("staff-suite")
                && gui.core().moduleConfig("staff-suite").getBoolean("vanish.enabled", true)) {
            boolean vanished = suite.vanish().isVanished(viewer.getUniqueId());
            items.put(GuiLayout.HUB_CATEGORY_2, gui.item(Material.ENDER_EYE,
                    vanished ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                    vanished ? "Unvanish" : "Vanish",
                    vanished ? "Become visible again" : "Hide from players"));
            actions.put(GuiLayout.HUB_CATEGORY_2, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"vanish"});
            });
        } else {
            // Placeholder when staff-suite disabled
            items.put(GuiLayout.HUB_CATEGORY_2, gui.item(Material.BARRIER,
                    NamedTextColor.GRAY, "Vanish",
                    "§cStaff Suite disabled§7 - vanish unavailable"));
            actions.put(GuiLayout.HUB_CATEGORY_2, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"vanish"});
            });
        }

        // Separate inventory - always shows (depends on staff-account)
        items.put(GuiLayout.HUB_CATEGORY_3, gui.item(THEME, accountManager != null && gui.core().moduleEnabled("staff-account")
                && accountManager.separateInventory() ? Material.LIME_DYE : Material.GRAY_DYE,
                accountManager != null && gui.core().moduleEnabled("staff-account") && accountManager.separateInventory() ? NamedTextColor.GREEN : NamedTextColor.YELLOW,
                "Separate Inventory",
                accountManager != null && gui.core().moduleEnabled("staff-account") 
                        ? (accountManager.separateInventory() ? "Inventory and Ender Chest are separate" : "Inventory and Ender Chest share contents")
                        : "Staff Account module disabled"));
        actions.put(GuiLayout.HUB_CATEGORY_3, p -> {
            if (accountManager != null) {
                accountManager.setSeparateInventory(!accountManager.separateInventory());
                open(gui, p);
            }
        });

        // Random spectate - always available
        items.put(GuiLayout.HUB_CATEGORY_4, gui.primaryItem(THEME, Material.COMPASS, "Random Spectate",
                "Spectate a random online player"));
        actions.put(GuiLayout.HUB_CATEGORY_4, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });

        // Server section
        gui.putHeader(items, THEME, GuiLayout.HUB_QUICK_ROW, "Server");
        
        // Panic mode - shows if panic module enabled
        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            items.put(GuiLayout.HUB_QUICK_1, gui.item(THEME, Material.TNT, NamedTextColor.RED, "Panic Mode",
                    "Toggle server lockdown"));
            actions.put(GuiLayout.HUB_QUICK_1, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        } else {
            items.put(GuiLayout.HUB_QUICK_1, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Panic Mode",
                    "§cPanic module disabled§7"));
        }

        // Clear drops - always available
        items.put(GuiLayout.HUB_QUICK_2, gui.warningItem(THEME, Material.HOPPER, "Clear Drops",
                "Remove all dropped items"));
        actions.put(GuiLayout.HUB_QUICK_2, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });

        // New announcement - shows if utilities enabled
        if (util != null) {
            items.put(GuiLayout.HUB_QUICK_3, gui.primaryItem(THEME, Material.WRITABLE_BOOK, "New Announcement",
                    "Guided announcement broadcast",
                    "Pick type, duration, and text"));
            actions.put(GuiLayout.HUB_QUICK_3, p -> AnnounceWizardGui.open(gui, p, q -> StaffPanelGui.open(gui, q)));
        } else {
            items.put(GuiLayout.HUB_QUICK_3, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "New Announcement",
                    "§cUtilities module disabled§7"));
        }

        // Graves - shows if graves module enabled
        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(GuiLayout.HUB_QUICK_4, gui.primaryItem(THEME, Material.SKELETON_SKULL, "Graves",
                    "Browse all player graves"));
            actions.put(GuiLayout.HUB_QUICK_4, p -> com.shanbase.adminutilz.paper.gui.GravesGui.open(gui, p, 0));
        } else {
            items.put(GuiLayout.HUB_QUICK_4, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Graves",
                    "§cGraves module disabled§7"));
        }

        // Info & Tools section
        gui.putHeader(items, THEME, GuiLayout.HUB_STATUS_ROW, "Info & Tools");
        
        // Module status - always shows
        items.put(GuiLayout.HUB_STATUS_1, gui.primaryItem(THEME, Material.REDSTONE, "Module Status",
                "Show enabled modules in chat"));
        actions.put(GuiLayout.HUB_STATUS_1, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });

        // Storage status - always shows
        items.put(GuiLayout.HUB_STATUS_2, gui.primaryItem(THEME, Material.ENDER_CHEST, "Storage Status",
                "Show storage backend info"));
        actions.put(GuiLayout.HUB_STATUS_2, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"storage", "status"});
        });

        // Rule book - shows if utilities enabled
        if (util != null && util.ruleBook() != null) {
            items.put(GuiLayout.HUB_STATUS_3, gui.primaryItem(THEME, Material.ENCHANTED_BOOK, "Rule Book",
                    "Give yourself the rule book"));
            actions.put(GuiLayout.HUB_STATUS_3, p -> util.ruleBook().giveBook(p));
        } else {
            items.put(GuiLayout.HUB_STATUS_3, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Rule Book",
                    "§cRule book unavailable§7"));
        }

        // Navigation section
        gui.putHeader(items, THEME, 36, "Navigation");
        
        // Player manager - always available
        items.put(38, gui.primaryItem(THEME, Material.ENDER_PEARL, "Player Manager",
                "Browse online players and run actions"));
        actions.put(38, p -> PlayersGui.open(gui, p, 0));

        // Lookup player - always available
        items.put(40, gui.primaryItem(THEME, Material.PLAYER_HEAD, "Lookup Player",
                "IP history and alt lookup by name"));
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
        gui.open(viewer, "Staff Panel", SIZE, items, actions);
    }
}