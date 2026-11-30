package com.onlinestore.service.transaction;

public interface TransactionManager {
    <T> T execute(TransactionCallback<T> callback);
}
