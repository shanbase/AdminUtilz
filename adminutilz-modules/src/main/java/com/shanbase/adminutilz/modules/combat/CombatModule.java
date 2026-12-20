package com.shanbase.adminutilz.modules.combat;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.integration.CombatTagQuery;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public class CombatModule implements AdminModule {
    public static final String ID = "combat";

    private AdminContext ctx;
    private CombatTagManager tags;
    private CombatListener listener;
    private CombatLogManager logManager;
    private BukkitTask tickTask;
    private BukkitTask countdownTask;
    private boolean countdownActionBar = true;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Combat Protection";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        var cfg = context.moduleConfig(ID);
        countdownActionBar = cfg.getBoolean("combat-tag.countdown-actionbar", true);
        tags = new CombatTagManager();
        listener = new CombatListener(this, tags);
        listener.loadConfig(cfg);
        logManager = new CombatLogManager(context, tags);
        logManager.loadConfig(cfg);
        context.registerListener(listener);
        context.registerListener(logManager);
        context.registerIntegration(CombatTagQuery.class, tags);
        tickTask = Bukkit.getScheduler().runTaskTimer(context.plugin(), listener::tick, 20L, 20L);
        countdownTask = Bukkit.getScheduler().runTaskTimer(context.plugin(), this::countdown, 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }
        if (listener != null) {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            listener = null;
        }
        if (logManager != null) {
            org.bukkit.event.HandlerList.unregisterAll(logManager);
            logManager = null;
        }
        if (tags != null) {
            for (UUID uuid : tags.taggedPlayers()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    listener.clearFakeHealth(player);
                }
            }
            tags = null;
        }
        ctx = null;
    }

    private void countdown() {
        if (!countdownActionBar || tags == null) {
            return;
        }
        for (UUID uuid : tags.taggedPlayers()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                continue;
            }
            long remaining = tags.remainingMillis(uuid);
            if (remaining <= 0) {
                continue;
            }
            int seconds = (int) Math.ceil(remaining / 1000.0);
            player.sendActionBar(ctx.i18n().msg("combat.countdown",
                    com.shanbase.adminutilz.core.I18nImpl.placeholder("seconds", String.valueOf(seconds))));
        }
        for (UUID uuid : new java.util.ArrayList<>(tags.taggedPlayers())) {
            if (!tags.isTagged(uuid)) {
                onTagExpired(uuid);
            }
        }
    }

    private void onTagExpired(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) {
            return;
        }
        if (listener != null && listener.postCombatCooldown()) {
            tags.startCooldown(uuid, listener.cooldownMillis());
        }
        if (listener != null) {
            listener.clearFakeHealth(player);
        }
        player.sendMessage(ctx.i18n().msg("combat.tag-ended"));
    }

    public void onCombatLogout(Player player) {
        if (logManager != null) {
            logManager.onCombatLogout(player);
        }
    }

    public CombatTagManager tags() {
        return tags;
    }

    public AdminContext context() {
        return ctx;
    }
}
