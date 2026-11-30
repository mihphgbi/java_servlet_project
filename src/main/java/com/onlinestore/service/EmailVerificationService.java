package com.onlinestore.service;

import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.dao.UserDao;
import com.onlinestore.model.User;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public class EmailVerificationService {
    private static final Duration TOKEN_TTL = Duration.ofHours(24);
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
            Pattern.CASE_INSENSITIVE
    );

    private final UserDao userDao;
    private final EmailVerificationTokenDao tokenDao;
    private final EmailSender emailSender;
    private final TransactionManager transactionManager;
    private final VerificationTokenCodec tokenCodec;
    private final Clock clock;
    private final String applicationBaseUrl;

    public EmailVerificationService(
            UserDao userDao,
            EmailVerificationTokenDao tokenDao,
            EmailSender emailSender,
            TransactionManager transactionManager,
            VerificationTokenCodec tokenCodec,
            Clock clock,
            String applicationBaseUrl
    ) {
        this.userDao = userDao;
        this.tokenDao = tokenDao;
        this.emailSender = emailSender;
        this.transactionManager = transactionManager;
        this.tokenCodec = tokenCodec;
        this.clock = clock;
        this.applicationBaseUrl = applicationBaseUrl;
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
        String rawToken = tokenCodec.generate();
        String tokenHash = tokenCodec.hash(rawToken);
        boolean issued = transactionManager.execute(connection -> {
            if (tokenDao.hasTokenCreatedAfter(
                    connection,
                    user.getId(),
                    now.minus(RESEND_COOLDOWN)
            )) {
                return false;
            }
            tokenDao.invalidateActive(connection, user.getId(), now);
            tokenDao.create(connection, user.getId(), tokenHash, now.plus(TOKEN_TTL));
            return true;
        });

        if (!issued) {
            return;
        }

        emailSender.sendVerificationEmail(
                user.getEmail(),
                user.getFullName(),
                buildVerificationUrl(rawToken)
        );
    }

    private String normalizeEmail(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isValidEmail(String email) {
        return !email.isBlank()
                && email.length() <= MAX_EMAIL_LENGTH
                && EMAIL_PATTERN.matcher(email).matches();
    }

    private String buildVerificationUrl(String rawToken) {
        return applicationBaseUrl + "/email-verifications/confirm#token=" + rawToken;
    }
}
