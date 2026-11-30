package com.onlinestore.dao;

import com.onlinestore.model.Product;

import java.util.List;

public interface ProductDao {
    List<Product> findLatestActive(int limit);
}

