package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.staffsuite.FreezeManager;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.staffsuite.VanishManager;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class PlayersGui {
    private PlayersGui() {
    }

    public static void open(GuiEngine gui, Player viewer) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        int slot = 0;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (slot >= 45) {
                break;
            }
            items.put(slot, gui.head(target, target.getName(),
                    "Left-click: actions", "Shift-click: spectate"));
            Player t = target;
            actions.put(slot, p -> {
                if (p.isSneaking()) {
                    gui.plugin().spectate().start(p, t);
                } else {
                    PlayerActionsGui.open(gui, p, t);
                }
            });
            slot++;
        }
        gui.open(viewer, "Online Players", 54, items, actions);
    }
}
