package com.educhain.auth.service;

import com.educhain.auth.config.AuthProperties;
import com.educhain.auth.dto.TotpConfirmResponse;
import com.educhain.auth.dto.TotpSetupResponse;
import com.educhain.auth.entity.TotpSecret;
import com.educhain.auth.entity.User;
import com.educhain.auth.repository.TotpSecretRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.jwt.JwtProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * RFC 6238 TOTP 2FA setup, AES-GCM encrypted secret storage, verification, and recovery codes.
 */
@Service
@RequiredArgsConstructor
public class TotpService {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOTP_STEP_SECONDS = 30;
    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;

    private final TotpSecretRepository totpSecretRepository;
    private final UserRepository userRepository;
    private final AuthProperties authProperties;
    private final JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;

    /**
     * Generates and persists a new unconfirmed encrypted TOTP secret for the user.
     */
    @Transactional
    public TotpSetupResponse setup(User user) {
        String rawSecret = generateBase32Secret(20);
        TotpSecret entity = totpSecretRepository.findById(user.getId()).orElseGet(TotpSecret::new);
        entity.setUserId(user.getId());
        entity.setSecretEncrypted(encrypt(rawSecret));
        entity.setConfirmedAt(null);
        entity.setRecoveryCodesHash(null);
        totpSecretRepository.save(entity);

        return new TotpSetupResponse(rawSecret, buildOtpAuthUri(user.getEmail(), rawSecret));
    }

    /**
     * Confirms TOTP setup by verifying an authenticator code and returns single-use recovery codes.
     */
    @Transactional
    public TotpConfirmResponse confirm(User user, String code) {
        TotpSecret entity = totpSecretRepository.findById(user.getId())
                .orElseThrow(() -> BusinessException.notFound("TOTP setup not initialized"));

        String secret = decrypt(entity.getSecretEncrypted());
        if (!verifyCodeForSecret(secret, code)) {
            throw new BusinessException(ErrorCode.OTP_INVALID, "Invalid TOTP verification code");
        }

        List<String> recoveryCodes = generateRecoveryCodes();
        List<String> hashedCodes = recoveryCodes.stream().map(OtpHashUtil::sha256Hex).toList();
        try {
            entity.setRecoveryCodesHash(objectMapper.writeValueAsString(hashedCodes));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize recovery codes", ex);
        }
        entity.setConfirmedAt(Instant.now());
        totpSecretRepository.save(entity);

        user.setTwoFactorEnabled(true);
        userRepository.save(user);

        return new TotpConfirmResponse(true, recoveryCodes);
    }

    /**
     * Verifies a 6-digit TOTP code or single-use recovery code for an already-configured account.
     */
    @Transactional
    public boolean verifyLoginCode(User user, String code) {
        TotpSecret entity = totpSecretRepository.findById(user.getId()).orElse(null);
        if (entity == null || entity.getConfirmedAt() == null) {
            return false;
        }
        String secret = decrypt(entity.getSecretEncrypted());
        if (code != null && code.matches("^\\d{6}$") && verifyCodeForSecret(secret, code)) {
            return true;
        }
        return consumeRecoveryCode(entity, code);
    }

    /**
     * Verifies a 6-digit TOTP code against a pending setup secret and confirms it on first Admin login.
     */
    @Transactional
    public boolean confirmPendingDuringLogin(User user, String code) {
        TotpSecret entity = totpSecretRepository.findById(user.getId()).orElse(null);
        if (entity == null) {
            return false;
        }
        String secret = decrypt(entity.getSecretEncrypted());
        if (!verifyCodeForSecret(secret, code)) {
            return false;
        }
        entity.setConfirmedAt(Instant.now());
        totpSecretRepository.save(entity);
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
        return true;
    }

    /**
     * Generates a valid current 6-digit TOTP code for a given Base32 secret (used in tests and verification).
     */
    public String generateCurrentCode(String base32Secret) {
        long counter = Instant.now().getEpochSecond() / TOTP_STEP_SECONDS;
        return computeTotp(decodeBase32(base32Secret), counter);
    }

