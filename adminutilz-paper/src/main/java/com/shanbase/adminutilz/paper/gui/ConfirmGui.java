package com.shanbase.adminutilz.paper.gui;

import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ConfirmGui {
    private final GuiEngine gui;
    private final Player viewer;
    private final String title;
    private final String message;
    private final Runnable onConfirm;
    private final Runnable onCancel;

    public ConfirmGui(GuiEngine gui, Player viewer, String title, String message,
            Runnable onConfirm, Runnable onCancel) {
        this.gui = gui;
        this.viewer = viewer;
        this.title = title;
        this.message = message;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    public void open() {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        int size = GuiLayout.CONFIRM_SIZE;
        gui.border(items, GuiTheme.CONFIRM, size);

        items.put(GuiLayout.CONFIRM_MESSAGE, gui.item(GuiTheme.CONFIRM, Material.PAPER, NamedTextColor.YELLOW, title,
                message));

        items.put(GuiLayout.CONFIRM_YES, gui.successItem(GuiTheme.CONFIRM, Material.ENCHANTED_GOLDEN_APPLE, "Confirm",
                "Yes, proceed with this action."));
        actions.put(GuiLayout.CONFIRM_YES, p -> {
            p.closeInventory();
            gui.confirmationConsumed(viewer.getUniqueId());
            if (onConfirm != null) onConfirm.run();
        });

        items.put(GuiLayout.CONFIRM_NO, gui.dangerItem(GuiTheme.CONFIRM, Material.BARRIER, "Cancel",
                "Abort and return to the previous menu."));
        actions.put(GuiLayout.CONFIRM_NO, p -> {
            p.closeInventory();
            gui.confirmationConsumed(viewer.getUniqueId());
            if (onCancel != null) onCancel.run();
        });

        gui.fillEmpty(items, GuiTheme.CONFIRM, size, GuiLayout.CONFIRM_YES, GuiLayout.CONFIRM_MESSAGE, GuiLayout.CONFIRM_NO);
        gui.open(viewer, title, size, items, actions);
    }
}
