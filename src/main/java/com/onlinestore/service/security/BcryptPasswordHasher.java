package com.onlinestore.service.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

import java.util.Arrays;

public class BcryptPasswordHasher implements PasswordHasher {
    private static final int DEFAULT_COST = 12;

    private final int cost;

    public BcryptPasswordHasher() {
        this(DEFAULT_COST);
    }

    public BcryptPasswordHasher(int cost) {
        if (cost < 4 || cost > 16) {
            throw new IllegalArgumentException("BCrypt cost phải nằm trong khoảng 4..16.");
        }
        this.cost = cost;
    }

    @Override
    public String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException("Mật khẩu không được để trống.");
        }

        char[] password = rawPassword.toCharArray();
        try {
            return BCrypt.withDefaults().hashToString(cost, password);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    @Override
    public boolean matches(String rawPassword, String passwordHash) {
        if (rawPassword == null || passwordHash == null || passwordHash.isBlank()) {
            return false;
        }

        char[] password = rawPassword.toCharArray();
        try {
            return BCrypt.verifyer().verify(password, passwordHash).verified;
        } catch (IllegalArgumentException exception) {
            return false;
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}

