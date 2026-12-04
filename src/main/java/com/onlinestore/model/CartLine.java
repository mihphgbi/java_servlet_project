package com.onlinestore.model;

import java.math.BigDecimal;

public record CartLine(Product product, int quantity, BigDecimal lineTotal) {
    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
