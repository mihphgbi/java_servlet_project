package com.onlinestore.service;

import com.onlinestore.dao.ProductDao;
import com.onlinestore.model.Product;

import java.util.List;

public class ProductService {
    private static final int MAX_PAGE_SIZE = 50;

    private final ProductDao productDao;

    public ProductService(ProductDao productDao) {
        this.productDao = productDao;
    }

    public List<Product> getLatestProducts(int requestedLimit) {
        int safeLimit = Math.max(1, Math.min(requestedLimit, MAX_PAGE_SIZE));
        return productDao.findLatestActive(safeLimit);
    }
}

