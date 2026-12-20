package com.shanbase.adminutilz.paper.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.shanbase.adminutilz.paper.AdminUtilzPlugin;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.CommandSender;

public final class AdminuCommands {
    private AdminuCommands() {
    }

    public static void register(AdminUtilzPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var registrar = event.registrar();
            LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("au")
                    .executes(ctx -> {
                        PaperCommands.help(plugin, ctx.getSource().getSender());
                        return 1;
                    })
                    .then(Commands.argument("args", StringArgumentType.greedyString())
                            .suggests((ctx, builder) -> suggest(plugin, ctx, builder))
                            .executes(ctx -> {
                                String raw = StringArgumentType.getString(ctx, "args");
                                String[] parts = raw.trim().isEmpty() ? new String[0] : raw.trim().split("\\s+");
                                return PaperCommands.dispatch(plugin, ctx.getSource().getSender(), parts) ? 1 : 0;
                            }));
            registrar.register(plugin.getPluginMeta(), root.build(), "AdminUtilz commands",
                    java.util.List.of("adminutilz", "adminu"));
            for (String shortcut : PaperCommands.SHORTCUTS.keySet()) {
                LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(shortcut)
                        .executes(ctx -> PaperCommands.dispatchShortcut(plugin, shortcut, ctx.getSource().getSender(), new String[0]) ? 1 : 0)
                        .then(Commands.argument("args", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> suggestShortcut(plugin, shortcut, ctx, builder))
                                .executes(ctx -> {
                                    String raw = StringArgumentType.getString(ctx, "args");
                                    String[] parts = raw.trim().isEmpty() ? new String[0] : raw.trim().split("\\s+");
                                    return PaperCommands.dispatchShortcut(plugin, shortcut, ctx.getSource().getSender(), parts) ? 1 : 0;
                                }));
                registrar.register(plugin.getPluginMeta(), node.build(), "AdminUtilz shortcut",
                        java.util.List.of());
            }
        });
    }

    private static CompletableFuture<Suggestions> suggest(AdminUtilzPlugin plugin,
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        if (ctx.getNodes().size() <= 2 && !remaining.contains(" ")) {
            String partial = remaining.toLowerCase(Locale.ROOT);
            for (String name : PaperCommands.knownCommands(plugin)) {
                if (name.toLowerCase(Locale.ROOT).startsWith(partial)) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        }
        String full = "/au " + remaining;
        List<String> completions = plugin.core().commands().suggest(ctx.getSource().getSender(),
                remaining.isEmpty() ? "" : remaining);
        for (String c : completions) {
            builder.suggest(c);
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestShortcut(AdminUtilzPlugin plugin, String shortcut,
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        String[] parts = remaining.trim().isEmpty() ? new String[0] : remaining.trim().split("\\s+");
        String[] mapped = PaperCommands.SHORTCUTS.get(shortcut);
        String[] args = new String[mapped.length + parts.length];
        System.arraycopy(mapped, 0, args, 0, mapped.length);
        System.arraycopy(parts, 0, args, mapped.length, parts.length);
        List<String> completions = plugin.core().commands().suggest(ctx.getSource().getSender(),
                String.join(" ", args));
        for (String c : completions) {
            String stripped = c.startsWith(mapped[0]) ? c.substring(mapped[0].length()).trim() : c;
            if (!stripped.isEmpty()) {
                builder.suggest(stripped);
            }
        }
        return builder.buildFuture();
    }

    public static CommandSender sender(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getSender();
    }
}
