package com.onlinestore.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Product {
    private final long id;
    private final long categoryId;
    private final String sku;
    private final String name;
    private final String slug;
    private final String description;
    private final BigDecimal price;
    private final int stockQuantity;
    private final String imageUrl;
    private final ProductStatus status;
    private final boolean featured;
    private final Long createdBy;
    private final String creatorName;
    private final String categoryName;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public Product(
            long id,
            long categoryId,
            String sku,
            String name,
            String slug,
            String description,
            BigDecimal price,
            int stockQuantity,
            String imageUrl,
            ProductStatus status,
            boolean featured,
            Long createdBy,
            String creatorName,
            String categoryName,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this.id = id;
        this.categoryId = categoryId;
        this.sku = sku;
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.imageUrl = imageUrl;
        this.status = status;
        this.featured = featured;
        this.createdBy = createdBy;
        this.creatorName = creatorName;
        this.categoryName = categoryName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getId() {
        return id;
    }

    public long getCategoryId() {
        return categoryId;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public boolean isFeatured() {
        return featured;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public String getCreatorName() {
        return createdBy == null || creatorName == null || creatorName.isBlank() ? "System" : creatorName;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public boolean isInStock() {
        return stockQuantity > 0;
    }
}

