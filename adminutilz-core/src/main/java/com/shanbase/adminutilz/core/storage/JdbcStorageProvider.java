package com.shanbase.adminutilz.core.storage;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.shanbase.adminutilz.api.model.AuditEntry;
import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.api.model.IpInfo;
import com.shanbase.adminutilz.api.model.IpRecord;
import com.shanbase.adminutilz.api.model.PanicState;
import com.shanbase.adminutilz.api.model.ProfileData;
import com.shanbase.adminutilz.api.model.StaffData;
import com.shanbase.adminutilz.api.storage.SqlDialect;
import com.shanbase.adminutilz.api.storage.StorageConfig;
import com.shanbase.adminutilz.api.storage.StorageProvider;
import com.shanbase.adminutilz.api.storage.StorageType;
import com.shanbase.adminutilz.api.util.AsyncExecutor;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.inventory.ItemStack;

public class JdbcStorageProvider implements StorageProvider {
    private static final int AUDIT_LIMIT = 500;
    private static final int SCHEMA_VERSION = 1;

    private final StorageConfig config;
    private final SqlDialect dialect;
    private final AsyncExecutor async;
    private final Logger logger;
    private final Gson gson = new Gson();
    private HikariDataSource dataSource;
    private String prefix;

    public JdbcStorageProvider(StorageConfig config, File dataFolder, AsyncExecutor async, Logger logger) {
        this.config = config;
        this.dialect = SqlDialect.from(config.type());
        this.async = async;
        this.logger = logger;
    }

    @Override
    public String type() {
        return config.type().name().toLowerCase();
    }

    @Override
    public StorageConfig config() {
        return config;
    }

