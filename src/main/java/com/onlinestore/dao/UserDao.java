package com.onlinestore.dao;

import com.onlinestore.model.User;

import java.sql.Connection;
import java.util.Optional;

public interface UserDao {
    Optional<User> findByEmail(String email);

    long create(Connection connection, User user);
}

