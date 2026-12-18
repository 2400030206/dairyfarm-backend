package com.dairyfarm.security;

import com.dairyfarm.exception.ApiException;

import java.nio.charset.StandardCharsets;

public final class Passwords {
    private Passwords() {}

    public static void check(String password, String confirmation) {
        if (!password.equals(confirmation)) {
            throw new ApiException("Passwords do not match");
        }
        if (password.isBlank()
                || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException("Use at least 8 characters and at most 72 UTF-8 bytes");
        }
    }
}
