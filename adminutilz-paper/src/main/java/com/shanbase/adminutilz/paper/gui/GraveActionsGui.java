package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.modules.graves.GraveManager;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class GraveActionsGui {
    private static final GuiTheme THEME = GuiTheme.GRAVES;
    private static final int SIZE = GuiLayout.HUB_SIZE;

    private GraveActionsGui() {
    }

    public static void open(GuiEngine gui, Player viewer, GraveManager.GraveSession session) {
        GraveRecord record = session.record();
        GraveManager manager = GravesGui.manager(gui);
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        boolean canAct = viewer.getUniqueId().equals(record.ownerUuid())
                || viewer.hasPermission("adminutilz.admin");

        gui.border(items, THEME, SIZE);

        Player owner = Bukkit.getPlayer(record.ownerUuid());
        String ownerName = owner != null ? owner.getName() : record.ownerName();
        String[] infoLore = {
                "Owner: " + record.ownerName(),
                "World: " + record.world(),
                "Items: " + record.items().size() + " | XP: " + record.experience(),
                "Claimed: " + record.claimed()};
        items.put(GuiLayout.HUB_HEADER_SLOT, owner != null
                ? gui.head(owner, "Grave of " + ownerName, infoLore)
                : gui.item(THEME, Material.PLAYER_HEAD, NamedTextColor.YELLOW, "Grave of " + ownerName, infoLore));

        int actionSlot = 19;
        if (canAct && !record.claimed()) {
            items.put(actionSlot, gui.primaryItem(THEME, Material.ENDER_PEARL, "Teleport",
                "Teleport to this grave"));
            actions.put(actionSlot, p -> {
                var world = Bukkit.getWorld(record.world());
                if (world != null) {
                    p.teleport(new org.bukkit.Location(world, record.x(), record.y() + 1, record.z(),
                            record.yaw(), record.pitch()));
                    p.closeInventory();
                }
            });
            actionSlot += 2;
            items.put(actionSlot, gui.successItem(THEME, Material.CHEST, "Claim Items",
                "Take the grave contents"));
            actions.put(actionSlot, p -> gui.confirm(p, "Claim Grave Items?",
                "Take the contents of " + ownerName + "'s grave?",
                () -> {
                    p.closeInventory();
                    if (manager != null) {
                        manager.claim(p, session);
                    }
                },
                () -> open(gui, p, session)));
            actionSlot += 2;
        }

        if (canAct && record.claimed() && manager != null
                && gui.core().moduleConfig("graves").getBoolean("restore.enabled", true)) {
            items.put(actionSlot, gui.primaryItem(THEME, Material.WRITABLE_BOOK, "Restore",
                "Re-create grave contents remotely"));
            actions.put(actionSlot, p -> gui.confirm(p, "Restore Grave?",
                "Re-create " + ownerName + "'s grave contents remotely?",
                () -> {
                    p.closeInventory();
                    manager.restore(p, record);
                },
                () -> open(gui, p, session)));
        }

        // Navigation bar (theme-aware)
        gui.navBar(items, actions, THEME, SIZE,
                p -> GravesGui.open(gui, p, 0),
                p -> open(gui, p, session));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_54, GuiLayout.NAV_REFRESH_54, GuiLayout.NAV_CLOSE_54);
        gui.open(viewer, "Grave: " + ownerName, SIZE, items, actions);
    }
}
