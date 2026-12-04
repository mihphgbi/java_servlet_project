package com.onlinestore.service.account;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.account.AccountService.ProfileUpdateResult;
import com.onlinestore.service.account.AccountService.ProfileUpdateStatus;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.PasswordHasher;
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

class AccountProfileServiceTest {
    private static final long USER_ID = 7L;

    @Test
    void updateProfileNormalizesAndPersistsEditableFields() {
        Fixture fixture = new Fixture();

        ProfileUpdateResult result = fixture.service.updateProfile(
                USER_ID,
                "  An   Nguyễn  ",
                " 090 123 4567 ",
                "  12   Nguyễn Huệ  "
        );

        assertTrue(result.isSuccess());
        assertEquals(USER_ID, fixture.userDao.updatedUserId);
        assertEquals("An Nguyễn", fixture.userDao.updatedFullName);
        assertEquals("090 123 4567", fixture.userDao.updatedPhone);
        assertEquals("12 Nguyễn Huệ", fixture.userDao.updatedAddress);
        assertEquals("An Nguyễn", result.user().getFullName());
        assertFalse(result.user().isVerified());
    }

    @Test
    void updateProfileStoresBlankOptionalFieldsAsNull() {
        Fixture fixture = new Fixture();

        ProfileUpdateResult result = fixture.service.updateProfile(USER_ID, "An Nguyễn", " ", null);

        assertTrue(result.isSuccess());
        assertNull(fixture.userDao.updatedPhone);
        assertNull(fixture.userDao.updatedAddress);
        assertNull(result.user().getPhone());
        assertNull(result.user().getAddress());
    }

    @Test
    void updateProfileRejectsInvalidInputWithoutWriting() {
        Fixture fixture = new Fixture();

        ProfileUpdateResult result = fixture.service.updateProfile(USER_ID, " ", "abc", "a".repeat(501));

        assertEquals(ProfileUpdateStatus.INVALID_INPUT, result.status());
        assertEquals("Vui lòng nhập họ và tên.", result.validationErrors().get("fullName"));
        assertEquals("Số điện thoại không hợp lệ.", result.validationErrors().get("phone"));
        assertEquals(
                "Địa chỉ không được vượt quá 500 ký tự.",
                result.validationErrors().get("address")
        );
        assertEquals(0, fixture.userDao.updateCallCount);
    }

    @Test
    void updateProfileReturnsNotFoundWhenAccountNoLongerExists() {
        Fixture fixture = new Fixture();
        fixture.userDao.removeAfterUpdate = true;

        ProfileUpdateResult result = fixture.service.updateProfile(USER_ID, "An Nguyễn", null, null);

        assertEquals(ProfileUpdateStatus.NOT_FOUND, result.status());
        assertEquals(1, fixture.userDao.updateCallCount);
    }

    private static final class Fixture {
        private final ProfileUserDao userDao = new ProfileUserDao();
        private final AccountService service = new AccountService(
                userDao,
                new UnsupportedTokenDao(),
                new UnsupportedPasswordHasher(),
                new UnsupportedEmailSender(),
                new DirectTransactionManager(),
                new VerificationTokenCodec(),
                Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneOffset.UTC),
                "http://localhost:8080/online-sales-manager"
        );
    }

    private static final class ProfileUserDao extends StubUserDao {
        private User user = user("An cũ", "0900000000", "Địa chỉ cũ");
        private int updateCallCount;
        private long updatedUserId;
        private String updatedFullName;
        private String updatedPhone;
        private String updatedAddress;
        private boolean removeAfterUpdate;

        @Override
        public Optional<User> findById(long id) {
            return id == USER_ID ? Optional.ofNullable(user) : Optional.empty();
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return Optional.empty();
        }

        @Override
        public long create(Connection connection, User user) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void updateProfile(long userId, String fullName, String phone, String address) {
            updateCallCount++;
            updatedUserId = userId;
            updatedFullName = fullName;
            updatedPhone = phone;
            updatedAddress = address;
            user = removeAfterUpdate ? null : user(fullName, phone, address);
        }

        private static User user(String fullName, String phone, String address) {
            return new User(
                    USER_ID,
                    "user@example.com",
                    "password-hash",
                    fullName,
                    phone,
                    address,
                    UserRole.CUSTOMER,
                    UserStatus.ACTIVE,
                    false
            );
        }
    }

    private static final class UnsupportedTokenDao implements EmailVerificationTokenDao {
        @Override
        public void create(Connection connection, long userId, String tokenHash, Instant expiresAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void invalidateActive(Connection connection, long userId, Instant invalidatedAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean hasTokenCreatedAfter(Connection connection, long userId, Instant threshold) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean verify(String tokenHash, Instant verifiedAt) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class UnsupportedPasswordHasher implements PasswordHasher {
        @Override
        public String hash(String rawPassword) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean matches(String rawPassword, String passwordHash) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class UnsupportedEmailSender implements EmailSender {
        @Override
        public void sendVerificationEmail(
                String recipientEmail,
                String recipientName,
                String verificationUrl
        ) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class DirectTransactionManager implements TransactionManager {
        @Override
        public <T> T execute(TransactionCallback<T> callback) {
            return callback.execute(null);
        }
    }
}
