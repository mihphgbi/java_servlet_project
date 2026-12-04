package com.onlinestore.service.cart;

import com.onlinestore.model.CartSummary;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductStatus;
import com.onlinestore.model.ShoppingCart;
import com.onlinestore.service.cart.CartService.CartOperationResult;
import com.onlinestore.service.cart.CartService.CartOperationStatus;
import com.onlinestore.service.support.StubProductDao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CartServiceTest {
    @Test
    void addsActiveProductWithinAvailableStock() {
        CartService service = new CartService(new SingleProductDao(product(5)));
        ShoppingCart cart = new ShoppingCart();

        CartOperationResult result = service.addItem(cart, 1, 2);

        assertEquals(CartOperationStatus.SUCCESS, result.status());
        assertEquals(2, cart.getQuantity(1));
    }

    @Test
    void rejectsQuantityAboveStock() {
        CartService service = new CartService(new SingleProductDao(product(2)));
        ShoppingCart cart = new ShoppingCart();

        CartOperationResult result = service.addItem(cart, 1, 3);

        assertEquals(CartOperationStatus.EXCEEDS_STOCK, result.status());
        assertEquals(0, cart.getQuantity(1));
    }

    @Test
    void calculatesCartSubtotal() {
        CartService service = new CartService(new SingleProductDao(product(10)));
        ShoppingCart cart = new ShoppingCart();
        cart.setQuantity(1, 3);

        CartSummary summary = service.getSummary(cart);

        assertEquals(3, summary.totalQuantity());
        assertEquals(new BigDecimal("300000.00"), summary.subtotal());
    }

    private Product product(int stock) {
        return new Product(
                1,
                1,
                "TOY-001",
                "Doll",
                "doll-toy-001",
                null,
                new BigDecimal("100000.00"),
                stock,
                null,
                ProductStatus.ACTIVE,
                true,
                17L,
                "Admin",
                "Doll",
                null,
                null
        );
    }

    private static class SingleProductDao extends StubProductDao {
        private final Product product;

        private SingleProductDao(Product product) {
            this.product = product;
        }

        @Override
        public Optional<Product> findActiveById(long id) {
            return product.getId() == id ? Optional.of(product) : Optional.empty();
        }
    }
}
