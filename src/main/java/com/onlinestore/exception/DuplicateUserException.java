package com.onlinestore.exception;

public class DuplicateUserException extends DataAccessException {
    public DuplicateUserException(String message, Throwable cause) {
        super(message, cause);
    }
}
