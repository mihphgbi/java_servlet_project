package com.onlinestore.model;

import java.math.BigDecimal;
import java.util.List;

public record CartSummary(List<CartLine> lines, int totalQuantity, BigDecimal subtotal) {
    public CartSummary {
        lines = List.copyOf(lines);
    }

    public List<CartLine> getLines() {
        return lines;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }
}
