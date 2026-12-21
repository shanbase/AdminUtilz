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
    private static final int SIZE = 54;

    private GraveActionsGui() {
    }

    public static void open(GuiEngine gui, Player viewer, GraveManager.GraveSession session) {
        GraveRecord record = session.record();
        GraveManager manager = GravesGui.manager(gui);
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        boolean canAct = viewer.getUniqueId().equals(record.ownerUuid())
                || viewer.hasPermission("adminutilz.admin");

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        Player owner = Bukkit.getPlayer(record.ownerUuid());
        String ownerName = owner != null ? owner.getName() : record.ownerName();
        String[] infoLore = {
                "Owner: " + record.ownerName(),
                "World: " + record.world(),
                "Items: " + record.items().size() + " | XP: " + record.experience(),
                "Claimed: " + record.claimed()};
        items.put(4, owner != null
                ? gui.head(owner, "Grave of " + ownerName, infoLore)
                : gui.item(Material.PLAYER_HEAD, NamedTextColor.YELLOW, "Grave of " + ownerName, infoLore));

        int actionSlot = 19;
        if (canAct && !record.claimed()) {
            items.put(actionSlot, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Teleport",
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
            items.put(actionSlot, gui.item(Material.CHEST, NamedTextColor.GREEN, "Claim Items",
                "Take the grave contents"));
            actions.put(actionSlot, p -> {
                p.closeInventory();
                if (manager != null) {
                    manager.claim(p, session);
                }
            });
            actionSlot += 2;
        }

        if (canAct && record.claimed() && manager != null
                && gui.core().moduleConfig("graves").getBoolean("restore.enabled", true)) {
            items.put(actionSlot, gui.item(Material.WRITABLE_BOOK, NamedTextColor.YELLOW, "Restore",
                "Re-create grave contents remotely"));
            actions.put(actionSlot, p -> {
                p.closeInventory();
                manager.restore(p, record);
            });
        }

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to grave list"));
        actions.put(45, p -> GravesGui.open(gui, p, 0));

        items.put(48, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this menu"));
        actions.put(48, p -> open(gui, p, session));

        items.put(50, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(50, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 45, 48, 50);
        gui.open(viewer, "Grave: " + ownerName, SIZE, items, actions);
    }
}
