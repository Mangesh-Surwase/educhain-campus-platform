package com.educhain.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Encrypted TOTP secret and hashed recovery codes per user.
 */
@Entity
@Table(name = "totp_secrets")
@Getter
@Setter
@NoArgsConstructor
public class TotpSecret {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "secret_encrypted", nullable = false, length = 255)
    private String secretEncrypted;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "recovery_codes_hash", columnDefinition = "TEXT")
    private String recoveryCodesHash;
}
