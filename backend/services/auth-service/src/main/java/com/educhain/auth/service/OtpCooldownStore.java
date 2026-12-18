package com.educhain.auth.service;

import java.time.Duration;

/**
 * Tracks OTP resend cooldown windows per user/email.
 */
public interface OtpCooldownStore {

    /**
     * Attempts to acquire a resend cooldown lock for the given email.
     *
     * @param email    target user email
     * @param cooldown cooldown duration
     * @return {@code true} if resend is permitted now, {@code false} if still in cooldown
     */
    boolean tryAcquireCooldown(String email, Duration cooldown);
}
