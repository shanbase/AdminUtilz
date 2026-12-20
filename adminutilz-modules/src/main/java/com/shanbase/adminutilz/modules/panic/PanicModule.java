package com.shanbase.adminutilz.modules.panic;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.command.AdminCommand;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PanicModule implements AdminModule {
    public static final String ID = "panic";

    private AdminContext ctx;
    private PanicManager manager;
    private PanicListener listener;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Panic / Lockdown";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        manager = new PanicManager(context);
        manager.loadConfig(context.moduleConfig(ID));
        listener = new PanicListener(manager);
        context.registerListener(listener);
        context.registerCommand(new PanicCommand());
        manager.load();
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            listener = null;
        }
        manager = null;
        ctx = null;
    }

    public PanicManager manager() {
        return manager;
    }

    private class PanicCommand implements AdminCommand {
        @Override
        public String name() {
            return "panic";
        }

        @Override
        public String usage() {
            return "[on|off|status]";
        }

        @Override
        public String description() {
            return "Toggle panic lockdown mode";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
            String actor = sender.getName();
            switch (action) {
                case "on", "enable" -> {
                    manager.activate(actor);
                    sender.sendMessage(ctx.i18n().msg("panic.activated"));
                }
                case "off", "disable" -> {
                    manager.deactivate(actor);
                    sender.sendMessage(ctx.i18n().msg("panic.deactivated"));
                }
                case "status" -> sender.sendMessage(ctx.i18n().msg(
                        manager.isActive() ? "panic.status-on" : "panic.status-off"));
                default -> sender.sendMessage(ctx.i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au panic " + usage())));
            }
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return List.of("on", "off", "status").stream()
                        .filter(s -> s.startsWith(partial.toLowerCase(Locale.ROOT))).toList();
            }
            return List.of();
        }
    }
}
