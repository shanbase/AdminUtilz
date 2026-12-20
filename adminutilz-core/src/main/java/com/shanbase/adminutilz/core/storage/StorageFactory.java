package com.shanbase.adminutilz.core.storage;

import com.shanbase.adminutilz.api.storage.StorageConfig;
import com.shanbase.adminutilz.api.storage.StorageProvider;
import com.shanbase.adminutilz.api.storage.StorageType;
import com.shanbase.adminutilz.api.util.AsyncExecutor;
import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;

public final class StorageFactory {
    private StorageFactory() {
    }

    public static StorageProvider create(ConfigurationSection section, File dataFolder,
                                         AsyncExecutor async, Logger logger) {
        StorageConfig config = parse(section, dataFolder);
        return switch (config.type()) {
            case YAML -> new YamlStorageProvider(dataFolder, config, async, logger);
            case SQLITE, MYSQL, MARIADB, POSTGRESQL -> new JdbcStorageProvider(config, dataFolder, async, logger);
        };
    }

    public static StorageConfig parse(ConfigurationSection section, File dataFolder) {
        String raw = section == null ? "yaml" : section.getString("type", "yaml");
        StorageType type;
        try {
            type = StorageType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            type = StorageType.YAML;
        }
        Map<String, String> extra = new HashMap<>();
        ConfigurationSection extraSection = section == null ? null : section.getConfigurationSection("extra");
        if (extraSection != null) {
            for (String key : extraSection.getKeys(false)) {
                extra.put(key, extraSection.getString(key, ""));
            }
        }
        return new StorageConfig(
                type,
                section == null ? null : section.getString("sqlite.file",
                        new File(dataFolder, "data/adminutilz.db").getAbsolutePath()),
                section == null ? null : section.getString("mysql.host", "localhost"),
                section == null ? 3306 : section.getInt("mysql.port", 3306),
                section == null ? null : section.getString("mysql.database", "adminutilz"),
                section == null ? null : section.getString("mysql.username", "root"),
                section == null ? null : section.getString("mysql.password", ""),
                section == null ? "au_" : section.getString("mysql.table-prefix", "au_"),
                section == null ? false : section.getBoolean("mysql.ssl", false),
                section == null ? 10 : section.getInt("pool.size", 10),
                section == null ? null : section.getString("postgresql.schema", "public"),
                section == null ? false : section.getBoolean("yaml.split-by-player", false),
                section == null ? 30 : section.getInt("yaml.autosave-seconds", 30),
                extra);
    }
}
