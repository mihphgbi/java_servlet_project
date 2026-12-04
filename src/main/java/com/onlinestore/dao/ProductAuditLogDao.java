package com.onlinestore.dao;

import com.onlinestore.model.ProductAuditLog;

import java.sql.Connection;
import java.util.List;

public interface ProductAuditLogDao {
    void create(Connection connection, ProductAuditLog auditLog);

    List<ProductAuditLog> findLatestByProductIds(List<Long> productIds, int limitPerProduct);
}
