package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class PlayerActionsGui {
    private PlayerActionsGui() {
    }

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        items.put(10, gui.item(Material.ENDER_PEARL, "Teleport to " + target.getName(), "Click to teleport"));
        actions.put(10, p -> p.teleport(target.getLocation()));
        items.put(12, gui.item(Material.LEAD, "Bring " + target.getName(), "Click to bring them to you"));
        actions.put(12, p -> {
            target.teleport(p.getLocation());
            gui.message(p, "utilities.brought-self", "player", target.getName());
        });
        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        if (suite != null && suite.freeze() != null) {
            boolean frozen = suite.freeze().isFrozen(target.getUniqueId());
            items.put(14, gui.item(Material.ICE, frozen ? "Unfreeze " + target.getName() : "Freeze " + target.getName()));
            actions.put(14, p -> {
                if (frozen) {
                    suite.freeze().unfreeze(target);
                } else {
                    suite.freeze().freeze(target);
                }
                open(gui, p, target);
            });
        }
        items.put(16, gui.item(Material.SPYGLASS, "Spectate " + target.getName(), "Click to spectate"));
        actions.put(16, p -> gui.plugin().spectate().start(p, target));
        items.put(22, gui.item(Material.PLAYER_HEAD, "Lookup " + target.getName(), "Click for IP/alt info"));
        actions.put(22, p -> {
            p.closeInventory();
            if (gui.core().commands().get("lookup") != null) {
                gui.core().commands().dispatch(p, new String[]{"lookup", target.getName()});
            }
        });
        items.put(26, gui.item(Material.ARROW, "Back", "Return to player list"));
        actions.put(26, p -> PlayersGui.open(gui, p));
        gui.open(viewer, "Actions: " + target.getName(), 27, items, actions);
    }
}
