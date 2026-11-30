package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.ProductDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.model.Product;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class JdbcProductDao implements ProductDao {
    private static final String FIND_LATEST_ACTIVE = """
            SELECT p.id,
                   p.sku,
                   p.name,
                   p.description,
                   p.price,
                   p.stock_quantity,
                   p.image_url,
                   c.name AS category_name
            FROM products p
            JOIN categories c ON c.id = p.category_id
            WHERE p.status = 'ACTIVE'
              AND c.status = 'ACTIVE'
            ORDER BY p.created_at DESC, p.id DESC
            LIMIT ?
            """;

    private final DataSource dataSource;

    public JdbcProductDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Product> findLatestActive(int limit) {
        List<Product> products = new ArrayList<>();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_LATEST_ACTIVE)) {
            statement.setInt(1, limit);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(mapProduct(resultSet));
                }
            }
            return products;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải danh sách sản phẩm.", exception);
        }
    }

    private Product mapProduct(ResultSet resultSet) throws SQLException {
        return new Product(
                resultSet.getLong("id"),
                resultSet.getString("sku"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getBigDecimal("price"),
                resultSet.getInt("stock_quantity"),
                resultSet.getString("image_url"),
                resultSet.getString("category_name")
        );
    }
}

