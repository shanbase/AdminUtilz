package com.shanbase.adminutilz.modules.utilities;

import com.shanbase.adminutilz.api.AdminContext;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;

public class RuleBook implements Listener {
    private final AdminContext ctx;
    private final NamespacedKey bookKey;
    private final Set<UUID> acknowledged = ConcurrentHashMap.newKeySet();
    private List<String> pages = List.of();
    private String title = "Server Rules";
    private String author = "AdminUtilz";

    public RuleBook(AdminContext ctx, YamlConfiguration cfg) {
        this.ctx = ctx;
        this.bookKey = new NamespacedKey(ctx.plugin(), "rulebook");
        title = cfg.getString("rule-book.title", "Server Rules");
        author = cfg.getString("rule-book.author", "AdminUtilz");
        pages = cfg.getStringList("rule-book.pages");
    }

    public void giveBook(Player player) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.setTitle(title);
        meta.setAuthor(author);
        List<Component> components = pages.stream()
                .<Component>map(p -> Component.text(p).color(NamedTextColor.BLACK))
                .toList();
        meta.pages(components.isEmpty() ? List.of(Component.text("No rules configured.")) : components);
        meta.getPersistentDataContainer().set(bookKey, PersistentDataType.BYTE, (byte) 1);
        book.setItemMeta(meta);
        player.getInventory().addItem(book);
        acknowledged.remove(player.getUniqueId());
    }

    public void resetProgress(Player player) {
        acknowledged.remove(player.getUniqueId());
        player.sendMessage(Component.text("Rule book progress reset for " + player.getName()));
    }

    public boolean hasAcknowledged(UUID uuid) {
        return acknowledged.contains(uuid);
    }

    public boolean isRuleBook(ItemStack item) {
        return item != null && item.getItemMeta() instanceof BookMeta meta
                && meta.getPersistentDataContainer().has(bookKey, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (isRuleBook(item) && event.getAction().name().contains("RIGHT_CLICK")) {
            acknowledged.add(event.getPlayer().getUniqueId());
        }
    }
}
