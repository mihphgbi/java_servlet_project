package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.CategoryDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.DuplicateCategoryException;
import com.onlinestore.model.Category;
import com.onlinestore.model.CategoryStatus;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcCategoryDao implements CategoryDao {
    private static final int MYSQL_DUPLICATE_KEY = 1062;
    private static final String FIND_PAGE = """
            SELECT id, name, slug, description, status
            FROM categories
            WHERE status <> 'DELETED'
            ORDER BY id DESC
            LIMIT ? OFFSET ?
            """;
    private static final String FIND_ONE = """
            SELECT id, name, slug, description, status
            FROM categories
            WHERE id = ? AND status <> 'DELETED'
            """;
    private static final String CREATE = """
            INSERT INTO categories (name, slug, description, status) VALUES (?, ?, ?, ?)
            """;
    private static final String UPDATE = """
            UPDATE categories SET name = ?, slug = ?, description = ?, status = ?
            WHERE id = ? AND status <> 'DELETED'
            """;
    private static final String DELETE = """
            UPDATE categories SET status = 'DELETED' WHERE id = ? AND status <> 'DELETED'
            """;

    private final DataSource dataSource;

    public JdbcCategoryDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Category> findForManagement(int limit, long offset) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_PAGE)) {
            statement.setInt(1, limit);
            statement.setLong(2, offset);
            try (ResultSet rows = statement.executeQuery()) {
                List<Category> categories = new ArrayList<>();
                while (rows.next()) {
                    categories.add(mapCategory(rows));
                }
                return categories;
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải danh sách danh mục.", exception);
        }
    }

    @Override
    public Optional<Category> findById(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ONE)) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapCategory(rows)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải danh mục.", exception);
        }
    }

    @Override
    public void create(Category category) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(CREATE)) {
            bindFields(statement, category);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw writeFailure("Không thể tạo danh mục.", exception);
        }
    }

    @Override
    public boolean update(Category category) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE)) {
            bindFields(statement, category);
            statement.setLong(5, category.id());
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw writeFailure("Không thể cập nhật danh mục.", exception);
        }
    }

    @Override
    public boolean delete(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE)) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể xóa danh mục.", exception);
        }
    }

    private void bindFields(PreparedStatement statement, Category category) throws SQLException {
        statement.setString(1, category.name());
        statement.setString(2, category.slug());
        statement.setString(3, category.description());
        statement.setString(4, category.status().name());
    }

    private Category mapCategory(ResultSet rows) throws SQLException {
        return new Category(rows.getLong("id"), rows.getString("name"), rows.getString("slug"),
                rows.getString("description"), CategoryStatus.valueOf(rows.getString("status")));
    }

    private DataAccessException writeFailure(String message, SQLException exception) {
        if (exception.getErrorCode() == MYSQL_DUPLICATE_KEY) {
            return new DuplicateCategoryException(exception);
        }
        return new DataAccessException(message, exception);
    }
}
