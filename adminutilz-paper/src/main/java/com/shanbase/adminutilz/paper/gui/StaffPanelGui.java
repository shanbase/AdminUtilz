package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class StaffPanelGui {
    private StaffPanelGui() {
    }

    public static void open(GuiEngine gui, Player viewer) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        StaffModeQuery staffQuery = gui.core().integration(StaffModeQuery.class);
        boolean inStaff = staffQuery != null && staffQuery.isStaffMode(viewer.getUniqueId());
        UtilitiesModule util = gui.plugin().module("utilities") instanceof UtilitiesModule m ? m : null;

        double tps = Bukkit.getTPS().length > 0 ? Bukkit.getTPS()[0] : 20.0;
        items.put(4, gui.head(viewer, viewer.getName() + (inStaff ? " (Staff)" : ""),
                "Profile: " + (inStaff ? "staff" : "player"),
                "Ping: " + viewer.getPing() + "ms",
                "Server: " + Bukkit.getOnlinePlayers().size() + " online | TPS: "
                        + String.format(java.util.Locale.ROOT, "%.1f", tps)));
        if (inStaff) {
            gui.glow(items.get(4));
        }

        gui.putHeader(items, 10, "Self");
        items.put(11, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                inStaff ? "Exit Staff Mode" : "Enter Staff Mode",
                inStaff ? "Return to your player profile" : "Swap to your staff profile"));
        actions.put(11, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"staff"});
        });

        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        boolean suiteEnabled = suite != null && gui.core().moduleEnabled("staff-suite");
        if (suiteEnabled && suite.vanish() != null
                && gui.core().moduleConfig("staff-suite").getBoolean("vanish.enabled", true)) {
            boolean vanished = suite.vanish().isVanished(viewer.getUniqueId());
            items.put(12, gui.item(Material.ENDER_EYE,
                    vanished ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                    vanished ? "Unvanish" : "Vanish",
                    vanished ? "Become visible again" : "Hide from players"));
            actions.put(12, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"vanish"});
            });
        }
        if (util != null) {
            boolean muted = util.isMuted(viewer.getUniqueId());
            items.put(13, gui.item(muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW, "Announcements",
                    muted ? "Unmute announcement messages" : "Mute announcement messages for yourself"));
            actions.put(13, p -> {
                util.toggleMuted(p.getUniqueId());
                open(gui, p);
            });
        }
        items.put(14, gui.item(Material.COMPASS, NamedTextColor.AQUA, "Random Spectate",
                "Spectate a random online player"));
        actions.put(14, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });

        gui.putHeader(items, 19, "Server");
        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            items.put(20, gui.item(Material.TNT, NamedTextColor.RED, "Panic Mode",
                "Toggle server lockdown"));
            actions.put(20, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        }
        items.put(21, gui.item(Material.HOPPER, NamedTextColor.YELLOW, "Clear Drops",
                "Remove all dropped items"));
        actions.put(21, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });
        items.put(22, gui.item(Material.WRITABLE_BOOK, NamedTextColor.AQUA, "New Announcement",
                "Guided announcement broadcast",
                "Pick type, duration, and text"));
        actions.put(22, p -> AnnounceWizardGui.open(gui, p, q -> StaffPanelGui.open(gui, q)));
        if (gui.plugin().module("graves") != null && gui.core().moduleEnabled("graves")) {
            items.put(23, gui.item(Material.SKELETON_SKULL, NamedTextColor.YELLOW, "Graves",
                    "Browse all player graves"));
            actions.put(23, p -> com.shanbase.adminutilz.paper.gui.GravesGui.open(gui, p, 0));
        }

        gui.putHeader(items, 28, "Info & Tools");
        items.put(29, gui.item(Material.REDSTONE, NamedTextColor.GRAY, "Module Status",
                "Show enabled modules in chat"));
        actions.put(29, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });
        items.put(30, gui.item(Material.CHEST, NamedTextColor.GRAY, "Storage Status",
                "Show storage backend info"));
        actions.put(30, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"storage", "status"});
        });
        items.put(31, gui.item(Material.BOOK, NamedTextColor.AQUA, "Rule Book",
                "Give yourself the rule book"));
        actions.put(31, p -> {
            if (util != null && util.ruleBook() != null) {
                util.ruleBook().giveBook(p);
            } else {
                p.sendMessage(Component.text("Rule book is not enabled.", NamedTextColor.RED));
            }
        });

        gui.putHeader(items, 37, "Navigation");
        items.put(38, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Player Manager",
                "Browse online players and run actions"));
        actions.put(38, p -> PlayersGui.open(gui, p, 0));
        items.put(39, gui.item(Material.PLAYER_HEAD, NamedTextColor.AQUA, "Lookup Player",
                "IP history and alt lookup by name"));
        actions.put(39, p -> gui.openInput(p, "Lookup Player", "player name or IP",
                q -> {
                    if (gui.core().commands().get("lookup") != null) {
                        gui.core().commands().dispatch(p, new String[]{"lookup", q});
                    }
                }));

        items.put(49, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this panel"));
        actions.put(49, p -> open(gui, p));
        items.put(51, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Main Menu",
                "Return to the AdminUtilz menu"));
        actions.put(51, p -> MainMenuGui.open(gui, p));
        items.put(53, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(53, Player::closeInventory);

        gui.border(items, 54, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 54, 49, 50, 51, 52, 53);
        gui.open(viewer, "Staff Panel", 54, items, actions);
    }
}
