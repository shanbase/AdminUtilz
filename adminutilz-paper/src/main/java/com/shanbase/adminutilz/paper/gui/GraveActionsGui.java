package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.modules.graves.GraveManager;
import com.shanbase.adminutilz.modules.graves.GravesModule;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class GraveActionsGui {
    private GraveActionsGui() {
    }

    public static void open(GuiEngine gui, Player viewer, GraveManager.GraveSession session) {
        GraveRecord record = session.record();
        GraveManager manager = GravesGui.manager(gui);
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        boolean canAct = viewer.getUniqueId().equals(record.ownerUuid())
                || viewer.hasPermission("adminutilz.admin");

        items.put(11, gui.item(Material.OAK_SIGN, NamedTextColor.YELLOW, "Grave Info",
                "Owner: " + record.ownerName(),
                "World: " + record.world(),
                "Items: " + record.items().size() + " | XP: " + record.experience(),
                "Claimed: " + record.claimed()));

        if (canAct && !record.claimed()) {
            items.put(13, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Teleport",
                "Teleport to this grave"));
            actions.put(13, p -> {
                var world = Bukkit.getWorld(record.world());
                if (world != null) {
                    p.teleport(new org.bukkit.Location(world, record.x(), record.y() + 1, record.z(),
                            record.yaw(), record.pitch()));
                    p.closeInventory();
                }
            });
            items.put(15, gui.item(Material.CHEST, NamedTextColor.GREEN, "Claim Items",
                "Take the grave contents"));
            actions.put(15, p -> {
                p.closeInventory();
                if (manager != null) {
                    manager.claim(p, session);
                }
            });
        }

        if (canAct && record.claimed() && manager != null
                && gui.core().moduleConfig("graves").getBoolean("restore.enabled", true)) {
            items.put(22, gui.item(Material.WRITABLE_BOOK, NamedTextColor.YELLOW, "Restore",
                "Re-create grave contents remotely"));
            actions.put(22, p -> {
                p.closeInventory();
                manager.restore(p, record);
            });
        }

        items.put(26, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to grave list"));
        actions.put(26, p -> GravesGui.open(gui, p, 0));

        gui.border(items, 27, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 27);
        String titleOwner = Bukkit.getPlayer(record.ownerUuid()) != null
                ? Bukkit.getPlayer(record.ownerUuid()).getName() : record.ownerName();
        gui.open(viewer, "Grave: " + titleOwner, 27, items, actions);
    }
}
