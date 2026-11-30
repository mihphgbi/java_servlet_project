package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.UserDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.DuplicateUserException;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.Optional;

public class JdbcUserDao implements UserDao {
    private static final String FIND_BY_EMAIL = """
            SELECT id,
                   email,
                   password_hash,
                   full_name,
                   phone,
                   address,
                   role,
                   status,
                   is_verified
            FROM users
            WHERE email = ?
            LIMIT 1
            """;
    private static final String CREATE_USER = """
            INSERT INTO users (
                email,
                password_hash,
                full_name,
                phone,
                address,
                role,
                status,
                is_verified
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final DataSource dataSource;

    public JdbcUserDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<User> findByEmail(String email) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_EMAIL)) {
            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapUser(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể đọc thông tin tài khoản.", exception);
        }
    }

    @Override
    public long create(Connection connection, User user) {
        try (PreparedStatement statement = connection.prepareStatement(
                     CREATE_USER,
                     Statement.RETURN_GENERATED_KEYS
             )) {
            statement.setString(1, user.getEmail());
            statement.setString(2, user.getPasswordHash());
            statement.setString(3, user.getFullName());
            statement.setString(4, user.getPhone());
            statement.setString(5, user.getAddress());
            statement.setString(6, user.getRole().name());
            statement.setString(7, user.getStatus().name());
            statement.setBoolean(8, user.isVerified());

            if (statement.executeUpdate() != 1) {
                throw new DataAccessException("Không thể tạo tài khoản.");
            }

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
            }
            throw new DataAccessException("Không thể lấy mã tài khoản vừa tạo.");
        } catch (SQLIntegrityConstraintViolationException exception) {
            throw new DuplicateUserException("Email đã tồn tại.", exception);
        } catch (SQLException exception) {
            if ("23000".equals(exception.getSQLState())) {
                throw new DuplicateUserException("Email đã tồn tại.", exception);
            }
            throw new DataAccessException("Không thể tạo tài khoản.", exception);
        }
    }

    private User mapUser(ResultSet resultSet) throws SQLException {
        try {
            return new User(
                    resultSet.getLong("id"),
                    resultSet.getString("email"),
                    resultSet.getString("password_hash"),
                    resultSet.getString("full_name"),
                    resultSet.getString("phone"),
                    resultSet.getString("address"),
                    UserRole.valueOf(resultSet.getString("role")),
                    UserStatus.valueOf(resultSet.getString("status")),
                    resultSet.getBoolean("is_verified")
            );
        } catch (IllegalArgumentException exception) {
            throw new SQLException("Dữ liệu role/status của tài khoản không hợp lệ.", exception);
        }
    }
}

