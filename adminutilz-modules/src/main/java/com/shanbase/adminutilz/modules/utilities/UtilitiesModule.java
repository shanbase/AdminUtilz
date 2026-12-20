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
    private String announceMode = "chat";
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

    public boolean announce(Player sender, String[] args) {
        if (!sender.hasPermission("adminutilz.command")) {
            return false;
        }
        int ticks = -1;
        String mode = "chat";
        int start = 1;
        if (args.length >= 3 && "-t".equalsIgnoreCase(args[0])) {
            try {
                ticks = Integer.parseInt(args[1]) * 20;
            } catch (NumberFormatException ignored) {
            }
            start = 2;
        }
        if (args.length >= start + 1 && "-m".equalsIgnoreCase(args[start])) {
            if (args.length > start + 1) {
                mode = args[start + 1].toLowerCase(Locale.ROOT);
                start += 2;
            }
        }
        String text = String.join(" ", java.util.Arrays.copyOfRange(args, Math.min(start, args.length), args.length));
        if (text.isBlank()) {
            return true;
        }
        Component component = MiniMessage.miniMessage().deserialize(text);
        broadcastAnnouncement(sender, component, mode, ticks);
        return true;
    }

    public void broadcastAnnouncement(Player sender, Component component, String mode, int ticks) {
        String modeLower = mode == null ? "chat" : mode.toLowerCase(Locale.ROOT);
        switch (modeLower) {
            case "title" -> Bukkit.getOnlinePlayers().forEach(p -> {
                if (!isMuted(p.getUniqueId())) {
                    p.showTitle(Title.title(component, Component.empty()));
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
                var boss = Bukkit.createBossBar(plain, org.bukkit.boss.BarColor.PINK, org.bukkit.boss.BarStyle.SOLID);
                Bukkit.getOnlinePlayers().stream().filter(p -> !isMuted(p.getUniqueId())).forEach(boss::addPlayer);
                Bukkit.getScheduler().runTaskLater(ctx.plugin(), boss::removeAll, 100L);
                Bukkit.getScheduler().runTaskLater(ctx.plugin(), () -> {
                    if (boss.getPlayers().isEmpty()) {
                        boss.setVisible(false);
                    }
                }, 105L);
            }
            default -> Bukkit.getOnlinePlayers().forEach(p -> {
                if (!isMuted(p.getUniqueId())) {
                    p.sendMessage(component);
                }
            });
        }
        if (ticks > 0 && "chat".equals(modeLower)) {
            if (announceTask != null) {
                announceTask.cancel();
            }
            announceComponent = component;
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
            return "[-t <seconds>] [-m <chat|title|actionbar|bossbar>] <message>";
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
                return List.of("-t", "-m").stream().filter(s -> s.startsWith(partial)).toList();
            }
            if (args.length == 1 && "-m".equalsIgnoreCase(args[0])) {
                return List.of("chat", "title", "actionbar", "bossbar").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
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
