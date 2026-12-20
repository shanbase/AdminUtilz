package com.shanbase.adminutilz.core.storage;

import com.shanbase.adminutilz.api.model.AuditEntry;
import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.api.model.IpInfo;
import com.shanbase.adminutilz.api.model.IpRecord;
import com.shanbase.adminutilz.api.model.PanicState;
import com.shanbase.adminutilz.api.model.ProfileData;
import com.shanbase.adminutilz.api.model.StaffData;
import com.shanbase.adminutilz.api.storage.StorageConfig;
import com.shanbase.adminutilz.api.storage.StorageProvider;
import com.shanbase.adminutilz.api.util.AsyncExecutor;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

public class YamlStorageProvider implements StorageProvider {
    private static final int AUDIT_LIMIT = 500;

    private final File dataFolder;
    private final StorageConfig config;
    private final AsyncExecutor async;
    private final Logger logger;
    private final Object lock = new Object();

    private final Map<UUID, PlayerEntry> players = new ConcurrentHashMap<>();
    private final Map<UUID, List<IpRecord>> ipHistory = new ConcurrentHashMap<>();
    private final Map<String, Set<UUID>> ipIndex = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> alts = new ConcurrentHashMap<>();
    private final Map<String, IpInfo> riskCache = new ConcurrentHashMap<>();
    private final Map<UUID, GraveRecord> graves = new ConcurrentHashMap<>();
    private volatile PanicState panic = PanicState.inactive();
    private final List<AuditEntry> audit = new ArrayList<>();

    private final Set<String> dirty = ConcurrentHashMap.newKeySet();
    private final CompletableFuture<Void> ready = new CompletableFuture<>();
    private ScheduledFuture<?> autosave;
    private volatile boolean closed;

    private static final class PlayerEntry {
        StaffData staff = new StaffData();
        final Map<String, ProfileData> profiles = new ConcurrentHashMap<>();
        final Map<String, Double> balances = new ConcurrentHashMap<>();
        final Map<String, String> flags = new ConcurrentHashMap<>();
        volatile List<ItemStack> combatLog = List.of();
    }

    public YamlStorageProvider(File dataFolder, StorageConfig config, AsyncExecutor async, Logger logger) {
        this.dataFolder = dataFolder;
        this.config = config;
        this.async = async;
        this.logger = logger;
    }

    @Override
    public String type() {
        return "yaml";
    }

    @Override
    public StorageConfig config() {
        return config;
    }

    @Override
    public CompletableFuture<Void> init() {
        async.run(this::loadAll).whenComplete((v, t) -> {
            if (t != null) {
                ready.completeExceptionally(t);
                return;
            }
            ready.complete(null);
            int interval = Math.max(5, config.autosaveSeconds());
            autosave = async.schedule(this::flushQuietly, interval * 1000L, interval * 1000L);
        });
        return ready;
    }

    private PlayerEntry entry(UUID uuid) {
        return players.computeIfAbsent(uuid, k -> new PlayerEntry());
    }

    @Override
    public CompletableFuture<StaffData> staffData(UUID uuid) {
        return afterReady(() -> {
            synchronized (lock) {
                return entry(uuid).staff;
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveStaffData(UUID uuid, StaffData data) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                entry(uuid).staff = data;
                markStaff(uuid);
            }
        });
    }

    @Override
    public CompletableFuture<ProfileData> profile(UUID uuid, String profile) {
        return afterReady(() -> {
            synchronized (lock) {
                ProfileData data = entry(uuid).profiles.get(profile);
                return data == null ? ProfileData.empty() : data;
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveProfile(UUID uuid, String profile, ProfileData data) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                entry(uuid).profiles.put(profile, data);
                markPlayer(uuid);
            }
        });
    }

    @Override
    public CompletableFuture<Map<String, Double>> balances(UUID uuid) {
        return afterReady(() -> {
            synchronized (lock) {
                return new LinkedHashMap<>(entry(uuid).balances);
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveBalances(UUID uuid, Map<String, Double> balances) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                entry(uuid).balances.clear();
                entry(uuid).balances.putAll(balances);
                markPlayer(uuid);
            }
        });
    }

    @Override
    public CompletableFuture<Map<String, String>> flags(UUID uuid) {
        return afterReady(() -> {
            synchronized (lock) {
                return new LinkedHashMap<>(entry(uuid).flags);
            }
        });
    }

