package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.CombatTagQuery;
import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.modules.staffsuite.FreezeManager;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.staffsuite.VanishManager;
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
    private static final int SIZE = 54;
    private static final int PER_PAGE = 36;
    private static final int CONTENT_START = 9;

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

        items.put(45, gui.item(Material.NAME_TAG, NamedTextColor.AQUA, "Search",
                filter.isEmpty() ? "Filter players by name" : "Current filter: " + filter,
                "Click to type a new search"));
        actions.put(45, p -> gui.openInput(p, "Search Players", "player name",
                q -> PlayersGui.open(gui, p, 0, q)));

        items.put(46, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Previous Page",
                currentPage > 0 ? "Go to page " + currentPage : "No previous page"));
        if (currentPage > 0) {
            actions.put(46, p -> open(gui, p, currentPage - 1, currentQuery));
        }

        items.put(48, gui.item(Material.PLAYER_HEAD, NamedTextColor.YELLOW, "Players",
                players.size() + " online",
                "Page " + (currentPage + 1) + "/" + pages,
                filter.isEmpty() ? "No filter" : "Filter: " + filter));

        items.put(50, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Next Page",
                currentPage < pages - 1 ? "Go to page " + (currentPage + 2) : "No next page"));
        if (currentPage < pages - 1) {
            actions.put(50, p -> open(gui, p, currentPage + 1, currentQuery));
        }

        if (!filter.isEmpty()) {
            items.put(47, gui.item(Material.BARRIER, NamedTextColor.RED, "Clear Filter",
                    "Show all players again"));
            actions.put(47, p -> open(gui, p, 0, ""));
        }

        items.put(51, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Main Menu",
                "Return to the AdminUtilz menu"));
        actions.put(51, p -> MainMenuGui.open(gui, p));
        items.put(52, gui.item(Material.NETHER_STAR, NamedTextColor.AQUA, "Staff Panel",
                "Open the staff control panel"));
        actions.put(52, p -> StaffPanelGui.open(gui, p));

        items.put(53, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(53, Player::closeInventory);

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, SIZE, 45, 46, 47, 48, 49, 50, 51, 52, 53);
        String title = "Players (" + players.size() + ") - Page " + (currentPage + 1) + "/" + pages;
        if (!filter.isEmpty()) {
            title += " | " + filter;
        }
        gui.open(viewer, title, SIZE, items, actions, rightActions);
    }
}
