package com.onlinestore.service;

import com.onlinestore.dao.UserDao;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.User;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.security.PasswordHasher;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public class AuthenticationService {
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
            Pattern.CASE_INSENSITIVE
    );

    private final UserDao userDao;
    private final PasswordHasher passwordHasher;
    private final String dummyPasswordHash;

    public AuthenticationService(UserDao userDao, PasswordHasher passwordHasher) {
        this.userDao = userDao;
        this.passwordHasher = passwordHasher;
        this.dummyPasswordHash = passwordHasher.hash("dummy-password-for-timing-only");
    }

    public AuthenticationResult authenticate(String rawEmail, String rawPassword) {
        String email = normalizeEmail(rawEmail);
        String password = rawPassword == null ? "" : rawPassword;
        Map<String, String> validationErrors = validate(email, password);
        if (!validationErrors.isEmpty()) {
            return AuthenticationResult.invalidInput(validationErrors);
        }

        Optional<User> foundUser = userDao.findByEmail(email);
        if (foundUser.isEmpty()) {
            passwordHasher.matches(password, dummyPasswordHash);
            return AuthenticationResult.failure(AuthenticationStatus.INVALID_CREDENTIALS);
        }

        User user = foundUser.get();
        if (!passwordHasher.matches(password, user.getPasswordHash())) {
            return AuthenticationResult.failure(AuthenticationStatus.INVALID_CREDENTIALS);
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            return AuthenticationResult.failure(AuthenticationStatus.ACCOUNT_LOCKED);
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            return AuthenticationResult.failure(AuthenticationStatus.ACCOUNT_INACTIVE);
        }
        if (!user.isVerified()) {
            return AuthenticationResult.failure(AuthenticationStatus.EMAIL_UNVERIFIED);
        }

        return AuthenticationResult.success(AuthenticatedUser.from(user));
    }

    private Map<String, String> validate(String email, String password) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (email.isBlank()) {
            errors.put("email", "Vui lòng nhập email.");
        } else if (email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            errors.put("email", "Email không đúng định dạng.");
        }

        if (password.isBlank()) {
            errors.put("password", "Vui lòng nhập mật khẩu.");
        } else if (password.length() > MAX_PASSWORD_LENGTH) {
            errors.put("password", "Mật khẩu không hợp lệ.");
        }
        return errors;
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

