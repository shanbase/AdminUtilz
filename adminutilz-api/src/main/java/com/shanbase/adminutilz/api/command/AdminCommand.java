package com.shanbase.adminutilz.api.command;

import java.util.List;
import org.bukkit.command.CommandSender;

public interface AdminCommand {
    String name();

    String usage();

    String description();

    String permission();

    default boolean playerOnly() {
        return false;
    }

    boolean execute(CommandSender sender, String[] args);

    default List<String> suggest(CommandSender sender, String[] args, String partial) {
        return List.of();
    }
}
