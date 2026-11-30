package com.onlinestore.dao;

import java.sql.Connection;
import java.time.Instant;

public interface EmailVerificationTokenDao {
    void create(Connection connection, long userId, String tokenHash, Instant expiresAt);

    void invalidateActive(Connection connection, long userId, Instant invalidatedAt);

    boolean hasTokenCreatedAfter(Connection connection, long userId, Instant threshold);

    boolean verify(String tokenHash, Instant verifiedAt);
}
