package com.onlinestore.service;

import java.util.Map;

public record RegistrationResult(
        RegistrationStatus status,
        Map<String, String> validationErrors
) {
    public RegistrationResult {
        validationErrors = validationErrors == null ? Map.of() : Map.copyOf(validationErrors);
    }

    public static RegistrationResult success() {
        return new RegistrationResult(RegistrationStatus.SUCCESS, Map.of());
    }

    public static RegistrationResult invalidInput(Map<String, String> validationErrors) {
        return new RegistrationResult(RegistrationStatus.INVALID_INPUT, validationErrors);
    }

    public static RegistrationResult duplicateEmail() {
        return new RegistrationResult(
                RegistrationStatus.EMAIL_ALREADY_EXISTS,
                Map.of("email", "Email này đã được sử dụng.")
        );
    }

    public boolean isSuccess() {
        return status == RegistrationStatus.SUCCESS;
    }
}
