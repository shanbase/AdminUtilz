package com.shanbase.adminutilz.modules.panic;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.model.PanicState;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class PanicManager {
    private final AdminContext ctx;
    private volatile PanicState state = PanicState.inactive();

    private boolean blockJoins = true;
    private boolean blockChat = true;
    private boolean blockCommands = true;
    private boolean blockInteractions = true;
    private String title;
    private String subtitle;
    private String broadcast;
    private String kickMessage;
    private List<String> commands = List.of();
    private boolean kickPlayers;

    public PanicManager(AdminContext ctx) {
        this.ctx = ctx;
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        blockJoins = cfg.getBoolean("defaults.block-joins", true);
        blockChat = cfg.getBoolean("defaults.block-chat", true);
        blockCommands = cfg.getBoolean("defaults.block-commands", true);
        blockInteractions = cfg.getBoolean("defaults.block-interactions", true);
        title = cfg.getString("defaults.title", "<red>LOCKDOWN");
        subtitle = cfg.getString("defaults.subtitle", "<gray>Server is in panic mode");
        broadcast = cfg.getString("defaults.broadcast", "<red><bold>LOCKDOWN</bold> <gray>The server is now in panic mode.");
        kickMessage = cfg.getString("defaults.kick-message", "<red>Server is in lockdown.");
        commands = cfg.getStringList("defaults.commands");
        kickPlayers = cfg.getBoolean("defaults.kick-players", false);
    }

    public PanicState state() {
        return state;
    }

    public boolean isActive() {
        return state.active();
    }

    public void load() {
        ctx.storage().panicState().thenAccept(s -> {
            state = s == null ? PanicState.inactive() : s;
            if (state.active()) {
                Bukkit.getScheduler().runTask(ctx.plugin(), this::enforceRestrictions);
            }
        });
    }

    public void activate(String actor) {
        state = new PanicState(true, actor, System.currentTimeMillis(),
                blockJoins, blockChat, blockCommands, blockInteractions,
                title, subtitle, broadcast, kickMessage, commands);
        ctx.storage().savePanicState(state);
        net.kyori.adventure.text.minimessage.MiniMessage mm = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage();
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            if (broadcast != null && !broadcast.isEmpty()) {
                Bukkit.broadcast(mm.deserialize(broadcast));
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.hasPermission("adminutilz.panic.bypass")) {
                    continue;
                }
                if (title != null) {
                    player.showTitle(net.kyori.adventure.title.Title.title(
                            mm.deserialize(title), mm.deserialize(subtitle == null ? "" : subtitle)));
                }
                if (kickPlayers) {
                    player.kick(mm.deserialize(kickMessage == null ? "Lockdown" : kickMessage));
                }
            }
            for (String command : commands) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
        });
        ctx.storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                System.currentTimeMillis(), null, actor, "panic-on", "server", null));
    }

    public void deactivate(String actor) {
        state = PanicState.inactive();
        ctx.storage().savePanicState(state);
        Bukkit.getScheduler().runTask(ctx.plugin(), () ->
                Bukkit.broadcast(ctx.i18n().msg("panic.broadcast-off")));

        ctx.storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                System.currentTimeMillis(), null, actor, "panic-off", "server", null));
    }

    private void enforceRestrictions() {
        if (!state.blockJoins()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.hasPermission("adminutilz.panic.bypass")) {
                player.kick(ctx.i18n().msg("panic.kick"));
            }
        }
    }

    public boolean canChat(Player player) {
        return !state.active() || !state.blockChat() || player.hasPermission("adminutilz.panic.bypass");
    }

    public boolean canCommand(Player player, String command) {
        if (!state.active() || !state.blockCommands()) {
            return true;
        }
        if (player.hasPermission("adminutilz.panic.bypass")) {
            return true;
        }
        return command.equalsIgnoreCase("au") || command.equalsIgnoreCase("adminutilz")
                || command.equalsIgnoreCase("adminu");
    }

    public boolean canInteract(Player player) {
        return !state.active() || !state.blockInteractions()
                || player.hasPermission("adminutilz.panic.bypass");
    }

    public boolean canJoin(Player player) {
        return !state.active() || !state.blockJoins() || player.hasPermission("adminutilz.panic.bypass");
    }
}
