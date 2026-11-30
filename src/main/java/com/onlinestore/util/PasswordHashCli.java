package com.onlinestore.util;

import at.favre.lib.crypto.bcrypt.BCrypt;

import java.io.Console;
import java.util.Arrays;

public final class PasswordHashCli {
    private static final int MINIMUM_PASSWORD_LENGTH = 12;

    private PasswordHashCli() {
    }

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Hãy chạy PasswordHashCli trong terminal tương tác hoặc trực tiếp từ IDE.");
            return;
        }

        char[] password = console.readPassword("Mật khẩu mới: ");
        char[] confirmation = console.readPassword("Nhập lại mật khẩu: ");
        try {
            if (password == null || password.length < MINIMUM_PASSWORD_LENGTH) {
                System.err.println("Mật khẩu cần có ít nhất 12 ký tự.");
                return;
            }
            if (!Arrays.equals(password, confirmation)) {
                System.err.println("Hai mật khẩu không khớp.");
                return;
            }

            System.out.println(BCrypt.withDefaults().hashToString(12, password));
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }
}