    @Override
    public CompletableFuture<Void> init() {
        return async.supply(() -> {
            try {
                openDataSource();
                migrate();
                logger.info("Storage backend '" + type() + "' initialized.");
                return null;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });
    }

    private void openDataSource() {
        HikariConfig hc = new HikariConfig();
        prefix = config.tablePrefix() == null || config.tablePrefix().isEmpty() ? "au_" : config.tablePrefix();
        switch (config.type()) {
            case SQLITE -> {
                File dbFile = config.sqliteFile() != null
                        ? new File(config.sqliteFile())
                        : new File("plugins/AdminUtilz/data/adminutilz.db");
                dbFile.getParentFile().mkdirs();
                hc.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
                hc.setDriverClassName("org.sqlite.JDBC");
                hc.addDataSourceProperty("journal_mode", "WAL");
                hc.addDataSourceProperty("busy_timeout", "5000");
                hc.addDataSourceProperty("synchronous", "NORMAL");
                hc.addDataSourceProperty("foreign_keys", "ON");
            }
            case MYSQL -> {
                hc.setJdbcUrl("jdbc:mysql://" + config.host() + ":" + config.port() + "/"
                        + config.database() + "?useSSL=" + config.ssl()
                        + "&allowPublicKeyRetrieval=true&serverTimezone=UTC");
                hc.setDriverClassName("com.mysql.cj.jdbc.Driver");
                hc.setUsername(config.username());
                hc.setPassword(config.password());
            }
            case MARIADB -> {
                hc.setJdbcUrl("jdbc:mariadb://" + config.host() + ":" + config.port() + "/"
                        + config.database() + "?useSsl=" + config.ssl());
                hc.setDriverClassName("org.mariadb.jdbc.Driver");
                hc.setUsername(config.username());
                hc.setPassword(config.password());
            }
            case POSTGRESQL -> {
                String schema = config.schema() == null || config.schema().isEmpty()
                        ? "public" : config.schema();
                hc.setJdbcUrl("jdbc:postgresql://" + config.host() + ":" + config.port() + "/"
                        + config.database() + "?ssl=" + config.ssl() + "&currentSchema=" + schema);
                hc.setDriverClassName("org.postgresql.Driver");
                hc.setUsername(config.username());
                hc.setPassword(config.password());
            }
            default -> throw new IllegalStateException("Unsupported SQL type " + config.type());
        }
        hc.setMaximumPoolSize(Math.max(1, config.poolSize()));
        hc.setPoolName("AdminUtilz-" + type());
        hc.setConnectionTimeout(10_000);
        dataSource = new HikariDataSource(hc);
    }

    private void migrate() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + prefix + "schema_migrations ("
                    + "version INTEGER NOT NULL, applied_at BIGINT NOT NULL, PRIMARY KEY (version))");
            int current = 0;
            try (ResultSet rs = st.executeQuery("SELECT MAX(version) FROM " + prefix + "schema_migrations")) {
                if (rs.next()) {
                    current = rs.getInt(1);
                }
            }
            for (int v = current + 1; v <= SCHEMA_VERSION; v++) {
                for (String ddl : migration(v)) {
                    st.executeUpdate(ddl);
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO " + prefix + "schema_migrations (version, applied_at) VALUES (?, ?)")) {
                    ps.setInt(1, v);
                    ps.setLong(2, System.currentTimeMillis());
                    ps.executeUpdate();
                }
            }
        }
    }

    private List<String> migration(int version) {
        String t = prefix;
        String bool = dialect == SqlDialect.POSTGRESQL ? "BOOLEAN" : "INTEGER";
        return List.of(
                "CREATE TABLE IF NOT EXISTS " + t + "staff_data (uuid VARCHAR(36) PRIMARY KEY, payload TEXT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + t + "profiles (uuid VARCHAR(36) NOT NULL, profile VARCHAR(32) NOT NULL, payload TEXT NOT NULL, PRIMARY KEY (uuid, profile))",
                "CREATE TABLE IF NOT EXISTS " + t + "balances (uuid VARCHAR(36) NOT NULL, k VARCHAR(64) NOT NULL, v DOUBLE PRECISION NOT NULL, PRIMARY KEY (uuid, k))",
                "CREATE TABLE IF NOT EXISTS " + t + "flags (uuid VARCHAR(36) NOT NULL, k VARCHAR(64) NOT NULL, v TEXT, PRIMARY KEY (uuid, k))",
                "CREATE TABLE IF NOT EXISTS " + t + "ip_history (" + dialect.autoIncrementPrimaryKey("id")
                        + ", uuid VARCHAR(36) NOT NULL, name VARCHAR(64), ip VARCHAR(64) NOT NULL, ts BIGINT NOT NULL,"
                        + " country VARCHAR(64), country_code VARCHAR(8), city VARCHAR(128))",
                "CREATE TABLE IF NOT EXISTS " + t + "ip_index (ip VARCHAR(64) NOT NULL, uuid VARCHAR(36) NOT NULL, PRIMARY KEY (ip, uuid))",
                "CREATE TABLE IF NOT EXISTS " + t + "alts (uuid VARCHAR(36) NOT NULL, alt VARCHAR(36) NOT NULL, PRIMARY KEY (uuid, alt))",
                "CREATE TABLE IF NOT EXISTS " + t + "graves (id VARCHAR(36) PRIMARY KEY, owner_uuid VARCHAR(36) NOT NULL,"
                        + " owner_name VARCHAR(64), world VARCHAR(64), x DOUBLE PRECISION, y DOUBLE PRECISION, z DOUBLE PRECISION,"
                        + " yaw DOUBLE PRECISION, pitch DOUBLE PRECISION, items TEXT, experience INTEGER,"
                        + " created_at BIGINT, protected_until BIGINT, claimed " + bool + ")",
                "CREATE TABLE IF NOT EXISTS " + t + "panic (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + t + "audit (" + dialect.autoIncrementPrimaryKey("id")
                        + ", ts BIGINT NOT NULL, actor_uuid VARCHAR(36), actor_name VARCHAR(64),"
                        + " action VARCHAR(64), target VARCHAR(128), details TEXT)",
                "CREATE TABLE IF NOT EXISTS " + t + "risk_cache (ip VARCHAR(64) PRIMARY KEY, payload TEXT NOT NULL, checked_at BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + t + "combat_log (uuid VARCHAR(36) PRIMARY KEY, items TEXT)");
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T apply(Connection c) throws SQLException;
    }

    private <T> CompletableFuture<T> query(SqlWork<T> work) {
        return async.supply(() -> {
            try (Connection c = dataSource.getConnection()) {
                return work.apply(c);
            } catch (SQLException e) {
                throw new CompletionException(e);
            }
        });
    }

    private String uuidParam(UUID uuid) {
        return uuid.toString();
    }

    @Override
    public CompletableFuture<StaffData> staffData(UUID uuid) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT payload FROM " + prefix + "staff_data WHERE uuid = ?")) {
                ps.setString(1, uuidParam(uuid));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return StaffData.fromMap(gson.fromJson(rs.getString(1),
                                new TypeToken<Map<String, Object>>() {}.getType()));
                    }
                }
            }
            return new StaffData();
        });
    }

    @Override
    public CompletableFuture<Void> saveStaffData(UUID uuid, StaffData data) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(insertOrReplace("staff_data", new String[]{"uuid"}, "uuid", "payload"))) {
                ps.setString(1, uuidParam(uuid));
                ps.setString(2, gson.toJson(data.toMap()));
                ps.executeUpdate();
            }
            return null;
        });
    }

    private String insertOrReplace(String table, String[] conflictCols, String... columns) {
        StringBuilder cols = new StringBuilder();
        StringBuilder marks = new StringBuilder();
        for (int i = 0; i < columns.length; i++) {
            if (i > 0) {
                cols.append(", ");
                marks.append(", ");
            }
            cols.append(dialect.quote(columns[i]));
            marks.append("?");
        }
        String conflict = String.join(", ", java.util.Arrays.stream(conflictCols)
                .map(dialect::quote).toList());
        String last = columns[columns.length - 1];
        String fullTable = dialect.quote(prefix + table);
        String base = "INSERT INTO " + fullTable + " (" + cols + ") VALUES (" + marks + ")";
        return switch (dialect) {
            case MYSQL, MARIADB -> base + " ON DUPLICATE KEY UPDATE " + dialect.quote(last)
                    + " = VALUES(" + dialect.quote(last) + ")";
            case POSTGRESQL -> base + " ON CONFLICT (" + conflict + ") DO UPDATE SET "
                    + dialect.quote(last) + " = EXCLUDED." + dialect.quote(last);
            case SQLITE -> "INSERT OR REPLACE INTO " + fullTable
                    + " (" + cols + ") VALUES (" + marks + ")";
        };
    }

    @Override
    public CompletableFuture<ProfileData> profile(UUID uuid, String profile) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT payload FROM " + prefix + "profiles WHERE uuid = ? AND profile = ?")) {
                ps.setString(1, uuidParam(uuid));
                ps.setString(2, profile);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return ProfileData.fromMap(gson.fromJson(rs.getString(1),
                                new TypeToken<Map<String, Object>>() {}.getType()));
                    }
                }
            }
            return ProfileData.empty();
        });
    }

    @Override
    public CompletableFuture<Void> saveProfile(UUID uuid, String profile, ProfileData data) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    insertOrReplace("profiles", new String[]{"uuid", "profile"}, "uuid", "profile", "payload"))) {
                ps.setString(1, uuidParam(uuid));
                ps.setString(2, profile);
                ps.setString(3, gson.toJson(data.toMap()));
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Map<String, Double>> balances(UUID uuid) {
        return query(c -> {
            Map<String, Double> out = new LinkedHashMap<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT k, v FROM " + prefix + "balances WHERE uuid = ?")) {
                ps.setString(1, uuidParam(uuid));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.put(rs.getString(1), rs.getDouble(2));
                    }
                }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Void> saveBalances(UUID uuid, Map<String, Double> balances) {
        return query(c -> {
            try (PreparedStatement del = c.prepareStatement(
                    "DELETE FROM " + prefix + "balances WHERE uuid = ?");
                 PreparedStatement ins = c.prepareStatement(
                    "INSERT INTO " + prefix + "balances (uuid, k, v) VALUES (?, ?, ?)")) {
                del.setString(1, uuidParam(uuid));
                del.executeUpdate();
                for (Map.Entry<String, Double> e : balances.entrySet()) {
                    ins.setString(1, uuidParam(uuid));
                    ins.setString(2, e.getKey());
                    ins.setDouble(3, e.getValue());
                    ins.addBatch();
                }
                ins.executeBatch();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Map<String, String>> flags(UUID uuid) {
        return query(c -> {
            Map<String, String> out = new LinkedHashMap<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT k, v FROM " + prefix + "flags WHERE uuid = ?")) {
                ps.setString(1, uuidParam(uuid));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.put(rs.getString(1), rs.getString(2));
                    }
                }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Void> putFlags(UUID uuid, Map<String, String> flags) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(insertOrReplace("flags", new String[]{"uuid", "k"}, "uuid", "k", "v"))) {
                for (Map.Entry<String, String> e : flags.entrySet()) {
                    ps.setString(1, uuidParam(uuid));
                    ps.setString(2, e.getKey());
                    ps.setString(3, e.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> removeFlag(UUID uuid, String key) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM " + prefix + "flags WHERE uuid = ? AND k = ?")) {
                ps.setString(1, uuidParam(uuid));
                ps.setString(2, key);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<List<IpRecord>> ipHistory(UUID uuid) {
        return query(c -> {
            List<IpRecord> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT uuid, name, ip, ts, country, country_code, city FROM "
                            + prefix + "ip_history WHERE uuid = ? ORDER BY ts")) {
                ps.setString(1, uuidParam(uuid));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new IpRecord(UUID.fromString(rs.getString(1)), rs.getString(2),
                                rs.getString(3), rs.getLong(4), rs.getString(5), rs.getString(6),
                                rs.getString(7)));
                    }
                }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Void> addIpRecord(IpRecord record) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO " + prefix + "ip_history (uuid, name, ip, ts, country, country_code, city)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, uuidParam(record.playerUuid()));
                ps.setString(2, record.playerName());
                ps.setString(3, record.ip());
                ps.setLong(4, record.timestamp());
                ps.setString(5, record.country());
                ps.setString(6, record.countryCode());
                ps.setString(7, record.city());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(insertIgnoreSql("ip_index", "ip", "uuid"))) {
                ps.setString(1, record.ip());
                ps.setString(2, uuidParam(record.playerUuid()));
                ps.executeUpdate();
            }
            return null;
        });
    }

    private String insertIgnoreSql(String table, String col1, String col2) {
        return switch (dialect) {
            case MYSQL, MARIADB -> "INSERT IGNORE INTO " + prefix + table + " (" + col1 + ", " + col2 + ") VALUES (?, ?)";
            case SQLITE -> "INSERT OR IGNORE INTO " + prefix + table + " (" + col1 + ", " + col2 + ") VALUES (?, ?)";
            case POSTGRESQL -> "INSERT INTO " + prefix + table + " (" + col1 + ", " + col2 + ") VALUES (?, ?) ON CONFLICT (" + col1 + ", " + col2 + ") DO NOTHING";
        };
    }

    @Override
    public CompletableFuture<List<UUID>> uuidsSharingIp(String ip) {
        return query(c -> {
            List<UUID> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT uuid FROM " + prefix + "ip_index WHERE ip = ?")) {
                ps.setString(1, ip);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(UUID.fromString(rs.getString(1)));
                    }
                }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Set<UUID>> alts(UUID uuid) {
        return query(c -> {
            Set<UUID> out = new java.util.HashSet<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT alt FROM " + prefix + "alts WHERE uuid = ?")) {
                ps.setString(1, uuidParam(uuid));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(UUID.fromString(rs.getString(1)));
                    }
                }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Void> linkAlt(UUID uuid, UUID alt) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(insertIgnoreSql("alts", "uuid", "alt"))) {
                ps.setString(1, uuidParam(uuid));
                ps.setString(2, uuidParam(alt));
                ps.executeUpdate();
                ps.setString(1, uuidParam(alt));
                ps.setString(2, uuidParam(uuid));
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<List<GraveRecord>> graves(UUID owner) {
        return query(c -> {
            List<GraveRecord> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT * FROM " + prefix + "graves WHERE owner_uuid = ? ORDER BY created_at DESC")) {
                ps.setString(1, uuidParam(owner));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        GraveRecord g = mapGrave(rs);
                        if (g != null) {
                            out.add(g);
                        }
                    }
                }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<List<GraveRecord>> allGraves() {
        return query(c -> {
            List<GraveRecord> out = new ArrayList<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT * FROM " + prefix + "graves ORDER BY created_at DESC")) {
                while (rs.next()) {
                    GraveRecord g = mapGrave(rs);
                    if (g != null) {
                        out.add(g);
                    }
                }
            }
            return out;
        });
    }

    private GraveRecord mapGrave(ResultSet rs) throws SQLException {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", rs.getString("id"));
            map.put("owner-uuid", rs.getString("owner_uuid"));
            map.put("owner-name", rs.getString("owner_name"));
            map.put("world", rs.getString("world"));
            map.put("x", rs.getDouble("x"));
            map.put("y", rs.getDouble("y"));
            map.put("z", rs.getDouble("z"));
            map.put("yaw", rs.getDouble("yaw"));
            map.put("pitch", rs.getDouble("pitch"));
            map.put("items", gson.fromJson(rs.getString("items"),
                    new TypeToken<List<Map<String, Object>>>() {}.getType()));
            map.put("experience", rs.getInt("experience"));
            map.put("created-at", rs.getLong("created_at"));
            map.put("protected-until", rs.getLong("protected_until"));
            map.put("claimed", rs.getBoolean("claimed"));
            return GraveRecord.fromMap(map);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to map grave row", e);
            return null;
        }
    }

    @Override
    public CompletableFuture<GraveRecord> grave(UUID graveId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT * FROM " + prefix + "graves WHERE id = ?")) {
                ps.setString(1, graveId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapGrave(rs);
                    }
                }
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Boolean> claimGrave(UUID graveId, UUID claimer) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE " + prefix + "graves SET claimed = " + claimedTrue()
                            + " WHERE id = ? AND claimed = " + claimedFalse())) {
                ps.setString(1, graveId.toString());
                return ps.executeUpdate() == 1;
            }
        });
    }

    private String claimedTrue() {
        return dialect == SqlDialect.POSTGRESQL ? "TRUE" : "1";
    }

    private String claimedFalse() {
        return dialect == SqlDialect.POSTGRESQL ? "FALSE" : "0";
    }

    @Override
    public CompletableFuture<Void> saveGrave(GraveRecord grave) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(insertOrReplace("graves", new String[]{"id"},
                    "id", "owner_uuid", "owner_name", "world", "x", "y", "z", "yaw", "pitch",
                    "items", "experience", "created_at", "protected_until", "claimed"))) {
                ps.setString(1, grave.id().toString());
                ps.setString(2, uuidParam(grave.ownerUuid()));
                ps.setString(3, grave.ownerName());
                ps.setString(4, grave.world());
                ps.setDouble(5, grave.x());
                ps.setDouble(6, grave.y());
                ps.setDouble(7, grave.z());
                ps.setDouble(8, grave.yaw());
                ps.setDouble(9, grave.pitch());
                ps.setString(10, gson.toJson(ProfileData.serializeItems(grave.items())));
                ps.setInt(11, grave.experience());
                ps.setLong(12, grave.createdAt());
                ps.setLong(13, grave.protectedUntil());
                ps.setBoolean(14, grave.claimed());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Boolean> deleteGrave(UUID graveId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + prefix + "graves WHERE id = ?")) {
                ps.setString(1, graveId.toString());
                return ps.executeUpdate() == 1;
            }
        });
    }

    @Override
    public CompletableFuture<PanicState> panicState() {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT payload FROM " + prefix + "panic WHERE id = 1")) {
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return PanicState.fromMap(gson.fromJson(rs.getString(1),
                                new TypeToken<Map<String, Object>>() {}.getType()));
                    }
                }
            }
            return PanicState.inactive();
        });
    }

    @Override
    public CompletableFuture<Void> savePanicState(PanicState state) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    insertOrReplace("panic", new String[]{"id"}, "id", "payload"))) {
                ps.setInt(1, 1);
                ps.setString(2, gson.toJson(state.toMap()));
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> appendAudit(AuditEntry entry) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO " + prefix + "audit (ts, actor_uuid, actor_name, action, target, details)"
                            + " VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, entry.timestamp());
                ps.setString(2, entry.actorUuid() == null ? null : entry.actorUuid().toString());
                ps.setString(3, entry.actorName());
                ps.setString(4, entry.action());
                ps.setString(5, entry.target());
                ps.setString(6, entry.details());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM " + prefix + "audit WHERE id NOT IN (SELECT id FROM "
                            + prefix + "audit ORDER BY id DESC LIMIT " + AUDIT_LIMIT + ")")) {
                ps.executeUpdate();
            } catch (SQLException ignored) {
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<IpInfo> cachedIpInfo(String ip) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT payload FROM " + prefix + "risk_cache WHERE ip = ?")) {
                ps.setString(1, ip);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return IpInfo.fromMap(gson.fromJson(rs.getString(1),
                                new TypeToken<Map<String, Object>>() {}.getType()));
                    }
                }
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> cacheIpInfo(String ip, IpInfo info) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(insertOrReplace("risk_cache", new String[]{"ip"}, "ip", "payload", "checked_at"))) {
                ps.setString(1, ip);
                ps.setString(2, gson.toJson(info.toMap()));
                ps.setLong(3, info.checkedAt());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<List<ItemStack>> combatLog(UUID uuid) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT items FROM " + prefix + "combat_log WHERE uuid = ?")) {
                ps.setString(1, uuidParam(uuid));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String json = rs.getString(1);
                        if (json == null) {
                            return List.of();
                        }
                        List<Map<String, Object>> maps = gson.fromJson(json,
                                new TypeToken<List<Map<String, Object>>>() {}.getType());
                        return ProfileData.deserializeItems(maps);
                    }
                }
            }
            return List.of();
        });
    }

    @Override
    public CompletableFuture<Void> saveCombatLog(UUID uuid, List<ItemStack> items) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(insertOrReplace("combat_log", new String[]{"uuid"}, "uuid", "items"))) {
                ps.setString(1, uuidParam(uuid));
                ps.setString(2, gson.toJson(ProfileData.serializeItems(items)));
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> flush() {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> close() {
        return CompletableFuture.runAsync(() -> {
            if (dataSource != null) {
                dataSource.close();
            }
        });
    }
}
