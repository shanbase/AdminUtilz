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
    private GamemodeGui() {
    }

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        add(items, actions, gui, 11, Material.GRASS_BLOCK, "Survival",
                "Set " + target.getName() + " to survival", GameMode.SURVIVAL, target);
        add(items, actions, gui, 13, Material.DIAMOND_SWORD, "Creative",
                "Set " + target.getName() + " to creative", GameMode.CREATIVE, target);
        add(items, actions, gui, 15, Material.ENDER_EYE, "Spectator",
                "Set " + target.getName() + " to spectator", GameMode.SPECTATOR, target);
        add(items, actions, gui, 19, Material.MAP, "Adventure",
                "Set " + target.getName() + " to adventure", GameMode.ADVENTURE, target);

        items.put(22, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to " + target.getName() + "'s actions"));
        actions.put(22, p -> PlayerActionsGui.open(gui, p, target));

        gui.border(items, 27, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 27);
        gui.open(viewer, "Gamemode: " + target.getName(), 27, items, actions);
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
