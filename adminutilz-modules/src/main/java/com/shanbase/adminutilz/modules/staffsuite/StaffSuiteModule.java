package com.shanbase.adminutilz.modules.staffsuite;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.command.AdminCommand;
import com.shanbase.adminutilz.api.util.AsyncExecutor;
import com.shanbase.adminutilz.core.CommandRegistry;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class StaffSuiteModule implements AdminModule {
    public static final String ID = "staff-suite";

    private AdminContext ctx;
    private VanishManager vanish;
    private FreezeManager freeze;
    private StaffSuiteListener listener;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Staff Suite";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        var cfg = context.moduleConfig(ID);
        vanish = new VanishManager(context);
        vanish.loadConfig(cfg);
        freeze = new FreezeManager(context);
        listener = new StaffSuiteListener(this, vanish, freeze);
        context.registerListener(listener);
        context.registerCommand(new VanishCommand());
        context.registerCommand(new FreezeCommand());
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            listener = null;
        }
        if (vanish != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (vanish.isVanished(player.getUniqueId())) {
                    vanish.unvanish(player);
                }
            }
            vanish = null;
        }
        if (freeze != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (freeze.isFrozen(player.getUniqueId())) {
                    freeze.unfreeze(player);
                }
            }
            freeze = null;
        }
        ctx = null;
    }

    public VanishManager vanish() {
        return vanish;
    }

    public FreezeManager freeze() {
        return freeze;
    }

    public com.shanbase.adminutilz.api.I18n i18n() {
        return ctx.i18n();
    }

    private static Player findPlayer(String name) {
        Player direct = Bukkit.getPlayerExact(name);
        if (direct != null) {
            return direct;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(name.toLowerCase(Locale.ROOT))) {
                return player;
            }
        }
        return null;
    }

    private class VanishCommand implements AdminCommand {
        @Override
        public String name() {
            return "vanish";
        }

        @Override
        public String usage() {
            return "[on|off|leave|invisible|mode]";
        }

        @Override
        public String description() {
            return "Toggle vanish";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean playerOnly() {
            return true;
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            Player player = (Player) sender;
            if (!ctx.moduleConfig(ID).getBoolean("vanish.enabled", true)) {
                player.sendMessage(i18n().msg("general.feature-disabled"));
                return true;
            }
            if (args.length == 0) {
                vanish.toggle(player);
                return true;
            }
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "on", "enable" -> vanish.vanish(player, "invisible");
                case "off", "disable" -> vanish.unvanish(player);
                case "leave" -> vanish.vanish(player, "leave");
                case "invisible" -> vanish.vanish(player, "invisible");
                case "mode" -> player.sendMessage(i18n().msg("vanish.mode",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("mode",
                                vanish.mode(player.getUniqueId()) == null ? "off"
                                        : vanish.mode(player.getUniqueId()))));
                default -> player.sendMessage(i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au vanish " + usage())));
            }
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return List.of("on", "off", "leave", "invisible", "mode").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            return List.of();
        }
    }

    private class FreezeCommand implements AdminCommand {
        @Override
        public String name() {
            return "freeze";
        }

        @Override
        public String usage() {
            return "<player> [on|off]";
        }

        @Override
        public String description() {
            return "Freeze a player";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            Player player = (Player) sender;
            if (!ctx.moduleConfig(ID).getBoolean("freeze.enabled", true)) {
                player.sendMessage(i18n().msg("general.feature-disabled"));
                return true;
            }
            if (args.length == 0) {
                player.sendMessage(i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au freeze " + usage())));
                return true;
            }
            Player target = findPlayer(args[0]);
            if (target == null) {
                player.sendMessage(i18n().msg("general.player-not-found",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("player", args[0])));
                return true;
            }
            boolean on;
            if (args.length >= 2) {
                on = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
                if (args[1].equalsIgnoreCase("off") || args[1].equalsIgnoreCase("false")) {
                    on = false;
                } else if (!args[1].equalsIgnoreCase("on") && !args[1].equalsIgnoreCase("true")) {
                    on = !freeze.isFrozen(target.getUniqueId());
                }
            } else {
                on = !freeze.isFrozen(target.getUniqueId());
            }
            if (on) {
                freeze.freeze(target);
            } else {
                freeze.unfreeze(target);
            }
            player.sendMessage(i18n().msg(on ? "freeze.froze-other" : "freeze.unfroze-other",
                    com.shanbase.adminutilz.core.I18nImpl.placeholder("player", target.getName())));
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return CommandRegistry.onlinePlayerNames(partial);
            }
            if (args.length == 1) {
                return List.of("on", "off").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            return List.of();
        }
    }
}
