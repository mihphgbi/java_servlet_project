package com.onlinestore.exception;

public class DuplicateCategoryException extends DataAccessException {
    public DuplicateCategoryException(Throwable cause) {
        super("Tên hoặc slug danh mục đã tồn tại.", cause);
    }
}
