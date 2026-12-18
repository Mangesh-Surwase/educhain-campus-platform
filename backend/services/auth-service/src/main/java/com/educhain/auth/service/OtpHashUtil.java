package com.educhain.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Set;

/**
 * Cryptographic helpers for generating/hashing OTP codes and rejecting common weak passwords.
 */
public final class OtpHashUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Set<String> COMMON_WEAK_PASSWORDS = Set.of(
            "password123",
            "password1234",
            "1234567890",
            "12345678901",
            "qwerty12345",
            "admin12345",
            "educhain123",
            "letmein1234",
            "welcome1234"
    );

    private OtpHashUtil() {
    }

    /**
     * Generates a cryptographically random 6-digit numeric OTP.
     */
    public static String generateSixDigitOtp() {
        int value = SECURE_RANDOM.nextInt(900_000) + 100_000;
        return Integer.toString(value);
    }

    /**
     * Computes a SHA-256 hex digest for storing OTP or reset tokens safely.
     */
    public static String sha256Hex(String rawValue) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawValue.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    /**
     * Constant-time hash comparison to prevent timing side-channels.
     */
    public static boolean matchesHash(String rawValue, String expectedHexHash) {
        if (rawValue == null || expectedHexHash == null) {
            return false;
        }
        byte[] candidate = sha256Hex(rawValue).getBytes(StandardCharsets.UTF_8);
        byte[] expected = expectedHexHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(candidate, expected);
    }

    public static boolean isCommonWeakPassword(String password) {
        return password != null && COMMON_WEAK_PASSWORDS.contains(password.trim().toLowerCase());
    }
}
