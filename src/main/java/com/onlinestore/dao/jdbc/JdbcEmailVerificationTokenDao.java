package com.onlinestore.dao.jdbc;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.exception.DataAccessException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

public class JdbcEmailVerificationTokenDao implements EmailVerificationTokenDao {
    private static final String CREATE_TOKEN = """
            INSERT INTO email_verification_tokens (user_id, token_hash, expires_at)
            VALUES (?, ?, ?)
            """;
    private static final String INVALIDATE_ACTIVE = """
            UPDATE email_verification_tokens
            SET used_at = ?
            WHERE user_id = ?
              AND used_at IS NULL
            """;
    private static final String HAS_RECENT_TOKEN = """
            SELECT EXISTS (
                SELECT 1
                FROM email_verification_tokens
                WHERE user_id = ?
                  AND created_at >= ?
                  AND used_at IS NULL
            )
            """;
    private static final String VERIFY_TOKEN = """
            UPDATE email_verification_tokens token
            JOIN users account ON account.id = token.user_id
            SET token.used_at = ?,
                account.is_verified = TRUE
            WHERE token.token_hash = ?
              AND token.used_at IS NULL
              AND token.expires_at > ?
            """;

    private final DataSource dataSource;

    public JdbcEmailVerificationTokenDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void create(Connection connection, long userId, String tokenHash, Instant expiresAt) {
        try (PreparedStatement statement = connection.prepareStatement(CREATE_TOKEN)) {
            statement.setLong(1, userId);
            statement.setString(2, tokenHash);
            statement.setTimestamp(3, Timestamp.from(expiresAt));
            if (statement.executeUpdate() != 1) {
                throw new DataAccessException("Không thể tạo mã xác minh email.");
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể tạo mã xác minh email.", exception);
        }
    }

    @Override
    public void invalidateActive(Connection connection, long userId, Instant invalidatedAt) {
        try (PreparedStatement statement = connection.prepareStatement(INVALIDATE_ACTIVE)) {
            statement.setTimestamp(1, Timestamp.from(invalidatedAt));
            statement.setLong(2, userId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể thu hồi mã xác minh email cũ.", exception);
        }
    }

    @Override
    public boolean hasTokenCreatedAfter(Connection connection, long userId, Instant threshold) {
        try (PreparedStatement statement = connection.prepareStatement(HAS_RECENT_TOKEN)) {
            statement.setLong(1, userId);
            statement.setTimestamp(2, Timestamp.from(threshold));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể kiểm tra mã xác minh email.", exception);
        }
    }

    @Override
    public boolean verify(String tokenHash, Instant verifiedAt) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(VERIFY_TOKEN)) {
            Timestamp now = Timestamp.from(verifiedAt);
            statement.setTimestamp(1, now);
            statement.setString(2, tokenHash);
            statement.setTimestamp(3, now);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("Không thể xác minh email.", exception);
        }
    }
}
