package com.onlinestore.model;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class ShoppingCart implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Map<Long, Integer> quantities = new LinkedHashMap<>();

    public Map<Long, Integer> getQuantities() {
        return Collections.unmodifiableMap(quantities);
    }

    public int getQuantity(long productId) {
        return quantities.getOrDefault(productId, 0);
    }

    public void setQuantity(long productId, int quantity) {
        if (quantity <= 0) {
            quantities.remove(productId);
        } else {
            quantities.put(productId, quantity);
        }
    }

    public void remove(long productId) {
        quantities.remove(productId);
    }

    public int getTotalQuantity() {
        return quantities.values().stream().mapToInt(Integer::intValue).sum();
    }

    public boolean isEmpty() {
        return quantities.isEmpty();
    }
}
