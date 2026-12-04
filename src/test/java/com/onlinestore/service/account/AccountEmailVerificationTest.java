package com.onlinestore.service.account;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.account.AccountService.EmailVerificationStatus;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.BcryptPasswordHasher;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionCallback;
import com.onlinestore.service.transaction.TransactionManager;
import com.onlinestore.service.support.StubUserDao;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountEmailVerificationTest {
    private static final Instant NOW = Instant.parse("2026-11-30T05:00:00Z");
    private static final String BASE_URL = "http://localhost:8080/online-sales-manager";

    @Test
    void verifyConsumesValidTokenHash() {
        VerificationFixture fixture = new VerificationFixture(Optional.empty());
        fixture.tokenDao.verifyResult = true;
        String rawToken = fixture.tokenCodec.generate();

        EmailVerificationStatus status = fixture.service.verify(rawToken);

        assertEquals(EmailVerificationStatus.VERIFIED, status);
        assertEquals(fixture.tokenCodec.hash(rawToken), fixture.tokenDao.verifiedTokenHash);
        assertEquals(NOW, fixture.tokenDao.verifiedAt);
    }

    @Test
    void verifyRejectsMalformedOrExpiredToken() {
        VerificationFixture fixture = new VerificationFixture(Optional.empty());

        EmailVerificationStatus malformed = fixture.service.verify("not-a-token");
        EmailVerificationStatus expired = fixture.service.verify(fixture.tokenCodec.generate());

        assertEquals(EmailVerificationStatus.INVALID_OR_EXPIRED, malformed);
        assertEquals(EmailVerificationStatus.INVALID_OR_EXPIRED, expired);
        assertEquals(1, fixture.tokenDao.verifyCallCount);
    }

    @Test
    void resendReplacesTokenAndSendsEmailForUnverifiedActiveUser() {
        VerificationFixture fixture = new VerificationFixture(Optional.of(user(false, UserStatus.ACTIVE)));

        fixture.service.resend(" USER@Example.COM ");

        assertEquals("user@example.com", fixture.userDao.lastEmail);
        assertEquals(1, fixture.tokenDao.invalidateCallCount);
        assertEquals(1, fixture.tokenDao.createCallCount);
        assertEquals(7L, fixture.tokenDao.createdUserId);
        assertEquals(NOW.plusSeconds(86_400), fixture.tokenDao.createdExpiresAt);
        assertEquals("user@example.com", fixture.emailSender.recipientEmail);
        assertTrue(fixture.emailSender.verificationUrl.startsWith(
                BASE_URL + "/email-verifications/confirm#token="
        ));
    }

    @Test
    void resendDoesNotRevealMissingOrVerifiedAccount() {
        VerificationFixture missing = new VerificationFixture(Optional.empty());
        VerificationFixture verified = new VerificationFixture(Optional.of(user(true, UserStatus.ACTIVE)));

        missing.service.resend("missing@example.com");
        verified.service.resend("user@example.com");

        assertNull(missing.emailSender.recipientEmail);
        assertNull(verified.emailSender.recipientEmail);
        assertEquals(0, missing.tokenDao.createCallCount);
        assertEquals(0, verified.tokenDao.createCallCount);
    }

    @Test
    void resendHonorsCooldownWithoutSendingAnotherEmail() {
        VerificationFixture fixture = new VerificationFixture(Optional.of(user(false, UserStatus.ACTIVE)));
        fixture.tokenDao.recentToken = true;

        fixture.service.resend("user@example.com");

        assertTrue(fixture.tokenDao.recentTokenChecked);
        assertEquals(0, fixture.tokenDao.invalidateCallCount);
        assertEquals(0, fixture.tokenDao.createCallCount);
        assertNull(fixture.emailSender.recipientEmail);
    }

    private static User user(boolean verified, UserStatus status) {
        return new User(
                7L,
                "user@example.com",
                "password-hash",
                "An Nguyễn",
                null,
                null,
                UserRole.CUSTOMER,
                status,
                verified
        );
    }

    private static final class VerificationFixture {
        private final CapturingUserDao userDao;
        private final CapturingTokenDao tokenDao = new CapturingTokenDao();
        private final CapturingEmailSender emailSender = new CapturingEmailSender();
        private final VerificationTokenCodec tokenCodec = new VerificationTokenCodec();
        private final AccountService service;

        private VerificationFixture(Optional<User> user) {
            userDao = new CapturingUserDao(user);
            service = new AccountService(
                    userDao,
                    tokenDao,
                    new BcryptPasswordHasher(4),
                    emailSender,
                    new DirectTransactionManager(),
                    tokenCodec,
                    Clock.fixed(NOW, ZoneOffset.UTC),
                    BASE_URL
            );
        }
    }

    private static final class CapturingUserDao extends StubUserDao {
        private final Optional<User> user;
        private String lastEmail;

        private CapturingUserDao(Optional<User> user) {
            this.user = user;
        }

        @Override
        public Optional<User> findById(long id) {
            return Optional.empty();
        }

        @Override
        public Optional<User> findByEmail(String email) {
            lastEmail = email;
            return user;
        }

        @Override
        public long create(Connection connection, User user) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void updateProfile(long userId, String fullName, String phone, String address) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class CapturingTokenDao implements EmailVerificationTokenDao {
        private boolean verifyResult;
        private int verifyCallCount;
        private String verifiedTokenHash;
        private Instant verifiedAt;
        private boolean recentToken;
        private boolean recentTokenChecked;
        private int invalidateCallCount;
        private int createCallCount;
        private long createdUserId;
        private Instant createdExpiresAt;

        @Override
        public void create(Connection connection, long userId, String tokenHash, Instant expiresAt) {
            createCallCount++;
            createdUserId = userId;
            createdExpiresAt = expiresAt;
        }

        @Override
        public void invalidateActive(Connection connection, long userId, Instant invalidatedAt) {
            invalidateCallCount++;
        }

        @Override
        public boolean hasTokenCreatedAfter(Connection connection, long userId, Instant threshold) {
            recentTokenChecked = true;
            return recentToken;
        }

        @Override
        public boolean verify(String tokenHash, Instant verifiedAt) {
            verifyCallCount++;
            verifiedTokenHash = tokenHash;
            this.verifiedAt = verifiedAt;
            return verifyResult;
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
