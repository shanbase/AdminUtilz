package com.shanbase.adminutilz.paper.integrations;

import com.shanbase.adminutilz.core.AdminUtilzCore;
import com.shanbase.adminutilz.paper.AdminUtilzPlugin;
import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class PlaceholderApiHook {
    private final AdminUtilzPlugin plugin;
    private final AdminUtilzCore core;

    public PlaceholderApiHook(AdminUtilzPlugin plugin, AdminUtilzCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    public void register() {
        new Expansion(plugin, core).register();
    }

    private static final class Expansion extends PlaceholderExpansion {
        private final AdminUtilzPlugin plugin;
        private final AdminUtilzCore core;

        Expansion(AdminUtilzPlugin plugin, AdminUtilzCore core) {
            this.plugin = plugin;
            this.core = core;
        }

        @Override
        public String getIdentifier() {
            return "adminutilz";
        }

        @Override
        public String getAuthor() {
            return "shanbase";
        }

        @Override
        public String getVersion() {
            return plugin.getDescription().getVersion();
        }

        @Override
        public String onPlaceholderRequest(Player viewer, String params) {
            if (viewer == null) {
                return "";
            }
            OfflinePlayer target = viewer;
            String p = params.toLowerCase(Locale.ROOT);
            switch (p) {
                case "ip" -> {
                    if (!viewer.hasPermission("adminutilz.admin")) {
                        return "hidden";
                    }
                    Player online = target.getPlayer();
                    if (online == null) {
                        return "offline";
                    }
                    return online.getAddress() == null ? "unknown" : online.getAddress().getAddress().getHostAddress();
                }
                case "country", "city" -> {
                    if (!core.moduleEnabled("security")) {
                        return "";
                    }
                    var module = plugin.module("security");
                    if (!(module instanceof com.shanbase.adminutilz.modules.security.SecurityModule sm)) {
                        return "";
                    }
                    String ip = ipOf(target);
                    if (ip == null) {
                        return "";
                    }
                    var info = sm.resolveIpInfo(ip);
                    if (info == null) {
                        return "";
                    }
                    return "country".equals(p) ? nullToEmpty(info.country()) : nullToEmpty(info.city());
                }
                case "combat_active", "combat_time", "pvp_cooldown" -> {
                    var combat = plugin.module("combat");
                    if (!(combat instanceof com.shanbase.adminutilz.modules.combat.CombatModule cm)
                            || cm.tags() == null) {
                        return p.equals("combat_active") ? "false" : "0";
                    }
                    var tags = cm.tags();
                    boolean tagged = tags.isTagged(target.getUniqueId());
                    switch (p) {
                        case "combat_active" -> {
                            return String.valueOf(tagged);
                        }
                        case "combat_time" -> {
                            return tagged ? String.valueOf(tags.remainingMillis(target.getUniqueId()) / 1000) : "0";
                        }
                        default -> {
                            return "0";
                        }
                    }
                }
                default -> {
                    return null;
                }
            }
        }

        private String ipOf(OfflinePlayer target) {
            Player online = target.getPlayer();
            if (online != null && online.getAddress() != null) {
                return online.getAddress().getAddress().getHostAddress();
            }
            return null;
        }

        private String nullToEmpty(String s) {
            return s == null ? "" : s;
        }
    }
}
