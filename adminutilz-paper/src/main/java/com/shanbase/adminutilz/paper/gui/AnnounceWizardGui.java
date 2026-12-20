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

        items.put(4, gui.item(Material.PAPER, NamedTextColor.YELLOW, "New Announcement",
                "Step 1 of 3: choose how it is delivered",
                "Chat, title, action bar, or boss bar"));

        addType(items, actions, gui, 20, Material.PAPER, "chat", "Chat",
                "Send as a normal chat message", "Supports MiniMessage & repeat timer", util, viewer, back);
        addType(items, actions, gui, 21, Material.NAME_TAG, "title", "Title",
                "Big title across the screen", "Fades in, holds, fades out", util, viewer, back);
        addType(items, actions, gui, 23, Material.FEATHER, "actionbar", "Action Bar",
                "Text above the hotbar", "Brief, non-intrusive display", util, viewer, back);
        addType(items, actions, gui, 24, Material.BLAZE_POWDER, "bossbar", "Boss Bar",
                "Progress bar at the top of the screen", "Stays for the chosen duration", util, viewer, back);

        items.put(26, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to previous menu"));
        actions.put(26, back);

        gui.border(items, 27, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 27);
        gui.open(viewer, "Announcement - Choose Type", 27, items, actions);
    }

    private static void addType(Map<Integer, ItemStack> items,
            Map<Integer, Consumer<Player>> actions, GuiEngine gui, int slot, Material material,
            String mode, String name, String lore1, String lore2,
            UtilitiesModule util, Player viewer, Consumer<Player> back) {
        items.put(slot, gui.item(material, NamedTextColor.AQUA, name, lore1, lore2));
        actions.put(slot, p -> durationPage(gui, p, util, back, mode));
    }

    private static void durationPage(GuiEngine gui, Player viewer, UtilitiesModule util,
            Consumer<Player> back, String mode) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, Consumer<Player>> actions = new HashMap<>();

        String modeLabel = switch (mode) {
            case "title" -> "Title";
            case "actionbar" -> "Action Bar";
            case "bossbar" -> "Boss Bar";
            default -> "Chat";
        };
        items.put(4, gui.item(Material.CLOCK, NamedTextColor.YELLOW,
                "Announcement - " + modeLabel,
                "Step 2 of 3: choose duration",
                mode.equals("chat") ? "Chat repeats for the chosen time"
                        : mode.equals("bossbar") ? "Boss bar stays for the chosen time"
                        : "Shown once (titles/action bars are momentary)"));

        addDuration(items, actions, gui, 20, "once", "Once", "Send a single time, no repeat", mode, util, viewer, back);
        addDuration(items, actions, gui, 21, "5", "5 Seconds", "Short repeat / display", mode, util, viewer, back);
        addDuration(items, actions, gui, 22, "10", "10 Seconds", "Medium repeat / display", mode, util, viewer, back);
        addDuration(items, actions, gui, 23, "15", "15 Seconds", "Longer repeat / display", mode, util, viewer, back);
        addDuration(items, actions, gui, 24, "30", "30 Seconds", "Maximum repeat / display", mode, util, viewer, back);

        items.put(31, gui.item(Material.ANVIL, NamedTextColor.GOLD, "Custom",
                "Type a custom duration in seconds",
                "Opens a text prompt"));
        actions.put(31, p -> gui.openInput(p, "Custom Duration (seconds)", "e.g. 20",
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

        items.put(26, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Choose a different type"));
        actions.put(26, p -> typePage(gui, p, util, back));

        gui.border(items, 27, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 27);
        gui.open(viewer, "Announcement - Duration (" + modeLabel + ")", 27, items, actions);
    }

    private static void addDuration(Map<Integer, ItemStack> items,
            Map<Integer, Consumer<Player>> actions, GuiEngine gui, int slot, String key,
            String name, String lore, String mode, UtilitiesModule util, Player viewer, Consumer<Player> back) {
        Material mat = key.equals("once") ? Material.BARRIER : Material.CLOCK;
        items.put(slot, gui.item(mat, NamedTextColor.AQUA, name, lore));
        actions.put(slot, p -> {
            int ticks;
            if (key.equals("once")) {
                ticks = mode.equals("bossbar") ? 100 : -1;
            } else {
                ticks = Integer.parseInt(key) * 20;
            }
            textMethodPage(gui, p, util, back, mode, ticks);
        });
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

        items.put(4, gui.item(Material.PAPER, NamedTextColor.YELLOW,
                "Announcement - " + modeLabel + " (" + durationLabel + ")",
                "Step 3 of 3: choose how to write the text"));

        items.put(20, gui.item(Material.ANVIL, NamedTextColor.AQUA, "Anvil Input",
                "Type the text in an anvil prompt",
                "Supports \\n for line breaks",
                "After typing you can add more lines"));
        actions.put(20, p -> textPage(gui, p, util, back, mode, ticks));

        items.put(22, gui.item(Material.WRITABLE_BOOK, NamedTextColor.GREEN, "Book & Quill",
                "Write the announcement in a book",
                "Full multi-line pages, up to ~1000 chars per page",
                "Best for longer announcements"));
        actions.put(22, p -> openBook(gui, p, util, back, mode, ticks));

        items.put(24, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Choose a different duration"));
        actions.put(24, p -> durationPage(gui, p, util, back, mode));

        gui.border(items, 27, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 27);
        gui.open(viewer, "Announcement - Write Text (" + modeLabel + ")", 27, items, actions);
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
