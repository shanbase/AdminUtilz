package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.CombatTagQuery;
import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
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

public final class PlayersGui {
    private static final GuiTheme THEME = GuiTheme.PLAYERS;
    private static final int SIZE = GuiLayout.LIST_SIZE;
    private static final int PER_PAGE = GuiLayout.LIST_PER_PAGE;
    private static final int CONTENT_START = GuiLayout.LIST_CONTENT_START;

    private PlayersGui() {
    }

    public static void open(GuiEngine gui, Player viewer, int page) {
        open(gui, viewer, page, "");
    }

    public static void open(GuiEngine gui, Player viewer, int page, String query) {
        String filter = query == null ? "" : query.trim();
        List<Player> players = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (filter.isEmpty()
                    || p.getName().toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT))) {
                players.add(p);
            }
        }
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int pages = Math.max(1, (players.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        final int currentPage = page;
        final String currentQuery = filter;

        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> rightActions = new HashMap<>();
        StaffModeQuery staffQuery = gui.core().integration(StaffModeQuery.class);
        CombatTagQuery combatQuery = gui.core().integration(CombatTagQuery.class);
        StaffSuiteModule suite = gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
        boolean suiteEnabled = suite != null && gui.core().moduleEnabled("staff-suite");

        gui.border(items, THEME, SIZE);

        int slot = CONTENT_START;
        for (int i = currentPage * PER_PAGE; i < Math.min(players.size(), (currentPage + 1) * PER_PAGE); i++) {
            Player target = players.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("World: " + target.getWorld().getName());
            lore.add("Gamemode: " + target.getGameMode().name());
            lore.add("Health: " + (int) target.getHealth() + "/" + (int) target.getMaxHealth()
                    + " | Ping: " + target.getPing() + "ms");
            boolean flagged = false;
            if (staffQuery != null && staffQuery.isStaffMode(target.getUniqueId())) {
                lore.add("Status: staff mode");
                flagged = true;
            }
            if (combatQuery != null && combatQuery.isTagged(target.getUniqueId())) {
                lore.add("Status: in combat");
                flagged = true;
            }
            if (suiteEnabled) {
                if (suite.freeze() != null && suite.freeze().isFrozen(target.getUniqueId())) {
                    lore.add("Status: frozen");
                    flagged = true;
                }
                if (suite.vanish() != null && suite.vanish().isVanished(target.getUniqueId())) {
                    lore.add("Status: vanished");
                    flagged = true;
                }
            }
            if (!flagged) {
                lore.add("Status: normal");
            }
            lore.add("");
            lore.add("Left-click: actions");
            lore.add("Right-click: teleport to them");
            ItemStack head = gui.head(target, target.getName(), lore.toArray(new String[0]));
            if (flagged) {
                gui.glow(head);
            }
            items.put(slot, head);
            Player t = target;
            actions.put(slot, p -> PlayerActionsGui.open(gui, p, t));
            rightActions.put(slot, p -> p.teleport(t.getLocation()));
            slot++;
        }

        // Empty state
        if (players.isEmpty()) {
            items.put(22, gui.infoItem(THEME, Material.BARRIER, "No players online",
                    "No players match your filter" + (filter.isEmpty() ? "" : ": " + filter)));
        }

        // Navigation bar - list style (theme-aware)
        items.put(GuiLayout.LIST_BACK, gui.navItem(THEME, Material.ARROW, "Back", THEME.warning,
                "Return to main menu"));
        actions.put(GuiLayout.LIST_BACK, p -> MainMenuGui.open(gui, p));

        items.put(GuiLayout.LIST_SEARCH, gui.primaryItem(THEME, Material.NAME_TAG, "Search",
                filter.isEmpty() ? "Filter players by name" : "Filter: " + filter,
                "Click to type a new search"));
        actions.put(GuiLayout.LIST_SEARCH, p -> gui.openInput(p, "Search Players", "player name",
                q -> PlayersGui.open(gui, p, 0, q)));

        if (!filter.isEmpty()) {
            items.put(GuiLayout.LIST_CLEAR, gui.dangerItem(THEME, Material.BARRIER, "Clear Filter",
                    "Show all players again"));
            actions.put(GuiLayout.LIST_CLEAR, p -> open(gui, p, 0, ""));
        }

        items.put(GuiLayout.LIST_PAGE_LABEL, gui.item(THEME, Material.PLAYER_HEAD, NamedTextColor.YELLOW, "Players",
                players.size() + " online",
                "Page " + (currentPage + 1) + "/" + pages));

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

        items.put(GuiLayout.LIST_PLAYERS, gui.primaryItem(THEME, Material.NETHER_STAR, "Staff Panel",
                "Open the staff control panel"));
        actions.put(GuiLayout.LIST_PLAYERS, p -> StaffPanelGui.open(gui, p));

        items.put(GuiLayout.LIST_CLOSE, gui.navItem(THEME, Material.BARRIER, "Close", THEME.danger));
        actions.put(GuiLayout.LIST_CLOSE, Player::closeInventory);

        gui.fillEmpty(items, THEME, SIZE,
                GuiLayout.LIST_BACK, GuiLayout.LIST_SEARCH, GuiLayout.LIST_CLEAR,
                GuiLayout.LIST_PAGE_LABEL, GuiLayout.LIST_PREV, GuiLayout.LIST_NEXT,
                GuiLayout.LIST_PLAYERS, GuiLayout.LIST_CLOSE);
        String title = "Players (" + players.size() + ") - Page " + (currentPage + 1) + "/" + pages;
        if (!filter.isEmpty()) {
            title += " | " + filter;
        }
        gui.open(viewer, title, SIZE, items, actions, rightActions);
    }
}
