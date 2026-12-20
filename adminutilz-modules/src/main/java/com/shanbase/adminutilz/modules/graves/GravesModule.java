package com.shanbase.adminutilz.modules.graves;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.command.AdminCommand;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class GravesModule implements AdminModule {
    public static final String ID = "graves";

    private AdminContext ctx;
    private GraveManager manager;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Graves";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        var cfg = context.moduleConfig(ID);
        manager = new GraveManager(context);
        manager.loadConfig(cfg);
        if (!"off".equals(manager.mode())) {
            context.registerListener(manager);
            manager.startTasks();
            manager.loadAll();
        }
        context.registerCommand(new GravesCommand());
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.stopTasks();
            org.bukkit.event.HandlerList.unregisterAll(manager);
            manager = null;
        }
        ctx = null;
    }

    public GraveManager manager() {
        return manager;
    }

    private Player findPlayer(String name) {
        Player direct = Bukkit.getPlayerExact(name);
        if (direct != null) {
            return direct;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(name.toLowerCase(Locale.ROOT))) {
                return p;
            }
        }
        return null;
    }

    private class GravesCommand implements AdminCommand {
        @Override
        public String name() {
            return "graves";
        }

        @Override
        public String usage() {
            return "[list|view|tp|restore|gui]";
        }

        @Override
        public String description() {
            return "Manage player graves";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            Player player = sender instanceof Player p ? p : null;
            String action = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
            if (player == null) {
                return true;
            }
            switch (action) {
                case "list" -> {
                    List<GraveManager.GraveSession> graves = manager.sessions().stream()
                            .filter(s -> s.record().ownerUuid().equals(player.getUniqueId()))
                            .toList();
                    if (graves.isEmpty()) {
                        player.sendMessage(ctx.i18n().msg("grave.list-empty"));
                    } else {
                        player.sendMessage(ctx.i18n().msg("grave.list-header"));
                        for (GraveManager.GraveSession s : graves) {
                            var r = s.record();
                            player.sendMessage(ctx.i18n().msg("grave.list-entry",
                                    com.shanbase.adminutilz.core.I18nImpl.placeholder("id", r.id().toString().substring(0, 8)),
                                    com.shanbase.adminutilz.core.I18nImpl.placeholder("world", r.world()),
                                    com.shanbase.adminutilz.core.I18nImpl.placeholder("items", String.valueOf(r.items().size())),
                                    com.shanbase.adminutilz.core.I18nImpl.placeholder("claimed", String.valueOf(r.claimed()))));
                        }
                    }
                }
                case "tp" -> {
                    GraveManager.GraveSession target = findSession(player, args);
                    if (target == null) {
                        return true;
                    }
                    var r = target.record();
                    World world = Bukkit.getWorld(r.world());
                    if (world == null) {
                        player.sendMessage(ctx.i18n().msg("grave.world-missing"));
                        return true;
                    }
                    player.teleport(new Location(world, r.x(), r.y() + 1, r.z(), r.yaw(), r.pitch()));
                    player.sendMessage(ctx.i18n().msg("grave.teleported"));
                }
                case "restore" -> {
                    GraveManager.GraveSession target = findSession(player, args);
                    if (target != null) {
                        manager.restore(player, target.record());
                    }
                }
                case "view" -> {
                    GraveManager.GraveSession target = findSession(player, args);
                    if (target != null) {
                        var r = target.record();
                        player.sendMessage(ctx.i18n().msg("grave.info",
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("player", r.ownerName()),
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("world", r.world()),
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("x", String.format(Locale.ROOT, "%.1f", r.x())),
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("y", String.format(Locale.ROOT, "%.1f", r.y())),
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("z", String.format(Locale.ROOT, "%.1f", r.z())),
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("items", String.valueOf(r.items().size())),
                                com.shanbase.adminutilz.core.I18nImpl.placeholder("xp", String.valueOf(r.experience()))));
                    }
                }
                case "gui" -> {
                    var graveGui = ctx.integration(com.shanbase.adminutilz.api.integration.GraveGui.class);
                    if (graveGui != null) {
                        graveGui.open(player);
                    } else {
                        player.sendMessage(ctx.i18n().msg("grave.gui-unavailable"));
                    }
                }
                default -> player.sendMessage(ctx.i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au graves " + usage())));
            }
            return true;
        }

        private GraveManager.GraveSession findSession(Player player, String[] args) {
            List<GraveManager.GraveSession> graves = manager.sessions().stream()
                    .filter(s -> s.record().ownerUuid().equals(player.getUniqueId()))
                    .toList();
            if (graves.isEmpty()) {
                player.sendMessage(ctx.i18n().msg("grave.list-empty"));
                return null;
            }
            int index = 0;
            if (args.length >= 2) {
                try {
                    index = Integer.parseInt(args[1]) - 1;
                } catch (NumberFormatException e) {
                    for (GraveManager.GraveSession s : graves) {
                        if (s.record().id().toString().startsWith(args[1])) {
                            return s;
                        }
                    }
                    player.sendMessage(ctx.i18n().msg("grave.not-found"));
                    return null;
                }
            }
            if (index < 0 || index >= graves.size()) {
                player.sendMessage(ctx.i18n().msg("grave.not-found"));
                return null;
            }
            return graves.get(index);
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return List.of("list", "view", "tp", "restore", "gui").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            if (args.length == 1 && sender instanceof Player p) {
                List<String> out = new java.util.ArrayList<>();
                int i = 1;
                for (var s : manager.sessions()) {
                    if (s.record().ownerUuid().equals(p.getUniqueId())) {
                        out.add(String.valueOf(i) + " - " + s.record().world());
                        i++;
                    }
                }
                return out.stream().filter(s -> s.toLowerCase(Locale.ROOT).contains(partial.toLowerCase(Locale.ROOT))).toList();
            }
            return List.of();
        }
    }
}
