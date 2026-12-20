package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.core.AdminUtilzCore;
import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.paper.AdminUtilzPlugin;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public class GuiEngine implements Listener, InventoryHolder {
    private final AdminUtilzPlugin plugin;
    private final AdminUtilzCore core;
    private Inventory inventory;
    private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
    private String title = "AdminUtilz";

    public GuiEngine(AdminUtilzPlugin plugin, AdminUtilzCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    public AdminUtilzPlugin plugin() {
        return plugin;
    }

    public AdminUtilzCore core() {
        return core;
    }

    public void openPlayers(Player player) {
        PlayersGui.open(this, player);
    }

    public void openPanel(Player player) {
        StaffPanelGui.open(this, player);
    }

    public void open(Player player, String title, int size, Map<Integer, ItemStack> items,
            Map<Integer, Consumer<Player>> actions) {
        this.title = title;
        this.actions.clear();
        this.actions.putAll(actions);
        this.inventory = Bukkit.createInventory(this, size, Component.text(title));
        items.forEach((slot, item) -> {
            if (slot >= 0 && slot < size) {
                inventory.setItem(slot, item);
            }
        });
        player.openInventory(inventory);
    }

    public ItemStack item(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name).color(NamedTextColor.YELLOW));
            if (lore.length > 0) {
                java.util.List<Component> lines = new java.util.ArrayList<>();
                for (String line : lore) {
                    lines.add(Component.text(line).color(NamedTextColor.GRAY));
                }
                meta.lore(lines);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack head(Player target, String name, String... lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        meta.setOwningPlayer(target);
        meta.displayName(Component.text(name).color(NamedTextColor.YELLOW));
        if (lore.length > 0) {
            java.util.List<Component> lines = new java.util.ArrayList<>();
            for (String line : lore) {
                lines.add(Component.text(line).color(NamedTextColor.GRAY));
            }
            meta.lore(lines);
        }
        item.setItemMeta(meta);
        return item;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuiEngine)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Consumer<Player> action = actions.get(event.getRawSlot());
        if (action != null) {
            Bukkit.getScheduler().runTask(plugin, () -> action.accept(player));
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof GuiEngine) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        actions.clear();
    }

    public void message(Player player, String key, String... pairs) {
        var resolvers = new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[0];
        java.util.List<net.kyori.adventure.text.minimessage.tag.resolver.TagResolver> list =
                new java.util.ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            list.add(I18nImpl.placeholder(pairs[i], pairs[i + 1]));
        }
        player.sendMessage(core.i18n().msg(key, list.toArray(resolvers)));
    }
}
