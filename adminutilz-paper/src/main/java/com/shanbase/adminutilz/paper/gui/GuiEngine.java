package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.core.AdminUtilzCore;
import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.paper.AdminUtilzPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public class GuiEngine implements Listener {
    private final AdminUtilzPlugin plugin;
    private final AdminUtilzCore core;
    private final Map<java.util.UUID, Consumer<String>> bookCallbacks = new java.util.concurrent.ConcurrentHashMap<>();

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
        MainMenuGui.open(this, player);
    }

    public void openPanel(Player player) {
        StaffPanelGui.open(this, player);
    }

    public void openInput(Player viewer, String title, String placeholder, Consumer<String> callback) {
        InputHolder holder = new InputHolder(title, callback);
        holder.inventory = Bukkit.createInventory(holder, org.bukkit.event.inventory.InventoryType.ANVIL,
                Component.text(title));
        viewer.openInventory(holder.inventory);
    }

    public void open(Player player, String title, int size, Map<Integer, ItemStack> items,
            Map<Integer, Consumer<Player>> actions) {
        open(player, title, size, items, actions, Map.of());
    }

    public void open(Player player, String title, int size, Map<Integer, ItemStack> items,
            Map<Integer, Consumer<Player>> actions, Map<Integer, Consumer<Player>> rightActions) {
        GuiHolder holder = new GuiHolder(size, title);
        holder.actions.putAll(actions);
        holder.rightActions.putAll(rightActions);
        for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
            int slot = entry.getKey();
            if (slot >= 0 && slot < size) {
                holder.inventory.setItem(slot, entry.getValue());
            }
        }
        player.openInventory(holder.inventory);
    }

    public static final class GuiHolder implements InventoryHolder {
        private final Inventory inventory;
        private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        private final Map<Integer, Consumer<Player>> rightActions = new HashMap<>();

        GuiHolder(int size, String title) {
            this.inventory = Bukkit.createInventory(this, size, Component.text(title));
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static final class InputHolder implements InventoryHolder {
        private Inventory inventory;
        private final Consumer<String> callback;

        InputHolder(String title, Consumer<String> callback) {
            this.callback = callback;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public ItemStack item(Material material, String name, String... lore) {
        return item(material, name, NamedTextColor.YELLOW, lore);
    }

    public ItemStack item(Material material, NamedTextColor nameColor, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name).color(nameColor));
            if (lore.length > 0) {
                meta.lore(loreLines(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack item(Material material, String name, NamedTextColor nameColor, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name).color(nameColor));
            if (lore.length > 0) {
                meta.lore(loreLines(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack glass() {
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            pane.setItemMeta(meta);
        }
        return pane;
    }

    public ItemStack accentGlass(Material material) {
        ItemStack pane = new ItemStack(material);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            pane.setItemMeta(meta);
        }
        return pane;
    }

    public void fillEmpty(Map<Integer, ItemStack> items, int size, int... reserved) {
        java.util.Set<Integer> skip = new java.util.HashSet<>();
        for (int slot : reserved) {
            skip.add(slot);
        }
        for (int i = 0; i < size; i++) {
            if (!items.containsKey(i) && !skip.contains(i)) {
                items.put(i, glass());
            }
        }
    }

    public void border(Map<Integer, ItemStack> items, int size, Material accent) {
        ItemStack pane = accentGlass(accent);
        for (int i = 0; i < 9; i++) {
            items.putIfAbsent(i, pane);
        }
        for (int i = size - 9; i < size; i++) {
            items.putIfAbsent(i, pane);
        }
    }

    public ItemStack header(String label) {
        return item(Material.GRAY_STAINED_GLASS_PANE, NamedTextColor.DARK_GRAY, "— " + label + " —");
    }

    public void putHeader(Map<Integer, ItemStack> items, int slot, String label) {
        items.put(slot, header(label));
    }

    public ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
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
            meta.lore(loreLines(lore));
        }
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> loreLines(String... lore) {
        List<Component> lines = new ArrayList<>(lore.length);
        for (String line : lore) {
            lines.add(Component.text(line).color(NamedTextColor.GRAY));
        }
        return lines;
    }

    public void openBookInput(Player viewer, String title, Consumer<String> callback) {
        bookCallbacks.put(viewer.getUniqueId(), callback);
        ItemStack book = new ItemStack(Material.WRITABLE_BOOK);
        org.bukkit.inventory.meta.WritableBookMeta meta = (org.bukkit.inventory.meta.WritableBookMeta) book.getItemMeta();
        if (meta != null) {
            meta.addPage("");
            book.setItemMeta(meta);
        }
        viewer.getInventory().setItemInMainHand(book);
        viewer.closeInventory();
        viewer.sendMessage(Component.text("Right-click the book in your hand to write, then save and close to submit.", NamedTextColor.YELLOW));
    }

    @EventHandler
    public void onEditBook(org.bukkit.event.player.PlayerEditBookEvent event) {
        Consumer<String> callback = bookCallbacks.remove(event.getPlayer().getUniqueId());
        if (callback == null) {
            return;
        }
        org.bukkit.inventory.meta.WritableBookMeta meta = event.getNewBookMeta();
        StringBuilder text = new StringBuilder();
        List<String> pages = meta.getPages();
        for (String page : pages) {
            if (page != null && !page.isBlank()) {
                if (text.length() > 0) {
                    text.append("\n");
                }
                text.append(page);
            }
        }
        String finalText = text.toString().trim();
        if (finalText.isBlank()) {
            event.getPlayer().sendMessage(Component.text("Book was empty - cancelled.", NamedTextColor.RED));
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> callback.accept(finalText));
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        bookCallbacks.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onInventoryClose(org.bukkit.event.inventory.InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof InputHolder input) {
            input.inventory = null;
        }
    }

    @SuppressWarnings("deprecation")
    @EventHandler
    public void onPrepareAnvil(org.bukkit.event.inventory.PrepareAnvilEvent event) {
        if (!(event.getInventory().getHolder() instanceof InputHolder)) {
            return;
        }
        ItemStack input = event.getInventory().getItem(0);
        if (input == null) {
            event.setResult(null);
            return;
        }
        ItemStack result = new ItemStack(Material.PAPER);
        ItemMeta meta = result.getItemMeta();
        if (meta != null) {
            String text = null;
            try {
                text = event.getInventory().getRenameText();
            } catch (Exception e) {
                text = null;
            }
            if (text == null || text.isBlank()) {
                text = inputText(input);
            }
            meta.displayName(Component.text(text.isEmpty() ? "Submit" : text)
                    .color(NamedTextColor.GREEN));
            meta.lore(List.of(Component.text("Click to submit").color(NamedTextColor.GRAY)));
            result.setItemMeta(meta);
        }
        event.setResult(result);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof InputHolder holder) {
            event.setCancelled(true);
            if (event.getRawSlot() != 2 || !(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            ItemStack input = event.getInventory().getItem(0);
            String renameText = null;
            Inventory top = event.getView().getTopInventory();
            if (top instanceof org.bukkit.inventory.AnvilInventory anvil) {
                try {
                    renameText = anvil.getRenameText();
                } catch (Exception e) {
                    renameText = null;
                }
            }
            String text;
            if (renameText != null && !renameText.isBlank()) {
                text = renameText;
            } else {
                text = input == null ? "" : inputText(input);
            }
            if (text.isBlank()) {
                return;
            }
            final String finalText = text.trim();
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.closeInventory();
                holder.callback.accept(finalText);
            });
            return;
        }
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Map<Integer, Consumer<Player>> map = event.isRightClick() ? holder.rightActions : holder.actions;
        Consumer<Player> found = map.get(event.getRawSlot());
        if (found == null && event.isRightClick()) {
            found = holder.actions.get(event.getRawSlot());
        }
        Consumer<Player> action = found;
        if (action != null) {
            Bukkit.getScheduler().runTask(plugin, () -> action.accept(player));
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof GuiHolder
                || event.getInventory().getHolder() instanceof InputHolder) {
            event.setCancelled(true);
        }
    }

    private static String inputText(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return "";
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(meta.displayName());
    }

    public void message(Player player, String key, String... pairs) {
        List<net.kyori.adventure.text.minimessage.tag.resolver.TagResolver> list = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            list.add(I18nImpl.placeholder(pairs[i], pairs[i + 1]));
        }
        player.sendMessage(core.i18n().msg(key, list.toArray(new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[0])));
    }
}
