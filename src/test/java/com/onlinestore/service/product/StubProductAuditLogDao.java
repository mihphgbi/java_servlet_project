package com.onlinestore.service.product;

import com.onlinestore.dao.ProductAuditLogDao;
import com.onlinestore.model.ProductAuditLog;

import java.sql.Connection;
import java.util.List;

class StubProductAuditLogDao implements ProductAuditLogDao {
    @Override
    public void create(Connection connection, ProductAuditLog auditLog) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<ProductAuditLog> findLatestByProductIds(List<Long> productIds, int limitPerProduct) {
        return List.of();
    }
}
