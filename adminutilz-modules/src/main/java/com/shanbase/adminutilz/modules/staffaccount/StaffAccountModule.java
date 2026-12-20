package com.shanbase.adminutilz.modules.staffaccount;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.command.AdminCommand;
import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public class StaffAccountModule implements AdminModule {
    public static final String ID = "staff-account";

    private AdminContext ctx;
    private StaffAccountManager manager;
    private StaffAccountListener listener;
    private BukkitTask reminderTask;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Staff Account";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        var cfg = context.moduleConfig(ID);
        manager = new StaffAccountManager(context);
        manager.loadConfig(cfg);
        listener = new StaffAccountListener(this, manager);
        listener.configure(cfg);
        context.registerListener(listener);
        context.registerIntegration(StaffModeQuery.class, manager);
        context.registerCommand(new StaffCommand());
        context.registerCommand(new BackCommand());
        context.registerCommand(new ExemptCommand());
        int interval = Math.max(10, manager.reminderTicks());
        reminderTask = Bukkit.getScheduler().runTaskTimer(context.plugin(), () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (manager.isStaffMode(player.getUniqueId())) {
                    manager.sendReminder(player);
                }
            }
        }, interval, interval);
    }

    @Override
    public void onDisable() {
        if (reminderTask != null) {
            reminderTask.cancel();
            reminderTask = null;
        }
        if (listener != null) {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            listener = null;
        }
        if (manager != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                manager.unloadPlayer(player);
            }
            manager = null;
        }
        ctx = null;
    }

    public StaffAccountManager manager() {
        return manager;
    }

    private AdminContext context() {
        return ctx;
    }

    public com.shanbase.adminutilz.api.I18n i18n() {
        return ctx.i18n();
    }

    private class StaffCommand implements AdminCommand {
        @Override
        public String name() {
            return "staff";
        }

        @Override
        public String usage() {
            return "";
        }

        @Override
        public String description() {
            return "Toggle staff mode";
        }

        @Override
        public String permission() {
            return "adminutilz.staffaccount";
        }

        @Override
        public boolean playerOnly() {
            return true;
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            manager.toggle((Player) sender);
            return true;
        }
    }

    private class BackCommand implements AdminCommand {
        @Override
        public String name() {
            return "back";
        }

        @Override
        public String usage() {
            return "";
        }

        @Override
        public String description() {
            return "Return to previous location or exit staff mode";
        }

        @Override
        public String permission() {
            return "adminutilz.back";
        }

        @Override
        public boolean playerOnly() {
            return true;
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            manager.back((Player) sender);
            return true;
        }
    }

    private class ExemptCommand implements AdminCommand {
        @Override
        public String name() {
            return "exempt";
        }

        @Override
        public String usage() {
            return "<add|remove|list> [command]";
        }

        @Override
        public String description() {
            return "Manage staff-only command exemptions";
        }

        @Override
        public String permission() {
            return "adminutilz.exempt";
        }

        @Override
        public boolean playerOnly() {
            return true;
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            Player player = (Player) sender;
            if (args.length == 0) {
                player.sendMessage(i18n().msg("general.usage", placeholder("usage", "/au exempt " + usage())));
                return true;
            }
            String action = args[0].toLowerCase();
            switch (action) {
                case "add" -> {
                    if (args.length < 2) {
                        player.sendMessage(i18n().msg("general.usage", placeholder("usage", "/au exempt add <command>")));
                        return true;
                    }
                    manager.addExempt(player, args[1]);
                    player.sendMessage(i18n().msg("staff.exempt-added", placeholder("command", args[1])));
                }
                case "remove" -> {
                    if (args.length < 2) {
                        player.sendMessage(i18n().msg("general.usage", placeholder("usage", "/au exempt remove <command>")));
                        return true;
                    }
                    manager.removeExempt(player, args[1]);
                    player.sendMessage(i18n().msg("staff.exempt-removed", placeholder("command", args[1])));
                }
                case "list" -> {
                    List<String> list = manager.exemptList(player);
                    player.sendMessage(i18n().msg("staff.exempt-list",
                            placeholder("commands", list.isEmpty() ? "none" : String.join(", ", list))));
                }
                default -> player.sendMessage(i18n().msg("general.usage", placeholder("usage", "/au exempt <add|remove|list> [command]")));
            }
            return true;
        }

        private net.kyori.adventure.text.minimessage.tag.resolver.TagResolver placeholder(String k, String v) {
            return com.shanbase.adminutilz.core.I18nImpl.placeholder(k, v);
        }
    }

    private static net.kyori.adventure.text.minimessage.tag.resolver.TagResolver placeholder(String k, String v) {
        return com.shanbase.adminutilz.core.I18nImpl.placeholder(k, v);
    }
}
