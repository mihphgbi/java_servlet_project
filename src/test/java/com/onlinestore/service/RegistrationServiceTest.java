package com.onlinestore.service;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.dao.UserDao;
import com.onlinestore.exception.DuplicateUserException;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.PasswordHasher;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionCallback;
import com.onlinestore.service.transaction.TransactionManager;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-30T05:00:00Z");
    private static final String BASE_URL = "http://localhost:8080/online-sales-manager";

    @Test
    void registerCreatesUnverifiedCustomerAndSendsHashedVerificationToken() {
        RegistrationFixture fixture = new RegistrationFixture();

        RegistrationResult result = fixture.service.register(
                "  An   Nguyễn  ",
                " USER@Example.COM ",
                "090 123 4567",
                "  12 Nguyễn Huệ  ",
                "safe-password",
                "safe-password"
        );

        assertEquals(RegistrationStatus.SUCCESS, result.status());
        assertTrue(result.validationErrors().isEmpty());
        assertEquals("safe-password", fixture.passwordHasher.lastRawPassword);
        assertEquals(1, fixture.userDao.createCallCount);
        assertEquals("user@example.com", fixture.userDao.createdUser.getEmail());
        assertEquals("An Nguyễn", fixture.userDao.createdUser.getFullName());
        assertEquals("hash:safe-password", fixture.userDao.createdUser.getPasswordHash());
        assertEquals(UserRole.CUSTOMER, fixture.userDao.createdUser.getRole());
        assertEquals(UserStatus.ACTIVE, fixture.userDao.createdUser.getStatus());
        assertFalse(fixture.userDao.createdUser.isVerified());
        assertEquals(12L, fixture.tokenDao.createdUserId);
        assertEquals(64, fixture.tokenDao.createdTokenHash.length());
        assertEquals(NOW.plusSeconds(86_400), fixture.tokenDao.createdExpiresAt);
        assertEquals("user@example.com", fixture.emailSender.recipientEmail);
        assertTrue(fixture.emailSender.verificationUrl.startsWith(
                BASE_URL + "/email-verifications/confirm#token="
        ));
    }

    @Test
    void registerRejectsInvalidInputBeforeHashingOrWriting() {
        RegistrationFixture fixture = new RegistrationFixture();

        RegistrationResult result = fixture.service.register(
                " ",
                "not-an-email",
                "abc",
                "address",
                "short",
                "different"
        );

        assertEquals(RegistrationStatus.INVALID_INPUT, result.status());
        assertEquals("Vui lòng nhập họ và tên.", result.validationErrors().get("fullName"));
        assertEquals("Email không đúng định dạng.", result.validationErrors().get("email"));
        assertEquals("Số điện thoại không hợp lệ.", result.validationErrors().get("phone"));
        assertEquals("Mật khẩu cần có ít nhất 8 ký tự.", result.validationErrors().get("password"));
        assertEquals("Mật khẩu nhập lại chưa khớp.", result.validationErrors().get("passwordConfirmation"));
        assertNull(fixture.passwordHasher.lastRawPassword);
        assertEquals(0, fixture.userDao.createCallCount);
        assertEquals(0, fixture.tokenDao.createCallCount);
        assertNull(fixture.emailSender.recipientEmail);
    }

    @Test
    void registerAllowsOptionalPhoneAndAddress() {
        RegistrationFixture fixture = new RegistrationFixture();

        RegistrationResult result = fixture.service.register(
                "An Nguyễn",
                "an@example.com",
                " ",
                null,
                "safe-password",
                "safe-password"
        );

        assertTrue(result.isSuccess());
        assertNull(fixture.userDao.createdUser.getPhone());
        assertNull(fixture.userDao.createdUser.getAddress());
    }

    @Test
    void registerMapsUniqueConstraintAndDoesNotCreateTokenOrSendEmail() {
        RegistrationFixture fixture = new RegistrationFixture();
        fixture.userDao.duplicateEmail = true;

        RegistrationResult result = fixture.service.register(
                "An Nguyễn",
                "an@example.com",
                null,
                null,
                "safe-password",
                "safe-password"
        );

        assertEquals(RegistrationStatus.EMAIL_ALREADY_EXISTS, result.status());
        assertEquals("Email này đã được sử dụng.", result.validationErrors().get("email"));
        assertEquals(1, fixture.userDao.createCallCount);
        assertEquals(0, fixture.tokenDao.createCallCount);
        assertNull(fixture.emailSender.recipientEmail);
    }

    private static final class RegistrationFixture {
        private final CapturingUserDao userDao = new CapturingUserDao();
        private final CapturingTokenDao tokenDao = new CapturingTokenDao();
        private final CapturingPasswordHasher passwordHasher = new CapturingPasswordHasher();
        private final CapturingEmailSender emailSender = new CapturingEmailSender();
        private final RegistrationService service = new RegistrationService(
                userDao,
                tokenDao,
                passwordHasher,
                emailSender,
                new DirectTransactionManager(),
                new VerificationTokenCodec(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                BASE_URL
        );
    }

    private static final class CapturingUserDao implements UserDao {
        private User createdUser;
        private int createCallCount;
        private boolean duplicateEmail;

        @Override
        public Optional<User> findByEmail(String email) {
            return Optional.empty();
        }

        @Override
        public long create(Connection connection, User user) {
            createCallCount++;
            if (duplicateEmail) {
                throw new DuplicateUserException(
                        "Email đã tồn tại.",
                        new SQLIntegrityConstraintViolationException()
                );
            }
            createdUser = user;
            return 12L;
        }
    }

    private static final class CapturingTokenDao implements EmailVerificationTokenDao {
        private int createCallCount;
        private long createdUserId;
        private String createdTokenHash;
        private Instant createdExpiresAt;

        @Override
        public void create(Connection connection, long userId, String tokenHash, Instant expiresAt) {
            createCallCount++;
            createdUserId = userId;
            createdTokenHash = tokenHash;
            createdExpiresAt = expiresAt;
        }

        @Override
        public void invalidateActive(Connection connection, long userId, Instant invalidatedAt) {
        }

        @Override
        public boolean hasTokenCreatedAfter(Connection connection, long userId, Instant threshold) {
            return false;
        }

        @Override
        public boolean verify(String tokenHash, Instant verifiedAt) {
            return false;
        }
    }

    private static final class CapturingPasswordHasher implements PasswordHasher {
        private String lastRawPassword;

        @Override
        public String hash(String rawPassword) {
            lastRawPassword = rawPassword;
            return "hash:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String passwordHash) {
            return false;
        }
    }

    private static final class CapturingEmailSender implements EmailSender {
        private String recipientEmail;
        private String verificationUrl;

        @Override
        public void sendVerificationEmail(
                String recipientEmail,
                String recipientName,
                String verificationUrl
        ) {
            this.recipientEmail = recipientEmail;
            this.verificationUrl = verificationUrl;
        }
    }

    private static final class DirectTransactionManager implements TransactionManager {
        @Override
        public <T> T execute(TransactionCallback<T> callback) {
            return callback.execute(null);
        }
    }
}
