package com.onlinestore.service.cart;

import com.onlinestore.dao.ProductDao;
import com.onlinestore.model.CartLine;
import com.onlinestore.model.CartSummary;
import com.onlinestore.model.Product;
import com.onlinestore.model.ShoppingCart;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CartService {
    private static final int MAX_QUANTITY_PER_PRODUCT = 99;

    private final ProductDao productDao;

    public CartService(ProductDao productDao) {
        this.productDao = productDao;
    }

    public CartOperationResult addItem(ShoppingCart cart, long productId, int quantity) {
        if (quantity <= 0 || quantity > MAX_QUANTITY_PER_PRODUCT) {
            return CartOperationResult.failure(
                    CartOperationStatus.INVALID_QUANTITY,
                    "Số lượng cần từ 1 đến 99."
            );
        }
        Optional<Product> product = productDao.findActiveById(productId);
        if (product.isEmpty()) {
            return CartOperationResult.failure(
                    CartOperationStatus.PRODUCT_NOT_FOUND,
                    "Sản phẩm không còn được bán."
            );
        }
        if (!product.get().isInStock()) {
            return CartOperationResult.failure(CartOperationStatus.OUT_OF_STOCK, "Sản phẩm đã hết hàng.");
        }

        int requestedTotal = cart.getQuantity(productId) + quantity;
        if (requestedTotal > product.get().getStockQuantity()
                || requestedTotal > MAX_QUANTITY_PER_PRODUCT) {
            return CartOperationResult.failure(
                    CartOperationStatus.EXCEEDS_STOCK,
                    "Số lượng chọn vượt quá tồn kho hiện có."
            );
        }
        cart.setQuantity(productId, requestedTotal);
        return CartOperationResult.success("Đã thêm sản phẩm vào giỏ hàng.");
    }

    public CartOperationResult updateItem(ShoppingCart cart, long productId, int quantity) {
        if (quantity <= 0 || quantity > MAX_QUANTITY_PER_PRODUCT) {
            return CartOperationResult.failure(
                    CartOperationStatus.INVALID_QUANTITY,
                    "Số lượng cần từ 1 đến 99."
            );
        }
        Optional<Product> product = productDao.findActiveById(productId);
        if (product.isEmpty()) {
            cart.remove(productId);
            return CartOperationResult.failure(
                    CartOperationStatus.PRODUCT_NOT_FOUND,
                    "Sản phẩm không còn được bán và đã được bỏ khỏi giỏ."
            );
        }
        if (quantity > product.get().getStockQuantity()) {
            return CartOperationResult.failure(
                    CartOperationStatus.EXCEEDS_STOCK,
                    "Số lượng chọn vượt quá tồn kho hiện có."
            );
        }
        cart.setQuantity(productId, quantity);
        return CartOperationResult.success("Đã cập nhật giỏ hàng.");
    }

    public CartOperationResult removeItem(ShoppingCart cart, long productId) {
        cart.remove(productId);
        return CartOperationResult.success("Đã bỏ sản phẩm khỏi giỏ hàng.");
    }

    public CartSummary getSummary(ShoppingCart cart) {
        List<CartLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQuantity = 0;

        for (Map.Entry<Long, Integer> entry : cart.getQuantities().entrySet()) {
            Optional<Product> product = productDao.findActiveById(entry.getKey());
            if (product.isEmpty()) {
                continue;
            }
            int quantity = entry.getValue();
            BigDecimal lineTotal = product.get().getPrice().multiply(BigDecimal.valueOf(quantity));
            lines.add(new CartLine(product.get(), quantity, lineTotal));
            subtotal = subtotal.add(lineTotal);
            totalQuantity += quantity;
        }
        return new CartSummary(lines, totalQuantity, subtotal);
    }

    public record CartOperationResult(CartOperationStatus status, String message) {
        public static CartOperationResult success(String message) {
            return new CartOperationResult(CartOperationStatus.SUCCESS, message);
        }

        public static CartOperationResult failure(CartOperationStatus status, String message) {
            return new CartOperationResult(status, message);
        }

        public boolean isSuccess() {
            return status == CartOperationStatus.SUCCESS;
        }
    }

    public enum CartOperationStatus {
        SUCCESS,
        INVALID_QUANTITY,
        PRODUCT_NOT_FOUND,
        OUT_OF_STOCK,
        EXCEEDS_STOCK
    }
}
