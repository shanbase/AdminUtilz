package com.shanbase.adminutilz.core;

import com.shanbase.adminutilz.api.command.AdminCommand;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class CommandRegistry {
    public static final String DEFAULT_PERMISSION = "adminutilz.command";

    private final Map<String, AdminCommand> commands = new LinkedHashMap<>();
    private String fallback;

    public void register(AdminCommand command) {
        commands.put(command.name().toLowerCase(Locale.ROOT), command);
    }

    public void unregister(String name) {
        commands.remove(name.toLowerCase(Locale.ROOT));
    }

    public void setFallback(String name) {
        this.fallback = name == null ? null : name.toLowerCase(Locale.ROOT);
    }

    public AdminCommand get(String name) {
        return commands.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<AdminCommand> commands() {
        return commands.values();
    }

    public boolean dispatch(CommandSender sender, String[] args) {
        if (args.length == 0) {
            return false;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        AdminCommand command = commands.get(name);
        String[] rest = new String[args.length - 1];
        System.arraycopy(args, 1, rest, 0, rest.length);
        if (command == null && fallback != null && !name.equals(fallback)) {
            AdminCommand fallbackCommand = commands.get(fallback);
            if (fallbackCommand != null && hasPermission(sender, fallbackCommand)) {
                return fallbackCommand.execute(sender, args);
            }
            return false;
        }
        if (command == null) {
            return false;
        }
        if (!hasPermission(sender, command)) {
            return true;
        }
        if (command.playerOnly() && !(sender instanceof Player)) {
            return true;
        }
        try {
            return command.execute(sender, rest);
        } catch (Exception e) {
            sender.sendMessage("<red>Command error: " + e.getMessage());
            return true;
        }
    }

    public List<String> suggest(CommandSender sender, String remaining) {
        String trimmed = remaining == null ? "" : remaining;
        boolean trailingSpace = trimmed.endsWith(" ");
        String[] tokens = trimmed.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            tokens = new String[0];
        }
        if (tokens.length <= 1 && !trailingSpace) {
            String partial = tokens.length == 1 ? tokens[0] : "";
            List<String> out = new ArrayList<>();
            for (AdminCommand command : commands.values()) {
                if (!command.name().startsWith(partial.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                if (!hasPermission(sender, command)) {
                    continue;
                }
                out.add(command.name());
            }
            if (fallback != null && hasPermission(sender, commands.get(fallback))) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase(Locale.ROOT).startsWith(partial.toLowerCase(Locale.ROOT))
                            && !out.contains(player.getName())) {
                        out.add(player.getName());
                    }
                }
            }
            return out;
        }
        String name = tokens[0].toLowerCase(Locale.ROOT);
        AdminCommand command = commands.get(name);
        if (command == null || !hasPermission(sender, command)) {
            return List.of();
        }
        int argCount = trailingSpace ? tokens.length - 1 : tokens.length - 1;
        String[] args = new String[Math.max(0, argCount)];
        for (int i = 0; i < args.length; i++) {
            args[i] = tokens[i + 1];
        }
        String partial = trailingSpace ? "" : tokens[tokens.length - 1];
        if (!trailingSpace && tokens.length > 1) {
            args = new String[tokens.length - 2];
            for (int i = 0; i < args.length; i++) {
                args[i] = tokens[i + 1];
            }
        }
        List<String> completions = new ArrayList<>();
        try {
            completions.addAll(command.suggest(sender, args, partial));
        } catch (Exception ignored) {
        }
        List<String> full = new ArrayList<>(completions.size());
        StringBuilder base = new StringBuilder(name);
        for (String arg : args) {
            base.append(' ').append(arg);
        }
        String baseStr = base.toString();
        for (String completion : completions) {
            full.add(baseStr.isEmpty() ? completion : baseStr + " " + completion);
        }
        return full;
    }

    public static boolean hasPermission(CommandSender sender, AdminCommand command) {
        String permission = command.permission() == null ? DEFAULT_PERMISSION : command.permission();
        return permission.isEmpty() || sender.hasPermission(permission);
    }

    public static List<String> onlinePlayerNames(String partial) {
        String p = partial == null ? "" : partial.toLowerCase(Locale.ROOT);
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(p)) {
                names.add(player.getName());
            }
        }
        return names;
    }
}
