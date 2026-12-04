package com.onlinestore.dao;

import com.onlinestore.model.Category;
import com.onlinestore.model.Product;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface ProductDao {
    List<Product> findLatestActive(int limit);

    List<Product> findLandingProducts(int limit);

    List<Product> findAllForManagement();

    List<Product> findAllForManagementByCreator(long creatorId);

    Optional<Product> findById(long id);

    Optional<Product> findByIdAndCreator(long id, long creatorId);

    Optional<Product> findActiveById(long id);

    List<Category> findActiveCategories();

    long create(Connection connection, Product product);

    boolean update(Connection connection, Product product);

    boolean archive(Connection connection, long productId);

    boolean delete(Connection connection, long productId);
}

