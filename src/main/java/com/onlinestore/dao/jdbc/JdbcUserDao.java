package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.UserDao;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.exception.DuplicateUserException;
import com.onlinestore.model.AccountSummary;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class JdbcUserDao implements UserDao {
    private static final String FIND_BY_ID = """
            SELECT id,
                   email,
                   password_hash,
                   full_name,
                   phone,
                   address,
                   role,
                   status,
                   is_verified,
                   created_by
            FROM users
            WHERE id = ? AND status <> 'DELETED'
            LIMIT 1
            """;
    private static final String FIND_BY_EMAIL = """
            SELECT id,
                   email,
                   password_hash,
                   full_name,
                   phone,
                   address,
                   role,
                   status,
                   is_verified,
                   created_by
            FROM users
            WHERE email = ? AND status <> 'DELETED'
            LIMIT 1
            """;
    private static final String FIND_ACCOUNT_SUMMARIES = """
            SELECT id, full_name, email, role, status, created_by
            FROM users
            WHERE (? IS NULL OR role = ?)
              AND (? IS NULL OR created_by = ?)
              AND status <> 'DELETED'
              AND full_name LIKE ? ESCAPE '!'
            ORDER BY id DESC
            LIMIT ? OFFSET ?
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
                is_verified,
                created_by
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String UPDATE_PROFILE = """
            UPDATE users
            SET full_name = ?,
                phone = ?,
                address = ?
            WHERE id = ? AND status <> 'DELETED'
            """;
    private static final String FIND_FOR_MANAGEMENT = """
            SELECT id, email, password_hash, full_name, phone, address, role, status, is_verified, created_by
            FROM users
            WHERE id = ? AND status <> 'DELETED' AND (? IS NULL OR created_by = ?)
            """;
    private static final String UPDATE_USER = """
            UPDATE users SET email = ?, full_name = ?, phone = ?, address = ?, role = ?, status = ?, is_verified = ?
            WHERE id = ? AND status <> 'DELETED' AND (? IS NULL OR created_by = ?)
            """;
    private static final String DELETE_USER = """
            UPDATE users SET status = 'DELETED'
            WHERE id = ? AND status <> 'DELETED' AND (? IS NULL OR created_by = ?)
            """;

    private final DataSource dataSource;

    public JdbcUserDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<User> findById(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_ID)) {
            statement.setLong(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapUser(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể đọc thông tin tài khoản.", exception);
        }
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
    public List<AccountSummary> findAccountSummaries(String keyword, UserRole role, Long creatorId, int limit, long offset) {
        String roleName = role == null ? null : role.name();
        String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ACCOUNT_SUMMARIES)) {
            statement.setString(1, roleName);
            statement.setString(2, roleName);
            statement.setObject(3, creatorId, java.sql.Types.BIGINT);
            statement.setObject(4, creatorId, java.sql.Types.BIGINT);
            statement.setString(5, pattern);
            statement.setInt(6, limit);
            statement.setLong(7, offset);

            Map<AccountSummary, Long> accounts = new LinkedHashMap<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    AccountSummary account = new AccountSummary(
                            resultSet.getLong("id"),
                            resultSet.getString("full_name"),
                            resultSet.getString("email"),
                            UserRole.valueOf(resultSet.getString("role")),
                            UserStatus.valueOf(resultSet.getString("status")),
                            null
                    );
                    accounts.put(account, creatorId == null ? resultSet.getObject("created_by", Long.class) : null);
                }
            }
            return withCreatorNames(connection, accounts);
        } catch (SQLException | IllegalArgumentException exception) {
            throw new DataAccessException("Không thể tải danh sách tài khoản.", exception);
        }
    }

    private List<AccountSummary> withCreatorNames(Connection connection, Map<AccountSummary, Long> accounts)
            throws SQLException {
        List<Long> ids = accounts.values().stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return new ArrayList<>(accounts.keySet());
        }

        // Query the page's creators in one batch, including soft-deleted users.
        String placeholders = String.join(", ", Collections.nCopies(ids.size(), "?"));
        Map<Long, String> names = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, full_name FROM users WHERE id IN (" + placeholders + ")")) {
            for (int i = 0; i < ids.size(); i++) {
                statement.setLong(i + 1, ids.get(i));
            }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    names.put(rows.getLong("id"), rows.getString("full_name"));
                }
            }
        }
        return accounts.entrySet().stream().map(entry -> {
            AccountSummary account = entry.getKey();
            return new AccountSummary(account.id(), account.fullName(), account.email(), account.role(),
                    account.status(), names.get(entry.getValue()));
        }).toList();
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
            statement.setObject(9, user.getCreatedBy(), java.sql.Types.BIGINT);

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
            if (exception.getErrorCode() == 1062) {
                throw new DuplicateUserException("Email đã tồn tại.", exception);
            }
            throw new DataAccessException("Không thể tạo tài khoản.", exception);
        } catch (SQLException exception) {
            if (exception.getErrorCode() == 1062) {
                throw new DuplicateUserException("Email đã tồn tại.", exception);
            }
            throw new DataAccessException("Không thể tạo tài khoản.", exception);
        }
    }

    @Override
    public void updateProfile(long userId, String fullName, String phone, String address) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_PROFILE)) {
            statement.setString(1, fullName);
            statement.setString(2, phone);
            statement.setString(3, address);
            statement.setLong(4, userId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể cập nhật hồ sơ tài khoản.", exception);
        }
    }

    @Override
    public Optional<User> findForManagement(long id, Long creatorId) {
        try (Connection connection = dataSource.getConnection()) {
            return findScoped(connection, id, creatorId, false);
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải tài khoản quản lý.", exception);
        }
    }

    @Override
    public Optional<User> findForUpdate(Connection connection, long id, Long creatorId) {
        return findScoped(connection, id, creatorId, true);
    }

    private Optional<User> findScoped(Connection connection, long id, Long creatorId, boolean forUpdate) {
        try (PreparedStatement statement = connection.prepareStatement(
                FIND_FOR_MANAGEMENT + (forUpdate ? " FOR UPDATE" : ""))) {
            statement.setLong(1, id);
            statement.setObject(2, creatorId, java.sql.Types.BIGINT);
            statement.setObject(3, creatorId, java.sql.Types.BIGINT);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapUser(rows)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tải tài khoản quản lý.", exception);
        }
    }

    @Override
    public boolean update(Connection connection, User user, Long creatorId) {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_USER)) {
            statement.setString(1, user.getEmail());
            statement.setString(2, user.getFullName());
            statement.setString(3, user.getPhone());
            statement.setString(4, user.getAddress());
            statement.setString(5, user.getRole().name());
            statement.setString(6, user.getStatus().name());
            statement.setBoolean(7, user.isVerified());
            statement.setLong(8, user.getId());
            statement.setObject(9, creatorId, java.sql.Types.BIGINT);
            statement.setObject(10, creatorId, java.sql.Types.BIGINT);
            return statement.executeUpdate() > 0;
        } catch (SQLIntegrityConstraintViolationException exception) {
            if (exception.getErrorCode() == 1062) {
                throw new DuplicateUserException("Email đã tồn tại.", exception);
            }
            throw new DataAccessException("Không thể cập nhật tài khoản.", exception);
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể cập nhật tài khoản.", exception);
        }
    }

    @Override
    public boolean delete(Connection connection, long userId, Long creatorId) {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_USER)) {
            statement.setLong(1, userId);
            statement.setObject(2, creatorId, java.sql.Types.BIGINT);
            statement.setObject(3, creatorId, java.sql.Types.BIGINT);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể xóa tài khoản.", exception);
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
                    resultSet.getBoolean("is_verified"),
                    resultSet.getObject("created_by", Long.class)
            );
        } catch (IllegalArgumentException exception) {
            throw new SQLException("Dữ liệu role/status của tài khoản không hợp lệ.", exception);
        }
    }
}

