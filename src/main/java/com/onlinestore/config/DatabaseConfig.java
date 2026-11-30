package com.onlinestore.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public final class DatabaseConfig {
    private static final String MYSQL_DRIVER_CLASS_NAME = "com.mysql.cj.jdbc.Driver";
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/online_store"
                    + "?useUnicode=true&characterEncoding=UTF-8"
                    + "&serverTimezone=Asia/Ho_Chi_Minh"
                    + "&allowPublicKeyRetrieval=true&useSSL=false";
    private static final int DEFAULT_POOL_SIZE = 10;

    private DatabaseConfig() {
    }

    public static HikariDataSource createDataSource() {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName(MYSQL_DRIVER_CLASS_NAME);
        config.setJdbcUrl(readSetting("db.url", "DB_URL", DEFAULT_URL));
        config.setUsername(readSetting("db.username", "DB_USERNAME", "root"));
        config.setPassword(readSetting("db.password", "DB_PASSWORD", ""));
        config.setMaximumPoolSize(readPositiveInt("db.pool.size", "DB_POOL_SIZE", DEFAULT_POOL_SIZE));
        config.setMinimumIdle(2);
        config.setConnectionTimeout(10_000);
        config.setIdleTimeout(300_000);
        config.setMaxLifetime(1_800_000);
        config.setInitializationFailTimeout(-1);
        config.setPoolName("online-sales-pool");
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        config.addDataSourceProperty("useServerPrepStmts", "true");
        return new HikariDataSource(config);
    }

    private static String readSetting(String systemProperty, String environmentVariable, String defaultValue) {
        String value = System.getProperty(systemProperty);
        if (value == null || value.isBlank()) {
            value = System.getenv(environmentVariable);
        }
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private static int readPositiveInt(String systemProperty, String environmentVariable, int defaultValue) {
        String value = readSetting(systemProperty, environmentVariable, Integer.toString(defaultValue));
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : defaultValue;
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }
}

