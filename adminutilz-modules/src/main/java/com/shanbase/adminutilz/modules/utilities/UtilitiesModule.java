package com.shanbase.adminutilz.modules.utilities;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.command.AdminCommand;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public class UtilitiesModule implements AdminModule {
    public static final String ID = "utilities";

    private AdminContext ctx;
    private UtilitiesListener listener;
    private DiscordWebhook webhook;
    private ItemClearer itemClearer;
    private RedstoneLimiter redstoneLimiter;
    private ChatMonitor chatMonitor;
    private RuleBook ruleBook;
    private CommandWatch commandWatch;
    private final Set<UUID> announcementsMuted = ConcurrentHashMap.newKeySet();
    private boolean announcementsEnabled = true;
    private BukkitTask announceTask;
    private Component announceComponent;
    private final Set<String> announceModes = ConcurrentHashMap.newKeySet();
    private int announceTicksRemaining;
    private long announceIntervalTicks = 40L;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Utilities";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        var cfg = context.moduleConfig(ID);
        announceIntervalTicks = Math.max(10L, cfg.getLong("announce.repeat-interval-ticks", 40L));
        listener = new UtilitiesListener(this);
        listener.loadConfig(cfg);
        context.registerListener(listener);

        var hooks = cfg.getConfigurationSection("hooks");
        boolean webhooks = hooks != null && hooks.getBoolean("discord-webhooks.enabled", false);
        webhook = webhooks ? new DiscordWebhook(cfg.getString("hooks.discord-webhooks.url", "")) : DiscordWebhook.DISABLED;
        itemClearer = cfg.getBoolean("item-clearer.enabled", false) ? new ItemClearer(cfg) : null;
        redstoneLimiter = cfg.getBoolean("redstone-limiter.enabled", false) ? new RedstoneLimiter(cfg) : null;
        chatMonitor = cfg.getBoolean("smart-chat-monitor.enabled", false) ? new ChatMonitor(this, cfg) : null;
        ruleBook = cfg.getBoolean("rule-book.enabled", false) ? new RuleBook(context, cfg) : null;
        commandWatch = cfg.getBoolean("command-watch.enabled", false) ? new CommandWatch(this, cfg) : null;
        if (itemClearer != null) {
            context.registerListener(itemClearer);
            itemClearer.start(context.plugin());
        }
        if (redstoneLimiter != null) {
            context.registerListener(redstoneLimiter);
        }
        if (chatMonitor != null) {
            context.registerListener(chatMonitor);
        }
        if (ruleBook != null) {
            context.registerListener(ruleBook);
            context.registerCommand(new BookCommand());
        }
        context.registerIntegration(com.shanbase.adminutilz.api.integration.AlertSink.class,
                (com.shanbase.adminutilz.api.integration.AlertSink) this::alert);
        context.registerCommand(new AnnounceCommand());
        context.registerCommand(new AnnouncementsCommand());
        context.registerCommand(new ClearDropsCommand());
    }

    @Override
    public void onDisable() {
        if (announceTask != null) {
            announceTask.cancel();
            announceTask = null;
        }
        if (webhook != null) {
            webhook.close();
            webhook = null;
        }
        if (listener != null) {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            listener = null;
        }
        ctx = null;
    }

    public AdminContext ctx() {
        return ctx;
    }

    public DiscordWebhook webhook() {
        return webhook;
    }

    public void alert(String kind, String message) {
        if (webhook != null) {
            webhook.send(kind, message);
        }
    }

    public boolean announcementsEnabled() {
        return announcementsEnabled;
    }

    public void setAnnouncementsEnabled(boolean enabled) {
        this.announcementsEnabled = enabled;
    }

    public boolean isMuted(UUID uuid) {
        return announcementsMuted.contains(uuid);
    }

    public void toggleMuted(UUID uuid) {
        if (!announcementsMuted.remove(uuid)) {
            announcementsMuted.add(uuid);
        }
    }

    private static final Set<String> VALID_MODES = Set.of("chat", "title", "actionbar", "bossbar");

    public boolean announce(Player sender, String[] args) {
        if (!sender.hasPermission("adminutilz.command")) {
            return false;
        }
        int ticks = -1;
        Sound sound = null;
        Set<String> modes = new java.util.LinkedHashSet<>();
        int i = 0;
        while (i < args.length) {
            String flag = args[i].toLowerCase(Locale.ROOT);
            switch (flag) {
                case "-t", "--time", "-time", "time" -> {
                    if (i + 1 >= args.length) {
                        return usageError(sender);
                    }
                    try {
                        int seconds = Integer.parseInt(args[i + 1]);
                        if (seconds <= 0) {
                            return usageError(sender);
                        }
                        ticks = seconds * 20;
                    } catch (NumberFormatException e) {
                        return usageError(sender);
                    }
                    i += 2;
                }
                case "-m", "--mode", "-mode", "mode" -> {
                    if (i + 1 >= args.length) {
                        return usageError(sender);
                    }
                    modes.clear();
                    for (String part : args[i + 1].toLowerCase(Locale.ROOT).split(",")) {
                        String mode = part.trim();
                        if (!VALID_MODES.contains(mode)) {
                            sender.sendMessage(net.kyori.adventure.text.Component.text(
                                    "Unknown announce mode: " + mode + " (valid: chat, title, actionbar, bossbar)",
                                    net.kyori.adventure.text.format.NamedTextColor.RED));
                            return true;
                        }
                        modes.add(mode);
                    }
                    i += 2;
                }
                case "-s", "--sound", "-sound", "sound" -> {
                    if (i + 1 >= args.length) {
                        return usageError(sender);
                    }
                    try {
                        sound = Sound.valueOf(args[i + 1].toUpperCase(Locale.ROOT).replace('-', '_'));
                    } catch (IllegalArgumentException e) {
                        sender.sendMessage(net.kyori.adventure.text.Component.text(
                                "Unknown sound: " + args[i + 1], net.kyori.adventure.text.format.NamedTextColor.RED));
                        return true;
                    }
                    i += 2;
                }
                case "--" -> i = args.length;
                default -> {
                    if (flag.startsWith("-")) {
                        sender.sendMessage(net.kyori.adventure.text.Component.text(
                                "Unknown flag: " + args[i], net.kyori.adventure.text.format.NamedTextColor.RED));
                        return usageError(sender);
                    }
                    i = args.length;
                }
            }
        }
        if (i == 0) {
            return usageError(sender);
        }
        int messageStart = findMessageStart(args);
        if (messageStart < 0 || messageStart >= args.length) {
            return usageError(sender);
        }
        String text = String.join(" ", java.util.Arrays.copyOfRange(args, messageStart, args.length))
                .replace("\\n", "\n");
        if (text.isBlank()) {
            return usageError(sender);
        }
        if (modes.isEmpty()) {
            modes.add("chat");
        }
        Component component = MiniMessage.miniMessage()
                .deserialize(com.shanbase.adminutilz.core.Markdown.toMiniMessage(text));
        broadcastAnnouncement(sender, component, modes, ticks, sound);
        return true;
    }

    private int findMessageStart(String[] args) {
        int i = 0;
        while (i < args.length) {
            if (args[i].equals("--")) {
                return i + 1 < args.length ? i + 1 : -1;
            }
            String flag = args[i].toLowerCase(Locale.ROOT);
            if (flag.equals("-t") || flag.equals("--time") || flag.equals("-time") || flag.equals("time")
                    || flag.equals("-m") || flag.equals("--mode") || flag.equals("-mode") || flag.equals("mode")
                    || flag.equals("-s") || flag.equals("--sound") || flag.equals("-sound") || flag.equals("sound")) {
                i += 2;
            } else {
                break;
            }
        }
        return i < args.length && !args[i].startsWith("-") ? i : -1;
    }

    private boolean usageError(Player sender) {
        sender.sendMessage(net.kyori.adventure.text.Component.text(
                "Usage: /au announce [-t <seconds>] [-m <chat,title,actionbar,bossbar>] [-s <sound>] <message>",
                net.kyori.adventure.text.format.NamedTextColor.RED));
        return true;
    }

    public void broadcastAnnouncement(Player sender, Component component, Set<String> modes, int ticks, Sound sound) {
        Set<String> modeSet = modes == null || modes.isEmpty() ? Set.of("chat") : modes;
        for (String mode : modeSet) {
            switch (mode) {
                case "title" -> Bukkit.getOnlinePlayers().forEach(p -> {
                    if (!isMuted(p.getUniqueId())) {
                        p.showTitle(Title.title(component, Component.empty(),
                                Title.Times.times(java.time.Duration.ofMillis(500),
                                        java.time.Duration.ofSeconds(4),
                                        java.time.Duration.ofMillis(500))));
                    }
                });
                case "actionbar" -> Bukkit.getOnlinePlayers().forEach(p -> {
                    if (!isMuted(p.getUniqueId())) {
                        p.sendActionBar(component);
                    }
                });
                case "bossbar" -> {
                    String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText().serialize(component);
                    long durationTicks = ticks > 0 ? ticks : 100L;
                    var boss = Bukkit.createBossBar(plain, org.bukkit.boss.BarColor.PINK, org.bukkit.boss.BarStyle.SOLID);
                    Bukkit.getOnlinePlayers().stream().filter(p -> !isMuted(p.getUniqueId())).forEach(boss::addPlayer);
                    boss.setVisible(true);
                    Bukkit.getScheduler().runTaskLater(ctx.plugin(), () -> boss.setVisible(false), durationTicks);
                    Bukkit.getScheduler().runTaskLater(ctx.plugin(), () -> {
                        if (boss.getPlayers().isEmpty()) {
                            boss.setVisible(false);
                        }
                    }, durationTicks + 5L);
                }
                default -> Bukkit.getOnlinePlayers().forEach(p -> {
                    if (!isMuted(p.getUniqueId())) {
                        p.sendMessage(component);
                    }
                });
            }
        }
        if (sound != null) {
            Bukkit.getOnlinePlayers().stream().filter(p -> !isMuted(p.getUniqueId()))
                    .forEach(p -> p.playSound(p.getLocation(), sound, 1.0f, 1.0f));
        }
        if (ticks > 0 && modeSet.contains("chat")) {
            if (announceTask != null) {
                announceTask.cancel();
            }
            announceComponent = component;
            announceModes.clear();
            announceModes.addAll(modeSet);
            announceTicksRemaining = ticks;
            announceTask = Bukkit.getScheduler().runTaskTimer(ctx.plugin(), () -> {
                announceTicksRemaining -= announceIntervalTicks;
                if (announceTicksRemaining <= 0) {
                    if (announceTask != null) {
                        announceTask.cancel();
                        announceTask = null;
                    }
                    return;
                }
                Bukkit.getOnlinePlayers().forEach(p -> {
                    if (!isMuted(p.getUniqueId())) {
                        p.sendMessage(component);
                    }
                });
            }, announceIntervalTicks, announceIntervalTicks);
        }
        if (sender != null) {
            sender.sendMessage(net.kyori.adventure.text.Component.text("Preview (only you see this): ",
                    net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY).append(component));
        }
        sender.sendMessage(net.kyori.adventure.text.Component.text(
                "Announcement sent via " + String.join(", ", modeSet)
                        + (ticks > 0 ? " (repeating every " + (announceIntervalTicks / 20) + "s for " + (ticks / 20) + "s)" : ""),
                net.kyori.adventure.text.format.NamedTextColor.GREEN));
    }

    public void clearDrops(CommandSender sender) {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item item) {
                    item.remove();
                    removed++;
                }
            }
        }
        sender.sendMessage(ctx.i18n().msg("utilities.clearedrops-done",
                com.shanbase.adminutilz.core.I18nImpl.placeholder("count", String.valueOf(removed))));
        alert("cleardrops", sender.getName() + " cleared " + removed + " dropped items");
    }

    public ItemClearer itemClearer() {
        return itemClearer;
    }

    public RuleBook ruleBook() {
        return ruleBook;
    }

    public CommandWatch commandWatch() {
        return commandWatch;
    }

    public ChatMonitor chatMonitor() {
        return chatMonitor;
    }

    private class AnnounceCommand implements AdminCommand {
        @Override
        public String name() {
            return "announce";
        }

        @Override
        public String usage() {
            return "[-t <seconds>] [-m <chat,title,actionbar,bossbar>] [-s <sound>] [--] <message>";
        }

        @Override
        public String description() {
            return "Broadcast an announcement";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            if (!(sender instanceof Player player)) {
                return true;
            }
            if (args.length == 0) {
                player.sendMessage(ctx.i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au announce " + usage())));
                return true;
            }
            announce(player, args);
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return List.of("-t", "-m", "-s", "--").stream()
                        .filter(s -> s.startsWith(partial)).toList();
            }
            String prev = args[args.length - 1].toLowerCase(Locale.ROOT);
            if (args.length >= 2) {
                String before = args[args.length - 2].toLowerCase(Locale.ROOT);
                if (before.equals("-m") || before.equals("--mode") || before.equals("-mode") || before.equals("mode")) {
                    return VALID_MODES.stream().filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
                }
                if (before.equals("-s") || before.equals("--sound") || before.equals("-sound") || before.equals("sound")) {
                    return List.of("BLOCK_NOTE_BLOCK_PLING", "ENTITY_EXPERIENCE_ORB_PICKUP", "UI_TOAST_CHALLENGE_COMPLETE")
                            .stream().filter(s -> s.startsWith(partial.toUpperCase(Locale.ROOT))).toList();
                }
            }
            if (prev.equals("-m") || prev.equals("--mode") || prev.equals("-mode") || prev.equals("mode")) {
                return VALID_MODES.stream().filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            return List.of();
        }
    }

    private class AnnouncementsCommand implements AdminCommand {
        @Override
        public String name() {
            return "announcements";
        }

        @Override
        public String usage() {
            return "[on|off|mute]";
        }

        @Override
        public String description() {
            return "Toggle announcements";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            if (!(sender instanceof Player player)) {
                return true;
            }
            String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
            switch (action) {
                case "on" -> {
                    setAnnouncementsEnabled(true);
                    player.sendMessage(ctx.i18n().msg("utilities.announcements-on"));
                }
                case "off" -> {
                    setAnnouncementsEnabled(false);
                    player.sendMessage(ctx.i18n().msg("utilities.announcements-off"));
                }
                case "mute" -> {
                    toggleMuted(player.getUniqueId());
                    player.sendMessage(ctx.i18n().msg(isMuted(player.getUniqueId())
                            ? "utilities.announcements-muted" : "utilities.announcements-unmuted"));
                }
                default -> player.sendMessage(ctx.i18n().msg("utilities.announcements-status",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("state",
                                announcementsEnabled ? "on" : "off")));
            }
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return List.of("on", "off", "mute", "status").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            return List.of();
        }
    }

    private class ClearDropsCommand implements AdminCommand {
        @Override
        public String name() {
            return "cleardrops";
        }

        @Override
        public String usage() {
            return "";
        }

        @Override
        public String description() {
            return "Clear all dropped items";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            clearDrops(sender);
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            return List.of();
        }
    }

    private class BookCommand implements AdminCommand {
        @Override
        public String name() {
            return "book";
        }

        @Override
        public String usage() {
            return "give <player>|reset";
        }

        @Override
        public String description() {
            return "Manage the rule book";
        }

        @Override
        public String permission() {
            return "adminutilz.book";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            if (ruleBook == null) {
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(ctx.i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au book " + usage())));
                return true;
            }
            String action = args[0].toLowerCase(Locale.ROOT);
            if ("give".equals(action) && args.length >= 2) {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(ctx.i18n().msg("general.player-not-found",
                            com.shanbase.adminutilz.core.I18nImpl.placeholder("player", args[1])));
                    return true;
                }
                ruleBook.giveBook(target);
            } else if ("reset".equals(action) && args.length >= 2) {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(ctx.i18n().msg("general.player-not-found",
                            com.shanbase.adminutilz.core.I18nImpl.placeholder("player", args[1])));
                    return true;
                }
                ruleBook.resetProgress(target);
            }
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return List.of("give", "reset").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            if (args.length == 1) {
                String prefix = partial.toLowerCase(Locale.ROOT);
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            }
            return List.of();
        }
    }
}
