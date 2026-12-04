package com.onlinestore.service.support;

import com.onlinestore.dao.UserDao;
import com.onlinestore.model.AccountSummary;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.User;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public abstract class StubUserDao implements UserDao {
    @Override
    public List<AccountSummary> findAccountSummaries(String keyword, UserRole role, Long creatorId, int limit, long offset) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Optional<User> findForManagement(long id, Long creatorId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Optional<User> findForUpdate(Connection connection, long id, Long creatorId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean update(Connection connection, User user, Long creatorId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean delete(Connection connection, long userId, Long creatorId) {
        throw new UnsupportedOperationException();
    }
}
