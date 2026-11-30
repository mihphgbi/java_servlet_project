package com.onlinestore.service;

import com.onlinestore.dao.ProductDao;
import com.onlinestore.model.Product;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductServiceTest {
    @Test
    void capsRequestedLimitAtFifty() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = new ProductService(productDao);

        service.getLatestProducts(500);

        assertEquals(50, productDao.capturedLimit);
    }

    @Test
    void raisesNonPositiveLimitToOne() {
        CapturingProductDao productDao = new CapturingProductDao();
        ProductService service = new ProductService(productDao);

        service.getLatestProducts(0);

        assertEquals(1, productDao.capturedLimit);
    }

    private static class CapturingProductDao implements ProductDao {
        private int capturedLimit;

        @Override
        public List<Product> findLatestActive(int limit) {
            capturedLimit = limit;
            return List.of();
        }
    }
}
