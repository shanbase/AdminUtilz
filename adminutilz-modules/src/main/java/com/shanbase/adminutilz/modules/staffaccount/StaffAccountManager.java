package com.shanbase.adminutilz.modules.staffaccount;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.event.StaffModeChangeEvent;
import com.shanbase.adminutilz.api.integration.EconomyProvider;
import com.shanbase.adminutilz.api.integration.RankProvider;
import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import com.shanbase.adminutilz.api.model.ProfileData;
import com.shanbase.adminutilz.api.model.StaffData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class StaffAccountManager implements StaffModeQuery {
    private final AdminContext ctx;
    private final Map<UUID, StaffData> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Long> ghostRefresh = new ConcurrentHashMap<>();

    private boolean separateInventory = true;
    private boolean separateEconomy;
    private boolean separateRanks;
    private boolean staffGodmode = true;
    private boolean teleportGhosting;
    private boolean hiddenCoordinates;
    private boolean persistentSessions = true;
    private boolean staffRankWeightEnabled;
    private String staffGroup;
    private int reminderTicks = 40;
    private double staffBalance;

    public StaffAccountManager(AdminContext ctx) {
        this.ctx = ctx;
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        separateInventory = cfg.getBoolean("separate-inventory.enabled", true);
        separateEconomy = cfg.getBoolean("separate-economy.enabled", false);
        separateRanks = cfg.getBoolean("separate-ranks.enabled", false);
        staffGodmode = cfg.getBoolean("staff-godmode.enabled", true);
        teleportGhosting = cfg.getBoolean("teleport-ghosting.enabled", false);
        hiddenCoordinates = cfg.getBoolean("hidden-coordinates.enabled", false);
        persistentSessions = cfg.getBoolean("persistent-sessions.enabled", true);
        staffRankWeightEnabled = cfg.getBoolean("separate-ranks.staff-weight.enabled", false);
        staffGroup = cfg.getString("separate-ranks.staff-group", "staff");
        reminderTicks = cfg.getInt("reminders.interval-ticks", 40);
        staffBalance = cfg.getDouble("separate-economy.staff-balance", 0.0);
    }

    public int reminderTicks() {
        return reminderTicks;
    }

    public boolean staffGodmode() {
        return staffGodmode;
    }

    public boolean ghostingActive() {
        return (teleportGhosting || hiddenCoordinates) && ctx.packets().isActive();
    }

    public boolean persistentSessions() {
        return persistentSessions;
    }

    public boolean separateEconomy() {
        return separateEconomy;
    }

    public void setSeparateInventory(boolean separate) {
        this.separateInventory = separate;
    }

    public boolean separateRanks() {
        return separateRanks;
    }

    public String staffGroup() {
        return staffGroup;
    }

    public boolean staffRankWeightEnabled() {
        return staffRankWeightEnabled;
    }

    public boolean isStaffMode(UUID uuid) {
        StaffData data = sessions.get(uuid);
        return data != null && data.isStaffMode();
    }

    public StaffData data(UUID uuid) {
        return sessions.get(uuid);
    }

    public void cache(UUID uuid, StaffData data) {
        sessions.put(uuid, data);
    }

    public void unload(UUID uuid) {
        sessions.remove(uuid);
        ghostRefresh.remove(uuid);
    }

    public void loadPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        ctx.storage().staffData(uuid).thenAccept(data -> {
            sessions.put(uuid, data);
            if (persistentSessions && data.isStaffMode()) {
                Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                    Player online = Bukkit.getPlayer(uuid);
                    if (online != null) {
                        applyStaffState(online, data, false);
                    }
                });
            }
        });
    }

    public void unloadPlayer(Player player) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data != null) {
            ctx.storage().saveStaffData(player.getUniqueId(), data);
        }
        unload(player.getUniqueId());
    }

    public void toggle(Player player) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data == null) {
            ctx.storage().staffData(player.getUniqueId()).thenAccept(d ->
                    Bukkit.getScheduler().runTask(ctx.plugin(), () -> toggle(player)));
            return;
        }
        if (data.isStaffMode()) {
            exitStaff(player, data);
        } else {
            enterStaff(player, data);
        }
    }

    private void enterStaff(Player player, StaffData data) {
        UUID uuid = player.getUniqueId();
        data.setExitLocation(player.getLocation(), player.getGameMode());
        data.setStaffMode(true);
        sessions.put(uuid, data);
        ctx.storage().saveStaffData(uuid, data);
        swapToProfile(player, "player", "staff", true);
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            applyStaffState(player, data, true);
            Bukkit.getPluginManager().callEvent(new StaffModeChangeEvent(player, true));
        });
    }

    private void exitStaff(Player player, StaffData data) {
        UUID uuid = player.getUniqueId();
        data.setStaffMode(false);
        sessions.put(uuid, data);
        ctx.storage().saveStaffData(uuid, data);
        swapToProfile(player, "staff", "player", false);
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            applyStaffState(player, data, false);
            Location exit = data.exitLocationResolved();
            if (exit != null && exit.getWorld() != null) {
                player.teleport(exit);
            }
            GameMode gm = data.exitGameMode();
            if (gm != null) {
                player.setGameMode(gm);
            }
            Bukkit.getPluginManager().callEvent(new StaffModeChangeEvent(player, false));
        });
    }

    private void applyStaffState(Player player, StaffData data, boolean entering) {
        if (entering) {
            player.sendMessage(ctx.i18n().msg("staff.entered"));
        } else {
            player.sendMessage(ctx.i18n().msg("staff.exited"));
        }
        refreshGhosting(player);
    }

    private void swapToProfile(Player player, String from, String to, boolean entering) {
        UUID uuid = player.getUniqueId();
        ProfileData current = capture(player);
        ctx.storage().saveProfile(uuid, from, current);
        ctx.storage().profile(uuid, to).thenAccept(stored ->
                Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                    if (separateInventory) {
                        apply(player, stored);
                    }
                    if (separateEconomy) {
                        swapEconomy(player, from, to, entering);
                    }
                    if (separateRanks) {
                        swapRanks(player, entering);
                    }
                }));
    }

    private void swapEconomy(Player player, String from, String to, boolean entering) {
        EconomyProvider economy = ctx.integration(EconomyProvider.class);
        if (economy == null || !economy.available()) {
            return;
        }
        UUID uuid = player.getUniqueId();
        double currentBalance = economy.balance(uuid);
        ctx.storage().balances(uuid).thenAccept(balances -> {
            Map<String, Double> map = new java.util.HashMap<>(balances);
            map.put(from, currentBalance);
            double target = map.getOrDefault(to, staffBalance);
            ctx.storage().saveBalances(uuid, map);
            Bukkit.getScheduler().runTask(ctx.plugin(), () -> economy.setBalance(uuid, target));
        });
    }

    private void swapRanks(Player player, boolean entering) {
        RankProvider ranks = ctx.integration(RankProvider.class);
        if (ranks == null || !ranks.available()) {
            return;
        }
        if (entering) {
            ranks.setTemporaryGroup(player.getUniqueId(), staffGroup);
        } else {
            ranks.clearTemporaryGroups(player.getUniqueId());
        }
    }

    private ProfileData capture(Player player) {
        PlayerInventory inv = player.getInventory();
        List<ItemStack> inventory = new ArrayList<>();
        for (ItemStack item : inv.getContents()) {
            inventory.add(item == null ? null : item.clone());
        }
        List<ItemStack> ender = new ArrayList<>();
        for (ItemStack item : player.getEnderChest().getContents()) {
            ender.add(item == null ? null : item.clone());
        }
        return new ProfileData(inventory, ender, player.getLevel(), player.getExp(),
                player.getTotalExperience(), player.getHealth(), player.getMaxHealth());
    }

    private void apply(Player player, ProfileData data) {
        if (data == null) {
            return;
        }
        ItemStack[] contents = data.inventory().toArray(new ItemStack[0]);
        player.getInventory().setContents(pad(contents, 41));
        player.getEnderChest().setContents(pad(data.enderChest().toArray(new ItemStack[0]), 27));
        player.setLevel(data.experienceLevel());
        player.setExp(data.experienceProgress());
        player.setTotalExperience(data.totalExperience());
        double health = Math.min(data.health(), player.getMaxHealth());
        player.setHealth(Math.max(1.0, health));
    }

    private ItemStack[] pad(ItemStack[] items, int size) {
        ItemStack[] out = new ItemStack[size];
        for (int i = 0; i < Math.min(items.length, size); i++) {
            out[i] = items[i];
        }
        return out;
    }

    public void back(Player player) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data == null) {
            return;
        }
        if (data.isStaffMode()) {
            exitStaff(player, data);
            return;
        }
        Location last = data.lastLocationResolved();
        if (last != null && last.getWorld() != null) {
            player.teleport(last);
            player.sendMessage(ctx.i18n().msg("staff.back-to-last"));
        } else {
            Location death = data.lastDeathLocationResolved();
            if (death != null && death.getWorld() != null) {
                player.teleport(death);
                player.sendMessage(ctx.i18n().msg("staff.back-to-death"));
            } else {
                player.sendMessage(ctx.i18n().msg("staff.back-none"));
            }
        }
    }

    public void recordTeleport(Player player, Location to) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data == null || data.isStaffMode()) {
            return;
        }
        data.setLastLocation(to);
    }

    public void recordDeath(Player player, Location loc) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data != null) {
            data.setLastDeathLocation(loc);
        }
    }

    public boolean isExempt(Player player, String command) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data != null && data.exemptCommands().contains(command.toLowerCase())) {
            return true;
        }
        return player.hasPermission("adminutilz.staffaccount.exempt." + command.toLowerCase());
    }

    public void addExempt(Player player, String command) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data != null) {
            data.exemptCommands().add(command.toLowerCase());
            ctx.storage().saveStaffData(player.getUniqueId(), data);
        }
    }

    public void removeExempt(Player player, String command) {
        StaffData data = sessions.get(player.getUniqueId());
        if (data != null) {
            data.exemptCommands().remove(command.toLowerCase());
            ctx.storage().saveStaffData(player.getUniqueId(), data);
        }
    }

    public List<String> exemptList(Player player) {
        StaffData data = sessions.get(player.getUniqueId());
        return data == null ? List.of() : new ArrayList<>(data.exemptCommands());
    }

    public void refreshGhosting(Player staff) {
        if (!ghostingActive()) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = ghostRefresh.get(staff.getUniqueId());
        if (last != null && now - last < 350) {
            return;
        }
        ghostRefresh.put(staff.getUniqueId(), now);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(staff) || viewer.hasPermission("adminutilz.admin")) {
                ctx.packets().showPosition(viewer, staff);
            } else {
                ctx.packets().hidePosition(viewer, staff);
            }
        }
    }

    public void onViewerJoin(Player viewer) {
        if (!ghostingActive() || viewer.hasPermission("adminutilz.admin")) {
            return;
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (isStaffMode(online.getUniqueId()) && !online.equals(viewer)) {
                ctx.packets().hidePosition(viewer, online);
            }
        }
    }

    public void clearGhosting(Player staff) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            ctx.packets().showPosition(viewer, staff);
        }
        ghostRefresh.remove(staff.getUniqueId());
    }

    public void sendReminder(Player player) {
        Component component = ctx.i18n().msg("staff.reminder",
                com.shanbase.adminutilz.core.I18nImpl.placeholder("profile", "staff"));
        player.sendActionBar(component);
    }

    public List<Player> staffModePlayers() {
        List<Player> out = new ArrayList<>();
        for (UUID uuid : sessions.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && isStaffMode(uuid)) {
                out.add(p);
            }
        }
        return out;
    }
}