    private boolean verifyCodeForSecret(String base32Secret, String code) {
        if (code == null || !code.matches("^\\d{6}$")) {
            return false;
        }
        byte[] key = decodeBase32(base32Secret);
        long currentCounter = Instant.now().getEpochSecond() / TOTP_STEP_SECONDS;
        for (long offset = -1; offset <= 1; offset++) {
            if (computeTotp(key, currentCounter + offset).equals(code)) {
                return true;
            }
        }
        return false;
    }

    private boolean consumeRecoveryCode(TotpSecret entity, String candidate) {
        if (entity.getRecoveryCodesHash() == null || candidate == null) {
            return false;
        }
        try {
            List<String> hashes = objectMapper.readValue(entity.getRecoveryCodesHash(), new TypeReference<>() {});
            String candidateHash = OtpHashUtil.sha256Hex(candidate.trim().toUpperCase());
            if (hashes.remove(candidateHash)) {
                entity.setRecoveryCodesHash(objectMapper.writeValueAsString(hashes));
                totpSecretRepository.save(entity);
                return true;
            }
            return false;
        } catch (Exception ex) {
            return false;
        }
    }

    private String computeTotp(byte[] key, long counter) {
        try {
            byte[] data = ByteBuffer.allocate(8).putLong(counter).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(data);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % 1_000_000;
            return String.format("%06d", otp);
        } catch (Exception ex) {
            throw new IllegalStateException("TOTP calculation failed", ex);
        }
    }

    private String buildOtpAuthUri(String email, String secret) {
        String issuer = URLEncoder.encode(authProperties.getTotpIssuer(), StandardCharsets.UTF_8);
        String account = URLEncoder.encode(email, StandardCharsets.UTF_8);
        return "otpauth://totp/" + issuer + ":" + account + "?secret=" + secret + "&issuer=" + issuer;
    }

    private List<String> generateRecoveryCodes() {
        List<String> codes = new ArrayList<>(8);
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        for (int i = 0; i < 8; i++) {
            StringBuilder sb = new StringBuilder(10);
            for (int j = 0; j < 10; j++) {
                sb.append(chars.charAt(SECURE_RANDOM.nextInt(chars.length())));
            }
            codes.add(sb.toString());
        }
        return codes;
    }

    private String generateBase32Secret(int byteLength) {
        byte[] bytes = new byte[byteLength];
        SECURE_RANDOM.nextBytes(bytes);
        StringBuilder out = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                out.append(BASE32_ALPHABET.charAt((buffer >> (bitsLeft - 5)) & 0x1F));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            out.append(BASE32_ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
        }
        return out.toString();
    }

    private byte[] decodeBase32(String secret) {
        String clean = secret.trim().toUpperCase().replace("=", "");
        byte[] result = new byte[clean.length() * 5 / 8];
        int buffer = 0;
        int bitsLeft = 0;
        int idx = 0;
        for (char c : clean.toCharArray()) {
            int val = BASE32_ALPHABET.indexOf(c);
            if (val < 0) {
                throw new IllegalArgumentException("Invalid Base32 character");
            }
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                result[idx++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return Arrays.copyOf(result, idx);
    }

    private String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherText, 0, combined, iv.length, cipherText.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encrypt TOTP secret", ex);
        }
    }

    private String decrypt(String encrypted) {
        try {
            byte[] combined = Base64.getDecoder().decode(encrypted);
            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_BYTES);
            byte[] cipherText = Arrays.copyOfRange(combined, GCM_IV_BYTES, combined.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to decrypt TOTP secret", ex);
        }
    }

    private SecretKeySpec aesKey() throws Exception {
        String raw = jwtProperties.getInternalSecret();
        if (raw == null || raw.isBlank()) {
            raw = "educhain_dev_totp_fallback_secret";
        }
        byte[] key = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(key, "AES");
    }
}
