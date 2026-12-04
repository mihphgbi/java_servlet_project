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
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.PasswordHasher;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public class AccountService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AccountService.class);
    private static final Duration TOKEN_TTL = Duration.ofHours(24);
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MAX_FULL_NAME_LENGTH = 150;
    private static final int MAX_PHONE_LENGTH = 20;
    private static final int MAX_ADDRESS_LENGTH = 500;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;
    private static final int DEFAULT_ACCOUNT_PAGE_SIZE = 20;
    private static final int MAX_ACCOUNT_PAGE_SIZE = 50;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(?=.*\\d)[0-9+().\\- ]{8,20}$");
    private static final Map<UserRole, List<UserRole>> CREATABLE_ROLES = Map.of(
            UserRole.ADMIN, List.of(UserRole.AGENT, UserRole.CUSTOMER),
            UserRole.AGENT, List.of(UserRole.CUSTOMER),
            UserRole.CUSTOMER, List.of()
    );

    private final UserDao userDao;
    private final EmailVerificationTokenDao tokenDao;
    private final PasswordHasher passwordHasher;
    private final EmailSender emailSender;
    private final TransactionManager transactionManager;
    private final VerificationTokenCodec tokenCodec;
    private final Clock clock;
    private final String applicationBaseUrl;

    public AccountService(
            UserDao userDao,
            EmailVerificationTokenDao tokenDao,
            PasswordHasher passwordHasher,
            EmailSender emailSender,
            TransactionManager transactionManager,
            VerificationTokenCodec tokenCodec,
            Clock clock,
            String applicationBaseUrl
    ) {
        this.userDao = userDao;
        this.tokenDao = tokenDao;
        this.passwordHasher = passwordHasher;
        this.emailSender = emailSender;
        this.transactionManager = transactionManager;
        this.tokenCodec = tokenCodec;
        this.clock = clock;
        this.applicationBaseUrl = applicationBaseUrl;
    }

    public List<UserRole> getCreatableRoles(UserRole creatorRole) {
        return creatorRole == null ? List.of() : CREATABLE_ROLES.getOrDefault(creatorRole, List.of());
    }

    public List<UserRole> getViewableRoles(UserRole actorRole) {
        if (actorRole == UserRole.ADMIN || actorRole == UserRole.AGENT) {
            return List.of(UserRole.values());
        }
        return List.of();
    }

    public AccountListResult listAccounts(
            AuthenticatedUser actor,
            String rawKeyword,
            String rawRole,
            int requestedPage,
            int requestedSize
    ) {
        List<UserRole> viewableRoles = getViewableRoles(actor == null ? null : actor.getRole());
        int page = Math.max(1, requestedPage);
        int size = requestedSize <= 0 ? DEFAULT_ACCOUNT_PAGE_SIZE : Math.min(requestedSize, MAX_ACCOUNT_PAGE_SIZE);
        if (viewableRoles.isEmpty()) {
            return new AccountListResult(AccountListStatus.FORBIDDEN, List.of(), page, size, false, Map.of());
        }

        String keyword = rawKeyword == null ? "" : rawKeyword.strip();
        UserRole selectedRole = parseRole(rawRole);
        Map<String, String> errors = new LinkedHashMap<>();
        if (keyword.length() > MAX_FULL_NAME_LENGTH) {
            errors.put("keyword", "Tên tìm kiếm tối đa 150 ký tự.");
        }
        if (rawRole != null && !rawRole.isBlank()
                && (selectedRole == null || !viewableRoles.contains(selectedRole))) {
            errors.put("role", "Vui lòng chọn vai trò trong danh sách.");
        }
        if (!errors.isEmpty()) {
            return new AccountListResult(AccountListStatus.INVALID_INPUT, List.of(), page, size, false, errors);
        }

        List<AccountSummary> accounts = userDao.findAccountSummaries(
                keyword, selectedRole, creatorScope(actor), size + 1, (page - 1L) * size);
        boolean hasNext = accounts.size() > size;
        return new AccountListResult(
                AccountListStatus.SUCCESS, accounts.subList(0, Math.min(size, accounts.size())),
                page, size, hasNext, Map.of()
        );
    }

    public Optional<User> getProfile(long userId) {
        return userDao.findById(userId);
    }

    public ProfileUpdateResult updateProfile(
            long userId,
            String rawFullName,
            String rawPhone,
            String rawAddress
    ) {
        String fullName = normalizeRequiredText(rawFullName);
        String phone = normalizeOptionalText(rawPhone);
        String address = normalizeOptionalText(rawAddress);
        Map<String, String> validationErrors = validateProfile(fullName, phone, address);
        if (!validationErrors.isEmpty()) {
            return ProfileUpdateResult.invalidInput(validationErrors);
        }

        userDao.updateProfile(userId, fullName, phone, address);
        return userDao.findById(userId)
                .map(ProfileUpdateResult::success)
                .orElseGet(ProfileUpdateResult::notFound);
    }

    public AccountCreationResult register(
            String fullName,
            String email,
            String phone,
            String address,
            String password,
            String passwordConfirmation
    ) {
        return createAccount(
            UserRole.CUSTOMER, fullName, email, phone, address, password, passwordConfirmation, true, null
        );
    }

    public AccountCreationResult create(
            AuthenticatedUser creator,
            String rawRole,
            String rawFullName,
            String rawEmail,
            String rawPhone,
            String rawAddress,
            String rawPassword,
            String rawPasswordConfirmation
    ) {
        UserRole targetRole = parseRole(rawRole);
        if (targetRole == null) {
            return AccountCreationResult.invalidInput(
                    Map.of("role", "Vui lòng chọn vai trò hợp lệ.")
            );
        }
        if (creator == null || !getCreatableRoles(creator.getRole()).contains(targetRole)) {
            return AccountCreationResult.forbiddenRole();
        }

        return createAccount(
                targetRole, rawFullName, rawEmail, rawPhone, rawAddress, rawPassword, rawPasswordConfirmation,
                false, creator.getId()
        );
    }

    public Optional<User> findManagedAccount(AuthenticatedUser actor, long userId) {
        if (!canManage(actor) || userId <= 0) {
            return Optional.empty();
        }
        return userDao.findForManagement(userId, creatorScope(actor)).filter(user -> canAccess(actor, user));
    }

    public List<UserRole> getEditableRoles(AuthenticatedUser actor, User account) {
        if (!canAccess(actor, account)) {
            return List.of();
        }
        return actor.getRole() == UserRole.ADMIN ? List.of(UserRole.values()) : List.of(account.getRole());
    }

    public AccountMutationResult update(
            AuthenticatedUser actor, long userId, String rawFullName, String rawEmail,
            String rawPhone, String rawAddress, String rawRole, String rawStatus
    ) {
        if (!canManage(actor)) {
            return AccountMutationResult.failure(AccountMutationStatus.FORBIDDEN);
        }
        String fullName = normalizeRequiredText(rawFullName);
        String email = normalizeEmail(rawEmail);
        String phone = normalizeOptionalText(rawPhone);
        String address = normalizeOptionalText(rawAddress);
        UserRole role = parseRole(rawRole);
        UserStatus status = parseStatus(rawStatus);
        Map<String, String> errors = new LinkedHashMap<>(validateProfile(fullName, phone, address));
        if (userId <= 0) errors.put("id", "Mã tài khoản không hợp lệ.");
        if (!isValidEmail(email)) errors.put("email", "Email không đúng định dạng.");
        if (role == null) errors.put("role", "Vui lòng chọn vai trò hợp lệ.");
        if (status == null || status == UserStatus.DELETED) errors.put("status", "Vui lòng chọn trạng thái hợp lệ.");
        if (!errors.isEmpty()) {
            return AccountMutationResult.invalid(errors);
        }
        try {
            return transactionManager.execute(connection -> {
                Optional<User> existing = userDao.findForUpdate(connection, userId, creatorScope(actor))
                        .filter(user -> canAccess(actor, user));
                if (existing.isEmpty()) {
                    return AccountMutationResult.failure(AccountMutationStatus.NOT_FOUND);
                }
                User previous = existing.get();
                if (actor.getRole() == UserRole.AGENT && role != previous.getRole()) {
                    return AccountMutationResult.failure(AccountMutationStatus.FORBIDDEN);
                }
                if (userId == actor.getId() && (role != actor.getRole() || status != UserStatus.ACTIVE)) {
                    return AccountMutationResult.invalid(Map.of("account", "Không thể tự đổi vai trò hoặc khóa tài khoản đang đăng nhập."));
                }
                User updated = new User(userId, email, previous.getPasswordHash(), fullName, phone, address,
                        role, status, previous.isVerified() && email.equals(previous.getEmail()), previous.getCreatedBy());
                if (!userDao.update(connection, updated, creatorScope(actor))) {
                    return AccountMutationResult.failure(AccountMutationStatus.NOT_FOUND);
                }
                if (!email.equals(previous.getEmail())) {
                    tokenDao.invalidateActive(connection, userId, clock.instant());
                }
                return AccountMutationResult.success(updated);
            });
        } catch (DuplicateUserException exception) {
            LOGGER.warn("Không thể cập nhật tài khoản vì email đã tồn tại.", exception);
            return new AccountMutationResult(AccountMutationStatus.EMAIL_ALREADY_EXISTS, null,
                    Map.of("email", "Email này đã được sử dụng."));
        }
    }

    public AccountMutationResult delete(AuthenticatedUser actor, long userId) {
        if (!canManage(actor)) {
            return AccountMutationResult.failure(AccountMutationStatus.FORBIDDEN);
        }
        if (userId <= 0) {
            return AccountMutationResult.invalid(Map.of("id", "Mã tài khoản không hợp lệ."));
        }
        if (userId == actor.getId()) {
            return AccountMutationResult.invalid(Map.of("account", "Không thể xóa tài khoản đang đăng nhập."));
        }
        return transactionManager.execute(connection -> {
            Optional<User> existing = userDao.findForUpdate(connection, userId, creatorScope(actor))
                    .filter(user -> canAccess(actor, user));
            if (existing.isEmpty()) {
                return AccountMutationResult.failure(AccountMutationStatus.NOT_FOUND);
            }
            return userDao.delete(connection, userId, creatorScope(actor))
                    ? AccountMutationResult.success(null)
                    : AccountMutationResult.failure(AccountMutationStatus.NOT_FOUND);
        });
    }

    private boolean canManage(AuthenticatedUser actor) {
        return actor != null && (actor.getRole() == UserRole.ADMIN || actor.getRole() == UserRole.AGENT);
    }

    private boolean canAccess(AuthenticatedUser actor, User user) {
        return canManage(actor) && user != null && user.getStatus() != UserStatus.DELETED
                && (actor.getRole() == UserRole.ADMIN || Long.valueOf(actor.getId()).equals(user.getCreatedBy()));
    }

    private Long creatorScope(AuthenticatedUser actor) {
        return actor.getRole() == UserRole.AGENT ? actor.getId() : null;
    }

    private UserStatus parseStatus(String rawStatus) {
        try {
            return UserStatus.valueOf(normalizeRequiredText(rawStatus).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public EmailVerificationStatus verify(String rawToken) {
        if (!tokenCodec.isValidFormat(rawToken)) {
            return EmailVerificationStatus.INVALID_OR_EXPIRED;
        }
        return tokenDao.verify(tokenCodec.hash(rawToken), clock.instant())
                ? EmailVerificationStatus.VERIFIED
                : EmailVerificationStatus.INVALID_OR_EXPIRED;
    }

    public void resend(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        if (!isValidEmail(email)) {
            return;
        }

        Optional<User> foundUser = userDao.findByEmail(email);
        if (foundUser.isEmpty()) {
            return;
        }

        User user = foundUser.get();
        if (user.isVerified() || user.getStatus() != UserStatus.ACTIVE) {
            return;
        }

        Instant now = clock.instant();
        PendingToken token = prepareToken(tokenCodec.generate(), now);
        boolean issued = transactionManager.execute(connection -> {
            if (tokenDao.hasTokenCreatedAfter(
                    connection,
                    user.getId(),
                    now.minus(RESEND_COOLDOWN)
            )) {
                return false;
            }
            tokenDao.invalidateActive(connection, user.getId(), now);
            storeToken(connection, user.getId(), token);
            return true;
        });

        if (!issued) {
            return;
        }

        sendVerificationEmail(user, token.rawToken);
    }

    private AccountCreationResult createAccount(
            UserRole targetRole,
            String rawFullName,
            String rawEmail,
            String rawPhone,
            String rawAddress,
            String rawPassword,
            String rawPasswordConfirmation,
            boolean sendVerificationEmail,
            Long createdBy
    ) {
        String fullName = normalizeRequiredText(rawFullName);
        String email = normalizeEmail(rawEmail);
        String phone = normalizeOptionalText(rawPhone);
        String address = normalizeOptionalText(rawAddress);
        String password = rawPassword == null ? "" : rawPassword;
        String passwordConfirmation = rawPasswordConfirmation == null ? "" : rawPasswordConfirmation;
        Map<String, String> validationErrors = validate(
                fullName,
                email,
                phone,
                address,
                password,
                passwordConfirmation
        );
        if (!validationErrors.isEmpty()) {
            return AccountCreationResult.invalidInput(validationErrors);
        }

        User newUser = new User(
                0,
                email,
                passwordHasher.hash(password),
                fullName,
                phone,
                address,
                targetRole,
                UserStatus.ACTIVE,
                false,
                createdBy
        );

        try {
            if (sendVerificationEmail) {
                registerWithVerification(newUser);
            } else {
                transactionManager.execute(connection -> userDao.create(connection, newUser));
            }
        } catch (DuplicateUserException exception) {
            LOGGER.warn("Không thể tạo tài khoản vì email đã tồn tại.", exception);
            return AccountCreationResult.duplicateEmail();
        }
        return AccountCreationResult.success();
    }

    private void registerWithVerification(User newUser) {
        PendingToken token = prepareToken();
        long userId = transactionManager.execute(connection -> {
            long generatedUserId = userDao.create(connection, newUser);
            storeToken(connection, generatedUserId, token);
            return generatedUserId;
        });
        sendInitialVerification(newUser, userId, token);
    }

    private PendingToken prepareToken() {
        return prepareToken(tokenCodec.generate(), clock.instant());
    }

    private PendingToken prepareToken(String rawToken, Instant issuedAt) {
        return new PendingToken(rawToken, tokenCodec.hash(rawToken), issuedAt.plus(TOKEN_TTL));
    }

    private void storeToken(Connection connection, long userId, PendingToken token) {
        tokenDao.create(connection, userId, token.tokenHash, token.expiresAt);
    }

    private void sendInitialVerification(User user, long userId, PendingToken token) {
        try {
            sendVerificationEmail(user, token.rawToken);
        } catch (EmailDeliveryException deliveryException) {
            invalidateUndeliveredToken(userId, deliveryException);
            throw deliveryException;
        }
    }

    private void invalidateUndeliveredToken(long userId, EmailDeliveryException deliveryException) {
        try {
            transactionManager.execute(connection -> {
                tokenDao.invalidateActive(connection, userId, clock.instant());
                return null;
            });
        } catch (RuntimeException cleanupException) {
            deliveryException.addSuppressed(cleanupException);
        }
    }

    private void sendVerificationEmail(User user, String rawToken) {
        emailSender.sendVerificationEmail(
                user.getEmail(),
                user.getFullName(),
                applicationBaseUrl + "/email-verifications/confirm#token=" + rawToken
        );
    }

    private Map<String, String> validate(
            String fullName,
            String email,
            String phone,
            String address,
            String password,
            String passwordConfirmation
    ) {
        Map<String, String> errors = new LinkedHashMap<>(validateProfile(fullName, phone, address));

        if (email.isBlank()) {
            errors.put("email", "Vui lòng nhập email.");
        } else if (email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            errors.put("email", "Email không đúng định dạng.");
        }

        if (password.isBlank()) {
            errors.put("password", "Vui lòng nhập mật khẩu.");
        } else if (password.length() < MIN_PASSWORD_LENGTH) {
            errors.put("password", "Mật khẩu cần có ít nhất 8 ký tự.");
        } else if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
            errors.put("password", "Mật khẩu quá dài, vui lòng dùng tối đa 72 byte.");
        }

        if (passwordConfirmation.isBlank()) {
            errors.put("passwordConfirmation", "Vui lòng nhập lại mật khẩu.");
        } else if (!password.equals(passwordConfirmation)) {
            errors.put("passwordConfirmation", "Mật khẩu nhập lại chưa khớp.");
        }
        return errors;
    }

    private Map<String, String> validateProfile(String fullName, String phone, String address) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (fullName.isBlank()) {
            errors.put("fullName", "Vui lòng nhập họ và tên.");
        } else if (fullName.length() > MAX_FULL_NAME_LENGTH) {
            errors.put("fullName", "Họ và tên không được vượt quá 150 ký tự.");
        }

        if (phone != null
                && (phone.length() > MAX_PHONE_LENGTH || !PHONE_PATTERN.matcher(phone).matches())) {
            errors.put("phone", "Số điện thoại không hợp lệ.");
        }

        if (address != null && address.length() > MAX_ADDRESS_LENGTH) {
            errors.put("address", "Địa chỉ không được vượt quá 500 ký tự.");
        }
        return errors;
    }

    private UserRole parseRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return null;
        }
        try {
            return UserRole.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeRequiredText(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private String normalizeOptionalText(String value) {
        String normalized = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        return normalized.isEmpty() ? null : normalized;
    }

    private boolean isValidEmail(String email) {
        return !email.isBlank()
                && email.length() <= MAX_EMAIL_LENGTH
                && EMAIL_PATTERN.matcher(email).matches();
    }

    private static final class PendingToken {
        private final String rawToken;
        private final String tokenHash;
        private final Instant expiresAt;

        private PendingToken(String rawToken, String tokenHash, Instant expiresAt) {
            this.rawToken = rawToken;
            this.tokenHash = tokenHash;
            this.expiresAt = expiresAt;
        }
    }

    public record AccountCreationResult(
            AccountCreationStatus status,
            Map<String, String> validationErrors
    ) {
        public AccountCreationResult {
            validationErrors = validationErrors == null ? Map.of() : Map.copyOf(validationErrors);
        }

        public static AccountCreationResult success() {
            return new AccountCreationResult(AccountCreationStatus.SUCCESS, Map.of());
        }

        public static AccountCreationResult invalidInput(Map<String, String> validationErrors) {
            return new AccountCreationResult(AccountCreationStatus.INVALID_INPUT, validationErrors);
        }

        public static AccountCreationResult duplicateEmail() {
            return new AccountCreationResult(
                    AccountCreationStatus.EMAIL_ALREADY_EXISTS,
                    Map.of("email", "Email này đã được sử dụng.")
            );
        }

        public static AccountCreationResult forbiddenRole() {
            return new AccountCreationResult(
                    AccountCreationStatus.FORBIDDEN_ROLE,
                    Map.of("role", "Bạn không có quyền tạo tài khoản với vai trò này.")
            );
        }

        public boolean isSuccess() {
            return status == AccountCreationStatus.SUCCESS;
        }
    }

    public enum AccountCreationStatus {
        SUCCESS,
        INVALID_INPUT,
        EMAIL_ALREADY_EXISTS,
        FORBIDDEN_ROLE
    }

    public record AccountListResult(
            AccountListStatus status,
            List<AccountSummary> accounts,
            int page,
            int size,
            boolean hasNext,
            Map<String, String> validationErrors
    ) {
        public AccountListResult {
            accounts = List.copyOf(accounts);
            validationErrors = Map.copyOf(validationErrors);
        }
    }

    public enum AccountListStatus {
        SUCCESS,
        INVALID_INPUT,
        FORBIDDEN
    }

    public record AccountMutationResult(AccountMutationStatus status, User user, Map<String, String> validationErrors) {
        public AccountMutationResult {
            validationErrors = Map.copyOf(validationErrors);
        }

        public static AccountMutationResult success(User user) {
            return new AccountMutationResult(AccountMutationStatus.SUCCESS, user, Map.of());
        }

        public static AccountMutationResult failure(AccountMutationStatus status) {
            return new AccountMutationResult(status, null, Map.of());
        }

        public static AccountMutationResult invalid(Map<String, String> errors) {
            return new AccountMutationResult(AccountMutationStatus.INVALID_INPUT, null, errors);
        }

        public boolean isSuccess() {
            return status == AccountMutationStatus.SUCCESS;
        }
    }

    public enum AccountMutationStatus {
        SUCCESS, INVALID_INPUT, FORBIDDEN, NOT_FOUND, EMAIL_ALREADY_EXISTS
    }

    public record ProfileUpdateResult(
            ProfileUpdateStatus status,
            User user,
            Map<String, String> validationErrors
    ) {
        public ProfileUpdateResult {
            validationErrors = validationErrors == null ? Map.of() : Map.copyOf(validationErrors);
        }

        public static ProfileUpdateResult success(User user) {
            return new ProfileUpdateResult(ProfileUpdateStatus.SUCCESS, user, Map.of());
        }

        public static ProfileUpdateResult invalidInput(Map<String, String> validationErrors) {
            return new ProfileUpdateResult(ProfileUpdateStatus.INVALID_INPUT, null, validationErrors);
        }

        public static ProfileUpdateResult notFound() {
            return new ProfileUpdateResult(ProfileUpdateStatus.NOT_FOUND, null, Map.of());
        }

        public boolean isSuccess() {
            return status == ProfileUpdateStatus.SUCCESS;
        }
    }

    public enum ProfileUpdateStatus {
        SUCCESS,
        INVALID_INPUT,
        NOT_FOUND
    }

    public enum EmailVerificationStatus {
        VERIFIED,
        INVALID_OR_EXPIRED
    }
}
