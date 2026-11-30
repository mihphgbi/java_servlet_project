package com.onlinestore.service;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.dao.UserDao;
import com.onlinestore.exception.DuplicateUserException;
import com.onlinestore.exception.EmailDeliveryException;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.PasswordHasher;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionManager;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class RegistrationService {
    private static final Duration VERIFICATION_TOKEN_TTL = Duration.ofHours(24);
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MAX_FULL_NAME_LENGTH = 150;
    private static final int MAX_PHONE_LENGTH = 20;
    private static final int MAX_ADDRESS_LENGTH = 500;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(?=.*\\d)[0-9+().\\- ]{8,20}$");

    private final UserDao userDao;
    private final EmailVerificationTokenDao tokenDao;
    private final PasswordHasher passwordHasher;
    private final EmailSender emailSender;
    private final TransactionManager transactionManager;
    private final VerificationTokenCodec tokenCodec;
    private final Clock clock;
    private final String applicationBaseUrl;

    public RegistrationService(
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

    public RegistrationResult register(
            String rawFullName,
            String rawEmail,
            String rawPhone,
            String rawAddress,
            String rawPassword,
            String rawPasswordConfirmation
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
            return RegistrationResult.invalidInput(validationErrors);
        }

        User newUser = new User(
                0,
                email,
                passwordHasher.hash(password),
                fullName,
                phone,
                address,
                UserRole.CUSTOMER,
                UserStatus.ACTIVE,
                false
        );

        String rawToken = tokenCodec.generate();
        String tokenHash = tokenCodec.hash(rawToken);
        Instant expiresAt = clock.instant().plus(VERIFICATION_TOKEN_TTL);

        try {
            long userId = transactionManager.execute(connection -> {
                long generatedUserId = userDao.create(connection, newUser);
                tokenDao.create(connection, generatedUserId, tokenHash, expiresAt);
                return generatedUserId;
            });

            try {
                emailSender.sendVerificationEmail(
                        email,
                        fullName,
                        buildVerificationUrl(rawToken)
                );
            } catch (EmailDeliveryException deliveryException) {
                invalidateUndeliveredToken(userId, deliveryException);
                throw deliveryException;
            }
        } catch (DuplicateUserException exception) {
            return RegistrationResult.duplicateEmail();
        }
        return RegistrationResult.success();
    }

    private Map<String, String> validate(
            String fullName,
            String email,
            String phone,
            String address,
            String password,
            String passwordConfirmation
    ) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (fullName.isBlank()) {
            errors.put("fullName", "Vui lòng nhập họ và tên.");
        } else if (fullName.length() > MAX_FULL_NAME_LENGTH) {
            errors.put("fullName", "Họ và tên không được vượt quá 150 ký tự.");
        }

        if (email.isBlank()) {
            errors.put("email", "Vui lòng nhập email.");
        } else if (email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            errors.put("email", "Email không đúng định dạng.");
        }

        if (phone != null
                && (phone.length() > MAX_PHONE_LENGTH || !PHONE_PATTERN.matcher(phone).matches())) {
            errors.put("phone", "Số điện thoại không hợp lệ.");
        }

        if (address != null && address.length() > MAX_ADDRESS_LENGTH) {
            errors.put("address", "Địa chỉ không được vượt quá 500 ký tự.");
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

    private String buildVerificationUrl(String rawToken) {
        return applicationBaseUrl + "/email-verifications/confirm#token=" + rawToken;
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
}
