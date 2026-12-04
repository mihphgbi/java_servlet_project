package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.ProductAuditLogDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.model.ProductAuditAction;
import com.onlinestore.model.ProductAuditLog;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class JdbcProductAuditLogDao implements ProductAuditLogDao {
    private static final String CREATE_AUDIT_LOG = """
            INSERT INTO product_audit_logs (
                product_id, action, changed_by, changed_by_name
            ) VALUES (?, ?, ?, ?)
            """;
    private static final String FIND_LATEST_BY_PRODUCT_IDS = """
            SELECT ranked.id,
                   ranked.product_id,
                   ranked.product_sku,
                   ranked.product_name,
                   ranked.action,
                   ranked.changed_by,
                   ranked.changed_by_name,
                   ranked.changed_at
            FROM (
                SELECT audit_log.id,
                       audit_log.product_id,
                       product.sku AS product_sku,
                       product.name AS product_name,
                       audit_log.action,
                       audit_log.changed_by,
                       audit_log.changed_by_name,
                       audit_log.created_at AS changed_at,
                       ROW_NUMBER() OVER (
                           PARTITION BY audit_log.product_id
                           ORDER BY audit_log.created_at DESC, audit_log.id DESC
                       ) AS log_position
                FROM product_audit_logs audit_log
                JOIN products product ON product.id = audit_log.product_id
                WHERE audit_log.product_id IN (%s)
            ) ranked
            WHERE ranked.log_position <= ?
            ORDER BY ranked.product_id, ranked.changed_at DESC, ranked.id DESC
            """;

    private final DataSource dataSource;

    public JdbcProductAuditLogDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void create(Connection connection, ProductAuditLog auditLog) {
        try (PreparedStatement statement = connection.prepareStatement(CREATE_AUDIT_LOG)) {
            statement.setLong(1, auditLog.getProductId());
            statement.setString(2, auditLog.getAction().name());
            if (auditLog.getChangedBy() == null) {
                statement.setNull(3, java.sql.Types.BIGINT);
            } else {
                statement.setLong(3, auditLog.getChangedBy());
            }
            statement.setString(4, auditLog.getChangedByName());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể ghi nhật ký thay đổi sản phẩm.", exception);
        }
    }

    @Override
    public List<ProductAuditLog> findLatestByProductIds(List<Long> productIds, int limitPerProduct) {
        if (productIds == null || productIds.isEmpty() || limitPerProduct <= 0) {
            return List.of();
        }

        String placeholders = String.join(", ", Collections.nCopies(productIds.size(), "?"));
        String sql = FIND_LATEST_BY_PRODUCT_IDS.formatted(placeholders);
        List<ProductAuditLog> auditLogs = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int parameterIndex = 1;
            for (Long productId : productIds) {
                statement.setLong(parameterIndex++, productId);
            }
            statement.setInt(parameterIndex, limitPerProduct);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    auditLogs.add(mapAuditLog(resultSet));
                }
            }
            return auditLogs;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải nhật ký thay đổi sản phẩm.", exception);
        }
    }

    private ProductAuditLog mapAuditLog(ResultSet resultSet) throws SQLException {
        long changedByValue = resultSet.getLong("changed_by");
        Long changedBy = resultSet.wasNull() ? null : changedByValue;
        Timestamp changedAt = resultSet.getTimestamp("changed_at");
        try {
            return new ProductAuditLog(
                    resultSet.getLong("id"),
                    resultSet.getLong("product_id"),
                    resultSet.getString("product_sku"),
                    resultSet.getString("product_name"),
                    ProductAuditAction.valueOf(resultSet.getString("action")),
                    changedBy,
                    resultSet.getString("changed_by_name"),
                    changedAt == null ? null : changedAt.toInstant()
            );
        } catch (IllegalArgumentException exception) {
            throw new SQLException("Loại thay đổi sản phẩm không hợp lệ.", exception);
        }
    }
}
