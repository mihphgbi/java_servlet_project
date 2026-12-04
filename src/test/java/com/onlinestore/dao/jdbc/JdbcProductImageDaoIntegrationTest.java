package com.onlinestore.dao.jdbc;

import com.onlinestore.model.ProductImage;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "SEREIN_TEST_DB_URL", matches = ".+")
class JdbcProductImageDaoIntegrationTest {
    @Test
    void singleImageCanBeReplacedRemovedAndRolledBack() throws Exception {
        try (HikariDataSource dataSource = dataSource()) {
            createTemporaryImages(dataSource, "database/schema.sql");
            JdbcProductImageDao dao = new JdbcProductImageDao(dataSource);
            assertTrue(dao.findByProductId(5).isEmpty());

            try (Connection connection = dataSource.getConnection()) {
                dao.replace(connection, image("first.png"));
            }
            assertEquals("first.png", dao.findByProductId(5).orElseThrow().getStorageKey());

            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(false);
                dao.replace(connection, image("rolled-back.png"));
                connection.rollback();
            }
            assertEquals("first.png", dao.findByProductId(5).orElseThrow().getStorageKey());

            try (Connection connection = dataSource.getConnection()) {
                dao.replace(connection, image("replacement.png"));
            }
            assertEquals("replacement.png", dao.findByProductId(5).orElseThrow().getStorageKey());
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                assertThrows(SQLIntegrityConstraintViolationException.class, () -> statement.executeUpdate("""
                        INSERT INTO product_images
                            (product_id, storage_key, image_url, original_filename, content_type, size_bytes)
                        VALUES (5, 'extra.png', '/product-images/extra.png', 'extra.png', 'image/png', 8)
                        """));
                dao.delete(connection, 5);
            }
            assertTrue(dao.findByProductId(5).isEmpty());
        }
    }

    @Test
    void migrationPreservesDisplayedImageAndEnforcesSingleImage() throws Exception {
        try (HikariDataSource dataSource = dataSource()) {
            createTemporaryImages(dataSource, "database/migrations/009_product_images.sql");
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        INSERT INTO product_images
                            (id, product_id, storage_key, image_url, original_filename, content_type,
                             size_bytes, sort_order, is_cover)
                        VALUES
                            (1, 5, 'first.png', '/first.png', 'first.png', 'image/png', 8, 0, FALSE),
                            (2, 5, 'cover.png', '/cover.png', 'cover.png', 'image/png', 8, 1, TRUE),
                            (3, 6, 'later.png', '/later.png', 'later.png', 'image/png', 8, 1, FALSE),
                            (4, 6, 'earlier.png', '/earlier.png', 'earlier.png', 'image/png', 8, 0, FALSE),
                            (5, 6, 'tie.png', '/tie.png', 'tie.png', 'image/png', 8, 0, FALSE)
                        """);
                String migration = Files.readString(Path.of("database/migrations/010_single_product_image.sql"))
                        .replaceAll("(?m)^--.*$", "");
                for (String command : migration.split(";")) {
                    String sql = command.strip();
                    if (!sql.isEmpty() && !sql.startsWith("SET ") && !sql.startsWith("USE ")) {
                        statement.executeUpdate(sql);
                    }
                }
                try (var rows = statement.executeQuery("SELECT COUNT(*) FROM product_images")) {
                    assertTrue(rows.next());
                    assertEquals(2, rows.getInt(1));
                }
                assertThrows(SQLIntegrityConstraintViolationException.class, () -> statement.executeUpdate("""
                        INSERT INTO product_images
                            (product_id, storage_key, image_url, original_filename, content_type, size_bytes)
                        VALUES (5, 'extra.png', '/extra.png', 'extra.png', 'image/png', 8)
                        """));
                try (var columns = statement.executeQuery("SHOW COLUMNS FROM product_images")) {
                    while (columns.next()) {
                        String name = columns.getString("Field");
                        assertTrue(!name.equals("sort_order") && !name.equals("is_cover"));
                    }
                }
            }
            JdbcProductImageDao dao = new JdbcProductImageDao(dataSource);
            assertEquals("cover.png", dao.findByProductId(5).orElseThrow().getStorageKey());
            assertEquals("earlier.png", dao.findByProductId(6).orElseThrow().getStorageKey());
        }
    }

    private void createTemporaryImages(HikariDataSource dataSource, String schemaPath) throws Exception {
        String schema = Files.readString(Path.of(schemaPath));
        int start = schema.indexOf("CREATE TABLE IF NOT EXISTS product_images");
        String sql = schema.substring(start, schema.indexOf(';', start))
                .replace("CREATE TABLE IF NOT EXISTS", "CREATE TEMPORARY TABLE")
                .replaceAll("(?s),\\s*CONSTRAINT fk_product_images_product.*?ON UPDATE RESTRICT ON DELETE CASCADE", "");
        // Connection-local temporary tables keep the configured database untouched.
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private ProductImage image(String storageKey) {
        return new ProductImage(0, 5, storageKey, "/product-images/" + storageKey,
                storageKey, "image/png", 8, null);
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
}