    @Override
    public CompletableFuture<Void> putFlags(UUID uuid, Map<String, String> flags) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                entry(uuid).flags.putAll(flags);
                markPlayer(uuid);
            }
        });
    }

    @Override
    public CompletableFuture<Void> removeFlag(UUID uuid, String key) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                entry(uuid).flags.remove(key);
                markPlayer(uuid);
            }
        });
    }

    @Override
    public CompletableFuture<List<IpRecord>> ipHistory(UUID uuid) {
        return afterReady(() -> {
            synchronized (lock) {
                List<IpRecord> list = ipHistory.getOrDefault(uuid, List.of());
                return new ArrayList<>(list);
            }
        });
    }

    @Override
    public CompletableFuture<Void> addIpRecord(IpRecord record) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                List<IpRecord> list = ipHistory.computeIfAbsent(record.playerUuid(),
                        k -> new ArrayList<>());
                list.add(record);
                ipIndex.computeIfAbsent(record.ip(), k -> ConcurrentHashMap.newKeySet())
                        .add(record.playerUuid());
                dirty.add("ip-history");
            }
        });
    }

    @Override
    public CompletableFuture<List<UUID>> uuidsSharingIp(String ip) {
        return afterReady(() -> {
            synchronized (lock) {
                Set<UUID> set = ipIndex.get(ip);
                return set == null ? List.of() : new ArrayList<>(set);
            }
        });
    }

    @Override
    public CompletableFuture<Set<UUID>> alts(UUID uuid) {
        return afterReady(() -> {
            synchronized (lock) {
                Set<UUID> set = alts.getOrDefault(uuid, Set.of());
                return new HashSet<>(set);
            }
        });
    }

    @Override
    public CompletableFuture<Void> linkAlt(UUID uuid, UUID alt) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                alts.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet()).add(alt);
                alts.computeIfAbsent(alt, k -> ConcurrentHashMap.newKeySet()).add(uuid);
                dirty.add("ip-history");
            }
        });
    }

    @Override
    public CompletableFuture<List<GraveRecord>> graves(UUID owner) {
        return afterReady(() -> {
            synchronized (lock) {
                List<GraveRecord> out = new ArrayList<>();
                for (GraveRecord grave : graves.values()) {
                    if (grave.ownerUuid().equals(owner)) {
                        out.add(grave);
                    }
                }
                return out;
            }
        });
    }

    @Override
    public CompletableFuture<List<GraveRecord>> allGraves() {
        return afterReady(() -> {
            synchronized (lock) {
                return new ArrayList<>(graves.values());
            }
        });
    }

    @Override
    public CompletableFuture<GraveRecord> grave(UUID graveId) {
        return afterReady(() -> {
            synchronized (lock) {
                return graves.get(graveId);
            }
        });
    }

    @Override
    public CompletableFuture<Boolean> claimGrave(UUID graveId, UUID claimer) {
        return afterReady(() -> {
            synchronized (lock) {
                GraveRecord grave = graves.get(graveId);
                if (grave == null || grave.claimed()) {
                    return false;
                }
                GraveRecord claimed = new GraveRecord(grave.id(), grave.ownerUuid(), grave.ownerName(),
                        grave.world(), grave.x(), grave.y(), grave.z(), grave.yaw(), grave.pitch(),
                        grave.items(), grave.experience(), grave.createdAt(), grave.protectedUntil(), true);
                graves.put(graveId, claimed);
                dirty.add("graves");
                return true;
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveGrave(GraveRecord grave) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                graves.put(grave.id(), grave);
                dirty.add("graves");
            }
        });
    }

    @Override
    public CompletableFuture<Boolean> deleteGrave(UUID graveId) {
        return afterReady(() -> {
            synchronized (lock) {
                GraveRecord removed = graves.remove(graveId);
                if (removed != null) {
                    dirty.add("graves");
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public CompletableFuture<PanicState> panicState() {
        return afterReady(() -> panic);
    }

    @Override
    public CompletableFuture<Void> savePanicState(PanicState state) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                panic = state;
                dirty.add("panic");
            }
        });
    }

    @Override
    public CompletableFuture<Void> appendAudit(AuditEntry entry) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                audit.add(entry);
                while (audit.size() > AUDIT_LIMIT) {
                    audit.remove(0);
                }
                dirty.add("audit");
            }
        });
    }

    @Override
    public CompletableFuture<IpInfo> cachedIpInfo(String ip) {
        return afterReady(() -> {
            synchronized (lock) {
                return riskCache.get(ip);
            }
        });
    }

    @Override
    public CompletableFuture<Void> cacheIpInfo(String ip, IpInfo info) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                riskCache.put(ip, info);
                dirty.add("ip-history");
            }
        });
    }

    @Override
    public CompletableFuture<List<ItemStack>> combatLog(UUID uuid) {
        return afterReady(() -> {
            synchronized (lock) {
                return new ArrayList<>(entry(uuid).combatLog);
            }
        });
    }

    @Override
    public CompletableFuture<Void> saveCombatLog(UUID uuid, List<ItemStack> items) {
        return afterReadyVoid(() -> {
            synchronized (lock) {
                entry(uuid).combatLog = items == null ? List.of() : new ArrayList<>(items);
                markPlayer(uuid);
            }
        });
    }

    @Override
    public CompletableFuture<Void> flush() {
        return ready.thenCompose(v -> async.run(() -> {
            synchronized (lock) {
                writeDirtyFiles();
            }
        }));
    }

    @Override
    public CompletableFuture<Void> close() {
        if (closed) {
            return CompletableFuture.completedFuture(null);
        }
        closed = true;
        if (autosave != null) {
            autosave.cancel(false);
        }
        return flush().exceptionally(t -> null);
    }

    private <T> CompletableFuture<T> afterReady(java.util.function.Supplier<T> task) {
        return ready.thenCompose(v -> async.supply(task));
    }

    private CompletableFuture<Void> afterReadyVoid(Runnable task) {
        return ready.thenCompose(v -> async.run(task));
    }

    private void markPlayer(UUID uuid) {
        if (config.splitByPlayer()) {
            dirty.add("player:" + uuid);
        } else {
            dirty.add("players");
            dirty.add("staff:" + uuid);
        }
    }

    private void markStaff(UUID uuid) {
        if (config.splitByPlayer()) {
            dirty.add("player:" + uuid);
        } else {
            dirty.add("staff:" + uuid);
        }
    }

    private void loadAll() {
        File dir = dataFolder;
        if (!dir.exists() && !dir.mkdirs()) {
            logger.warning("Could not create data folder: " + dir);
        }
        synchronized (lock) {
            loadPlayersFile(new File(dir, "players.yml"), false);
            loadPlayersFile(new File(dir, "staff-profiles.yml"), true);
            loadSplitPlayers(dir);
            loadIpHistory(new File(dir, "ip-history.yml"));
            loadGraves(new File(dir, "graves.yml"));
            loadPanic(new File(dir, "panic.yml"));
            loadAudit(new File(dir, "audit.yml"));
        }
        logger.info("Storage backend 'yaml' loaded.");
    }

    private void loadPlayersFile(File file, boolean staffFile) {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection(staffFile ? "staff" : "players");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            PlayerEntry entry = entry(uuid);
            ConfigurationSection sec = root.getConfigurationSection(key);
            if (sec == null) {
                continue;
            }
            if (staffFile) {
                entry.staff = StaffData.fromMap(sec.getValues(false));
            } else {
                ConfigurationSection staffSec = sec.getConfigurationSection("staff");
                if (staffSec != null) {
                    entry.staff = StaffData.fromMap(staffSec.getValues(false));
                }
                ConfigurationSection profiles = sec.getConfigurationSection("profiles");
                if (profiles != null) {
                    for (String name : profiles.getKeys(false)) {
                        ConfigurationSection p = profiles.getConfigurationSection(name);
                        if (p != null) {
                            entry.profiles.put(name, ProfileData.fromMap(p.getValues(false)));
                        }
                    }
                }
                ConfigurationSection balances = sec.getConfigurationSection("balances");
                if (balances != null) {
                    for (String k : balances.getKeys(false)) {
                        entry.balances.put(k, balances.getDouble(k));
                    }
                }
                ConfigurationSection flags = sec.getConfigurationSection("flags");
                if (flags != null) {
                    for (String k : flags.getKeys(false)) {
                        entry.flags.put(k, flags.getString(k, ""));
                    }
                }
                entry.combatLog = ProfileData.deserializeItems(sec.get("combat-log"));
            }
        }
    }

    private void loadSplitPlayers(File dir) {
        if (!config.splitByPlayer()) {
            return;
        }
        File playersDir = new File(dir, "players");
        if (!playersDir.isDirectory()) {
            return;
        }
        File[] files = playersDir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String name = file.getName().replace(".yml", "");
            UUID uuid;
            try {
                uuid = UUID.fromString(name);
            } catch (IllegalArgumentException e) {
                continue;
            }
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            PlayerEntry entry = entry(uuid);
            entry.staff = StaffData.fromMap(yaml.getValues(false).entrySet().stream()
                    .filter(en -> en.getKey().equals("staff"))
                    .findFirst().map(en -> asMap(en.getValue())).orElse(Map.of()));
            ConfigurationSection profiles = yaml.getConfigurationSection("profiles");
            if (profiles != null) {
                for (String pname : profiles.getKeys(false)) {
                    ConfigurationSection p = profiles.getConfigurationSection(pname);
                    if (p != null) {
                        entry.profiles.put(pname, ProfileData.fromMap(p.getValues(false)));
                    }
                }
            }
            ConfigurationSection balances = yaml.getConfigurationSection("balances");
            if (balances != null) {
                for (String k : balances.getKeys(false)) {
                    entry.balances.put(k, balances.getDouble(k));
                }
            }
            ConfigurationSection flags = yaml.getConfigurationSection("flags");
            if (flags != null) {
                for (String k : flags.getKeys(false)) {
                    entry.flags.put(k, flags.getString(k, ""));
                }
            }
            entry.combatLog = ProfileData.deserializeItems(yaml.get("combat-log"));
        }
    }

    private static Map<String, Object> asMap(Object value) {
        if (value instanceof ConfigurationSection section) {
            return new LinkedHashMap<>(section.getValues(false));
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(String.valueOf(k), v));
            return out;
        }
        return Map.of();
    }

    private void loadIpHistory(File file) {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection history = yaml.getConfigurationSection("history");
        if (history != null) {
            for (String key : history.getKeys(false)) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                List<IpRecord> records = new ArrayList<>();
                for (Map<?, ?> raw : history.getMapList(key)) {
                    Map<String, Object> typed = new LinkedHashMap<>();
                    raw.forEach((k, v) -> typed.put(String.valueOf(k), v));
                    try {
                        records.add(IpRecord.fromMap(typed));
                    } catch (Exception ignored) {
                    }
                }
                ipHistory.put(uuid, records);
            }
        }
        ConfigurationSection byIp = yaml.getConfigurationSection("by-ip");
        if (byIp != null) {
            for (String ip : byIp.getKeys(false)) {
                Set<UUID> set = ConcurrentHashMap.newKeySet();
                for (String s : byIp.getStringList(ip)) {
                    try {
                        set.add(UUID.fromString(s));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                ipIndex.put(ip, set);
            }
        }
        ConfigurationSection altsSection = yaml.getConfigurationSection("alts");
        if (altsSection != null) {
            for (String key : altsSection.getKeys(false)) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                Set<UUID> set = ConcurrentHashMap.newKeySet();
                for (String s : altsSection.getStringList(key)) {
                    try {
                        set.add(UUID.fromString(s));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                alts.put(uuid, set);
            }
        }
        ConfigurationSection risk = yaml.getConfigurationSection("risk");
        if (risk != null) {
            for (String ip : risk.getKeys(false)) {
                IpInfo info = IpInfo.fromMap(risk.getConfigurationSection(ip).getValues(false));
                if (info != null) {
                    riskCache.put(ip, info);
                }
            }
        }
    }

    private void loadGraves(File file) {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("graves");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection g = section.getConfigurationSection(key);
            if (g == null) {
                continue;
            }
            GraveRecord grave = GraveRecord.fromMap(g.getValues(false));
            if (grave != null) {
                graves.put(grave.id(), grave);
            }
        }
    }

    private void loadPanic(File file) {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("panic");
        if (section != null) {
            panic = PanicState.fromMap(section.getValues(false));
        }
    }

    private void loadAudit(File file) {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> raw : yaml.getMapList("entries")) {
            Map<String, Object> typed = new LinkedHashMap<>();
            raw.forEach((k, v) -> typed.put(String.valueOf(k), v));
            AuditEntry entry = AuditEntry.fromMap(typed);
            if (entry != null) {
                audit.add(entry);
            }
        }
        while (audit.size() > AUDIT_LIMIT) {
            audit.remove(0);
        }
    }

    private void writeDirtyFiles() {
        Set<String> snapshot = new HashSet<>(dirty);
        dirty.clear();
        for (String key : snapshot) {
            try {
                if (key.startsWith("player:")) {
                    writeSplitPlayer(UUID.fromString(key.substring(7)));
                } else if (key.startsWith("staff:")) {
                    writeStaffFile(UUID.fromString(key.substring(6)));
                } else {
                    switch (key) {
                        case "players" -> writePlayersFile();
                        case "ip-history" -> writeIpHistory();
                        case "graves" -> writeGraves();
                        case "panic" -> writePanic();
                        case "audit" -> writeAudit();
                        default -> {
                        }
                    }
                }
            } catch (Exception e) {
                logger.log(Level.WARNING, "Failed to write storage file '" + key + "'", e);
            }
        }
    }

    private void flushQuietly() {
        try {
            if (!ready.isDone()) {
                return;
            }
            synchronized (lock) {
                writeDirtyFiles();
            }
        } catch (Exception e) {
            logger.log(Level.WARNING, "Autosave failed", e);
        }
    }

    private File file(String name) {
        return new File(dataFolder, name);
    }

    private void atomicSave(YamlConfiguration yaml, File target) throws IOException {
        if (!target.getParentFile().exists() && !target.getParentFile().mkdirs()) {
            throw new IOException("Cannot create directory " + target.getParent());
        }
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        yaml.save(tmp);
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private void writePlayersFile() {
        if (config.splitByPlayer()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerEntry> en : players.entrySet()) {
            PlayerEntry p = en.getValue();
            String base = "players." + en.getKey();
            yaml.set(base + ".profiles", profilesMap(p));
            yaml.set(base + ".balances", new LinkedHashMap<>(p.balances));
            yaml.set(base + ".flags", new LinkedHashMap<>(p.flags));
            yaml.set(base + ".combat-log", ProfileData.serializeItems(p.combatLog));
        }
        try {
            atomicSave(yaml, file("players.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save players.yml", e);
        }
    }

    private Map<String, Object> profilesMap(PlayerEntry p) {
        Map<String, Object> out = new LinkedHashMap<>();
        p.profiles.forEach((k, v) -> out.put(k, v.toMap()));
        return out;
    }

    private void writeSplitPlayer(UUID uuid) {
        PlayerEntry p = players.get(uuid);
        if (p == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("staff", p.staff.toMap());
        yaml.set("profiles", profilesMap(p));
        yaml.set("balances", new LinkedHashMap<>(p.balances));
        yaml.set("flags", new LinkedHashMap<>(p.flags));
        yaml.set("combat-log", ProfileData.serializeItems(p.combatLog));
        try {
            File dir = new File(dataFolder, "players");
            atomicSave(yaml, new File(dir, uuid + ".yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save player file " + uuid, e);
        }
    }

    private void writeStaffFile(UUID uuid) {
        if (config.splitByPlayer()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerEntry> en : players.entrySet()) {
            yaml.set("staff." + en.getKey(), en.getValue().staff.toMap());
        }
        try {
            atomicSave(yaml, file("staff-profiles.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save staff-profiles.yml", e);
        }
    }

    private void writeIpHistory() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, List<IpRecord>> en : ipHistory.entrySet()) {
            List<Map<String, Object>> records = new ArrayList<>();
            for (IpRecord r : en.getValue()) {
                records.add(r.toMap());
            }
            yaml.set("history." + en.getKey(), records);
        }
        for (Map.Entry<String, Set<UUID>> en : ipIndex.entrySet()) {
            yaml.set("by-ip." + en.getKey(), new ArrayList<>(en.getValue().stream()
                    .map(UUID::toString).toList()));
        }
        for (Map.Entry<UUID, Set<UUID>> en : alts.entrySet()) {
            yaml.set("alts." + en.getKey(), new ArrayList<>(en.getValue().stream()
                    .map(UUID::toString).toList()));
        }
        for (Map.Entry<String, IpInfo> en : riskCache.entrySet()) {
            yaml.set("risk." + en.getKey(), en.getValue().toMap());
        }
        try {
            atomicSave(yaml, file("ip-history.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save ip-history.yml", e);
        }
    }

    private void writeGraves() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (GraveRecord grave : graves.values()) {
            yaml.set("graves." + grave.id(), grave.toMap());
        }
        try {
            atomicSave(yaml, file("graves.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save graves.yml", e);
        }
    }

    private void writePanic() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("panic", panic.toMap());
        try {
            atomicSave(yaml, file("panic.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save panic.yml", e);
        }
    }

    private void writeAudit() {
        YamlConfiguration yaml = new YamlConfiguration();
        List<Map<String, Object>> entries = new ArrayList<>();
        for (AuditEntry entry : audit) {
            entries.add(entry.toMap());
        }
        yaml.set("entries", entries);
        try {
            atomicSave(yaml, file("audit.yml"));
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save audit.yml", e);
        }
    }
}
