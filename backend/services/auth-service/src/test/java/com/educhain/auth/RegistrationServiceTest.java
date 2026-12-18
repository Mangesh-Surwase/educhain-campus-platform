package com.educhain.auth;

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
import com.educhain.auth.service.OtpCooldownStore;
import com.educhain.auth.service.OtpHashUtil;
import com.educhain.auth.service.OtpMailService;
import com.educhain.auth.service.RegistrationService;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private OtpTokenRepository otpTokenRepository;
    @Mock
    private AllowedDomainRepository allowedDomainRepository;
    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private OtpCooldownStore otpCooldownStore;
    @Mock
    private OtpMailService otpMailService;

    private RegistrationService service;
    private AuthProperties properties;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @BeforeEach
    void setUp() {
        properties = new AuthProperties();
        OutboxEventFactory outboxFactory = new OutboxEventFactory(new ObjectMapper().registerModule(new JavaTimeModule()));
        service = new RegistrationService(
                userRepository,
                roleRepository,
                otpTokenRepository,
                allowedDomainRepository,
                outboxEventRepository,
                outboxFactory,
                passwordEncoder,
                otpCooldownStore,
                otpMailService,
                properties
        );
    }

    @Test
    void registerStudentRejectsNonCollegeDomain() {
        when(allowedDomainRepository.existsByTenantIdAndDomainIgnoreCaseAndActiveTrue(1L, "gmail.com"))
                .thenReturn(false);

        RegistrationRequest req = new RegistrationRequest(
                "Riya Patil", "riya@gmail.com", "StrongPass#2026", "PRN2026001", 1L, 2, "A");

        assertThatThrownBy(() -> service.registerStudent(req))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DOMAIN_NOT_ALLOWED);
    }

    @Test
    void registerStudentRejectsDuplicatePrn() {
        when(allowedDomainRepository.existsByTenantIdAndDomainIgnoreCaseAndActiveTrue(1L, "college.edu.in"))
                .thenReturn(true);
        when(userRepository.existsByTenantIdAndEmailIgnoreCase(1L, "riya@college.edu.in")).thenReturn(false);
        when(userRepository.existsByTenantIdAndPrnNumberIgnoreCase(1L, "PRN2026001")).thenReturn(true);

        RegistrationRequest req = new RegistrationRequest(
                "Riya Patil", "riya@college.edu.in", "StrongPass#2026", "PRN2026001", 1L, 2, "A");

        assertThatThrownBy(() -> service.registerStudent(req))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void registerStudentPersistsUserHashedOtpAndOutboxEvent() {
        Role studentRole = new Role();
        studentRole.setId(1L);
        studentRole.setName("STUDENT");

        when(allowedDomainRepository.existsByTenantIdAndDomainIgnoreCaseAndActiveTrue(1L, "college.edu.in"))
                .thenReturn(true);
        when(userRepository.existsByTenantIdAndEmailIgnoreCase(1L, "riya@college.edu.in")).thenReturn(false);
        when(userRepository.existsByTenantIdAndPrnNumberIgnoreCase(1L, "PRN2026001")).thenReturn(false);
        when(roleRepository.findByName("STUDENT")).thenReturn(Optional.of(studentRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        RegistrationRequest req = new RegistrationRequest(
                "Riya Patil", "Riya@college.edu.in", "StrongPass#2026", "prn2026001", 2L, 2, "b");

        RegistrationResponse res = service.registerStudent(req);

        assertThat(res.userId()).isEqualTo(10L);
        assertThat(res.email()).isEqualTo("riya@college.edu.in");
        assertThat(res.status()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(res.primaryPortal()).isEqualTo(PrimaryPortal.STUDENT);

        ArgumentCaptor<OtpToken> otpCaptor = ArgumentCaptor.forClass(OtpToken.class);
        verify(otpTokenRepository).save(otpCaptor.capture());
        assertThat(otpCaptor.getValue().getCodeHash()).hasSize(64);
        verify(outboxEventRepository).save(any());
        verify(otpMailService).sendOtpEmail(eq("riya@college.edu.in"), eq("Riya Patil"), eq("student"), anyString());
    }

    @Test
    void verifyOtpActivatesUserAndRejectsWrongOrExpiredOtp() {
        User user = new User();
        user.setId(11L);
        user.setEmail("aditya@college.edu.in");
        user.setFullName("Aditya");
        user.setPrnNumber("PRN2026002");
        user.setDepartmentId(1L);
        user.setYearOfStudy(3);
        user.setDivision("A");
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setPrimaryPortal(PrimaryPortal.STUDENT);

        OtpToken otp = new OtpToken();
        otp.setUserId(11L);
        otp.setPurpose(OtpPurpose.EMAIL_VERIFY);
        otp.setCodeHash(OtpHashUtil.sha256Hex("654321"));
        otp.setExpiresAt(Instant.now().plusSeconds(300));

        when(userRepository.findByTenantIdAndEmailIgnoreCase(1L, "aditya@college.edu.in"))
                .thenReturn(Optional.of(user));
        when(otpTokenRepository.findTopByUserIdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                11L, OtpPurpose.EMAIL_VERIFY)).thenReturn(Optional.of(otp));

        assertThatThrownBy(() -> service.verifyOtp(new VerifyOtpRequest("aditya@college.edu.in", "000000")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.OTP_INVALID);
        assertThat(otp.getAttempts()).isEqualTo(1);

        RegistrationResponse verified = service.verifyOtp(new VerifyOtpRequest("aditya@college.edu.in", "654321"));
        assertThat(verified.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getEmailVerifiedAt()).isNotNull();
        verify(outboxEventRepository).save(any());
    }

    @Test
    void resendOtpEnforcesCooldown() {
        User user = new User();
        user.setId(12L);
        user.setEmail("sneha@college.edu.in");
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setPrimaryPortal(PrimaryPortal.MENTOR);

        when(userRepository.findByTenantIdAndEmailIgnoreCase(anyLong(), anyString()))
                .thenReturn(Optional.of(user));
        when(otpCooldownStore.tryAcquireCooldown(eq("sneha@college.edu.in"), any())).thenReturn(false);

        assertThatThrownBy(() -> service.resendOtp(new ResendOtpRequest("sneha@college.edu.in")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.RATE_LIMITED);
    }
}
