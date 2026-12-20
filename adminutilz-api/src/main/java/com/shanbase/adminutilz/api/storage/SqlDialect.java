package com.shanbase.adminutilz.api.storage;

import java.util.Locale;

public enum SqlDialect {
    SQLITE,
    MYSQL,
    MARIADB,
    POSTGRESQL;

    public static SqlDialect from(StorageType type) {
        return switch (type) {
            case SQLITE -> SQLITE;
            case MYSQL -> MYSQL;
            case MARIADB -> MARIADB;
            case POSTGRESQL -> POSTGRESQL;
            case YAML -> throw new IllegalArgumentException("YAML is not a SQL dialect");
        };
    }

    public String quote(String identifier) {
        return switch (this) {
            case MYSQL, MARIADB -> "`" + identifier + "`";
            case POSTGRESQL -> "\"" + identifier + "\"";
            case SQLITE -> "\"" + identifier + "\"";
        };
    }

    public String upsertIgnore(String table, String conflictColumn) {
        return switch (this) {
            case MYSQL, MARIADB -> "INSERT IGNORE INTO " + table;
            case POSTGRESQL -> "INSERT INTO " + table + " ON CONFLICT (" + conflictColumn + ") DO NOTHING";
            case SQLITE -> "INSERT OR IGNORE INTO " + table;
        };
    }

    public boolean supportsReturning() {
        return this == POSTGRESQL;
    }

    public String autoIncrementPrimaryKey(String column) {
        return switch (this) {
            case MYSQL, MARIADB -> column + " BIGINT AUTO_INCREMENT PRIMARY KEY";
            case POSTGRESQL -> column + " BIGSERIAL PRIMARY KEY";
            case SQLITE -> column + " INTEGER PRIMARY KEY AUTOINCREMENT";
        };
    }

    public String booleanType() {
        return switch (this) {
            case MYSQL, MARIADB, SQLITE -> "TINYINT(1)";
            case POSTGRESQL -> "BOOLEAN";
        };
    }

    public static SqlDialect parse(String name) {
        return SqlDialect.valueOf(name.trim().toUpperCase(Locale.ROOT));
    }
}
