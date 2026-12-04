package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.ProductImageDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.model.ProductImage;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

public class JdbcProductImageDao implements ProductImageDao {
    private static final String FIND_BY_PRODUCT = """
            SELECT id, product_id, storage_key, image_url, original_filename, content_type,
                   size_bytes, created_at
            FROM product_images
            WHERE product_id = ?
            """;
    private static final String DELETE_BY_PRODUCT = "DELETE FROM product_images WHERE product_id = ?";
    private static final String INSERT_IMAGE = """
            INSERT INTO product_images (
                product_id, storage_key, image_url, original_filename, content_type,
                size_bytes
            ) VALUES (?, ?, ?, ?, ?, ?)
            """;

    private final DataSource dataSource;

    public JdbcProductImageDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<ProductImage> findByProductId(long productId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_PRODUCT)) {
            statement.setLong(1, productId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapImage(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải ảnh sản phẩm.", exception);
        }
    }

    @Override
    public void delete(Connection connection, long productId) {
        try (PreparedStatement deleteStatement = connection.prepareStatement(DELETE_BY_PRODUCT)) {
            deleteStatement.setLong(1, productId);
            deleteStatement.executeUpdate();
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể cập nhật ảnh sản phẩm.", exception);
        }
    }

    @Override
    public void replace(Connection connection, ProductImage image) {
        delete(connection, image.getProductId());
        try (PreparedStatement insertStatement = connection.prepareStatement(INSERT_IMAGE)) {
            insertStatement.setLong(1, image.getProductId());
            insertStatement.setString(2, image.getStorageKey());
            insertStatement.setString(3, image.getImageUrl());
            insertStatement.setString(4, image.getOriginalFilename());
            insertStatement.setString(5, image.getContentType());
            insertStatement.setLong(6, image.getSizeBytes());
            insertStatement.executeUpdate();
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể lưu ảnh sản phẩm.", exception);
        }
    }

    private ProductImage mapImage(ResultSet resultSet) throws SQLException {
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new ProductImage(
                resultSet.getLong("id"),
                resultSet.getLong("product_id"),
                resultSet.getString("storage_key"),
                resultSet.getString("image_url"),
                resultSet.getString("original_filename"),
                resultSet.getString("content_type"),
                resultSet.getLong("size_bytes"),
                createdAt == null ? null : createdAt.toLocalDateTime()
        );
    }
}
