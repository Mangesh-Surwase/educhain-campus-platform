package com.educhain.auth.service;

import com.educhain.auth.config.AuthProperties;
import com.educhain.auth.dto.AdminLoginChallengeResponse;
import com.educhain.auth.dto.AdminTwoFactorVerifyRequest;
import com.educhain.auth.dto.AuthTokenResponse;
import com.educhain.auth.dto.AuthUserSummary;
import com.educhain.auth.dto.ChangePasswordRequest;
import com.educhain.auth.dto.ForgotPasswordRequest;
import com.educhain.auth.dto.LoginRequest;
import com.educhain.auth.dto.ResetPasswordRequest;
import com.educhain.auth.dto.TotpConfirmRequest;
import com.educhain.auth.dto.TotpConfirmResponse;
import com.educhain.auth.dto.TotpSetupResponse;
import com.educhain.auth.entity.LoginAttempt;
import com.educhain.auth.entity.OtpPurpose;
import com.educhain.auth.entity.OtpToken;
import com.educhain.auth.entity.PasswordResetToken;
import com.educhain.auth.entity.PrimaryPortal;
import com.educhain.auth.entity.RefreshToken;
import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.repository.LoginAttemptRepository;
import com.educhain.auth.repository.OtpTokenRepository;
import com.educhain.auth.repository.PasswordResetTokenRepository;
import com.educhain.auth.repository.RefreshTokenRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.dto.ErrorDetail;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.model.PortalType;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Handles portal-scoped login, lockout, refresh token rotation with reuse detection, password reset, and 2FA.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OtpTokenRepository otpTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenIssuer jwtTokenIssuer;
    private final TotpService totpService;
    private final OtpMailService mailService;
    private final AuthProperties properties;

    public record IssuedTokens(AuthTokenResponse body, String rawRefreshToken, long refreshMaxAgeSeconds) {
    }

    /**
     * Authenticates a Student or Mentor user on their matching portal.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public IssuedTokens loginForPortal(
            LoginRequest request,
            PortalType expectedPortal,
            String clientIp,
            String userAgent
    ) {
        if (expectedPortal == PortalType.ADMIN) {
            throw new IllegalArgumentException("Admin login requires 2FA flow");
        }
        User user = verifyCredentialsAndPortal(request, expectedPortal, clientIp);
        return issueTokenPair(user, expectedPortal, UUID.randomUUID().toString(), userAgent);
    }

    /**
     * Step 1 of Admin login: validates credentials and portal, then issues a 2FA challenge.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public AdminLoginChallengeResponse adminLoginStep1(LoginRequest request, String clientIp) {
        User user = verifyCredentialsAndPortal(request, PortalType.ADMIN, clientIp);

        String challengeId = generateOpaqueToken();
        OtpToken challenge = new OtpToken();
        challenge.setUserId(user.getId());
        challenge.setPurpose(OtpPurpose.LOGIN_2FA);
        challenge.setCodeHash(OtpHashUtil.sha256Hex(challengeId));
        challenge.setExpiresAt(Instant.now().plus(Duration.ofMinutes(5)));
        otpTokenRepository.save(challenge);

        if (!user.isTwoFactorEnabled()) {
            TotpSetupResponse setup = totpService.setup(user);
            return new AdminLoginChallengeResponse(true, challengeId, true, setup.otpauthUri(), setup.secret());
        }
        return new AdminLoginChallengeResponse(true, challengeId, false, null, null);
    }

    /**
     * Step 2 of Admin login: verifies the TOTP code (or confirms initial setup) and issues {@code aud=admin} tokens.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public IssuedTokens adminLoginVerify2fa(AdminTwoFactorVerifyRequest request, String userAgent) {
        OtpToken challenge = otpTokenRepository.findAll().stream()
                .filter(t -> t.getPurpose() == OtpPurpose.LOGIN_2FA
                        && t.getConsumedAt() == null
                        && OtpHashUtil.matchesHash(request.challengeId(), t.getCodeHash()))
                .findFirst()
                .orElseThrow(() -> BusinessException.unauthorized("Invalid or expired 2FA challenge"));

        if (challenge.getExpiresAt().isBefore(Instant.now())) {
            throw BusinessException.unauthorized("2FA challenge expired");
        }
        if (challenge.getAttempts() >= properties.getOtpMaxAttempts()) {
            throw new BusinessException(ErrorCode.OTP_INVALID, "Maximum 2FA attempts exceeded");
        }

        User user = userRepository.findById(challenge.getUserId())
                .orElseThrow(() -> BusinessException.unauthorized("Account not found"));

        boolean valid = user.isTwoFactorEnabled()
                ? totpService.verifyLoginCode(user, request.code())
                : totpService.confirmPendingDuringLogin(user, request.code());

        if (!valid) {
            challenge.setAttempts(challenge.getAttempts() + 1);
            otpTokenRepository.save(challenge);
            throw new BusinessException(ErrorCode.OTP_INVALID, "Invalid 2FA verification code");
        }

        challenge.setConsumedAt(Instant.now());
        otpTokenRepository.save(challenge);

        return issueTokenPair(user, PortalType.ADMIN, UUID.randomUUID().toString(), userAgent);
    }

    /**
     * Rotates a valid opaque refresh token; revokes the entire token family immediately if reuse is detected.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public IssuedTokens refresh(String rawRefreshToken, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw BusinessException.unauthorized("Refresh token cookie is missing");
        }
        String tokenHash = OtpHashUtil.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> BusinessException.unauthorized("Invalid refresh token"));

        if (existing.getRevokedAt() != null || existing.getReplacedBy() != null) {
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), Instant.now());
            throw BusinessException.unauthorized("Refresh token reuse detected; session family revoked");
        }
        if (existing.getExpiresAt().isBefore(Instant.now())) {
            throw BusinessException.unauthorized("Refresh token expired");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> BusinessException.unauthorized("User no longer exists"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
            throw BusinessException.forbidden("Account is not active");
        }

        PortalType portal = PortalType.fromAudience(existing.getPortal());
        if (portal == null) {
            throw BusinessException.unauthorized("Invalid token portal");
        }

        IssuedTokens next = issueTokenPair(user, portal, existing.getFamilyId(), userAgent);
        existing.setRevokedAt(Instant.now());
        existing.setReplacedBy(OtpHashUtil.sha256Hex(next.rawRefreshToken()));
        refreshTokenRepository.save(existing);
        return next;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(OtpHashUtil.sha256Hex(rawRefreshToken))
                .ifPresent(rt -> {
                    if (rt.getRevokedAt() == null) {
                        rt.setRevokedAt(Instant.now());
                        refreshTokenRepository.save(rt);
                    }
                });
    }

    @Transactional
    public void logoutAll(Long userId) {
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    /**
     * Creates a 15-minute password reset token and sends an email without leaking account existence.
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        Long tenantId = TenantContext.getTenantId();
        String email = request.email().trim().toLowerCase();
        userRepository.findByTenantIdAndEmailIgnoreCase(tenantId, email)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    String rawToken = generateOpaqueToken();
                    PasswordResetToken resetToken = new PasswordResetToken();
                    resetToken.setUserId(user.getId());
                    resetToken.setTokenHash(OtpHashUtil.sha256Hex(rawToken));
                    resetToken.setExpiresAt(Instant.now().plus(Duration.ofMinutes(properties.getPasswordResetTtlMinutes())));
                    passwordResetTokenRepository.save(resetToken);
                    mailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), rawToken);
                });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        validatePasswordStrength(request.newPassword());
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHash(OtpHashUtil.sha256Hex(request.token()))
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "Invalid password reset token"));

        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Password reset token is expired or already used");
        }

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> BusinessException.notFound("User not found"));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        resetToken.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);
        refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> BusinessException.notFound("User not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Current password is incorrect");
        }
        validatePasswordStrength(request.newPassword());
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    @Transactional
    public TotpSetupResponse setupTotp(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> BusinessException.notFound("User not found"));
        return totpService.setup(user);
    }

    @Transactional
    public TotpConfirmResponse confirmTotp(Long userId, TotpConfirmRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> BusinessException.notFound("User not found"));
        return totpService.confirm(user, request.code());
    }

    private User verifyCredentialsAndPortal(LoginRequest request, PortalType expectedPortal, String clientIp) {
        Long tenantId = TenantContext.getTenantId();
        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByTenantIdAndEmailIgnoreCase(tenantId, email).orElse(null);
        if (user == null) {
            recordAttempt(email, clientIp, expectedPortal, false);
            throw BusinessException.unauthorized("Invalid email or password");
        }

        if (user.getStatus() == UserStatus.SUSPENDED || user.getStatus() == UserStatus.DELETED) {
            recordAttempt(email, clientIp, expectedPortal, false);
            throw BusinessException.forbidden("Account is suspended or deleted");
        }
        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            recordAttempt(email, clientIp, expectedPortal, false);
            throw BusinessException.forbidden("Please verify your college email OTP before logging in");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            recordAttempt(email, clientIp, expectedPortal, false);
            throw new BusinessException(
                    ErrorCode.ACCOUNT_LOCKED,
                    "Account temporarily locked due to repeated failed attempts. Try again later.");
        }

        if (!portalMatches(user.getPrimaryPortal(), expectedPortal)) {
            recordAttempt(email, clientIp, expectedPortal, false);
            throw BusinessException.wrongPortal(
                    "This account belongs to the " + user.getPrimaryPortal().name().toLowerCase()
                            + " portal and cannot log in here.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);
            if (attempts >= properties.getMaxFailedLoginAttempts()) {
                user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(properties.getAccountLockMinutes())));
            }
            userRepository.save(user);
            recordAttempt(email, clientIp, expectedPortal, false);
            throw BusinessException.unauthorized("Invalid email or password");
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);
        recordAttempt(email, clientIp, expectedPortal, true);
        return user;
    }

    private boolean portalMatches(PrimaryPortal userPortal, PortalType expectedPortal) {
        return switch (expectedPortal) {
            case STUDENT -> userPortal == PrimaryPortal.STUDENT;
            case MENTOR -> userPortal == PrimaryPortal.MENTOR;
            case ADMIN -> userPortal == PrimaryPortal.ADMIN;
            case INTERNAL -> false;
        };
    }

    private IssuedTokens issueTokenPair(User user, PortalType portal, String familyId, String userAgent) {
        String accessToken = jwtTokenIssuer.issueAccessToken(user, portal);
        long accessExpiresIn = jwtTokenIssuer.accessTokenTtlSeconds(portal);

        String rawRefresh = generateOpaqueToken();
        long refreshSeconds = portal == PortalType.ADMIN
                ? properties.getJwt().getAdminRefreshTtlHours() * 3600L
                : properties.getJwt().getRefreshTtlDays() * 86400L;

        RefreshToken refreshEntity = new RefreshToken();
        refreshEntity.setUserId(user.getId());
        refreshEntity.setTokenHash(OtpHashUtil.sha256Hex(rawRefresh));
        refreshEntity.setFamilyId(familyId);
        refreshEntity.setPortal(portal.getAudience());
        refreshEntity.setDeviceInfo(userAgent != null && userAgent.length() > 250
                ? userAgent.substring(0, 250) : userAgent);
        refreshEntity.setExpiresAt(Instant.now().plusSeconds(refreshSeconds));
        refreshTokenRepository.save(refreshEntity);

        Set<String> roleNames = user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
        AuthUserSummary summary = new AuthUserSummary(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPrnNumber(),
                user.getDepartmentId(),
                user.getYearOfStudy(),
                user.getDivision(),
                user.getPrimaryPortal().name(),
                roleNames,
                user.isTwoFactorEnabled()
        );
        return new IssuedTokens(new AuthTokenResponse(accessToken, accessExpiresIn, summary), rawRefresh, refreshSeconds);
    }

    private void recordAttempt(String email, String ip, PortalType portal, boolean success) {
        LoginAttempt attempt = new LoginAttempt();
        attempt.setEmail(email);
        attempt.setIp(ip);
        attempt.setPortal(portal.getAudience());
        attempt.setSuccess(success);
        loginAttemptRepository.save(attempt);
    }

    private void validatePasswordStrength(String password) {
        if (OtpHashUtil.isCommonWeakPassword(password)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Password is too common; please choose a stronger passphrase",
                    List.of(new ErrorDetail("newPassword", "must not be a commonly used password"))
            );
        }
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
