package com.onlinestore.dao.jdbc;

import com.onlinestore.config.JdbcTransactionManager;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductAuditAction;
import com.onlinestore.model.ProductAuditLog;
import com.onlinestore.model.UserRole;
import com.onlinestore.service.product.ProductService;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "SEREIN_TEST_DB_URL", matches = ".+")
class JdbcProductDeletionIntegrationTest {
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(17, "admin@serein.test", "Admin", UserRole.ADMIN);

    @Test
    void deletionHidesProductPreservesRecordAndCannotBeUndoneByStaleUpdate() throws Exception {
        try (HikariDataSource dataSource = dataSource()) {
            prepareTemporaryTables(dataSource);
            JdbcProductDao productDao = new JdbcProductDao(dataSource);
            JdbcProductAuditLogDao auditLogDao = new JdbcProductAuditLogDao(dataSource);
            ProductService service = new ProductService(
                    productDao,
                    new JdbcProductImageDao(dataSource),
                    auditLogDao,
                    new JdbcTransactionManager(dataSource),
                    null
            );
            Product staleProduct = productDao.findById(1).orElseThrow();

            assertTrue(service.delete(ADMIN, 1).isSuccess());

            assertEquals(List.of(2L), productDao.findAllForManagement().stream().map(Product::getId).toList());
            assertTrue(productDao.findAllForManagementByCreator(22).isEmpty());
            assertTrue(productDao.findById(1).isEmpty());
            assertTrue(productDao.findByIdAndCreator(1, 22).isEmpty());
            assertTrue(productDao.findActiveById(1).isEmpty());
            assertTrue(productDao.findLatestActive(10).isEmpty());
            assertTrue(productDao.findLandingProducts(10).isEmpty());
            assertEquals(ProductAuditAction.DELETE, auditLogDao.findLatestByProductIds(List.of(1L), 100).get(0).getAction());
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                assertFalse(productDao.update(connection, staleProduct));
                assertFalse(productDao.archive(connection, 1));
                assertFalse(productDao.delete(connection, 1));
                try (ResultSet row = statement.executeQuery("SELECT status, is_featured, stock_quantity FROM products WHERE id = 1")) {
                    assertTrue(row.next());
                    assertEquals("DELETED", row.getString("status"));
                    assertFalse(row.getBoolean("is_featured"));
                    assertEquals(5, row.getInt("stock_quantity"));
                }
            }
            assertEquals(1, auditLogDao.findLatestByProductIds(List.of(1L), 100).size());
        }
    }

    @Test
    void auditFailureRollsBackDeletion() throws Exception {
        try (HikariDataSource dataSource = dataSource()) {
            prepareTemporaryTables(dataSource);
            JdbcProductDao productDao = new JdbcProductDao(dataSource);
            JdbcProductAuditLogDao failingAuditDao = new JdbcProductAuditLogDao(dataSource) {
                @Override
                public void create(Connection connection, ProductAuditLog auditLog) {
                    throw new DataAccessException("Simulated audit failure");
                }
            };
            ProductService service = new ProductService(
                    productDao,
                    new JdbcProductImageDao(dataSource),
                    failingAuditDao,
                    new JdbcTransactionManager(dataSource),
                    null
            );

            assertThrows(DataAccessException.class, () -> service.delete(ADMIN, 1));

            assertTrue(productDao.findActiveById(1).orElseThrow().isFeatured());
            assertTrue(failingAuditDao.findLatestByProductIds(List.of(1L), 100).isEmpty());
        }
    }

    private HikariDataSource dataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(System.getenv("SEREIN_TEST_DB_URL"));
        config.setUsername(System.getenv("SEREIN_TEST_DB_USERNAME"));
        config.setPassword(System.getenv("SEREIN_TEST_DB_PASSWORD"));
        // Temporary tables shadow real tables only on this connection and disappear when it closes.
        config.setMaximumPoolSize(1);
        config.setMaxLifetime(0);
        config.setConnectionTimeout(5_000);
        return new HikariDataSource(config);
    }

    private void prepareTemporaryTables(HikariDataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TEMPORARY TABLE users (id BIGINT PRIMARY KEY, full_name VARCHAR(150), role VARCHAR(20) DEFAULT 'AGENT')");
            statement.executeUpdate("""
                    CREATE TEMPORARY TABLE categories (
                        id BIGINT PRIMARY KEY, name VARCHAR(120), slug VARCHAR(140),
                        status ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE'
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TEMPORARY TABLE products (
                        id BIGINT PRIMARY KEY, category_id BIGINT, sku VARCHAR(64), name VARCHAR(200),
                        slug VARCHAR(220), description TEXT, price DECIMAL(15,2), stock_quantity INT UNSIGNED,
                        image_url VARCHAR(500), status ENUM('DRAFT', 'ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'DRAFT',
                        is_featured BOOLEAN, created_by BIGINT,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                    ) ENGINE = InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TEMPORARY TABLE product_audit_logs (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT,
                        action ENUM('CREATE', 'UPDATE', 'ARCHIVE') NOT NULL,
                        changed_by BIGINT, changed_by_name VARCHAR(150),
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE = InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TEMPORARY TABLE product_images (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT UNIQUE,
                        storage_key VARCHAR(255), image_url VARCHAR(500), original_filename VARCHAR(255),
                        content_type VARCHAR(50), size_bytes BIGINT,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE = InnoDB
                    """);
            for (String sql : Files.readString(Path.of("database/migrations/006_product_soft_delete.sql")).split(";")) {
                if (sql.strip().startsWith("ALTER TABLE")) {
                    statement.executeUpdate(sql);
                }
            }
            statement.executeUpdate("INSERT INTO categories (id, name, slug) VALUES (1, 'Test category', 'test-category')");
            statement.executeUpdate("""
                    INSERT INTO products (id, category_id, sku, name, slug, price, stock_quantity, status, is_featured, created_by)
                    VALUES (1, 1, 'TEST-1', 'Test product', 'test-product', 100, 5, 'ACTIVE', TRUE, 22),
                           (2, 1, 'TEST-2', 'Other product', 'other-product', 200, 3, 'INACTIVE', FALSE, 99)
                    """);
        }
    }
}
