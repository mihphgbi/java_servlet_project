package com.onlinestore.dao;

import com.onlinestore.model.ProductImage;

import java.sql.Connection;
import java.util.Optional;

public interface ProductImageDao {
    Optional<ProductImage> findByProductId(long productId);

    void replace(Connection connection, ProductImage image);

    void delete(Connection connection, long productId);
}
