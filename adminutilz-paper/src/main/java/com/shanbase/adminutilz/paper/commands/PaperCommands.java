package com.shanbase.adminutilz.paper.commands;

import com.shanbase.adminutilz.api.command.AdminCommand;
import com.shanbase.adminutilz.core.CommandRegistry;
import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.paper.AdminUtilzPlugin;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class PaperCommands {
    public static final Map<String, String[]> SHORTCUTS = new LinkedHashMap<>();

    static {
        SHORTCUTS.put("vanish", new String[]{"vanish"});
        SHORTCUTS.put("freeze", new String[]{"freeze"});
        SHORTCUTS.put("bring", new String[]{"bring"});
        SHORTCUTS.put("announce", new String[]{"announce"});
        SHORTCUTS.put("cleardrops", new String[]{"cleardrops"});
        SHORTCUTS.put("staff", new String[]{"staff"});
        SHORTCUTS.put("auback", new String[]{"back"});
        SHORTCUTS.put("staffgui", new String[]{"panel"});
        SHORTCUTS.put("randomplayer", new String[]{"spectate", "random"});
        SHORTCUTS.put("adminutilzgui", new String[]{"gui"});
        SHORTCUTS.put("adminutilzreload", new String[]{"reload"});
    }

    private PaperCommands() {
    }

    public static List<String> knownCommands(AdminUtilzPlugin plugin) {
        List<String> names = new ArrayList<>();
        names.add("help");
        names.add("gui");
        names.add("panel");
        names.add("bring");
        names.add("spectate");
        names.add("modules");
        names.add("storage");
        names.add("reload");
        names.add("debug");
        names.add("test");
        for (AdminCommand c : plugin.core().commands().commands()) {
            if (!names.contains(c.name())) {
                names.add(c.name());
            }
        }
        return names;
    }

    public static boolean dispatch(AdminUtilzPlugin plugin, CommandSender sender, String[] args) {
        if (args.length == 0) {
            help(plugin, sender);
            return true;
        }
        String head = args[0].toLowerCase(Locale.ROOT);
        if (head.equals("_confirm") || head.equals("_rewrite")) {
            return handleAnnouncementAction(plugin, sender, head.equals("_confirm"));
        }
        if (isBuiltin(head)) {
            return handleBuiltin(plugin, sender, head, rest(args));
        }
        if (plugin.core().commands().get(head) != null) {
            String[] full = new String[args.length];
            System.arraycopy(args, 0, full, 0, args.length);
            return plugin.core().commands().dispatch(sender, full);
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(head)) {
                    target = p;
                    break;
                }
            }
        }
        if (target != null && plugin.core().commands().get("lookup") != null) {
            String[] full = new String[args.length + 1];
            full[0] = "lookup";
            System.arraycopy(args, 0, full, 1, args.length);
            return plugin.core().commands().dispatch(sender, full);
        }
        String suggestion = suggestCommand(plugin, head);
        sender.sendMessage(Component.text("Unknown command. " + (suggestion == null ? "" : "Did you mean /au " + suggestion + "?"))
                .color(NamedTextColor.RED));
        return true;
    }

    private static boolean handleAnnouncementAction(AdminUtilzPlugin plugin, CommandSender sender, boolean confirm) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        var draft = com.shanbase.adminutilz.paper.gui.PendingAnnouncements.poll(player.getUniqueId());
        if (draft == null) {
            player.sendMessage(Component.text("No pending announcement (expired or already handled).",
                    NamedTextColor.RED));
            return true;
        }
        if (confirm) {
            var util = plugin.module("utilities")
                    instanceof com.shanbase.adminutilz.modules.utilities.UtilitiesModule m ? m : null;
            if (util == null) {
                player.sendMessage(Component.text("Utilities module is disabled.", NamedTextColor.RED));
                return true;
            }
            util.broadcastAnnouncement(player, draft.component(), draft.modes(), draft.ticks(), draft.sound());
        } else {
            draft.rewrite().accept(player);
        }
        return true;
    }

    private static boolean isBuiltin(String name) {
        return switch (name) {
            case "help", "gui", "panel", "bring", "spectate", "modules", "storage", "reload", "debug", "test" -> true;
            default -> false;
        };
    }

    private static String[] rest(String[] args) {
        String[] out = new String[Math.max(0, args.length - 1)];
        System.arraycopy(args, 1, out, 0, out.length);
        return out;
    }

    private static String suggestCommand(AdminUtilzPlugin plugin, String input) {
        String best = null;
        int bestDist = Integer.MAX_VALUE;
        for (String name : knownCommands(plugin)) {
            int d = levenshtein(input, name);
            if (d < bestDist) {
                bestDist = d;
                best = name;
            }
        }
        return best != null && bestDist <= 2 ? best : null;
    }

    private static int levenshtein(String a, String b) {
        int[] dp = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            dp[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int prev = dp[0];
            dp[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int tmp = dp[j];
                dp[j] = Math.min(Math.min(dp[j] + 1, dp[j - 1] + 1), prev + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                prev = tmp;
            }
        }
        return dp[b.length()];
    }

    public static boolean dispatchShortcut(AdminUtilzPlugin plugin, String shortcut, CommandSender sender, String[] args) {
        String[] mapped = SHORTCUTS.get(shortcut);
        if (mapped == null) {
            return false;
        }
        if (!shortcutAllowed(plugin, shortcut)) {
            sender.sendMessage(Component.text("This command is currently disabled.").color(NamedTextColor.RED));
            return true;
        }
        String[] full = new String[mapped.length + args.length];
        System.arraycopy(mapped, 0, full, 0, mapped.length);
        System.arraycopy(args, 0, full, mapped.length, args.length);
        return plugin.core().commands().dispatch(sender, full)
                || handleBuiltin(plugin, sender, mapped[0], full.length > 1 ? rest(full) : new String[0]);
    }

    private static boolean shortcutAllowed(AdminUtilzPlugin plugin, String shortcut) {
        var core = plugin.core();
        return switch (shortcut) {
            case "vanish", "freeze", "bring" -> core.moduleEnabled("staff-suite");
            case "announce", "cleardrops", "randomplayer", "adminutilzgui" -> core.moduleEnabled("utilities");
            case "staff", "auback" -> core.moduleEnabled("staff-account");
            case "staffgui" -> core.moduleEnabled("utilities");
            case "adminutilzreload" -> true;
            default -> true;
        };
    }

    private static boolean handleBuiltin(AdminUtilzPlugin plugin, CommandSender sender, String name, String[] args) {
        var core = plugin.core();
        var i18n = core.i18n();
        switch (name) {
            case "help" -> help(plugin, sender);
            case "reload", "modules", "storage", "debug", "test" -> {
                if (!sender.hasPermission("adminutilz.admin")) {
                    sender.sendMessage(Component.text("No permission.").color(NamedTextColor.RED));
                    return true;
                }
            }
            case "gui", "panel", "bring", "spectate" -> {
                if (!sender.hasPermission("adminutilz.gui") && !sender.hasPermission("adminutilz.command")) {
                    sender.sendMessage(Component.text("No permission.").color(NamedTextColor.RED));
                    return true;
                }
            }
            default -> {
            }
        }
        switch (name) {
            case "reload" -> {
                if (!sender.hasPermission("adminutilz.admin")) {
                    sender.sendMessage(Component.text("No permission.").color(NamedTextColor.RED));
                    return true;
                }
                core.reload();
                sender.sendMessage(i18n.msg("general.reloaded"));
            }
            case "modules" -> modules(plugin, sender, args);
            case "storage" -> storage(plugin, sender, args);
            case "debug" -> {
                sender.sendMessage(Component.text("AdminUtilz debug:")
                        .append(Component.newline())
                        .append(Component.text("Storage: " + core.storage().type()))
                        .append(Component.newline())
                        .append(Component.text("Modules: " + core.moduleRegistry().enabledIds())));
            }
            case "test" -> {
                core.storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                        System.currentTimeMillis(), sender instanceof Player p ? p.getUniqueId() : null,
                        sender.getName(), "test", null, "manual test"));
                var util = plugin.module("utilities");
                if (util instanceof com.shanbase.adminutilz.modules.utilities.UtilitiesModule um) {
                    um.alert("test", "Test alert from " + sender.getName());
                }
                sender.sendMessage(i18n.msg("general.test-sent"));
            }
            case "gui" -> {
                if (!(sender instanceof Player player)) {
                    return true;
                }
                if (!core.moduleEnabled("utilities")) {
                    sender.sendMessage(i18n.msg("general.feature-disabled"));
                    return true;
                }
                plugin.gui().openPlayers(player);
            }
            case "panel" -> {
                if (!(sender instanceof Player player)) {
                    return true;
                }
                plugin.gui().openPanel(player);
            }
            case "bring" -> bring(plugin, sender, args);
            case "spectate" -> spectate(plugin, sender, args);
            default -> {
                return plugin.core().commands().dispatch(sender, prepend(name, args));
            }
        }
        return true;
    }

    private static String[] prepend(String name, String[] args) {
        String[] full = new String[args.length + 1];
        full[0] = name;
        System.arraycopy(args, 0, full, 1, args.length);
        return full;
    }

    public static void help(AdminUtilzPlugin plugin, CommandSender sender) {
        sender.sendMessage(Component.text("AdminUtilz Commands").color(NamedTextColor.GOLD));
        for (String name : knownCommands(plugin)) {
            AdminCommand cmd = plugin.core().commands().get(name);
            String perm = cmd != null && cmd.permission() != null ? cmd.permission() : CommandRegistry.DEFAULT_PERMISSION;
            if (!perm.isEmpty() && !sender.hasPermission(perm)) {
                continue;
            }
            String usage = cmd != null ? cmd.usage() : "";
            String desc = cmd != null ? cmd.description() : builtinDescription(name);
            sender.sendMessage(Component.text("/au " + name + (usage.isEmpty() ? "" : " " + usage))
                    .color(NamedTextColor.YELLOW)
                    .append(Component.text(" - " + desc).color(NamedTextColor.GRAY)));
        }
    }

    private static String builtinDescription(String name) {
        return switch (name) {
            case "help" -> "Show this help";
            case "gui" -> "Online players GUI";
            case "panel" -> "Staff panel GUI";
            case "bring" -> "Bring a player to you";
            case "spectate" -> "Spectate a player";
            case "modules" -> "Manage modules";
            case "storage" -> "Storage status/migration";
            case "reload" -> "Reload configuration";
            case "debug" -> "Debug information";
            case "test" -> "Send a test alert";
            default -> "";
        };
    }

    private static void modules(AdminUtilzPlugin plugin, CommandSender sender, String[] args) {
        var core = plugin.core();
        if (!sender.hasPermission("adminutilz.admin")) {
            sender.sendMessage(Component.text("No permission.").color(NamedTextColor.RED));
            return;
        }
        String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "status" -> {
                sender.sendMessage(Component.text("Modules:").color(NamedTextColor.GOLD));
                for (var module : core.moduleRegistry().modules()) {
                    boolean enabled = core.moduleRegistry().isEnabled(module.id());
                    boolean configured = core.moduleEnabled(module.id());
                    sender.sendMessage(Component.text(" - " + module.id() + ": "
                            + (enabled ? "enabled" : configured ? "configured-off" : "disabled"))
                            .color(enabled ? NamedTextColor.GREEN : NamedTextColor.GRAY));
                }
            }
            case "enable", "disable" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /au modules " + action + " <module>").color(NamedTextColor.RED));
                    return;
                }
                boolean enable = action.equals("enable");
                core.setModuleEnabled(args[1], enable);
                sender.sendMessage(Component.text("Module " + args[1] + " " + (enable ? "enabled" : "disabled"))
                        .color(NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text("Usage: /au modules <enable|disable|status> [module]")
                    .color(NamedTextColor.RED));
        }
    }

    private static void storage(AdminUtilzPlugin plugin, CommandSender sender, String[] args) {
        if (!sender.hasPermission("adminutilz.admin")) {
            sender.sendMessage(Component.text("No permission.").color(NamedTextColor.RED));
            return;
        }
        var storage = plugin.core().storage();
        String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "status" -> sender.sendMessage(Component.text("Storage type: " + storage.type())
                    .append(Component.newline())
                    .append(Component.text("Config: " + storage.config().type())));
            case "migrate" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /au storage migrate <yaml|sqlite|mysql|mariadb|postgresql>")
                            .color(NamedTextColor.RED));
                    return;
                }
                sender.sendMessage(Component.text("Storage migration is configured via config.yml storage.type; "
                        + "restart or reload after changing it.").color(NamedTextColor.YELLOW));
            }
            default -> sender.sendMessage(Component.text("Usage: /au storage <status|migrate>").color(NamedTextColor.RED));
        }
    }

    private static void bring(AdminUtilzPlugin plugin, CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return;
        }
        if (args.length == 0) {
            player.sendMessage(plugin.core().i18n().msg("general.usage",
                    I18nImpl.placeholder("usage", "/au bring <player>")));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    target = p;
                    break;
                }
            }
        }
        if (target == null) {
            player.sendMessage(plugin.core().i18n().msg("general.player-not-found",
                    I18nImpl.placeholder("player", args[0])));
            return;
        }
        target.teleport(player.getLocation());
        target.sendMessage(plugin.core().i18n().msg("utilities.brought",
                I18nImpl.placeholder("player", player.getName())));
        player.sendMessage(plugin.core().i18n().msg("utilities.brought-self",
                I18nImpl.placeholder("player", target.getName())));
    }

    private static void spectate(AdminUtilzPlugin plugin, CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            return;
        }
        if (!plugin.core().moduleEnabled("utilities")) {
            sender.sendMessage(plugin.core().i18n().msg("general.feature-disabled"));
            return;
        }
        if (args.length == 0 || "stop".equalsIgnoreCase(args[0])) {
            plugin.spectate().stop(player);
            return;
        }
        if ("random".equalsIgnoreCase(args[0])) {
            plugin.spectate().random(player);
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    target = p;
                    break;
                }
            }
        }
        if (target == null) {
            player.sendMessage(plugin.core().i18n().msg("general.player-not-found",
                    I18nImpl.placeholder("player", args[0])));
            return;
        }
        plugin.spectate().start(player, target);
    }
}
