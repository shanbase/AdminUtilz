package com.shanbase.adminutilz.modules.security;

import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.IpRiskProvider;
import com.shanbase.adminutilz.api.command.AdminCommand;
import com.shanbase.adminutilz.api.integration.AlertSink;
import com.shanbase.adminutilz.api.model.IpInfo;
import com.shanbase.adminutilz.api.model.IpRecord;
import com.shanbase.adminutilz.api.util.TtlCache;
import com.shanbase.adminutilz.core.CommandRegistry;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class SecurityModule implements AdminModule {
    public static final String ID = "security";

    private AdminContext ctx;
    private SecurityListener listener;
    private TtlCache<String, IpInfo> riskCache;
    private IpRiskProvider provider;

    private boolean vpnCheck;
    private boolean geoIp;
    private boolean altLimit;
    private int altMaxIp = 3;
    private int altMaxSubnet = 5;
    private String vpnAction = "flag";
    private long cacheTtlSeconds = 3600;
    private Set<String> countryWhitelist = Set.of();
    private Set<String> countryBlacklist = Set.of();
    private boolean failClosed;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Security";
    }

    @Override
    public void onEnable(AdminContext context) {
        this.ctx = context;
        var cfg = context.moduleConfig(ID);
        vpnCheck = cfg.getBoolean("vpn-check.enabled", false);
        geoIp = cfg.getBoolean("geoip.enabled", false);
        altLimit = cfg.getBoolean("alt-limit.enabled", false);
        altMaxIp = cfg.getInt("alt-limit.max-per-ip", 3);
        altMaxSubnet = cfg.getInt("alt-limit.max-per-subnet", 5);
        vpnAction = cfg.getString("vpn-check.action", "flag");
        failClosed = "closed".equalsIgnoreCase(cfg.getString("vpn-check.fail-policy", "open"));
        cacheTtlSeconds = cfg.getLong("cache.ttl-seconds", 3600);
        countryWhitelist = Set.copyOf(cfg.getStringList("geoip.country-whitelist").stream()
                .map(s -> s.toUpperCase(Locale.ROOT)).toList());
        countryBlacklist = Set.copyOf(cfg.getStringList("geoip.country-blacklist").stream()
                .map(s -> s.toUpperCase(Locale.ROOT)).toList());
        String apiKey = cfg.getString("vpn-check.api-key", "");
        String endpoint = cfg.getString("vpn-check.endpoint", "");
        boolean proxyCheck = !apiKey.isEmpty() || endpoint.contains("proxycheck");
        provider = (vpnCheck || geoIp)
                ? new HttpIpRiskProvider(apiKey, endpoint, proxyCheck, context.logger())
                : IpRiskProvider.NOOP;
        riskCache = new TtlCache<>(Math.max(60, cacheTtlSeconds) * 1000L);
        listener = new SecurityListener(this);
        context.registerListener(listener);
        context.registerCommand(new LookupCommand());
        context.logger().info("Security module enabled (vpn-check=" + vpnCheck
                + ", geoip=" + geoIp + ", alt-limit=" + altLimit + ")");
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            listener = null;
        }
        if (riskCache != null) {
            riskCache.clear();
            riskCache = null;
        }
        ctx = null;
    }

    public AdminContext context() {
        return ctx;
    }

    public boolean vpnCheckEnabled() {
        return vpnCheck;
    }

    public boolean geoIpEnabled() {
        return geoIp;
    }

    public boolean altLimitEnabled() {
        return altLimit;
    }

    public int altMaxIp() {
        return altMaxIp;
    }

    public int altMaxSubnet() {
        return altMaxSubnet;
    }

    public String vpnAction() {
        return vpnAction;
    }

    public boolean failClosed() {
        return failClosed;
    }

    public boolean countryAllowed(String countryCode) {
        if (countryCode == null) {
            return true;
        }
        String code = countryCode.toUpperCase(Locale.ROOT);
        if (!countryBlacklist.isEmpty() && countryBlacklist.contains(code)) {
            return false;
        }
        return countryWhitelist.isEmpty() || countryWhitelist.contains(code);
    }

    public IpRiskProvider provider() {
        return provider;
    }

    public TtlCache<String, IpInfo> riskCache() {
        return riskCache;
    }

    public AlertSink alerts() {
        if (ctx == null) {
            return AlertSink.NOOP;
        }
        AlertSink sink = ctx.integration(AlertSink.class);
        return sink == null ? AlertSink.NOOP : sink;
    }

    public IpInfo resolveIpInfo(String ip) {
        IpInfo cached = riskCache.get(ip);
        if (cached != null) {
            return cached;
        }
        try {
            IpInfo stored = ctx.storage().cachedIpInfo(ip).join();
            if (stored != null && System.currentTimeMillis() - stored.checkedAt() < cacheTtlSeconds * 1000L) {
                riskCache.put(ip, stored);
                return stored;
            }
        } catch (Exception ignored) {
        }
        IpInfo fresh = provider.assess(ip).join();
        if (fresh != null) {
            riskCache.put(ip, fresh);
            ctx.storage().cacheIpInfo(ip, fresh);
        }
        return fresh;
    }

    public java.util.concurrent.CompletableFuture<IpInfo> resolveIpInfoAsync(String ip) {
        IpInfo cached = riskCache.get(ip);
        if (cached != null) {
            return java.util.concurrent.CompletableFuture.completedFuture(cached);
        }
        return ctx.storage().cachedIpInfo(ip).thenCompose(stored -> {
            if (stored != null && System.currentTimeMillis() - stored.checkedAt() < cacheTtlSeconds * 1000L) {
                riskCache.put(ip, stored);
                return java.util.concurrent.CompletableFuture.completedFuture(stored);
            }
            return provider.assess(ip).thenApply(fresh -> {
                if (fresh != null) {
                    riskCache.put(ip, fresh);
                    ctx.storage().cacheIpInfo(ip, fresh);
                }
                return fresh;
            });
        });
    }

    public void audit(String action, Player actor, String target, String details) {
        ctx.storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                System.currentTimeMillis(), actor == null ? null : actor.getUniqueId(),
                actor == null ? "console" : actor.getName(), action, target, details));
    }

    public java.util.concurrent.CompletableFuture<List<Component>> lookupLines(Player viewer, String query) {
        Player target = Bukkit.getPlayerExact(query);
        UUID uuid = target != null ? target.getUniqueId() : null;
        String name = target != null ? target.getName() : query;
        if (uuid == null) {
            try {
                uuid = UUID.fromString(query);
            } catch (IllegalArgumentException ignored) {
            }
        }
        List<Component> lines = new java.util.ArrayList<>();
        if (uuid == null) {
            lines.add(ctx.i18n().msg("lookup.not-found",
                    I18nImpl.placeholder("query", query)));
            return java.util.concurrent.CompletableFuture.completedFuture(lines);
        }
        return ctx.storage().ipHistory(uuid).thenCombine(ctx.storage().alts(uuid), (history, alts) -> {
            lines.add(ctx.i18n().msg("lookup.header",
                    I18nImpl.placeholder("player", name)));
            for (IpRecord record : history) {
                IpInfo info = record.ip() == null ? null : resolveIpInfo(record.ip());
                lines.add(ctx.i18n().msg("lookup.entry",
                        I18nImpl.placeholder("ip", record.ip() == null ? "?" : record.ip()),
                        I18nImpl.placeholder("time", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm")
                                .format(new java.util.Date(record.timestamp()))),
                        I18nImpl.placeholder("geo", geoString(info)),
                        I18nImpl.placeholder("flags", flagsString(info))));
            }
            if (alts.isEmpty()) {
                lines.add(ctx.i18n().msg("lookup.no-alts"));
            } else {
                StringBuilder sb = new StringBuilder();
                for (UUID alt : alts) {
                    Player p = Bukkit.getPlayer(alt);
                    sb.append(p != null ? p.getName() : alt.toString()).append(", ");
                }
                lines.add(ctx.i18n().msg("lookup.alts",
                        I18nImpl.placeholder("alts", sb.substring(0, sb.length() - 2))));
            }
            return lines;
        }).exceptionally(t -> {
            lines.clear();
            lines.add(ctx.i18n().msg("lookup.error"));
            return lines;
        });
    }

    private String geoString(IpInfo info) {
        if (info == null) {
            return "unknown";
        }
        StringBuilder sb = new StringBuilder();
        if (info.city() != null) {
            sb.append(info.city()).append(", ");
        }
        if (info.country() != null) {
            sb.append(info.country());
        }
        return sb.length() == 0 ? "unknown" : sb.toString();
    }

    private String flagsString(IpInfo info) {
        if (info == null) {
            return "";
        }
        List<String> flags = new java.util.ArrayList<>();
        if (info.vpn()) {
            flags.add("VPN");
        }
        if (info.proxy()) {
            flags.add("proxy");
        }
        if (info.tor()) {
            flags.add("tor");
        }
        if (info.datacenter()) {
            flags.add("datacenter");
        }
        return String.join(",", flags);
    }

    private class LookupCommand implements AdminCommand {
        @Override
        public String name() {
            return "lookup";
        }

        @Override
        public String usage() {
            return "<player|ip>";
        }

        @Override
        public String description() {
            return "Look up player IP history and alts";
        }

        @Override
        public String permission() {
            return "adminutilz.command";
        }

        @Override
        public boolean execute(CommandSender sender, String[] args) {
            if (!(sender instanceof Player viewer)) {
                return true;
            }
            if (args.length == 0) {
                viewer.sendMessage(ctx.i18n().msg("general.usage",
                        com.shanbase.adminutilz.core.I18nImpl.placeholder("usage", "/au lookup " + usage())));
                return true;
            }
            lookupLines(viewer, args[0]).thenAccept(lines ->
                    Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                        for (Component line : lines) {
                            viewer.sendMessage(line);
                        }
                    }));
            return true;
        }

        @Override
        public List<String> suggest(CommandSender sender, String[] args, String partial) {
            if (args.length == 0) {
                return CommandRegistry.onlinePlayerNames(partial);
            }
            return List.of();
        }
    }
}
