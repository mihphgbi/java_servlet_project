package com.onlinestore.model;

import java.time.LocalDateTime;

public class ProductImage {
    private final long id;
    private final long productId;
    private final String storageKey;
    private final String imageUrl;
    private final String originalFilename;
    private final String contentType;
    private final long sizeBytes;
    private final LocalDateTime createdAt;

    public ProductImage(
            long id,
            long productId,
            String storageKey,
            String imageUrl,
            String originalFilename,
            String contentType,
            long sizeBytes,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.productId = productId;
        this.storageKey = storageKey;
        this.imageUrl = imageUrl;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public long getProductId() {
        return productId;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
