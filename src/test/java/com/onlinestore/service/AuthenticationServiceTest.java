package com.onlinestore.service;

import com.onlinestore.dao.UserDao;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.security.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthenticationServiceTest {
    private static final String RAW_PASSWORD = "correct-password";
    private static final String PASSWORD_HASH = "hash:correct-password";

    @Test
    void authenticateReturnsSafeUserForValidCredentials() {
        CapturingUserDao userDao = new CapturingUserDao(Optional.of(user(UserStatus.ACTIVE, true)));
        AuthenticationService service = new AuthenticationService(userDao, new StubPasswordHasher());

        AuthenticationResult result = service.authenticate("  USER@Example.COM ", RAW_PASSWORD);

        assertEquals(AuthenticationStatus.SUCCESS, result.status());
        assertNotNull(result.user());
        assertEquals(7L, result.user().getId());
        assertEquals("user@example.com", result.user().getEmail());
        assertEquals("user@example.com", userDao.lastEmail);
        assertTrue(result.validationErrors().isEmpty());
    }

    @Test
    void authenticateRejectsBlankAndMalformedInputBeforeQueryingDatabase() {
        CapturingUserDao userDao = new CapturingUserDao(Optional.empty());
        AuthenticationService service = new AuthenticationService(userDao, new StubPasswordHasher());

        AuthenticationResult blankResult = service.authenticate(" ", " ");
        AuthenticationResult malformedResult = service.authenticate("not-an-email", RAW_PASSWORD);

        assertEquals(AuthenticationStatus.INVALID_INPUT, blankResult.status());
        assertEquals("Vui lòng nhập email.", blankResult.validationErrors().get("email"));
        assertEquals("Vui lòng nhập mật khẩu.", blankResult.validationErrors().get("password"));
        assertEquals(AuthenticationStatus.INVALID_INPUT, malformedResult.status());
        assertEquals("Email không đúng định dạng.", malformedResult.validationErrors().get("email"));
        assertEquals(0, userDao.callCount);
    }

    @Test
    void authenticateUsesGenericFailureForUnknownUserAndWrongPassword() {
        AuthenticationService missingUserService = new AuthenticationService(
                new CapturingUserDao(Optional.empty()),
                new StubPasswordHasher()
        );
        AuthenticationService wrongPasswordService = new AuthenticationService(
                new CapturingUserDao(Optional.of(user(UserStatus.ACTIVE, true))),
                new StubPasswordHasher()
        );

        AuthenticationResult missingUser = missingUserService.authenticate("user@example.com", RAW_PASSWORD);
        AuthenticationResult wrongPassword = wrongPasswordService.authenticate("user@example.com", "wrong-password");

        assertEquals(AuthenticationStatus.INVALID_CREDENTIALS, missingUser.status());
        assertEquals(AuthenticationStatus.INVALID_CREDENTIALS, wrongPassword.status());
        assertNull(missingUser.user());
        assertNull(wrongPassword.user());
    }

    @Test
    void authenticateRejectsLockedAccount() {
        AuthenticationService service = serviceFor(user(UserStatus.LOCKED, true));

        AuthenticationResult result = service.authenticate("user@example.com", RAW_PASSWORD);

        assertEquals(AuthenticationStatus.ACCOUNT_LOCKED, result.status());
    }

    @Test
    void authenticateRejectsInactiveAccount() {
        AuthenticationService service = serviceFor(user(UserStatus.INACTIVE, true));

        AuthenticationResult result = service.authenticate("user@example.com", RAW_PASSWORD);

        assertEquals(AuthenticationStatus.ACCOUNT_INACTIVE, result.status());
    }

    @Test
    void authenticateRejectsUnverifiedEmail() {
        AuthenticationService service = serviceFor(user(UserStatus.ACTIVE, false));

        AuthenticationResult result = service.authenticate("user@example.com", RAW_PASSWORD);

        assertEquals(AuthenticationStatus.EMAIL_UNVERIFIED, result.status());
        assertFalse(result.isSuccess());
    }

    private AuthenticationService serviceFor(User user) {
        return new AuthenticationService(
                new CapturingUserDao(Optional.of(user)),
                new StubPasswordHasher()
        );
    }

    private User user(UserStatus status, boolean verified) {
        return new User(
                7L,
                "user@example.com",
                PASSWORD_HASH,
                "An Nguyễn",
                null,
                null,
                UserRole.CUSTOMER,
                status,
                verified
        );
    }

    private static final class CapturingUserDao implements UserDao {
        private final Optional<User> result;
        private String lastEmail;
        private int callCount;

        private CapturingUserDao(Optional<User> result) {
            this.result = result;
        }

        @Override
        public Optional<User> findByEmail(String email) {
            lastEmail = email;
            callCount++;
            return result;
        }

        @Override
        public long create(Connection connection, User user) {
            throw new UnsupportedOperationException("Test đăng nhập không tạo tài khoản.");
        }
    }

    private static final class StubPasswordHasher implements PasswordHasher {
        @Override
        public String hash(String rawPassword) {
            return "hash:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String passwordHash) {
            return ("hash:" + rawPassword).equals(passwordHash);
        }
    }
}
