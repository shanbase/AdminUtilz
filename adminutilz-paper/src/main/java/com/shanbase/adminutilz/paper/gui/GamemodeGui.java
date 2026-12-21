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
    private static final int SIZE = 36;

    private GamemodeGui() {
    }

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(13, gui.item(Material.IRON_SWORD, NamedTextColor.YELLOW, "Gamemode",
                "Change " + target.getName() + "'s gamemode"));

        add(items, actions, gui, 19, Material.GRASS_BLOCK, "Survival",
                "Set " + target.getName() + " to survival", GameMode.SURVIVAL, target);
        add(items, actions, gui, 21, Material.DIAMOND_SWORD, "Creative",
                "Set " + target.getName() + " to creative", GameMode.CREATIVE, target);
        add(items, actions, gui, 23, Material.ENDER_EYE, "Spectator",
                "Set " + target.getName() + " to spectator", GameMode.SPECTATOR, target);
        add(items, actions, gui, 25, Material.MAP, "Adventure",
                "Set " + target.getName() + " to adventure", GameMode.ADVENTURE, target);

        items.put(27, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to " + target.getName() + "'s menu"));
        actions.put(27, p -> PlayerActionsGui.open(gui, p, target));
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this menu"));
        actions.put(31, p -> open(gui, p, target));
        items.put(34, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(34, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 27, 31, 34);
        gui.open(viewer, "Gamemode: " + target.getName(), SIZE, items, actions);
    }

    private static void add(Map<Integer, ItemStack> items,
            Map<Integer, java.util.function.Consumer<Player>> actions, GuiEngine gui,
            int slot, Material material, String name, String lore, GameMode mode, Player target) {
        items.put(slot, gui.item(material, NamedTextColor.AQUA, name,
                lore, "Current: " + target.getGameMode().name()));
        actions.put(slot, p -> {
            target.setGameMode(mode);
            p.sendMessage(Component.text("Set " + target.getName() + " to " + mode.name() + ".",
                    NamedTextColor.GREEN));
            open(gui, p, target);
        });
    }
}
