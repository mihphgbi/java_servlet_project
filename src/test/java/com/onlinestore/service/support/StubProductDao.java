package com.onlinestore.service.support;

import com.onlinestore.dao.ProductDao;
import com.onlinestore.model.Category;
import com.onlinestore.model.Product;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public class StubProductDao implements ProductDao {
    @Override
    public List<Product> findLatestActive(int limit) {
        return List.of();
    }

    @Override
    public List<Product> findLandingProducts(int limit) {
        return List.of();
    }

    @Override
    public List<Product> findAllForManagement() {
        return List.of();
    }

    @Override
    public List<Product> findAllForManagementByCreator(long creatorId) {
        return List.of();
    }

    @Override
    public Optional<Product> findById(long id) {
        return Optional.empty();
    }

    @Override
    public Optional<Product> findByIdAndCreator(long id, long creatorId) {
        return Optional.empty();
    }

    @Override
    public Optional<Product> findActiveById(long id) {
        return Optional.empty();
    }

    @Override
    public List<Category> findActiveCategories() {
        return List.of();
    }

    @Override
    public long create(Connection connection, Product product) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean update(Connection connection, Product product) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean archive(Connection connection, long productId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean delete(Connection connection, long productId) {
        throw new UnsupportedOperationException();
    }
}
