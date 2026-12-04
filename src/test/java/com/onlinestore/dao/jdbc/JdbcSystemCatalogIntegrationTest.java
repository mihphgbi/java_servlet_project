package com.onlinestore.dao.jdbc;

import com.onlinestore.model.Product;
import com.onlinestore.model.ProductStatus;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "SEREIN_TEST_DB_URL", matches = ".+")
class JdbcSystemCatalogIntegrationTest {
    @Test
    void seedsTwentySystemProductsWithoutAccountsAndPreservesExistingDataOnRerun() throws Exception {
        try (HikariDataSource dataSource = dataSource();
             Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            // Seed checks read their target tables, which MySQL disallows with temporary tables.
            // Unique names isolate these fixtures from application tables and concurrent test runs.
            String prefix = "seed_test_" + java.util.UUID.randomUUID().toString().replace("-", "") + "_";
            try {
                for (String table : List.of("categories", "products", "product_audit_logs")) {
                    statement.executeUpdate(replaceSeedTables(tableDdl(table), prefix)
                            .replaceAll("CONSTRAINT (\\w+)", "CONSTRAINT " + prefix + "$1"));
                }
                runSeed(statement, prefix);
                assertEquals(6, count(statement, replaceSeedTables("categories", prefix)));
                assertEquals(20, count(statement, replaceSeedTables("products WHERE created_by IS NULL AND status = 'ACTIVE' AND price > 0 AND stock_quantity > 0", prefix)));
                assertEquals(20, count(statement, replaceSeedTables("product_audit_logs WHERE action = 'CREATE' AND changed_by IS NULL AND changed_by_name = 'System'", prefix)));

                statement.executeUpdate(replaceSeedTables("UPDATE products SET price = 123.45, status = 'DELETED' WHERE sku = 'DOLL-MIKU-SAKURA-001'", prefix));
                statement.executeUpdate(replaceSeedTables("UPDATE categories SET description = 'Edited', status = 'INACTIVE' WHERE slug = 'artbook-sach'", prefix));
                statement.executeUpdate(replaceSeedTables("UPDATE categories SET status = 'DELETED' WHERE slug = 'goods-game'", prefix));
                runSeed(statement, prefix);
                assertEquals(6, count(statement, replaceSeedTables("categories", prefix)));
                assertEquals(20, count(statement, replaceSeedTables("products", prefix)));
                assertEquals(20, count(statement, replaceSeedTables("product_audit_logs", prefix)));
                assertEquals(1, count(statement, replaceSeedTables("products WHERE sku = 'DOLL-MIKU-SAKURA-001' AND price = 123.45 AND status = 'DELETED'", prefix)));
                assertEquals(1, count(statement, replaceSeedTables("categories WHERE slug = 'artbook-sach' AND description = 'Edited' AND status = 'INACTIVE'", prefix)));
                assertEquals(1, count(statement, replaceSeedTables("categories WHERE slug = 'goods-game' AND status = 'DELETED'", prefix)));
            } finally {
                for (String table : List.of("product_audit_logs", "products", "categories")) {
                    statement.executeUpdate("DROP TABLE IF EXISTS " + prefix + table);
                }
            }
        }
    }

    @Test
    void creatorNamesUseAdminOrAgentAndOtherwiseSystemAndDaoAcceptsNullCreator() throws Exception {
        try (HikariDataSource dataSource = dataSource()) {
            prepareTemporaryTables(dataSource);
            JdbcProductDao dao = new JdbcProductDao(dataSource);
            long productId;
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO categories (id, name, slug) VALUES (1, 'Test', 'test')");
                statement.executeUpdate("""
                        INSERT INTO users (id, email, password_hash, full_name, role) VALUES
                        (17, 'admin@serein.test', 'unused', 'Admin', 'ADMIN'),
                        (22, 'agent@serein.test', 'unused', 'Agent', 'AGENT'),
                        (30, 'customer@serein.test', 'unused', 'Customer', 'CUSTOMER')
                        """);
                productId = dao.create(connection, new Product(
                        0, 1, "SYSTEM-TEST", "Test", "system-test", null, new BigDecimal("100.00"), 5,
                        null, ProductStatus.ACTIVE, false, null, null, "Test", null, null
                ));
            }
            assertNull(dao.findById(productId).orElseThrow().getCreatedBy());
            assertEquals("System", dao.findById(productId).orElseThrow().getCreatorName());
            for (var creator : java.util.Map.of(17, "Admin", 22, "Agent", 30, "System", 99, "System").entrySet()) {
                try (Connection connection = dataSource.getConnection();
                     var statement = connection.prepareStatement("UPDATE products SET created_by = ? WHERE id = ?")) {
                    statement.setInt(1, creator.getKey());
                    statement.setLong(2, productId);
                    statement.executeUpdate();
                }
                assertEquals(creator.getValue(), dao.findById(productId).orElseThrow().getCreatorName());
            }
        }
    }

    private HikariDataSource dataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(System.getenv("SEREIN_TEST_DB_URL"));
        config.setUsername(System.getenv("SEREIN_TEST_DB_USERNAME"));
        config.setPassword(System.getenv("SEREIN_TEST_DB_PASSWORD"));
        config.setMaximumPoolSize(1);
        config.setMaxLifetime(0);
        config.setConnectionTimeout(5_000);
        return new HikariDataSource(config);
    }

    private void prepareTemporaryTables(HikariDataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            for (String table : List.of("users", "categories", "products", "product_images", "product_audit_logs")) {
                statement.executeUpdate(tableDdl(table).replace("CREATE TABLE", "CREATE TEMPORARY TABLE"));
            }
        }
    }

    private String tableDdl(String table) throws Exception {
        // MySQL temporary tables cannot have foreign keys. All other schema rules are retained.
        String schema = Files.readString(Path.of("database/schema.sql"));
        return java.util.Arrays.stream(schema.split(";"))
                .map(String::strip)
                .filter(sql -> sql.startsWith("CREATE TABLE IF NOT EXISTS " + table + " ("))
                .findFirst().orElseThrow()
                .replace("CREATE TABLE IF NOT EXISTS", "CREATE TABLE")
                .replaceAll("(?s),\\s*CONSTRAINT \\w+\\s+FOREIGN KEY.*?ON UPDATE \\w+ ON DELETE (?:SET NULL|CASCADE|RESTRICT)", "");
    }

    private String replaceSeedTables(String sql, String prefix) {
        return sql.replaceAll("\\b(categories|products|product_audit_logs)\\b", prefix + "$1");
    }

    private void runSeed(Statement statement, String prefix) throws Exception {
        String seed = Files.readString(Path.of("database/seed.sql")).replaceAll("(?m)^--.*$", "");
        for (String sql : seed.split(";")) {
            if (!sql.isBlank() && !sql.strip().equalsIgnoreCase("USE online_store")) {
                statement.execute(replaceSeedTables(sql, prefix));
            }
        }
    }

    private int count(Statement statement, String fromClause) throws Exception {
        try (var rows = statement.executeQuery("SELECT COUNT(*) FROM " + fromClause)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }
}
