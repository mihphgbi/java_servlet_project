package com.onlinestore.dao.jdbc;

import com.onlinestore.model.AccountSummary;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.model.User;
import com.onlinestore.config.JdbcTransactionManager;
import com.onlinestore.exception.DuplicateUserException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@EnabledIfEnvironmentVariable(named = "SEREIN_TEST_DB_URL", matches = ".+")
class JdbcUserDaoIntegrationTest {
    @Test
    void searchesAndFiltersWithStablePagination() throws Exception {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(System.getenv("SEREIN_TEST_DB_URL"));
        config.setUsername(System.getenv("SEREIN_TEST_DB_USERNAME"));
        config.setPassword(System.getenv("SEREIN_TEST_DB_PASSWORD"));
        // MySQL temporary tables are visible only to the connection that created them.
        config.setMaximumPoolSize(1);
        config.setMaxLifetime(0);
        config.setConnectionTimeout(5_000);

        try (HikariDataSource dataSource = new HikariDataSource(config)) {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TEMPORARY TABLE users (
                            id BIGINT AUTO_INCREMENT PRIMARY KEY,
                            full_name VARCHAR(150) NOT NULL,
                            email VARCHAR(255) NOT NULL UNIQUE,
                            role ENUM('ADMIN', 'AGENT', 'CUSTOMER') NOT NULL,
                            status ENUM('ACTIVE', 'INACTIVE', 'LOCKED', 'DELETED') NOT NULL,
                            created_by BIGINT NULL,
                            password_hash VARCHAR(255) NOT NULL DEFAULT 'test-hash',
                            phone VARCHAR(20), address VARCHAR(500),
                            is_verified BOOLEAN NOT NULL DEFAULT FALSE
                        ) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci
                        """);
                statement.executeUpdate("""
                        INSERT INTO users (id, full_name, email, role, status, created_by) VALUES
                          (1, 'Nguyễn An', 'an@example.test', 'CUSTOMER', 'ACTIVE', 22),
                          (2, 'Nguyễn Bảo', 'bao@example.test', 'AGENT', 'ACTIVE', NULL),
                          (3, 'Khách thử nghiệm', 'an_backup@example.test', 'CUSTOMER', 'LOCKED', 99),
                          (4, 'Deleted', 'deleted@example.test', 'CUSTOMER', 'DELETED', 22),
                          (22, 'Người tạo đã xóa', 'creator@example.test', 'AGENT', 'DELETED', NULL)
                        """);
            }

            JdbcUserDao dao = new JdbcUserDao(dataSource);
            assertEquals(List.of("an_backup@example.test", "bao@example.test"), emails(dao.findAccountSummaries("", null, null, 2, 0)));
            assertEquals(List.of("an@example.test"), emails(dao.findAccountSummaries("", null, null, 2, 2)));
            assertEquals(List.of("bao@example.test", "an@example.test"), emails(dao.findAccountSummaries("NGUYEN", null, null, 10, 0)));
            assertEquals(List.of("an@example.test"), emails(dao.findAccountSummaries("Nguyễn", UserRole.CUSTOMER, null, 10, 0)));
            assertEquals(List.of("an@example.test"), emails(dao.findAccountSummaries("", null, 22L, 10, 0)));
            assertEquals("Người tạo đã xóa", dao.findAccountSummaries("Nguyễn An", null, null, 10, 0)
                    .get(0).getCreatorName());
            assertNull(dao.findAccountSummaries("Nguyễn Bảo", null, null, 10, 0).get(0).getCreatorName());
            assertNull(dao.findAccountSummaries("Nguyễn An", null, 22L, 10, 0).get(0).getCreatorName());
            assertTrue(dao.findAccountSummaries("bao", UserRole.AGENT, 22L, 10, 0).isEmpty());
            assertTrue(dao.findAccountSummaries("example.test", null, null, 10, 0).isEmpty());
            assertTrue(dao.findAccountSummaries("Nguyễn_", null, null, 10, 0).isEmpty());
            assertTrue(dao.findAccountSummaries("%", null, null, 10, 0).isEmpty());

            assertTrue(dao.findForManagement(1, 22L).isPresent());
            assertTrue(dao.findForManagement(1, 99L).isEmpty());
            assertTrue(dao.findForManagement(2, null).isPresent());
            assertTrue(dao.findForManagement(2, 22L).isEmpty());
            assertTrue(dao.findById(4).isEmpty());
            JdbcTransactionManager transactions = new JdbcTransactionManager(dataSource);
            User created = new User(0, "new@example.test", "password-hash", "New account", "0901234567", "Address",
                    UserRole.CUSTOMER, UserStatus.ACTIVE, false, 22L);
            long createdId = transactions.execute(connection -> dao.create(connection, created));
            User loaded = dao.findForManagement(createdId, 22L).orElseThrow();
            assertEquals(22L, loaded.getCreatedBy());
            assertEquals("password-hash", loaded.getPasswordHash());
            User updated = new User(createdId, "updated@example.test", "ignored-by-update", "Updated", null, null,
                    UserRole.CUSTOMER, UserStatus.LOCKED, false, 99L);
            assertFalse(transactions.<Boolean>execute(connection -> dao.update(connection, updated, 99L)));
            assertTrue(transactions.<Boolean>execute(connection -> dao.update(connection, updated, 22L)));
            assertEquals(22L, dao.findById(createdId).orElseThrow().getCreatedBy());
            assertEquals("password-hash", dao.findById(createdId).orElseThrow().getPasswordHash());
            assertEquals("updated@example.test", dao.findById(createdId).orElseThrow().getEmail());
            User duplicate = new User(createdId, "an@example.test", "hash", "Duplicate", null, null,
                    UserRole.CUSTOMER, UserStatus.ACTIVE, false, 22L);
            assertThrows(DuplicateUserException.class, () -> transactions.execute(connection -> dao.update(connection, duplicate, 22L)));
            assertFalse(transactions.<Boolean>execute(connection -> dao.delete(connection, createdId, 99L)));
            assertTrue(transactions.<Boolean>execute(connection -> dao.delete(connection, createdId, 22L)));
            assertTrue(dao.findById(createdId).isEmpty());
            assertTrue(dao.findByEmail("updated@example.test").isEmpty());
            assertFalse(transactions.<Boolean>execute(connection -> dao.update(connection, updated, 22L)));
            assertFalse(transactions.<Boolean>execute(connection -> dao.delete(connection, createdId, 22L)));
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement();
                 var row = statement.executeQuery("SELECT status FROM users WHERE id = " + createdId)) {
                assertTrue(row.next());
                assertEquals("DELETED", row.getString(1));
            }
        }
    }

    private List<String> emails(List<AccountSummary> accounts) {
        return accounts.stream().map(AccountSummary::email).toList();
    }
}
