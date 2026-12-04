package com.onlinestore.model;

import java.time.Instant;
import java.util.Date;

public class ProductAuditLog {
    private final long id;
    private final long productId;
    private final String productSku;
    private final String productName;
    private final ProductAuditAction action;
    private final Long changedBy;
    private final String changedByName;
    private final Instant changedAt;

    public ProductAuditLog(
            long id,
            long productId,
            String productSku,
            String productName,
            ProductAuditAction action,
            Long changedBy,
            String changedByName,
            Instant changedAt
    ) {
        this.id = id;
        this.productId = productId;
        this.productSku = productSku;
        this.productName = productName;
        this.action = action;
        this.changedBy = changedBy;
        this.changedByName = changedByName;
        this.changedAt = changedAt;
    }

    public long getId() {
        return id;
    }

    public long getProductId() {
        return productId;
    }

    public String getProductSku() {
        return productSku;
    }

    public String getProductName() {
        return productName;
    }

    public ProductAuditAction getAction() {
        return action;
    }

    public Long getChangedBy() {
        return changedBy;
    }

    public String getChangedByName() {
        return changedByName;
    }

    public Instant getChangedAt() {
        return changedAt;
    }

    public Date getChangedAtDate() {
        return changedAt == null ? null : Date.from(changedAt);
    }
}
