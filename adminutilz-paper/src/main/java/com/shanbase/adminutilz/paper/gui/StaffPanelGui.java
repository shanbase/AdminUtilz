package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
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

        // Self section
        gui.putHeader(items, THEME, GuiLayout.HUB_CATEGORY_ROW, "Self");
        items.put(GuiLayout.HUB_CATEGORY_1, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                inStaff ? "Exit Staff Mode" : "Enter Staff Mode",
                inStaff ? "Return to your player profile" : "Swap to your staff profile"));
        actions.put(GuiLayout.HUB_CATEGORY_1, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"staff"});
        });

        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        boolean suiteEnabled = suite != null && gui.core().moduleEnabled("staff-suite");
        if (suiteEnabled && suite.vanish() != null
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
        }
        if (util != null) {
            boolean muted = util.isMuted(viewer.getUniqueId());
            items.put(GuiLayout.HUB_CATEGORY_3, gui.item(THEME, muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW, "Announcements",
                    muted ? "Unmute announcement messages" : "Mute announcement messages for yourself"));
            actions.put(GuiLayout.HUB_CATEGORY_3, p -> {
                util.toggleMuted(p.getUniqueId());
                open(gui, p);
            });
        }
        items.put(GuiLayout.HUB_CATEGORY_4, gui.primaryItem(THEME, Material.COMPASS, "Random Spectate",
                "Spectate a random online player"));
        actions.put(GuiLayout.HUB_CATEGORY_4, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });

        // Server section
        gui.putHeader(items, THEME, GuiLayout.HUB_QUICK_ROW, "Server");
        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            items.put(GuiLayout.HUB_QUICK_1, gui.item(THEME, Material.TNT, NamedTextColor.RED, "Panic Mode",
                    "Toggle server lockdown"));
            actions.put(GuiLayout.HUB_QUICK_1, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        }
        items.put(22, gui.warningItem(THEME, Material.HOPPER, "Clear Drops",
                "Remove all dropped items"));
        actions.put(22, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });
        items.put(24, gui.primaryItem(THEME, Material.WRITABLE_BOOK, "New Announcement",
                "Guided announcement broadcast",
                "Pick type, duration, and text"));
        actions.put(24, p -> AnnounceWizardGui.open(gui, p, q -> StaffPanelGui.open(gui, q)));
        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(26, gui.primaryItem(THEME, Material.SKELETON_SKULL, "Graves",
                    "Browse all player graves"));
            actions.put(26, p -> com.shanbase.adminutilz.paper.gui.GravesGui.open(gui, p, 0));
        }

        // Info & Tools section
        gui.putHeader(items, THEME, GuiLayout.HUB_STATUS_ROW, "Info & Tools");
        items.put(GuiLayout.HUB_STATUS_1, gui.primaryItem(THEME, Material.REDSTONE, "Module Status",
                "Show enabled modules in chat"));
        actions.put(GuiLayout.HUB_STATUS_1, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });
        items.put(31, gui.primaryItem(THEME, Material.ENDER_CHEST, "Storage Status",
                "Show storage backend info"));
        actions.put(31, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"storage", "status"});
        });
        items.put(33, gui.primaryItem(THEME, Material.ENCHANTED_BOOK, "Rule Book",
                "Give yourself the rule book"));
        actions.put(33, p -> {
            if (util != null && util.ruleBook() != null) {
                util.ruleBook().giveBook(p);
            } else {
                p.sendMessage(Component.text("Rule book is not enabled.", NamedTextColor.RED));
            }
        });

        // Navigation section
        gui.putHeader(items, THEME, 36, "Navigation");
        items.put(38, gui.primaryItem(THEME, Material.ENDER_PEARL, "Player Manager",
                "Browse online players and run actions"));
        actions.put(38, p -> PlayersGui.open(gui, p, 0));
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
