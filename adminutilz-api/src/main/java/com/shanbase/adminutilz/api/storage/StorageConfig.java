package com.shanbase.adminutilz.api.storage;

import java.util.Map;

public record StorageConfig(StorageType type, String sqliteFile, String host, int port,
                           String database, String username, String password,
                           String tablePrefix, boolean ssl, int poolSize,
                           String schema, boolean splitByPlayer,
                           int autosaveSeconds, Map<String, String> extra) {

    public static StorageConfig yamlDefaults() {
        return new StorageConfig(StorageType.YAML, null, null, 0, null, null, null,
                "au_", false, 10, null, false, 30, Map.of());
    }
}
