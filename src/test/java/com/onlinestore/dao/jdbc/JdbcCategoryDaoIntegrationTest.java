package com.onlinestore.dao.jdbc;

import com.onlinestore.exception.DuplicateCategoryException;
import com.onlinestore.model.Category;
import com.onlinestore.model.CategoryStatus;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "SEREIN_TEST_DB_URL", matches = ".+")
class JdbcCategoryDaoIntegrationTest {
    @Test
    void keepsDeletedCategoryRowAndPreventsEditingIt() throws Exception {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(System.getenv("SEREIN_TEST_DB_URL"));
        config.setUsername(System.getenv("SEREIN_TEST_DB_USERNAME"));
        config.setPassword(System.getenv("SEREIN_TEST_DB_PASSWORD"));
        config.setMaximumPoolSize(1);
        config.setMaxLifetime(0);

        try (HikariDataSource dataSource = new HikariDataSource(config)) {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TEMPORARY TABLE categories (
                            id BIGINT AUTO_INCREMENT PRIMARY KEY,
                            name VARCHAR(120) NOT NULL UNIQUE,
                            slug VARCHAR(140) NOT NULL UNIQUE,
                            description VARCHAR(500),
                            status ENUM('ACTIVE', 'INACTIVE', 'DELETED') NOT NULL
                        ) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci
                        """);
            }

            JdbcCategoryDao dao = new JdbcCategoryDao(dataSource);
            dao.create(new Category(0, "Đồ chơi", "do-choi", "Mô tả", CategoryStatus.ACTIVE));
            Category category = dao.findForManagement(1, 0).get(0);
            assertEquals("Mô tả", dao.findById(category.id()).orElseThrow().description());
            assertThrows(DuplicateCategoryException.class,
                    () -> dao.create(new Category(0, "Khác", "do-choi", null, CategoryStatus.ACTIVE)));

            Category updated = new Category(category.id(), "Artbook", "artbook", null, CategoryStatus.INACTIVE);
            assertTrue(dao.update(updated));
            assertEquals(updated, dao.findById(category.id()).orElseThrow());
            assertTrue(dao.delete(category.id()));
            assertTrue(dao.findForManagement(1, 0).isEmpty());
            assertTrue(dao.findById(category.id()).isEmpty());
            assertFalse(dao.update(updated));
            assertFalse(dao.delete(category.id()));

            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement();
                 var rows = statement.executeQuery("SELECT status FROM categories")) {
                assertTrue(rows.next());
                assertEquals("DELETED", rows.getString("status"));
            }
        }
    }
}
