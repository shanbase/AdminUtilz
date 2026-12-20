package com.shanbase.adminutilz.modules.security;

import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.api.model.IpInfo;
import com.shanbase.adminutilz.api.model.IpRecord;
import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class SecurityListener implements Listener {
    private final SecurityModule module;
    private final Map<String, Set<UUID>> subnetIndex = new ConcurrentHashMap<>();

    public SecurityListener(SecurityModule module) {
        this.module = module;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.getAddress() == null) {
            return;
        }
        InetAddress address = player.getAddress().getAddress();
        if (address == null) {
            return;
        }
        String ip = address.getHostAddress();
        if (ip == null || ip.isEmpty() || isLocal(ip)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        module.context().async().run(() -> processJoin(player, ip));
    }

    private boolean isLocal(String ip) {
        return ip.equals("127.0.0.1") || ip.startsWith("::1") || ip.startsWith("192.168.")
                || ip.startsWith("10.") || (ip.startsWith("172.") && isPrivate172(ip));
    }

    private boolean isPrivate172(String ip) {
        try {
            String[] parts = ip.split("\\.");
            int second = Integer.parseInt(parts[1]);
            return second >= 16 && second <= 31;
        } catch (Exception e) {
            return false;
        }
    }

    private void processJoin(Player player, String ip) {
        UUID uuid = player.getUniqueId();
        IpInfo info = null;
        try {
            module.context().storage().ipHistory(uuid).thenAccept(history -> {
                boolean known = history.stream().anyMatch(r -> ip.equals(r.ip()));
                if (!known) {
                    module.context().storage().addIpRecord(new IpRecord(uuid, player.getName(), ip,
                            System.currentTimeMillis(), null, null, null));
                }
            }).join();
        } catch (Exception ignored) {
        }
        if (module.vpnCheckEnabled() || module.geoIpEnabled()) {
            info = module.resolveIpInfo(ip);
        }
        recordSubnet(ip, uuid);
        evaluate(player, ip, info);
    }

    private void recordSubnet(String ip, UUID uuid) {
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return;
        }
        String subnet = parts[0] + "." + parts[1] + "." + parts[2];
        subnetIndex.computeIfAbsent(subnet, k -> ConcurrentHashMap.newKeySet()).add(uuid);
    }

    private void evaluate(Player player, String ip, IpInfo info) {
        UUID uuid = player.getUniqueId();
        if (module.geoIpEnabled() && info != null) {
            if (!module.countryAllowed(info.countryCode())) {
                String code = info.countryCode() == null ? "?" : info.countryCode();
                if (module.context().moduleConfig(SecurityModule.ID)
                        .getBoolean("geoip.enforce", true)) {
                    kickLater(player, module.context().i18n().msg("security.geoip-blocked",
                            I18nImpl.placeholder("country", code)));
                    module.audit("geoip-block", player, player.getName(), "country=" + code);
                    return;
                }
                notifyStaff(module.context().i18n().msg("security.geoip-flag",
                        I18nImpl.placeholder("player", player.getName()),
                        I18nImpl.placeholder("country", code),
                        I18nImpl.placeholder("ip", ip)));
            }
        }
        if (module.vpnCheckEnabled() && info != null && info.flagged()) {
            String flags = flags(info);
            module.context().storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                    System.currentTimeMillis(), null, "system", "ip-flag", player.getName(),
                    "ip=" + ip + " flags=" + flags));
            module.alerts().alert("vpn-detect",
                    player.getName() + " flagged: " + flags + " (" + ip + ")");
            if ("kick".equalsIgnoreCase(module.vpnAction())) {
                kickLater(player, module.context().i18n().msg("security.vpn-blocked",
                        I18nImpl.placeholder("flags", flags)));
                return;
            }
            notifyStaff(module.context().i18n().msg("security.vpn-flag",
                    I18nImpl.placeholder("player", player.getName()),
                    I18nImpl.placeholder("flags", flags),
                    I18nImpl.placeholder("ip", ip)));
        }
        if (module.altLimitEnabled()) {
            checkAlts(player, ip);
        }
    }

    private String flags(IpInfo info) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (info.vpn()) {
            out.add("VPN");
        }
        if (info.proxy()) {
            out.add("proxy");
        }
        if (info.tor()) {
            out.add("tor");
        }
        if (info.datacenter()) {
            out.add("datacenter");
        }
        return out.isEmpty() ? "suspicious" : String.join(",", out);
    }

    private void checkAlts(Player player, String ip) {
        UUID uuid = player.getUniqueId();
        if (player.hasPermission("adminutilz.security.alt-bypass")) {
            return;
        }
        module.context().storage().uuidsSharingIp(ip).thenAccept(uuids -> {
            int ipCount = uuids.size();
            String[] parts = ip.split("\\.");
            String subnet = parts.length == 4 ? parts[0] + "." + parts[1] + "." + parts[2] : null;
            int subnetCount = subnet == null ? 0
                    : subnetIndex.getOrDefault(subnet, Set.of()).size();
            if (ipCount > module.altMaxIp() || subnetCount > module.altMaxSubnet()) {
                Bukkit.getScheduler().runTask(module.context().plugin(), () -> {
                    if (player.isOnline()) {
                        player.kick(module.context().i18n().msg("security.alt-limit"));
                    }
                });
                module.audit("alt-limit", null, player.getName(),
                        "ip=" + ip + " ipCount=" + ipCount + " subnetCount=" + subnetCount);
            }
        });
    }

    private void kickLater(Player player, net.kyori.adventure.text.Component message) {
        Bukkit.getScheduler().runTask(module.context().plugin(), () -> {
            if (player.isOnline()) {
                player.kick(message);
            }
        });
    }

    private void notifyStaff(net.kyori.adventure.text.Component component) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission("adminutilz.notify")) {
                online.sendMessage(component);
            }
        }
    }
}
