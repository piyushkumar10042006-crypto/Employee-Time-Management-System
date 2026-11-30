package com.timemanagement.util;

import org.mindrot.jbcrypt.BCrypt;
import java.nio.charset.StandardCharsets;

public final class PasswordUtils {

    private static final int BCRYPT_WORK_FACTOR = 12;
    private static final int MAX_PASSWORD_BYTES = 72;

    private PasswordUtils() {
    }

    public static boolean isBCryptHash(String password) {
        if (password == null) {
            return false;
        }

        return password.length() == 60 &&
                (password.startsWith("$2a$") ||
                 password.startsWith("$2b$") ||
                 password.startsWith("$2y$"));
    }

    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException(
                    "Password cannot be null or empty.");
        }

        if (plainPassword.getBytes(StandardCharsets.UTF_8).length
                > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException(
                    "Password must not exceed 72 UTF-8 bytes.");
        }

        return BCrypt.hashpw(
                plainPassword,
                BCrypt.gensalt(BCRYPT_WORK_FACTOR));
    }

    public static boolean verifyPassword(
            String candidatePassword, String storedPassword) {

        if (candidatePassword == null || storedPassword == null) {
            return false;
        }

        if (candidatePassword.getBytes(StandardCharsets.UTF_8).length
                > MAX_PASSWORD_BYTES) {
            return false;
        }

        if (isBCryptHash(storedPassword)) {
            try {
                return BCrypt.checkpw(candidatePassword, storedPassword);
            } catch (IllegalArgumentException ex) {
                return false;
            }
        }

        // Temporary support for legacy plaintext passwords.
        return candidatePassword.equals(storedPassword);
    }
}
