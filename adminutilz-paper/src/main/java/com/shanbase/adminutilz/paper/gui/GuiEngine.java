package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.core.AdminUtilzCore;
import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.paper.AdminUtilzPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.meta.WritableBookMeta;

public class GuiEngine implements Listener {
    private final AdminUtilzPlugin plugin;
    private final AdminUtilzCore core;
    private final Map<UUID, Consumer<String>> bookCallbacks = new ConcurrentHashMap<>();
    private final Map<UUID, ConfirmGui> confirmations = new ConcurrentHashMap<>();
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public GuiEngine(AdminUtilzPlugin plugin, AdminUtilzCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    public AdminUtilzPlugin plugin() { return plugin; }
    public AdminUtilzCore core() { return core; }

    /* ---------------------------------------------------------------- item factory (legacy, no theme) */
    public ItemStack item(Material material, String name, String... lore) {
        return item(material, NamedTextColor.AQUA, name, lore);
    }

    public ItemStack item(Material material, NamedTextColor nameColor, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name).color(nameColor));
            if (lore.length > 0) {
                meta.lore(loreLines(NamedTextColor.GRAY, lore));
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
                meta.lore(loreLines(NamedTextColor.GRAY, lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    /* ---------------------------------------------------------------- item factory (theme-aware) */
    public ItemStack item(GuiTheme theme, Material material, String name, String... lore) {
        return item(theme, material, theme.primary, name, lore);
    }

    public ItemStack item(GuiTheme theme, Material material, NamedTextColor color, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name).color(color));
            if (lore.length > 0) {
                meta.lore(loreLines(theme.muted, lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Primary action - theme primary color. */
    public ItemStack primaryItem(GuiTheme theme, Material material, String name, String... lore) {
        return item(theme, material, theme.primary, name, lore);
    }

    /** Positive / safe action - green. */
    public ItemStack successItem(GuiTheme theme, Material material, String name, String... lore) {
        return item(theme, material, theme.success, name, lore);
    }

    /** Destructive / blocking action - red. */
    public ItemStack dangerItem(GuiTheme theme, Material material, String name, String... lore) {
        return item(theme, material, theme.danger, name, lore);
    }

    /** Caution / toggle - gold. */
    public ItemStack warningItem(GuiTheme theme, Material material, String name, String... lore) {
        return item(theme, material, theme.warning, name, lore);
    }

    /** Informational / read-only - muted gray. */
    public ItemStack infoItem(GuiTheme theme, Material material, String name, String... lore) {
        return item(theme, material, theme.muted, name, lore);
    }

    /** Navigation button - back / refresh / close. */
    public ItemStack navItem(GuiTheme theme, Material material, String name, NamedTextColor color, String... lore) {
        return item(theme, material, color, name, lore);
    }

    /** Legacy nav item without theme. */
    public ItemStack navItem(Material material, String name, NamedTextColor color, String... lore) {
        return item(material, color, name, lore);
    }

    public ItemStack glass(GuiTheme theme) {
        return pane(theme);
    }

    public ItemStack glass() {
        return glass(GuiTheme.MAIN);
    }

    public ItemStack pane(GuiTheme theme) {
        ItemStack pane = new ItemStack(theme.borderMaterial);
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

    /** Section header: "— Category —" in theme muted color on a border pane. */
    public ItemStack header(GuiTheme theme, String label) {
        return item(theme, theme.borderMaterial, theme.muted, "\u2500 " + label + " \u2500");
    }

    public void putHeader(Map<Integer, ItemStack> items, GuiTheme theme, int slot, String label) {
        items.put(slot, header(theme, label));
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
        if (meta != null) {
            meta.setOwningPlayer(target);
            meta.displayName(Component.text(name).color(NamedTextColor.AQUA));
            if (lore.length > 0) {
                meta.lore(loreLines(NamedTextColor.GRAY, lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Status dot: lime glass when active, gray glass when inactive. */
    public ItemStack statusDot(boolean active, String label) {
        ItemStack item = new ItemStack(
                active ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(label)
                    .color(active ? NamedTextColor.GREEN : NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Gradient title using MiniMessage. */
    public Component title(String gradient) {
        return MM.deserialize(gradient);
    }

    /** Plain title with theme color. */
    public Component title(GuiTheme theme, String text) {
        return Component.text(text).color(theme.title).decoration(TextDecoration.ITALIC, false);
    }

    private List<Component> loreLines(NamedTextColor color, String... lore) {
        List<Component> lines = new ArrayList<>(lore.length);
        for (String line : lore) {
            lines.add(Component.text(line).color(color));
        }
        return lines;
    }

    /* ---------------------------------------------------------------- layout helpers */
    public void fillEmpty(Map<Integer, ItemStack> items, int size, int... reserved) {
        Set<Integer> skip = new HashSet<>();
        for (int slot : reserved) skip.add(slot);
        for (int i = 0; i < size; i++) {
            if (!items.containsKey(i) && !skip.contains(i)) {
                items.put(i, glass());
            }
        }
    }

    public void border(Map<Integer, ItemStack> items, GuiTheme theme, int size) {
        ItemStack pane = pane(theme);
        for (int i = 0; i < 9; i++) items.putIfAbsent(i, pane);
        for (int i = size - 9; i < size; i++) items.putIfAbsent(i, pane);
        int rows = size / 9;
        for (int row = 1; row < rows - 1; row++) {
            items.putIfAbsent(row * 9, pane);
            items.putIfAbsent(row * 9 + 8, pane);
        }
    }

    /** Standard navigation bar: back | refresh | close. */
    public void navBar(Map<Integer, ItemStack> items,
            Map<Integer, Consumer<Player>> actions,
            int size,
            Consumer<Player> backAction, Consumer<Player> refreshAction) {
        int backSlot, refreshSlot, closeSlot;
        if (size == 36) {
            backSlot = GuiLayout.NAV_BACK_36;
            refreshSlot = GuiLayout.NAV_REFRESH_36;
            closeSlot = GuiLayout.NAV_CLOSE_36;
        } else {
            backSlot = GuiLayout.NAV_BACK_54;
            refreshSlot = GuiLayout.NAV_REFRESH_54;
            closeSlot = GuiLayout.NAV_CLOSE_54;
        }

        items.put(backSlot, navItem(GuiTheme.MAIN, Material.ARROW, "Back", GuiTheme.MAIN.warning,
                "Return to previous menu"));
        actions.put(backSlot, backAction);
        items.put(refreshSlot, navItem(GuiTheme.MAIN, Material.SUNFLOWER, "Refresh", GuiTheme.MAIN.primary,
                "Reload this menu"));
        actions.put(refreshSlot, refreshAction);
        items.put(closeSlot, navItem(GuiTheme.MAIN, Material.BARRIER, "Close", GuiTheme.MAIN.danger));
        actions.put(closeSlot, Player::closeInventory);
    }

    /* ---------------------------------------------------------------- confirmation */
    public void confirm(Player viewer, String title, String message,
            Runnable onConfirm, Runnable onCancel) {
        ConfirmGui gui = new ConfirmGui(this, viewer, title, message, onConfirm, onCancel);
        confirmations.put(viewer.getUniqueId(), gui);
        gui.open();
    }

    void confirmationConsumed(UUID uuid) {
        confirmations.remove(uuid);
    }

    /* ---------------------------------------------------------------- openers */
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
        playOpenSound(player);
    }

    /* ---------------------------------------------------------------- book input */
    public void openBookInput(Player viewer, String title, Consumer<String> callback) {
        bookCallbacks.put(viewer.getUniqueId(), callback);
        ItemStack book = new ItemStack(Material.WRITABLE_BOOK);
        WritableBookMeta meta = (WritableBookMeta) book.getItemMeta();
        if (meta != null) {
            meta.addPage("");
            book.setItemMeta(meta);
        }
        viewer.getInventory().setItemInMainHand(book);
        viewer.closeInventory();
        viewer.sendMessage(Component.text("Right-click the book in your hand to write, then save and close to submit.",
                NamedTextColor.AQUA));
    }

    @EventHandler
    public void onEditBook(PlayerEditBookEvent event) {
        Consumer<String> callback = bookCallbacks.remove(event.getPlayer().getUniqueId());
        if (callback == null) return;
        WritableBookMeta meta = event.getNewBookMeta();
        StringBuilder text = new StringBuilder();
        List<String> pages = meta.getPages();
        for (String page : pages) {
            if (page != null && !page.isBlank()) {
                if (text.length() > 0) text.append('\n');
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
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        bookCallbacks.remove(uuid);
        confirmations.remove(uuid);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof InputHolder input) {
            input.inventory = null;
        }
    }

    @SuppressWarnings("deprecation")
    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!(event.getInventory().getHolder() instanceof InputHolder)) return;
        ItemStack input = event.getInventory().getItem(0);
        if (input == null) {
            event.setResult(null);
            return;
        }
        ItemStack result = new ItemStack(Material.PAPER);
        ItemMeta meta = result.getItemMeta();
        if (meta != null) {
            String text = null;
            try { text = event.getInventory().getRenameText(); } catch (Exception ignored) { text = null; }
            if (text == null || text.isBlank()) text = inputText(input);
            meta.displayName(Component.text(text.isEmpty() ? "Submit" : text).color(NamedTextColor.GREEN));
            meta.lore(List.of(Component.text("Click to submit").color(NamedTextColor.GRAY)));
            result.setItemMeta(meta);
        }
        event.setResult(result);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof InputHolder holder) {
            event.setCancelled(true);
            if (event.getRawSlot() != 2 || !(event.getWhoClicked() instanceof Player player)) return;
            ItemStack input = event.getInventory().getItem(0);
            String renameText = null;
            Inventory top = event.getView().getTopInventory();
            if (top instanceof org.bukkit.inventory.AnvilInventory anvil) {
                try { renameText = anvil.getRenameText(); } catch (Exception ignored) { renameText = null; }
            }
            String text;
            if (renameText != null && !renameText.isBlank()) {
                text = renameText;
            } else {
                text = input == null ? "" : inputText(input);
            }
            if (text.isBlank()) return;
            final String finalText = text.trim();
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.closeInventory();
                holder.callback.accept(finalText);
            });
            return;
        }
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        playClickSound(player);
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
        if (meta == null || !meta.hasDisplayName()) return "";
        return PlainTextComponentSerializer.plainText().serialize(meta.displayName());
    }

    public void message(Player player, String key, String... pairs) {
        List<net.kyori.adventure.text.minimessage.tag.resolver.TagResolver> list = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            list.add(I18nImpl.placeholder(pairs[i], pairs[i + 1]));
        }
        player.sendMessage(core.i18n().msg(key, list.toArray(new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[0])));
    }

    private void playClickSound(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
    }

    private void playOpenSound(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
    }

    /* ---------------------------------------------------------------- holders */
    public static final class GuiHolder implements InventoryHolder {
        private final Inventory inventory;
        private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        private final Map<Integer, Consumer<Player>> rightActions = new HashMap<>();

        GuiHolder(int size, String title) {
            this.inventory = Bukkit.createInventory(this, size, Component.text(title));
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    public static final class InputHolder implements InventoryHolder {
        private Inventory inventory;
        private final Consumer<String> callback;

        InputHolder(String title, Consumer<String> callback) {
            this.callback = callback;
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }
}
