package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.format.NamedTextColor;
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

        items.put(10, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                inStaff ? "Exit Staff Mode" : "Enter Staff Mode",
                inStaff ? "Return to your player profile" : "Swap to your staff profile"));
        actions.put(10, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"staff"});
        });

        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        if (suite != null && suite.vanish() != null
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

        items.put(14, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Player Manager",
                "Browse online players and run actions"));
        actions.put(14, p -> PlayersGui.open(gui, p, 0));

        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            items.put(16, gui.item(Material.TNT, NamedTextColor.RED, "Panic Mode",
                "Toggle server lockdown"));
            actions.put(16, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        }

        items.put(20, gui.item(Material.HOPPER, NamedTextColor.YELLOW, "Clear Drops",
                "Remove all dropped items"));
        actions.put(20, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });

        items.put(22, gui.item(Material.COMPASS, NamedTextColor.AQUA, "Random Spectate",
                "Spectate a random online player"));
        actions.put(22, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });

        items.put(24, gui.item(Material.WRITABLE_BOOK, NamedTextColor.YELLOW, "Announcements",
                "Toggle announcement messages"));
        actions.put(24, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"announcements"});
        });

        items.put(31, gui.item(Material.REDSTONE, NamedTextColor.GRAY, "Module Status",
                "Show enabled modules in chat"));
        actions.put(31, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });

        gui.border(items, 27, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 27);
        gui.open(viewer, "Staff Panel", 27, items, actions);
    }
}
