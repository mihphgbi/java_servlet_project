package com.onlinestore.service.account;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.dao.UserDao;
import com.onlinestore.exception.DuplicateUserException;
import com.onlinestore.exception.EmailDeliveryException;
import com.onlinestore.model.AccountSummary;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.account.AccountService.AccountCreationResult;
import com.onlinestore.service.account.AccountService.AccountCreationStatus;
import com.onlinestore.service.account.AccountService.AccountListResult;
import com.onlinestore.service.account.AccountService.AccountListStatus;
import com.onlinestore.service.account.AccountService.AccountMutationStatus;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.PasswordHasher;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionCallback;
import com.onlinestore.service.transaction.TransactionManager;
import com.onlinestore.service.support.StubUserDao;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-30T05:00:00Z");
    private static final String BASE_URL = "http://localhost:8080/online-sales-manager";

    @Test
    void adminCanReadUpdateAndDeleteAnyAccount() {
        Fixture fixture = new Fixture();
        fixture.userDao.managedUser = managedUser(99L);
        assertTrue(fixture.service.findManagedAccount(actor(UserRole.ADMIN), 8).isPresent());
        assertTrue(fixture.service.update(actor(UserRole.ADMIN), 8, " New name ", "NEW@example.test",
                "0901234567", " Address ", "AGENT", "LOCKED").isSuccess());
        assertNull(fixture.userDao.mutationCreatorId);
        assertEquals("new@example.test", fixture.userDao.updatedUser.getEmail());
        assertEquals("New name", fixture.userDao.updatedUser.getFullName());
        assertEquals("existing-hash", fixture.userDao.updatedUser.getPasswordHash());
        assertEquals(99L, fixture.userDao.updatedUser.getCreatedBy());
        assertFalse(fixture.userDao.updatedUser.isVerified());
        assertTrue(fixture.service.delete(actor(UserRole.ADMIN), 8).isSuccess());
        assertTrue(fixture.userDao.deleteCalled);
    }

    @Test
    void agentCanReadUpdateAndDeleteOwnAccountRecords() {
        Fixture fixture = new Fixture();
        fixture.userDao.managedUser = managedUser(22L);
        assertTrue(fixture.service.findManagedAccount(actor(UserRole.AGENT), 8).isPresent());
        assertTrue(fixture.service.update(actor(UserRole.AGENT), 8, "Updated", "user@example.test",
                "", "", "CUSTOMER", "ACTIVE").isSuccess());
        assertEquals(22L, fixture.userDao.mutationCreatorId);
        assertTrue(fixture.userDao.updatedUser.isVerified());
        assertTrue(fixture.service.delete(actor(UserRole.AGENT), 8).isSuccess());
        assertEquals(22L, fixture.userDao.mutationCreatorId);
    }

    @Test
    void agentCannotReadUpdateOrDeleteOtherOrLegacyAccounts() {
        for (Long creatorId : java.util.Arrays.asList(99L, null)) {
            Fixture fixture = new Fixture();
            fixture.userDao.managedUser = managedUser(creatorId);
            assertTrue(fixture.service.findManagedAccount(actor(UserRole.AGENT), 8).isEmpty());
            assertEquals(AccountMutationStatus.NOT_FOUND, fixture.service.update(actor(UserRole.AGENT), 8,
                    "Name", "valid@example.test", "", "", "CUSTOMER", "ACTIVE").status());
            assertEquals(AccountMutationStatus.NOT_FOUND, fixture.service.delete(actor(UserRole.AGENT), 8).status());
            assertNull(fixture.userDao.updatedUser);
            assertFalse(fixture.userDao.deleteCalled);
        }
    }

    @Test
    void agentCannotChangeAnOwnedAccountsRole() {
        Fixture fixture = new Fixture();
        fixture.userDao.managedUser = managedUser(22L);
        assertEquals(AccountMutationStatus.FORBIDDEN, fixture.service.update(actor(UserRole.AGENT), 8,
                "Name", "valid@example.test", "", "", "ADMIN", "ACTIVE").status());
        assertNull(fixture.userDao.updatedUser);
    }

    @Test
    void mutationsRejectUnauthorizedActorsAndMissingAccounts() {
        Fixture fixture = new Fixture();
        assertEquals(AccountMutationStatus.FORBIDDEN, fixture.service.delete(actor(UserRole.CUSTOMER), 8).status());
        assertEquals(AccountMutationStatus.FORBIDDEN, fixture.service.update(null, 8,
                "Name", "valid@example.test", "", "", "CUSTOMER", "ACTIVE").status());
        assertEquals(AccountMutationStatus.NOT_FOUND, fixture.service.delete(actor(UserRole.ADMIN), 8).status());
        assertEquals(AccountMutationStatus.NOT_FOUND, fixture.service.update(actor(UserRole.ADMIN), 8,
                "Name", "valid@example.test", "", "", "CUSTOMER", "ACTIVE").status());
        assertFalse(fixture.userDao.deleteCalled);
        assertNull(fixture.userDao.updatedUser);
    }

    @Test
    void mutationsValidateInputAndKeepDeletedStatusOutOfEditForm() {
        Fixture fixture = new Fixture();
        assertEquals(AccountMutationStatus.INVALID_INPUT, fixture.service.delete(actor(UserRole.ADMIN), 0).status());
        var invalid = fixture.service.update(actor(UserRole.ADMIN), 8,
                "", "bad email", "invalid", "x".repeat(501), "INVALID", "DELETED");
        assertEquals(AccountMutationStatus.INVALID_INPUT, invalid.status());
        assertEquals(6, invalid.validationErrors().size());
        assertNull(fixture.userDao.updatedUser);
    }

    @Test
    void cannotDeleteDisableOrDemoteCurrentAccount() {
        Fixture fixture = new Fixture();
        fixture.userDao.managedUser = new User(17, "self@example.test", "hash", "Admin", null, null,
                UserRole.ADMIN, UserStatus.ACTIVE, true);
        assertEquals(AccountMutationStatus.INVALID_INPUT, fixture.service.delete(actor(UserRole.ADMIN), 17).status());
        assertEquals(AccountMutationStatus.INVALID_INPUT, fixture.service.update(actor(UserRole.ADMIN), 17,
                "Admin", "self@example.test", "", "", "CUSTOMER", "ACTIVE").status());
        assertEquals(AccountMutationStatus.INVALID_INPUT, fixture.service.update(actor(UserRole.ADMIN), 17,
                "Admin", "self@example.test", "", "", "ADMIN", "LOCKED").status());
        assertFalse(fixture.userDao.deleteCalled);
        assertNull(fixture.userDao.updatedUser);
    }

    @Test
    void editReportsDuplicateEmailAndConcurrentRemoval() {
        Fixture fixture = new Fixture();
        fixture.userDao.managedUser = managedUser(22L);
        fixture.userDao.duplicateEmail = true;
        var duplicate = fixture.service.update(actor(UserRole.ADMIN), 8,
                "Name", "duplicate@example.test", "", "", "CUSTOMER", "ACTIVE");
        assertEquals(AccountMutationStatus.EMAIL_ALREADY_EXISTS, duplicate.status());
        assertTrue(duplicate.validationErrors().containsKey("email"));
        fixture.userDao.duplicateEmail = false;
        fixture.userDao.mutationResult = false;
        assertEquals(AccountMutationStatus.NOT_FOUND, fixture.service.delete(actor(UserRole.ADMIN), 8).status());
    }

    private static User managedUser(Long createdBy) {
        return new User(8, "user@example.test", "existing-hash", "User", null, null,
                UserRole.CUSTOMER, UserStatus.ACTIVE, true, createdBy);
    }

    @Test
    void listsMatchingAccountsWithABoundedPageAndOneLookaheadRow() {
        Fixture fixture = new Fixture();
        AccountSummary account = new AccountSummary(1, "An Nguyễn", "an@example.test", UserRole.AGENT, UserStatus.ACTIVE, null);
        fixture.userDao.summaries = Collections.nCopies(51, account);

        AccountListResult result = fixture.service.listAccounts(actor(UserRole.ADMIN), "  Nguyễn  ", " agent ", 3, 999);

        assertEquals(AccountListStatus.SUCCESS, result.status());
        assertEquals("Nguyễn", fixture.userDao.listKeyword);
        assertEquals(UserRole.AGENT, fixture.userDao.listRole);
        assertEquals(100L, fixture.userDao.listOffset);
        assertEquals(51, fixture.userDao.listLimit);
        assertEquals(50, result.size());
        assertEquals(50, result.accounts().size());
        assertEquals(3, result.page());
        assertTrue(result.hasNext());
    }

    @Test
    void defaultsToFirstPageAndReturnsAnEmptyResultWhenNoAccountsMatch() {
        Fixture fixture = new Fixture();

        AccountListResult result = fixture.service.listAccounts(actor(UserRole.ADMIN), "missing", "", 0, 0);

        assertEquals(AccountListStatus.SUCCESS, result.status());
        assertEquals(1, result.page());
        assertEquals(20, result.size());
        assertNull(fixture.userDao.listRole);
        assertEquals(0, fixture.userDao.listOffset);
        assertTrue(result.accounts().isEmpty());
        assertFalse(result.hasNext());
    }

    @Test
    void agentListIsScopedToCreatorEvenWithARoleFilter() {
        Fixture fixture = new Fixture();
        assertEquals(List.of(UserRole.values()), fixture.service.getViewableRoles(UserRole.AGENT));

        AccountListResult result = fixture.service.listAccounts(actor(UserRole.AGENT), "", null, 1, 10);

        assertEquals(AccountListStatus.SUCCESS, result.status());
        assertNull(fixture.userDao.listRole);
        assertEquals(22L, fixture.userDao.listCreatorId);
        fixture.service.listAccounts(actor(UserRole.AGENT), "", "CUSTOMER", 1, 10);
        assertEquals(UserRole.CUSTOMER, fixture.userDao.listRole);
        assertEquals(22L, fixture.userDao.listCreatorId);
        assertEquals(2, fixture.userDao.listCallCount);
    }

    @Test
    void rejectsInvalidFiltersAndUnauthorizedCallersBeforeReadingAccounts() {
        Fixture fixture = new Fixture();

        AccountListResult invalid = fixture.service.listAccounts(actor(UserRole.ADMIN), "x".repeat(151), "UNKNOWN", 1, 20);
        AccountListResult forbidden = fixture.service.listAccounts(actor(UserRole.CUSTOMER), "", "", 1, 20);

        assertEquals(AccountListStatus.INVALID_INPUT, invalid.status());
        assertTrue(invalid.validationErrors().containsKey("role"));
        assertTrue(invalid.validationErrors().containsKey("keyword"));
        assertEquals(AccountListStatus.FORBIDDEN, forbidden.status());
        assertEquals(0, fixture.userDao.listCallCount);
    }

    @Test
    void registerCreatesUnverifiedCustomerAndSendsHashedVerificationToken() {
        Fixture fixture = new Fixture();

        AccountCreationResult result = fixture.service.register(
                "  An   Nguyễn  ",
                " USER@Example.COM ",
                "090 123 4567",
                "  12 Nguyễn Huệ  ",
                "safe-password",
                "safe-password"
        );

        assertEquals(AccountCreationStatus.SUCCESS, result.status());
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
        Fixture fixture = new Fixture();

        AccountCreationResult result = fixture.service.register(
                " ",
                "not-an-email",
                "abc",
                "address",
                "short",
                "different"
        );

        assertEquals(AccountCreationStatus.INVALID_INPUT, result.status());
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
        Fixture fixture = new Fixture();

        AccountCreationResult result = fixture.service.register(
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
        Fixture fixture = new Fixture();
        fixture.userDao.duplicateEmail = true;

        AccountCreationResult result = fixture.service.register(
                "An Nguyễn",
                "an@example.com",
                null,
                null,
                "safe-password",
                "safe-password"
        );

        assertEquals(AccountCreationStatus.EMAIL_ALREADY_EXISTS, result.status());
        assertEquals("Email này đã được sử dụng.", result.validationErrors().get("email"));
        assertEquals(1, fixture.userDao.createCallCount);
        assertEquals(0, fixture.tokenDao.createCallCount);
        assertNull(fixture.emailSender.recipientEmail);
    }

    @Test
    void exposesCreatableRolesForEachCreator() {
        Fixture fixture = new Fixture();

        assertEquals(
                List.of(UserRole.AGENT, UserRole.CUSTOMER),
                fixture.service.getCreatableRoles(UserRole.ADMIN)
        );
        assertEquals(
                List.of(UserRole.CUSTOMER),
                fixture.service.getCreatableRoles(UserRole.AGENT)
        );
        assertTrue(fixture.service.getCreatableRoles(UserRole.CUSTOMER).isEmpty());
    }

    @Test
    void adminCanCreateActiveAgentAccount() {
        Fixture fixture = new Fixture();

        AccountCreationResult result = fixture.create(UserRole.ADMIN, "AGENT");

        assertTrue(result.isSuccess());
        assertEquals(UserRole.AGENT, fixture.userDao.createdUser.getRole());
        assertEquals(17L, fixture.userDao.createdUser.getCreatedBy());
        assertEquals(UserStatus.ACTIVE, fixture.userDao.createdUser.getStatus());
        assertEquals("agent@example.com", fixture.userDao.createdUser.getEmail());
        assertEquals("Nhân Viên", fixture.userDao.createdUser.getFullName());
        assertEquals("hash:safe-password", fixture.userDao.createdUser.getPasswordHash());
        assertFalse(fixture.userDao.createdUser.isVerified());
        assertEquals(0, fixture.tokenDao.createCallCount);
        assertNull(fixture.emailSender.recipientEmail);
    }

    @Test
    void agentCanCreateCustomerAccount() {
        Fixture fixture = new Fixture();

        AccountCreationResult result = fixture.create(UserRole.AGENT, "CUSTOMER");

        assertTrue(result.isSuccess());
        assertEquals(UserRole.CUSTOMER, fixture.userDao.createdUser.getRole());
        assertEquals(22L, fixture.userDao.createdUser.getCreatedBy());
        assertEquals(1, fixture.userDao.createCallCount);
    }

    @Test
    void noRoleCanCreateAdminAccount() {
        for (UserRole creatorRole : UserRole.values()) {
            Fixture fixture = new Fixture();

            AccountCreationResult result = fixture.create(creatorRole, "ADMIN");

            assertEquals(AccountCreationStatus.FORBIDDEN_ROLE, result.status());
            assertEquals(
                    "Bạn không có quyền tạo tài khoản với vai trò này.",
                    result.validationErrors().get("role")
            );
            assertEquals(0, fixture.userDao.createCallCount);
            assertNull(fixture.passwordHasher.lastRawPassword);
        }
    }

    @Test
    void agentCannotCreateAgentAndCustomerCannotCreateAnyAccount() {
        Fixture agentFixture = new Fixture();
        Fixture customerFixture = new Fixture();

        AccountCreationResult agentResult = agentFixture.create(UserRole.AGENT, "AGENT");
        AccountCreationResult customerResult = customerFixture.create(UserRole.CUSTOMER, "CUSTOMER");

        assertEquals(AccountCreationStatus.FORBIDDEN_ROLE, agentResult.status());
        assertEquals(AccountCreationStatus.FORBIDDEN_ROLE, customerResult.status());
        assertEquals(0, agentFixture.userDao.createCallCount);
        assertEquals(0, customerFixture.userDao.createCallCount);
    }

    @Test
    void mapsDuplicateEmailWithoutExposingInfrastructureError() {
        Fixture fixture = new Fixture();
        fixture.userDao.duplicateEmail = true;

        AccountCreationResult result = fixture.create(UserRole.ADMIN, "CUSTOMER");

        assertEquals(AccountCreationStatus.EMAIL_ALREADY_EXISTS, result.status());
        assertEquals("Email này đã được sử dụng.", result.validationErrors().get("email"));
    }

    @Test
    void registerInvalidatesTokenWhenEmailDeliveryFails() {
        Fixture fixture = new Fixture();
        fixture.emailSender.failDelivery = true;

        assertThrows(EmailDeliveryException.class, () -> fixture.service.register(
                "An Nguyễn", "an@example.com", null, null, "safe-password", "safe-password"
        ));

        assertEquals(UserRole.CUSTOMER, fixture.userDao.createdUser.getRole());
        assertEquals(1, fixture.tokenDao.createCallCount);
        assertEquals(fixture.tokenDao.createdUserId, fixture.tokenDao.invalidatedUserId);
    }

    private static final class Fixture {
        private final CapturingUserDao userDao = new CapturingUserDao();
        private final CapturingTokenDao tokenDao = new CapturingTokenDao();
        private final CapturingPasswordHasher passwordHasher = new CapturingPasswordHasher();
        private final CapturingEmailSender emailSender = new CapturingEmailSender();
        private final TransactionManager transactionManager = new DirectTransactionManager();
        private final AccountService service = new AccountService(
                userDao,
                tokenDao,
                passwordHasher,
                emailSender,
                transactionManager,
                new VerificationTokenCodec(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                BASE_URL
        );

        private AccountCreationResult create(UserRole creatorRole, String targetRole) {
            return service.create(
                    actor(creatorRole),
                    targetRole,
                    "  Nhân   Viên ",
                    " AGENT@Example.COM ",
                    null,
                    null,
                    "safe-password",
                    "safe-password"
            );
        }
    }

    private static AuthenticatedUser actor(UserRole role) {
        return new AuthenticatedUser(role == UserRole.ADMIN ? 17 : 22, "actor@example.test", "Actor", role);
    }

    private static final class CapturingUserDao extends StubUserDao {
        private User createdUser;
        private int createCallCount;
        private boolean duplicateEmail;
        private List<AccountSummary> summaries = List.of();
        private String listKeyword;
        private UserRole listRole;
        private int listLimit;
        private long listOffset;
        private int listCallCount;
        private Long listCreatorId;
        private User managedUser;
        private User updatedUser;
        private Long mutationCreatorId;
        private boolean deleteCalled;
        private boolean mutationResult = true;

        @Override
        public Optional<User> findForManagement(long id, Long creatorId) {
            mutationCreatorId = creatorId;
            return Optional.ofNullable(managedUser).filter(user -> user.getId() == id);
        }

        @Override
        public Optional<User> findForUpdate(Connection connection, long id, Long creatorId) {
            return findForManagement(id, creatorId);
        }

        @Override
        public boolean update(Connection connection, User user, Long creatorId) {
            if (duplicateEmail) throw new DuplicateUserException("Duplicate email", new SQLIntegrityConstraintViolationException());
            updatedUser = user;
            mutationCreatorId = creatorId;
            return mutationResult;
        }

        @Override
        public boolean delete(Connection connection, long userId, Long creatorId) {
            deleteCalled = true;
            mutationCreatorId = creatorId;
            return mutationResult;
        }

        @Override
        public List<AccountSummary> findAccountSummaries(String keyword, UserRole role, Long creatorId, int limit, long offset) {
            listKeyword = keyword;
            listRole = role;
            listLimit = limit;
            listOffset = offset;
            listCallCount++;
            listCreatorId = creatorId;
            return summaries;
        }

        @Override
        public Optional<User> findById(long id) {
            return Optional.empty();
        }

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

        @Override
        public void updateProfile(long userId, String fullName, String phone, String address) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class CapturingTokenDao implements EmailVerificationTokenDao {
        private int createCallCount;
        private long createdUserId;
        private String createdTokenHash;
        private Instant createdExpiresAt;
        private long invalidatedUserId;

        @Override
        public void create(Connection connection, long userId, String tokenHash, Instant expiresAt) {
            createCallCount++;
            createdUserId = userId;
            createdTokenHash = tokenHash;
            createdExpiresAt = expiresAt;
        }

        @Override
        public void invalidateActive(Connection connection, long userId, Instant invalidatedAt) {
            invalidatedUserId = userId;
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
        private boolean failDelivery;

        @Override
        public void sendVerificationEmail(
                String recipientEmail,
                String recipientName,
                String verificationUrl
        ) {
            if (failDelivery) {
                throw new EmailDeliveryException("Không thể gửi email.");
            }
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
