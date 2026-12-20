package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.api.integration.StaffModeQuery;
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
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int pages = Math.max(1, (players.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        final int currentPage = page;

        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        StaffModeQuery staffQuery = gui.core().integration(StaffModeQuery.class);

        int slot = CONTENT_START;
        for (int i = page * PER_PAGE; i < Math.min(players.size(), (page + 1) * PER_PAGE); i++) {
            Player target = players.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("World: " + target.getWorld().getName());
            lore.add("Gamemode: " + target.getGameMode().name());
            lore.add("Health: " + (int) target.getHealth() + "/" + (int) target.getMaxHealth());
            lore.add("Ping: " + target.getPing() + "ms");
            if (staffQuery != null && staffQuery.isStaffMode(target.getUniqueId())) {
                lore.add("Status: staff mode");
            }
            lore.add("");
            lore.add("Click for actions");
            items.put(slot, gui.head(target, target.getName(), lore.toArray(new String[0])));
            Player t = target;
            actions.put(slot, p -> PlayerActionsGui.open(gui, p, t));
            slot++;
        }

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Previous Page",
                page > 0 ? "Go to page " + page : "No previous page"));
        if (currentPage > 0) {
            actions.put(45, p -> open(gui, p, currentPage - 1));
        }
        items.put(49, gui.item(Material.PLAYER_HEAD, NamedTextColor.YELLOW, "Players",
                players.size() + " online",
                "Page " + (page + 1) + "/" + pages));
        items.put(51, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Next Page",
                page < pages - 1 ? "Go to page " + (page + 2) : "No next page"));
        if (currentPage < pages - 1) {
            actions.put(51, p -> open(gui, p, currentPage + 1));
        }
        items.put(53, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(53, Player::closeInventory);
        items.put(47, gui.item(Material.NETHER_STAR, NamedTextColor.AQUA, "Staff Panel",
                "Open the staff control panel"));
        actions.put(47, p -> StaffPanelGui.open(gui, p));

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, SIZE, 45, 46, 47, 48, 49, 50, 51, 52, 53);
        gui.open(viewer, "Online Players (" + players.size() + ") - Page " + (page + 1) + "/" + pages,
                SIZE, items, actions);
    }
}
