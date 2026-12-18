package com.educhain.auth.service;

import com.educhain.auth.config.AuthProperties;
import com.educhain.auth.dto.RegistrationRequest;
import com.educhain.auth.dto.RegistrationResponse;
import com.educhain.auth.dto.ResendOtpRequest;
import com.educhain.auth.dto.VerifyOtpRequest;
import com.educhain.auth.entity.OtpPurpose;
import com.educhain.auth.entity.OtpToken;
import com.educhain.auth.entity.PrimaryPortal;
import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.repository.AllowedDomainRepository;
import com.educhain.auth.repository.OtpTokenRepository;
import com.educhain.auth.repository.OutboxEventRepository;
import com.educhain.auth.repository.RoleRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.dto.ErrorDetail;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Handles single-college campus registration, PRN/domain enforcement, and OTP verification.
 */
@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OtpTokenRepository otpTokenRepository;
    private final AllowedDomainRepository allowedDomainRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final PasswordEncoder passwordEncoder;
    private final OtpCooldownStore otpCooldownStore;
    private final OtpMailService otpMailService;
    private final AuthProperties properties;

    /**
     * Registers a student account after verifying the college email domain and unique PRN.
     *
     * @param request student onboarding registration payload
     * @return pending verification summary
     */
    @Transactional
    public RegistrationResponse registerStudent(RegistrationRequest request) {
        return registerForPortal(request, PrimaryPortal.STUDENT, "STUDENT");
    }

    /**
     * Registers a senior/mentor candidate account on the Mentor Portal.
     *
     * @param request mentor registration payload
     * @return pending verification summary
     */
    @Transactional
    public RegistrationResponse registerMentor(RegistrationRequest request) {
        return registerForPortal(request, PrimaryPortal.MENTOR, "STUDENT");
    }

    /**
     * Verifies a 6-digit email OTP, activates the account, and emits {@code user.verified}.
     *
     * @param request email and 6-digit OTP code
     * @return activated user summary
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public RegistrationResponse verifyOtp(VerifyOtpRequest request) {
        Long tenantId = TenantContext.getTenantId();
        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByTenantIdAndEmailIgnoreCase(tenantId, email)
                .orElseThrow(() -> BusinessException.notFound("Account not found for email"));

        if (user.getStatus() == UserStatus.ACTIVE) {
            return new RegistrationResponse(
                    user.getId(), user.getEmail(), user.getStatus(), user.getPrimaryPortal(),
                    "Email already verified");
        }
        if (user.getStatus() == UserStatus.SUSPENDED || user.getStatus() == UserStatus.DELETED) {
            throw BusinessException.forbidden("Account is not eligible for verification");
        }

        OtpToken otp = otpTokenRepository
                .findTopByUserIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(user.getId(), OtpPurpose.EMAIL_VERIFY)
                .orElseThrow(() -> new BusinessException(ErrorCode.OTP_INVALID, "No active verification OTP found"));

        if (otp.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(ErrorCode.OTP_EXPIRED, "Verification OTP has expired");
        }

        if (otp.getAttempts() >= properties.getOtpMaxAttempts()) {
            throw new BusinessException(ErrorCode.OTP_INVALID, "Maximum OTP verification attempts exceeded");
        }

        if (!OtpHashUtil.matchesHash(request.code(), otp.getCodeHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            otpTokenRepository.save(otp);
            throw new BusinessException(ErrorCode.OTP_INVALID, "Invalid verification OTP");
        }

        otp.setConsumedAt(Instant.now());
        otpTokenRepository.save(otp);

        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        userRepository.save(user);

        outboxEventRepository.save(outboxEventFactory.create(
                "User",
                String.valueOf(user.getId()),
                EventTopics.USER_VERIFIED,
                "auth-service",
                new DomainPayloads.UserVerifiedPayload(
                        user.getId(),
                        user.getEmail(),
                        user.getFullName(),
                        user.getPrnNumber(),
                        user.getDepartmentId(),
                        user.getYearOfStudy(),
                        user.getDivision(),
                        user.getPrimaryPortal().name()
                )
        ));

        return new RegistrationResponse(
                user.getId(), user.getEmail(), user.getStatus(), user.getPrimaryPortal(),
                "Email verified successfully");
    }

    /**
     * Generates and sends a fresh 6-digit verification OTP subject to a 60-second cooldown.
     *
     * @param request target email
     * @return confirmation summary
     */
    @Transactional
    public RegistrationResponse resendOtp(ResendOtpRequest request) {
        Long tenantId = TenantContext.getTenantId();
        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByTenantIdAndEmailIgnoreCase(tenantId, email)
                .orElseThrow(() -> BusinessException.notFound("Account not found for email"));

        if (user.getStatus() != UserStatus.PENDING_VERIFICATION) {
            throw BusinessException.conflict("Account does not require email verification");
        }

        Duration cooldown = Duration.ofSeconds(properties.getOtpResendCooldownSeconds());
        if (!otpCooldownStore.tryAcquireCooldown(email, cooldown)) {
            throw new BusinessException(
                    ErrorCode.RATE_LIMITED,
                    "Please wait " + properties.getOtpResendCooldownSeconds() + " seconds before requesting a new OTP");
        }

        String rawOtp = createAndPersistOtp(user);
        otpMailService.sendOtpEmail(user.getEmail(), user.getFullName(), user.getPrimaryPortal().name().toLowerCase(), rawOtp);

        return new RegistrationResponse(
                user.getId(), user.getEmail(), user.getStatus(), user.getPrimaryPortal(),
                "Verification OTP resent to your college email");
    }

    private RegistrationResponse registerForPortal(
            RegistrationRequest request,
            PrimaryPortal portal,
            String initialRoleName
    ) {
        Long tenantId = TenantContext.getTenantId();
        String email = request.email().trim().toLowerCase();
        String prn = request.prnNumber().trim().toUpperCase();

        validateCollegeDomain(tenantId, email);
        validatePasswordStrength(request.password());

        if (userRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, email)) {
            throw BusinessException.conflict("An account with this college email already exists");
        }
        if (userRepository.existsByTenantIdAndPrnNumberIgnoreCase(tenantId, prn)) {
            throw BusinessException.conflict("An account with this PRN / Enrollment number already exists");
        }

        Role role = roleRepository.findByName(initialRoleName)
                .orElseThrow(() -> new IllegalStateException("Seeded role missing: " + initialRoleName));

        User user = new User();
        user.setTenantId(tenantId);
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPrnNumber(prn);
        user.setDepartmentId(request.departmentId());
        user.setYearOfStudy(request.yearOfStudy());
        user.setDivision(request.division().trim().toUpperCase());
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setPrimaryPortal(portal);
        user.setRoles(Set.of(role));

        User saved = userRepository.save(user);
        String rawOtp = createAndPersistOtp(saved);
        otpCooldownStore.tryAcquireCooldown(email, Duration.ofSeconds(properties.getOtpResendCooldownSeconds()));

        outboxEventRepository.save(outboxEventFactory.create(
                "User",
                String.valueOf(saved.getId()),
                EventTopics.USER_REGISTERED,
                "auth-service",
                new DomainPayloads.UserRegisteredPayload(
                        saved.getId(),
                        saved.getEmail(),
                        saved.getFullName(),
                        rawOtp,
                        portal.name().toLowerCase()
                )
        ));

        otpMailService.sendOtpEmail(saved.getEmail(), saved.getFullName(), portal.name().toLowerCase(), rawOtp);

        return new RegistrationResponse(
                saved.getId(),
                saved.getEmail(),
                saved.getStatus(),
                saved.getPrimaryPortal(),
                "Registration successful. Please verify the 6-digit OTP sent to your college email."
        );
    }

    private void validateCollegeDomain(Long tenantId, String email) {
        int atIdx = email.lastIndexOf('@');
        if (atIdx < 0 || atIdx == email.length() - 1) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Invalid email address");
        }
        String domain = email.substring(atIdx + 1);
        if (!allowedDomainRepository.existsByTenantIdAndDomainIgnoreCaseAndActiveTrue(tenantId, domain)) {
            throw new BusinessException(
                    ErrorCode.DOMAIN_NOT_ALLOWED,
                    "Only verified college email domains are permitted to register");
        }
    }

    private void validatePasswordStrength(String password) {
        if (OtpHashUtil.isCommonWeakPassword(password)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Password is too common; please choose a stronger passphrase",
                    List.of(new ErrorDetail("password", "must not be a commonly used password"))
            );
        }
    }

    private String createAndPersistOtp(User user) {
        String rawOtp = OtpHashUtil.generateSixDigitOtp();
        OtpToken token = new OtpToken();
        token.setUserId(user.getId());
        token.setPurpose(OtpPurpose.EMAIL_VERIFY);
        token.setCodeHash(OtpHashUtil.sha256Hex(rawOtp));
        token.setExpiresAt(Instant.now().plus(Duration.ofMinutes(properties.getOtpTtlMinutes())));
        otpTokenRepository.save(token);
        return rawOtp;
    }
}
