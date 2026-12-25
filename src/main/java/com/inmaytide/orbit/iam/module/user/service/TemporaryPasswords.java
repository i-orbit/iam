package com.inmaytide.orbit.iam.module.user.service;

import java.security.SecureRandom;
import java.util.Base64;

/** Generates temporary credentials for account provisioning and administrative resets. */
public final class TemporaryPasswords {

    private static final SecureRandom RANDOM = new SecureRandom();

    private TemporaryPasswords() {
    }

    /** Returns a new URL-safe password containing 24 random bytes. */
    public static String generate() {
        byte[] secret = new byte[24];
        RANDOM.nextBytes(secret);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }
}
