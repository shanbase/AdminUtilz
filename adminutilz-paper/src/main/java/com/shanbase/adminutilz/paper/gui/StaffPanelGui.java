package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import java.util.HashMap;
import java.util.Map;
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
        items.put(10, gui.item(inStaff ? Material.GOLDEN_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE,
                inStaff ? "Exit Staff Mode" : "Enter Staff Mode"));
        actions.put(10, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"staff"});
        });
        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        if (suite != null && suite.vanish() != null && gui.core().moduleConfig("staff-suite")
                .getBoolean("vanish.enabled", true)) {
            boolean vanished = suite.vanish().isVanished(viewer.getUniqueId());
            items.put(12, gui.item(Material.ENDER_EYE, vanished ? "Unvanish" : "Vanish"));
            actions.put(12, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"vanish"});
            });
        }
        items.put(14, gui.item(Material.ENDER_PEARL, "Bring Player", "Opens player list"));
        actions.put(14, p -> PlayersGui.open(gui, p));
        PanicModule panic = gui.plugin().module("panic") instanceof PanicModule m ? m : null;
        if (panic != null && gui.core().moduleEnabled("panic")) {
            items.put(16, gui.item(Material.TNT, "Panic Mode", "Toggle lockdown"));
            actions.put(16, p -> {
                p.closeInventory();
                gui.core().commands().dispatch(p, new String[]{"panic"});
            });
        }
        items.put(20, gui.item(Material.HOPPER, "Clear Drops", "Remove all dropped items"));
        actions.put(20, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"cleardrops"});
        });
        items.put(22, gui.item(Material.COMPASS, "Random Player", "Spectate a random player"));
        actions.put(22, p -> {
            p.closeInventory();
            gui.plugin().spectate().random(p);
        });
        items.put(24, gui.item(Material.WRITABLE_BOOK, "Announcements", "Toggle announcements"));
        actions.put(24, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"announcements"});
        });
        items.put(31, gui.item(Material.REDSTONE, "Module Status", "Show module states in chat"));
        actions.put(31, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"modules", "status"});
        });
        gui.open(viewer, "Staff Panel", 27, items, actions);
    }
}
