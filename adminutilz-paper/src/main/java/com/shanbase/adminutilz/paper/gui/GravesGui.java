package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.modules.graves.GraveManager;
import com.shanbase.adminutilz.modules.graves.GravesModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class GravesGui {
    private static final int SIZE = 54;
    private static final int PER_PAGE = 36;
    private static final int CONTENT_START = 9;

    private GravesGui() {
    }

    public static void open(GuiEngine gui, Player viewer, int page) {
        GravesModule module = gui.plugin().module("graves") instanceof GravesModule m ? m : null;
        if (module == null || module.manager() == null) {
            viewer.sendMessage(gui.core().i18n().msg("general.feature-disabled"));
            return;
        }
        GraveManager manager = module.manager();
        List<GraveManager.GraveSession> graves = new ArrayList<>(manager.sessions());
        graves.sort(Comparator.comparing((GraveManager.GraveSession s) -> s.record().createdAt()).reversed());
        int pages = Math.max(1, (graves.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        final int currentPage = page;

        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        long now = System.currentTimeMillis();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        int slot = CONTENT_START;
        for (int i = currentPage * PER_PAGE; i < Math.min(graves.size(), (currentPage + 1) * PER_PAGE); i++) {
            GraveManager.GraveSession session = graves.get(i);
            GraveRecord record = session.record();
            Player owner = Bukkit.getPlayer(record.ownerUuid());
            String ownerName = owner != null ? owner.getName() : record.ownerName();
            long remaining = Math.max(0, (record.createdAt() + manager.despawnSeconds() * 1000L - now) / 1000L);
            List<String> lore = new ArrayList<>();
            lore.add("Owner: " + ownerName);
            lore.add("World: " + record.world());
            lore.add("Items: " + record.items().size() + " | XP: " + record.experience());
            lore.add(record.claimed() ? "Status: claimed" : "Status: unclaimed");
            if (!record.claimed()) {
                lore.add(record.isProtected(now) ? "Protected (owner only)" : "Public");
            }
            lore.add("Despawn in ~" + remaining + "s");
            lore.add("");
            lore.add("Click for actions");
            Material mat = record.claimed() ? Material.BARRIER : Material.PLAYER_HEAD;
            ItemStack icon;
            if (owner != null && !record.claimed()) {
                icon = gui.head(owner, "Grave of " + ownerName, lore.toArray(new String[0]));
            } else {
                icon = gui.item(mat, NamedTextColor.YELLOW, "Grave of " + ownerName, lore.toArray(new String[0]));
            }
            if (!record.claimed()) {
                gui.glow(icon);
            }
            items.put(slot, icon);
            GraveManager.GraveSession s = session;
            actions.put(slot, p -> GraveActionsGui.open(gui, p, s));
            slot++;
        }

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to main menu"));
        actions.put(45, p -> MainMenuGui.open(gui, p));

        items.put(48, gui.item(Material.CHEST, NamedTextColor.YELLOW, "Graves",
                graves.size() + " total", "Page " + (currentPage + 1) + "/" + pages));

        items.put(49, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Previous Page",
                currentPage > 0 ? "Go to page " + currentPage : "No previous page"));
        if (currentPage > 0) {
            actions.put(49, p -> open(gui, p, currentPage - 1));
        }

        items.put(50, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Next Page",
                currentPage < pages - 1 ? "Go to page " + (currentPage + 2) : "No next page"));
        if (currentPage < pages - 1) {
            actions.put(50, p -> open(gui, p, currentPage + 1));
        }

        items.put(52, gui.item(Material.COMPASS, NamedTextColor.AQUA, "Player List",
                "Back to online players"));
        actions.put(52, p -> PlayersGui.open(gui, p, 0));

        items.put(53, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(53, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 45, 48, 49, 50, 52, 53);
        gui.open(viewer, "Graves (" + graves.size() + ") - Page " + (currentPage + 1) + "/" + pages,
                SIZE, items, actions);
    }

    public static GraveManager manager(GuiEngine gui) {
        GravesModule module = gui.plugin().module("graves") instanceof GravesModule m ? m : null;
        return module == null ? null : module.manager();
    }
}
