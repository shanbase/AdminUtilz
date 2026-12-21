package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class AnnounceWizardGui {
    private static final int SIZE = 54;

    private AnnounceWizardGui() {
    }

    private static UtilitiesModule utilities(GuiEngine gui) {
        return gui.plugin().module("utilities") instanceof UtilitiesModule m ? m : null;
    }

    public static void open(GuiEngine gui, Player viewer) {
        open(gui, viewer, p -> ServerMenuGui.open(gui, p));
    }

    public static void open(GuiEngine gui, Player viewer, Consumer<Player> back) {
        UtilitiesModule util = utilities(gui);
        if (util == null) {
            viewer.sendMessage(Component.text("Utilities module is disabled.", NamedTextColor.RED));
            return;
        }
        typePage(gui, viewer, util, back);
    }

    private static void typePage(GuiEngine gui, Player viewer, UtilitiesModule util, Consumer<Player> back) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(4, gui.item(Material.PAPER, NamedTextColor.YELLOW, "New Announcement - Step 1 of 3",
                "Choose how it is delivered",
                "Chat, title, action bar, or boss bar"));

        items.put(20, gui.item(Material.PAPER, NamedTextColor.AQUA, "Chat",
                "Send as a normal chat message",
                "Supports MiniMessage & repeat timer"));
        actions.put(20, p -> durationPage(gui, p, util, back, "chat"));

        items.put(22, gui.item(Material.NAME_TAG, NamedTextColor.AQUA, "Title",
                "Big title across the screen",
                "Fades in, holds, fades out"));
        actions.put(22, p -> durationPage(gui, p, util, back, "title"));

        items.put(24, gui.item(Material.FEATHER, NamedTextColor.AQUA, "Action Bar",
                "Text above the hotbar",
                "Brief, non-intrusive display"));
        actions.put(24, p -> durationPage(gui, p, util, back, "actionbar"));

        items.put(26, gui.item(Material.BLAZE_POWDER, NamedTextColor.AQUA, "Boss Bar",
                "Progress bar at the top of the screen",
                "Stays for the chosen duration"));
        actions.put(26, p -> durationPage(gui, p, util, back, "bossbar"));

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to previous menu"));
        actions.put(45, back);
        items.put(48, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this page"));
        actions.put(48, p -> typePage(gui, p, util, back));
        items.put(50, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(50, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 45, 48, 50);
        gui.open(viewer, "Announcement - Choose Type", SIZE, items, actions);
    }

    private static void durationPage(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        String modeLabel = switch (mode) {
            case "title" -> "Title";
            case "actionbar" -> "Action Bar";
            case "bossbar" -> "Boss Bar";
            default -> "Chat";
        };
        items.put(4, gui.item(Material.CLOCK, NamedTextColor.YELLOW,
                "Announcement - " + modeLabel + " - Step 2 of 3",
                "Choose duration",
                mode.equals("chat") ? "Chat repeats for the chosen time"
                        : mode.equals("bossbar") ? "Boss bar stays for the chosen time"
                        : "Shown once (titles/action bars are momentary)"));

        items.put(20, gui.item(Material.BARRIER, NamedTextColor.AQUA, "Once",
                "Send a single time, no repeat"));
        actions.put(20, p -> {
            int ticks = mode.equals("bossbar") ? 100 : -1;
            textMethodPage(gui, p, util, back, mode, ticks);
        });

        items.put(21, gui.item(Material.CLOCK, NamedTextColor.AQUA, "5 Seconds",
                "Short repeat / display"));
        actions.put(21, p -> textMethodPage(gui, p, util, back, mode, 100));

        items.put(22, gui.item(Material.CLOCK, NamedTextColor.AQUA, "10 Seconds",
                "Medium repeat / display"));
        actions.put(22, p -> textMethodPage(gui, p, util, back, mode, 200));

        items.put(23, gui.item(Material.CLOCK, NamedTextColor.AQUA, "15 Seconds",
                "Longer repeat / display"));
        actions.put(23, p -> textMethodPage(gui, p, util, back, mode, 300));

        items.put(24, gui.item(Material.CLOCK, NamedTextColor.AQUA, "30 Seconds",
                "Maximum repeat / display"));
        actions.put(24, p -> textMethodPage(gui, p, util, back, mode, 600));

        items.put(29, gui.item(Material.ANVIL, NamedTextColor.GOLD, "Custom Duration",
                "Type a custom duration in seconds",
                "Opens a text prompt"));
        actions.put(29, p -> gui.openInput(p, "Custom Duration (seconds)", "e.g. 20",
                text -> {
                    try {
                        int seconds = Integer.parseInt(text.trim());
                        if (seconds <= 0 || seconds > 3600) {
                            throw new NumberFormatException();
                        }
                        textMethodPage(gui, p, util, back, mode, seconds * 20);
                    } catch (NumberFormatException e) {
                        p.sendMessage(Component.text("Invalid duration. Enter a number of seconds (1-3600).",
                                NamedTextColor.RED));
                        durationPage(gui, p, util, back, mode);
                    }
                }));

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Choose a different type"));
        actions.put(45, p -> typePage(gui, p, util, back));
        items.put(48, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this page"));
        actions.put(48, p -> durationPage(gui, p, util, back, mode));
        items.put(50, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(50, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 45, 48, 50);
        gui.open(viewer, "Announcement - Duration (" + modeLabel + ")", SIZE, items, actions);
    }

    private static void textMethodPage(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode, int ticks) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, Consumer<Player>> actions = new HashMap<>();
        String modeLabel = switch (mode) {
            case "title" -> "Title";
            case "actionbar" -> "Action Bar";
            case "bossbar" -> "Boss Bar";
            default -> "Chat";
        };
        String durationLabel = ticks < 0 ? "once" : (ticks / 20) + "s";

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(4, gui.item(Material.PAPER, NamedTextColor.YELLOW,
                "Announcement - " + modeLabel + " (" + durationLabel + ") - Step 3 of 3",
                "Choose how to write the text"));

        items.put(20, gui.item(Material.ANVIL, NamedTextColor.AQUA, "Anvil Input",
                "Type the text in an anvil prompt",
                "Supports \\n for line breaks",
                "After typing you can add more lines"));
        actions.put(20, p -> textPage(gui, p, util, back, mode, ticks));

        items.put(24, gui.item(Material.WRITABLE_BOOK, NamedTextColor.GREEN, "Book & Quill",
                "Write the announcement in a book",
                "Full multi-line pages, up to ~1000 chars per page",
                "Best for longer announcements"));
        actions.put(24, p -> openBook(gui, p, util, back, mode, ticks));

        items.put(45, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Choose a different duration"));
        actions.put(45, p -> durationPage(gui, p, util, back, mode));
        items.put(48, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this page"));
        actions.put(48, p -> textMethodPage(gui, p, util, back, mode, ticks));
        items.put(50, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(50, Player::closeInventory);

        gui.fillEmpty(items, SIZE, 45, 48, 50);
        gui.open(viewer, "Announcement - Write Text (" + modeLabel + ")", SIZE, items, actions);
    }

    private static void openBook(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode, int ticks) {
        gui.openBookInput(viewer, "Announcement", text -> sendPreview(gui, viewer, util, back, mode, ticks, text,
                p -> openBook(gui, p, util, back, mode, ticks)));
    }

    private static void textPage(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode, int ticks) {
        String modeLabel = switch (mode) {
            case "title" -> "Title";
            case "actionbar" -> "Action Bar";
            case "bossbar" -> "Boss Bar";
            default -> "Chat";
        };
        String durationLabel = ticks < 0 ? "once" : (ticks / 20) + "s";
        gui.openInput(viewer, "Announcement Text (" + modeLabel + ", " + durationLabel + ")",
                "announcement text - supports Markdown and \\n for new lines",
                text -> sendPreview(gui, viewer, util, back, mode, ticks,
                        text.replace("\\n", "\n"),
                        p -> textPage(gui, p, util, back, mode, ticks)));
    }

    private static void sendPreview(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode, int ticks, String text, Consumer<Player> rewrite) {
        Component component = MiniMessage.miniMessage().deserialize(
                com.shanbase.adminutilz.core.Markdown.toMiniMessage(text));
        int effectiveTicks = ticks;
        if ("title".equals(mode) || "actionbar".equals(mode)) {
            effectiveTicks = -1;
        }
        PendingAnnouncements.put(viewer.getUniqueId(), new PendingAnnouncements.Draft(
                component, Set.of(mode), effectiveTicks, null, rewrite, System.currentTimeMillis()));
        viewer.sendMessage(Component.text("Announcement preview (" + mode + "):", NamedTextColor.GRAY));
        viewer.sendMessage(component);
        viewer.sendMessage(Component.text("[Confirm] ", NamedTextColor.GREEN, net.kyori.adventure.text.format.TextDecoration.BOLD)
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/au _confirm"))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                        Component.text("Click to send this announcement", NamedTextColor.YELLOW)))
                .append(Component.text("[Rewrite] ", NamedTextColor.RED,
                        net.kyori.adventure.text.format.TextDecoration.BOLD)
                        .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/au _rewrite"))
                        .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                                Component.text("Click to rewrite the announcement", NamedTextColor.YELLOW)))));
    }
}
