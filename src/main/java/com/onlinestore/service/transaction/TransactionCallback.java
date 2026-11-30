package com.onlinestore.service.transaction;

import java.sql.Connection;

@FunctionalInterface
public interface TransactionCallback<T> {
    T execute(Connection connection);
}
