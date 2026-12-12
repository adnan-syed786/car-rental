package com.rental.security;

import com.rental.config.AppConfig;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class AdminAuth {
    private AdminAuth() { }

    public static boolean enabled() {
        return !AppConfig.get("ADMIN_PASSWORD", "admin.password", "").isBlank();
    }

    public static boolean matches(String password) {
        String expected = AppConfig.get("ADMIN_PASSWORD", "admin.password", "");
        return enabled() && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                password.getBytes(StandardCharsets.UTF_8));
    }
}
