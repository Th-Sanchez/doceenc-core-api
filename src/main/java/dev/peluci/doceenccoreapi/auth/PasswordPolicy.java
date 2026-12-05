package dev.peluci.doceenccoreapi.auth;

import java.nio.charset.StandardCharsets;

final class PasswordPolicy {

    static final int MIN_LENGTH = 12;
    static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    static boolean isWithinByteLimit(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    static boolean isValidNewPassword(String password) {
        return password != null && password.length() >= MIN_LENGTH && isWithinByteLimit(password);
    }
}
