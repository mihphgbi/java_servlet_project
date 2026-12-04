package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.ProductDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.DuplicateProductException;
import com.onlinestore.model.Category;
import com.onlinestore.model.Product;
import com.onlinestore.model.ProductStatus;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcProductDao implements ProductDao {
    private static final String PRODUCT_COLUMNS = """
            SELECT p.id,
                   p.category_id,
                   p.sku,
                   p.name,
                   p.slug,
                   p.description,
                   p.price,
                   p.stock_quantity,
                   COALESCE(pi.image_url, p.image_url) AS image_url,
                   p.status,
                   p.is_featured,
                   p.created_by,
                   CASE WHEN creator.role IN ('ADMIN', 'AGENT') THEN creator.full_name END AS creator_name,
                   c.name AS category_name,
                   p.created_at,
                   p.updated_at
            FROM products p
            JOIN categories c ON c.id = p.category_id
            LEFT JOIN users creator ON creator.id = p.created_by
            LEFT JOIN product_images pi ON pi.product_id = p.id
            """;
    private static final String FIND_LATEST_ACTIVE = PRODUCT_COLUMNS + """
            WHERE p.status = 'ACTIVE'
              AND c.status = 'ACTIVE'
            ORDER BY p.created_at DESC, p.id DESC
            LIMIT ?
            """;
    private static final String FIND_LANDING_PRODUCTS = PRODUCT_COLUMNS + """
            WHERE p.status = 'ACTIVE'
              AND c.status = 'ACTIVE'
            ORDER BY p.is_featured DESC, p.created_at DESC, p.id DESC
            LIMIT ?
            """;
    private static final String FIND_ALL_FOR_MANAGEMENT = PRODUCT_COLUMNS + """
            WHERE p.status <> 'DELETED'
            ORDER BY p.updated_at DESC, p.id DESC
            """;
    private static final String FIND_ALL_FOR_MANAGEMENT_BY_CREATOR = PRODUCT_COLUMNS + """
            WHERE p.created_by = ? AND p.status <> 'DELETED'
            ORDER BY p.updated_at DESC, p.id DESC
            """;
    private static final String FIND_BY_ID = PRODUCT_COLUMNS + " WHERE p.id = ? AND p.status <> 'DELETED'";
    private static final String FIND_BY_ID_AND_CREATOR = PRODUCT_COLUMNS + """
            WHERE p.id = ? AND p.created_by = ? AND p.status <> 'DELETED'
            """;
    private static final String FIND_ACTIVE_BY_ID = PRODUCT_COLUMNS + """
            WHERE p.id = ?
              AND p.status = 'ACTIVE'
              AND c.status = 'ACTIVE'
            """;
    private static final String FIND_ACTIVE_CATEGORIES = """
            SELECT id, name, slug
            FROM categories
            WHERE status = 'ACTIVE'
            ORDER BY name ASC, id ASC
            """;
    private static final String CREATE_PRODUCT = """
            INSERT INTO products (
                category_id, sku, name, slug, description, price, stock_quantity,
                image_url, status, is_featured, created_by
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String UPDATE_PRODUCT = """
            UPDATE products
            SET category_id = ?,
                sku = ?,
                name = ?,
                slug = ?,
                description = ?,
                price = ?,
                stock_quantity = ?,
                status = ?,
                is_featured = ?,
                image_url = ?
            WHERE id = ? AND status <> 'DELETED'
            """;
    private static final String ARCHIVE_PRODUCT = """
            UPDATE products
            SET status = 'INACTIVE', is_featured = FALSE
            WHERE id = ? AND status <> 'DELETED'
            """;
    private static final String DELETE_PRODUCT = """
            UPDATE products
            SET status = 'DELETED', is_featured = FALSE
            WHERE id = ? AND status <> 'DELETED'
            """;

    private final DataSource dataSource;

    public JdbcProductDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Product> findLatestActive(int limit) {
        return findLimited(FIND_LATEST_ACTIVE, limit, "Không thể tải danh sách sản phẩm.");
    }

    @Override
    public List<Product> findLandingProducts(int limit) {
        return findLimited(FIND_LANDING_PRODUCTS, limit, "Không thể tải sản phẩm trang chủ.");
    }

    @Override
    public List<Product> findAllForManagement() {
        return findForManagement(FIND_ALL_FOR_MANAGEMENT, null);
    }

    @Override
    public List<Product> findAllForManagementByCreator(long creatorId) {
        return findForManagement(FIND_ALL_FOR_MANAGEMENT_BY_CREATOR, creatorId);
    }

    private List<Product> findForManagement(String sql, Long creatorId) {
        List<Product> products = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (creatorId != null) {
                statement.setLong(1, creatorId);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(mapProduct(resultSet));
                }
            }
            return products;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải danh sách quản lý sản phẩm.", exception);
        }
    }

    @Override
    public Optional<Product> findById(long id) {
        return findOne(FIND_BY_ID, id);
    }

    @Override
    public Optional<Product> findByIdAndCreator(long id, long creatorId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_ID_AND_CREATOR)) {
            statement.setLong(1, id);
            statement.setLong(2, creatorId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapProduct(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải thông tin sản phẩm.", exception);
        }
    }

    @Override
    public Optional<Product> findActiveById(long id) {
        return findOne(FIND_ACTIVE_BY_ID, id);
    }

    @Override
    public List<Category> findActiveCategories() {
        List<Category> categories = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ACTIVE_CATEGORIES);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                categories.add(new Category(
                        resultSet.getLong("id"),
                        resultSet.getString("name"),
                        resultSet.getString("slug")
                ));
            }
            return categories;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải danh mục sản phẩm.", exception);
        }
    }

    @Override
    public long create(Connection connection, Product product) {
        try (PreparedStatement statement = connection.prepareStatement(
                CREATE_PRODUCT,
                Statement.RETURN_GENERATED_KEYS
        )) {
            bindProductForCreate(statement, product);
            statement.setObject(11, product.getCreatedBy(), java.sql.Types.BIGINT);
            statement.executeUpdate();
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
            }
            throw new DataAccessException("Không thể lấy mã sản phẩm vừa tạo.");
        } catch (SQLIntegrityConstraintViolationException exception) {
            throw duplicate(exception);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) {
                throw duplicate(exception);
            }
            throw new DataAccessException("Không thể tạo sản phẩm.", exception);
        }
    }

    @Override
    public boolean update(Connection connection, Product product) {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_PRODUCT)) {
            bindMutableProduct(statement, product);
            statement.setLong(11, product.getId());
            return statement.executeUpdate() > 0;
        } catch (SQLIntegrityConstraintViolationException exception) {
            throw duplicate(exception);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) {
                throw duplicate(exception);
            }
            throw new DataAccessException("Không thể cập nhật sản phẩm.", exception);
        }
    }

    @Override
    public boolean archive(Connection connection, long productId) {
        try (PreparedStatement statement = connection.prepareStatement(ARCHIVE_PRODUCT)) {
            statement.setLong(1, productId);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể ẩn sản phẩm.", exception);
        }
    }

    @Override
    public boolean delete(Connection connection, long productId) {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_PRODUCT)) {
            statement.setLong(1, productId);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể xóa sản phẩm.", exception);
        }
    }

    private List<Product> findLimited(String sql, int limit, String errorMessage) {
        List<Product> products = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(mapProduct(resultSet));
                }
            }
            return products;
        } catch (SQLException exception) {
            throw new DataAccessException(errorMessage, exception);
        }
    }

    private Optional<Product> findOne(String sql, long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapProduct(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải thông tin sản phẩm.", exception);
        }
    }

    private void bindProductForCreate(PreparedStatement statement, Product product) throws SQLException {
        bindBaseProduct(statement, product);
        statement.setString(8, product.getImageUrl());
        statement.setString(9, product.getStatus().name());
        statement.setBoolean(10, product.isFeatured());
    }

    private void bindMutableProduct(PreparedStatement statement, Product product) throws SQLException {
        bindBaseProduct(statement, product);
        statement.setString(8, product.getStatus().name());
        statement.setBoolean(9, product.isFeatured());
        statement.setString(10, product.getImageUrl());
    }

    private void bindBaseProduct(PreparedStatement statement, Product product) throws SQLException {
        statement.setLong(1, product.getCategoryId());
        statement.setString(2, product.getSku());
        statement.setString(3, product.getName());
        statement.setString(4, product.getSlug());
        statement.setString(5, product.getDescription());
        statement.setBigDecimal(6, product.getPrice());
        statement.setInt(7, product.getStockQuantity());
    }

    private DuplicateProductException duplicate(SQLException exception) {
        return new DuplicateProductException("SKU hoặc slug sản phẩm đã tồn tại.", exception);
    }

    private Product mapProduct(ResultSet resultSet) throws SQLException {
        long createdByValue = resultSet.getLong("created_by");
        Long createdBy = resultSet.wasNull() ? null : createdByValue;
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        Timestamp updatedAt = resultSet.getTimestamp("updated_at");
        try {
            return new Product(
                    resultSet.getLong("id"),
                    resultSet.getLong("category_id"),
                    resultSet.getString("sku"),
                    resultSet.getString("name"),
                    resultSet.getString("slug"),
                    resultSet.getString("description"),
                    resultSet.getBigDecimal("price"),
                    resultSet.getInt("stock_quantity"),
                    resultSet.getString("image_url"),
                    ProductStatus.valueOf(resultSet.getString("status")),
                    resultSet.getBoolean("is_featured"),
                    createdBy,
                    resultSet.getString("creator_name"),
                    resultSet.getString("category_name"),
                    createdAt == null ? null : createdAt.toLocalDateTime(),
                    updatedAt == null ? null : updatedAt.toLocalDateTime()
            );
        } catch (IllegalArgumentException exception) {
            throw new SQLException("Trạng thái sản phẩm không hợp lệ.", exception);
        }
    }
}
