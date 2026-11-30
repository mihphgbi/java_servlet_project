package com.onlinestore.service;

import com.onlinestore.model.AuthenticatedUser;

import java.util.Map;

public record AuthenticationResult(
        AuthenticationStatus status,
        AuthenticatedUser user,
        Map<String, String> validationErrors
) {
    public AuthenticationResult {
        validationErrors = validationErrors == null ? Map.of() : Map.copyOf(validationErrors);
    }

    public static AuthenticationResult success(AuthenticatedUser user) {
        return new AuthenticationResult(AuthenticationStatus.SUCCESS, user, Map.of());
    }

    public static AuthenticationResult failure(AuthenticationStatus status) {
        return new AuthenticationResult(status, null, Map.of());
    }

    public static AuthenticationResult invalidInput(Map<String, String> validationErrors) {
        return new AuthenticationResult(AuthenticationStatus.INVALID_INPUT, null, validationErrors);
    }

    public boolean isSuccess() {
        return status == AuthenticationStatus.SUCCESS;
    }
}

