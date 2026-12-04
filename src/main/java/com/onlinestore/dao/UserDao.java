package com.onlinestore.dao;

import com.onlinestore.model.AccountSummary;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface UserDao {
    Optional<User> findById(long id);

    Optional<User> findByEmail(String email);

    List<AccountSummary> findAccountSummaries(String keyword, UserRole role, Long creatorId, int limit, long offset);

    Optional<User> findForManagement(long id, Long creatorId);

    Optional<User> findForUpdate(Connection connection, long id, Long creatorId);

    boolean update(Connection connection, User user, Long creatorId);

    boolean delete(Connection connection, long userId, Long creatorId);

    long create(Connection connection, User user);

    void updateProfile(long userId, String fullName, String phone, String address);
}

