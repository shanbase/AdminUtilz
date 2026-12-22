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
    private static final GuiTheme THEME = GuiTheme.MAIN;
    private static final int SIZE = GuiLayout.HUB_SIZE;

    private AnnounceWizardGui() {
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

    private static UtilitiesModule utilities(GuiEngine gui) {
        return gui.plugin().module("utilities") instanceof UtilitiesModule m ? m : null;
    }

    private static void typePage(GuiEngine gui, Player viewer, UtilitiesModule util, Consumer<Player> back) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.HUB_HEADER_SLOT, gui.primaryItem(THEME, Material.PAPER, "New Announcement - Step 1 of 3",
                "Choose how it is delivered",
                "Chat, title, action bar, or boss bar"));

        items.put(20, gui.primaryItem(THEME, Material.PAPER, "Chat",
                "Send as a normal chat message",
                "Supports MiniMessage & repeat timer"));
        actions.put(20, p -> durationPage(gui, p, util, back, "chat"));

        items.put(22, gui.primaryItem(THEME, Material.NAME_TAG, "Title",
                "Big title across the screen",
                "Fades in, holds, fades out"));
        actions.put(22, p -> durationPage(gui, p, util, back, "title"));

        items.put(24, gui.primaryItem(THEME, Material.FEATHER, "Action Bar",
                "Text above the hotbar",
                "Brief, non-intrusive display"));
        actions.put(24, p -> durationPage(gui, p, util, back, "actionbar"));

        items.put(26, gui.primaryItem(THEME, Material.BLAZE_POWDER, "Boss Bar",
                "Progress bar at the top of the screen",
                "Stays for the chosen duration"));
        actions.put(26, p -> durationPage(gui, p, util, back, "bossbar"));

        gui.navBar(items, actions, THEME, SIZE, back,
                p -> typePage(gui, p, util, back));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_54, GuiLayout.NAV_REFRESH_54, GuiLayout.NAV_CLOSE_54);
        gui.open(viewer, "Announcement - Choose Type", SIZE, items, actions);
    }

    private static void durationPage(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        String modeLabel = switch (mode) {
            case "title" -> "Title";
            case "actionbar" -> "Action Bar";
            case "bossbar" -> "Boss Bar";
            default -> "Chat";
        };
        items.put(GuiLayout.HUB_HEADER_SLOT, gui.primaryItem(THEME, Material.CLOCK,
                "Announcement - " + modeLabel + " - Step 2 of 3",
                "Choose duration",
                mode.equals("chat") ? "Chat repeats for the chosen time"
                        : mode.equals("bossbar") ? "Boss bar stays for the chosen time"
                        : "Shown once (titles/action bars are momentary"));

        items.put(20, gui.primaryItem(THEME, Material.BARRIER, "Once",
                "Send a single time, no repeat"));
        actions.put(20, p -> {
            int ticks = mode.equals("bossbar") ? 100 : -1;
            textMethodPage(gui, p, util, back, mode, ticks);
        });

        items.put(21, gui.primaryItem(THEME, Material.CLOCK, "5 Seconds",
                "Short repeat / display"));
        actions.put(21, p -> textMethodPage(gui, p, util, back, mode, 100));

        items.put(22, gui.primaryItem(THEME, Material.CLOCK, "10 Seconds",
                "Medium repeat / display"));
        actions.put(22, p -> textMethodPage(gui, p, util, back, mode, 200));

        items.put(23, gui.primaryItem(THEME, Material.CLOCK, "15 Seconds",
                "Longer repeat / display"));
        actions.put(23, p -> textMethodPage(gui, p, util, back, mode, 300));

        items.put(24, gui.primaryItem(THEME, Material.CLOCK, "30 Seconds",
                "Maximum repeat / display"));
        actions.put(24, p -> textMethodPage(gui, p, util, back, mode, 600));

        items.put(29, gui.primaryItem(THEME, Material.ANVIL, "Custom Duration",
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

        gui.navBar(items, actions, THEME, SIZE,
                p -> typePage(gui, p, util, back),
                p -> durationPage(gui, p, util, back, mode));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_54, GuiLayout.NAV_REFRESH_54, GuiLayout.NAV_CLOSE_54);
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

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.HUB_HEADER_SLOT, gui.primaryItem(THEME, Material.PAPER,
                "Announcement - " + modeLabel + " (" + durationLabel + ") - Step 3 of 3",
                "Choose how to write the text"));

        items.put(20, gui.primaryItem(THEME, Material.ANVIL, "Anvil Input",
                "Type the text in an anvil prompt",
                "Supports \\n for line breaks",
                "After typing you can add more lines"));
        actions.put(20, p -> textPage(gui, p, util, back, mode, ticks));

        items.put(24, gui.successItem(THEME, Material.WRITABLE_BOOK, "Book & Quill",
                "Write the announcement in a book",
                "Full multi-line pages, up to ~1000 chars per page",
                "Best for longer announcements"));
        actions.put(24, p -> openBook(gui, p, util, back, mode, ticks));

        gui.navBar(items, actions, THEME, SIZE,
                p -> durationPage(gui, p, util, back, mode),
                p -> textMethodPage(gui, p, util, back, mode, ticks));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_54, GuiLayout.NAV_REFRESH_54, GuiLayout.NAV_CLOSE_54);
        gui.open(viewer, "Announcement - Write Text (" + modeLabel + ")", SIZE, items, actions);
    }

    private static void openBook(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode, int ticks) {
        gui.openBookInput(viewer, "Announcement", text -> {
            // Remove the book from the player's hand after writing
            viewer.getInventory().setItemInMainHand(null);
            sendPreview(gui, viewer, util, back, mode, ticks, text,
                p -> openBook(gui, p, util, back, mode, ticks));
        });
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
