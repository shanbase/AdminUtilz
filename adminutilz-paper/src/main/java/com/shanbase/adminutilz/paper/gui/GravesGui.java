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
    private static final GuiTheme THEME = GuiTheme.GRAVES;
    private static final int SIZE = GuiLayout.LIST_SIZE;
    private static final int PER_PAGE = GuiLayout.LIST_PER_PAGE;
    private static final int CONTENT_START = GuiLayout.LIST_CONTENT_START;

    private GravesGui() {
    }

    public static void open(GuiEngine gui, Player viewer, int page) {
        open(gui, viewer, page, "");
    }

    public static void open(GuiEngine gui, Player viewer, int page, String query) {
        GravesModule module = gui.plugin().module("graves") instanceof GravesModule m ? m : null;
        if (module == null || module.manager() == null) {
            viewer.sendMessage(gui.core().i18n().msg("general.feature-disabled"));
            return;
        }
        GraveManager manager = module.manager();
        String filter = query == null ? "" : query.trim();
        List<GraveManager.GraveSession> graves = new ArrayList<>(manager.sessions());
        if (!filter.isEmpty()) {
            graves.removeIf(s -> {
                String owner = s.record().ownerName();
                return owner == null || !owner.toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT));
            });
        }
        graves.sort(Comparator.comparing((GraveManager.GraveSession s) -> s.record().createdAt()).reversed());
        int pages = Math.max(1, (graves.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        final int currentPage = page;
        final String currentQuery = filter;

        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        long now = System.currentTimeMillis();

        gui.border(items, THEME, SIZE);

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
                icon = gui.item(THEME, mat, NamedTextColor.YELLOW, "Grave of " + ownerName, lore.toArray(new String[0]));
            }
            if (!record.claimed()) {
                gui.glow(icon);
            }
            items.put(slot, icon);
            GraveManager.GraveSession s = session;
            actions.put(slot, p -> GraveActionsGui.open(gui, p, s));
            slot++;
        }

        // Empty state
        if (graves.isEmpty()) {
            items.put(22, gui.infoItem(THEME, Material.BARRIER, "No graves found",
                    "No graves match your filter" + (filter.isEmpty() ? "" : ": " + filter)));
        }

        items.put(GuiLayout.LIST_BACK, gui.navItem(THEME, Material.ARROW, "Back", THEME.warning,
                "Return to main menu"));
        actions.put(GuiLayout.LIST_BACK, p -> MainMenuGui.open(gui, p));

        items.put(GuiLayout.LIST_SEARCH, gui.primaryItem(THEME, Material.NAME_TAG, "Search",
                filter.isEmpty() ? "Filter graves by owner" : "Filter: " + filter,
                "Click to type a new search"));
        actions.put(GuiLayout.LIST_SEARCH, p -> gui.openInput(p, "Search Graves", "owner name",
                q -> GravesGui.open(gui, p, 0, q)));

        if (!filter.isEmpty()) {
            items.put(GuiLayout.LIST_CLEAR, gui.dangerItem(THEME, Material.BARRIER, "Clear Filter",
                    "Show all graves again"));
            actions.put(GuiLayout.LIST_CLEAR, p -> open(gui, p, 0, ""));
        }

        items.put(GuiLayout.LIST_PAGE_LABEL, gui.item(THEME, Material.CHEST, NamedTextColor.YELLOW, "Graves",
                graves.size() + " total", "Page " + (currentPage + 1) + "/" + pages));

        items.put(GuiLayout.LIST_PREV, gui.navItem(THEME, Material.ARROW, "Previous Page", THEME.primary,
                currentPage > 0 ? "Go to page " + currentPage : "No previous page"));
        if (currentPage > 0) {
            actions.put(GuiLayout.LIST_PREV, p -> open(gui, p, currentPage - 1, currentQuery));
        }

        items.put(GuiLayout.LIST_NEXT, gui.navItem(THEME, Material.ARROW, "Next Page", THEME.primary,
                currentPage < pages - 1 ? "Go to page " + (currentPage + 2) : "No next page"));
        if (currentPage < pages - 1) {
            actions.put(GuiLayout.LIST_NEXT, p -> open(gui, p, currentPage + 1, currentQuery));
        }

        items.put(GuiLayout.LIST_PLAYERS, gui.primaryItem(THEME, Material.COMPASS, "Player List",
                "Back to online players"));
        actions.put(GuiLayout.LIST_PLAYERS, p -> PlayersGui.open(gui, p, 0));

        items.put(GuiLayout.LIST_CLOSE, gui.navItem(THEME, Material.BARRIER, "Close", THEME.danger));
        actions.put(GuiLayout.LIST_CLOSE, Player::closeInventory);

        gui.fillEmpty(items, THEME, SIZE,
                GuiLayout.LIST_BACK, GuiLayout.LIST_SEARCH, GuiLayout.LIST_CLEAR,
                GuiLayout.LIST_PAGE_LABEL, GuiLayout.LIST_PREV, GuiLayout.LIST_NEXT,
                GuiLayout.LIST_PLAYERS, GuiLayout.LIST_CLOSE);
        gui.open(viewer, "Graves (" + graves.size() + ") - Page " + (currentPage + 1) + "/" + pages,
                SIZE, items, actions);
    }

    public static GraveManager manager(GuiEngine gui) {
        GravesModule module = gui.plugin().module("graves") instanceof GravesModule m ? m : null;
        return module == null ? null : module.manager();
    }
}
