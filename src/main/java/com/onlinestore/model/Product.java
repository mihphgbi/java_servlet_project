package com.onlinestore.model;

import java.math.BigDecimal;

public class Product {
    private final long id;
    private final String sku;
    private final String name;
    private final String description;
    private final BigDecimal price;
    private final int stockQuantity;
    private final String imageUrl;
    private final String categoryName;

    public Product(
            long id,
            String sku,
            String name,
            String description,
            BigDecimal price,
            int stockQuantity,
            String imageUrl,
            String categoryName
    ) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.imageUrl = imageUrl;
        this.categoryName = categoryName;
    }

    public long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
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

    public String getCategoryName() {
        return categoryName;
    }

    public boolean isInStock() {
        return stockQuantity > 0;
    }
}

