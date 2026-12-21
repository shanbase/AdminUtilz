package com.shanbase.adminutilz.paper.gui;

import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class GamemodeGui {
    private static final GuiTheme THEME = GuiTheme.ACTIONS;
    private static final int SIZE = GuiLayout.SUBMENU_SIZE;

    private GamemodeGui() {
    }

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.SUBMENU_HEADER, gui.primaryItem(THEME, Material.IRON_SWORD, "Gamemode",
                "Change " + target.getName() + "'s gamemode"));

        add(items, actions, gui, 19, Material.GRASS_BLOCK, "Survival",
                "Set " + target.getName() + " to survival", GameMode.SURVIVAL, target);
        add(items, actions, gui, 21, Material.DIAMOND_SWORD, "Creative",
                "Set " + target.getName() + " to creative", GameMode.CREATIVE, target);
        add(items, actions, gui, 23, Material.ENDER_EYE, "Spectator",
                "Set " + target.getName() + " to spectator", GameMode.SPECTATOR, target);
        add(items, actions, gui, 25, Material.MAP, "Adventure",
                "Set " + target.getName() + " to adventure", GameMode.ADVENTURE, target);

        // Navigation bar (theme-aware)
        gui.navBar(items, actions, THEME, SIZE,
                p -> PlayerActionsGui.open(gui, p, target),
                p -> open(gui, p, target));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_36, GuiLayout.NAV_REFRESH_36, GuiLayout.NAV_CLOSE_36);
        gui.open(viewer, "Gamemode: " + target.getName(), SIZE, items, actions);
    }

    private static void add(Map<Integer, ItemStack> items,
            Map<Integer, java.util.function.Consumer<Player>> actions, GuiEngine gui,
            int slot, Material material, String name, String lore, GameMode mode, Player target) {
        boolean current = target.getGameMode() == mode;
        items.put(slot, gui.item(THEME, material, current ? NamedTextColor.GREEN : NamedTextColor.AQUA, name,
                lore, "Current: " + target.getGameMode().name()));
        actions.put(slot, p -> {
            target.setGameMode(mode);
            p.sendMessage(Component.text("Set " + target.getName() + " to " + mode.name() + ".",
                    NamedTextColor.GREEN));
            open(gui, p, target);
        });
    }
}
