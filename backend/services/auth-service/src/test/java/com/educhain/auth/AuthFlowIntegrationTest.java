package com.educhain.auth;

import com.educhain.auth.entity.PrimaryPortal;
import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.repository.LoginAttemptRepository;
import com.educhain.auth.repository.RoleRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.auth.service.OtpMailService;
import com.educhain.auth.service.TotpService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private LoginAttemptRepository loginAttemptRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private TotpService totpService;
    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OtpMailService otpMailService;

    @Test
    void jwksEndpointReturnsValidRsaPublicKey() throws Exception {
        mockMvc.perform(get("/api/auth/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].use").value("sig"));
    }

    @Test
    void studentLoginWrongPortalAndRefreshReuseDetectionWork() throws Exception {
        User student = createActiveUser("vinayak.b16@college.edu.in", "PRN_VINAYAK_1", PrimaryPortal.STUDENT, "STUDENT");

        // Wrong portal check: student tries mentor login
        String loginBody = """
                {"email":"%s","password":"CampusStrongPassword#9"}
                """.formatted(student.getEmail());

        mockMvc.perform(post("/api/auth/mentor/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("WRONG_PORTAL"));

        // Correct portal login
        MvcResult loginResult = mockMvc.perform(post("/api/auth/student/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(cookie().exists("educhain_refresh"))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.path("data").path("accessToken").asText();
        SignedJWT parsedJwt = SignedJWT.parse(accessToken);
        assertThat(parsedJwt.getJWTClaimsSet().getAudience()).containsExactly("student");
        assertThat(parsedJwt.getJWTClaimsSet().getStringClaim("email")).isEqualTo(student.getEmail());

        Cookie refreshCookie1 = loginResult.getResponse().getCookie("educhain_refresh");
        assertThat(refreshCookie1).isNotNull();

        // Rotate refresh token
        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        Cookie refreshCookie2 = refreshResult.getResponse().getCookie("educhain_refresh");
        assertThat(refreshCookie2).isNotNull();
        assertThat(refreshCookie2.getValue()).isNotEqualTo(refreshCookie1.getValue());

        // Reuse old refreshCookie1 -> must fail 401 AND revoke family (so refreshCookie2 also fails)
        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie2))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accountLocksAfterFiveFailedLogins() throws Exception {
        User user = createActiveUser("pranav.lock@college.edu.in", "PRN_LOCK_1", PrimaryPortal.STUDENT, "STUDENT");
        String wrongBody = """
                {"email":"%s","password":"WrongPassword123"}
                """.formatted(user.getEmail());

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/student/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(wrongBody))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/student/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCOUNT_LOCKED"));

        assertThat(loginAttemptRepository.count()).isGreaterThanOrEqualTo(6);
    }

    @Test
    void adminLoginEnforcesTotp2faAndIssuesAdminAudienceToken() throws Exception {
        String step1Body = """
                {"email":"admin@college.edu.in","password":"SuperAdminStrongPass123!"}
                """;

        MvcResult step1Res = mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(step1Body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.twoFactorRequired").value(true))
                .andExpect(jsonPath("$.data.challengeId").isNotEmpty())
                .andExpect(jsonPath("$.data.setupRequired").value(true))
                .andReturn();

        JsonNode step1Json = objectMapper.readTree(step1Res.getResponse().getContentAsString()).path("data");
        String challengeId = step1Json.path("challengeId").asText();
        String secret = step1Json.path("secret").asText();
        String totpCode = totpService.generateCurrentCode(secret);

        String step2Body = """
                {"challengeId":"%s","code":"%s"}
                """.formatted(challengeId, totpCode);

        MvcResult step2Res = mockMvc.perform(post("/api/auth/admin/login/2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(step2Body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        String adminJwt = objectMapper.readTree(step2Res.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
        assertThat(SignedJWT.parse(adminJwt).getJWTClaimsSet().getAudience()).containsExactly("admin");
    }

    @Test
    void forgotResetChangePasswordAndTotpSetupWork() throws Exception {
        User user = createActiveUser("vaibhav.pwd@college.edu.in", "PRN_PWD_1", PrimaryPortal.STUDENT, "STUDENT");

        // Unknown email also returns 202 (no enumeration)
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@college.edu.in\"}"))
                .andExpect(status().isAccepted());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\"}"))
                .andExpect(status().isAccepted());

        ArgumentCaptor<String> resetCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpMailService).sendPasswordResetEmail(eq(user.getEmail()), eq(user.getFullName()), resetCaptor.capture());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"NewStrongCampusPass#2"}
                                """.formatted(resetCaptor.getValue())))
                .andExpect(status().isOk());

        // Login with new password
        MvcResult loginRes = mockMvc.perform(post("/api/auth/student/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"NewStrongCampusPass#2"}
                                """.formatted(user.getEmail())))
                .andExpect(status().isOk())
                .andReturn();

        String jwt = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        // Setup and confirm TOTP on authenticated student
        MvcResult setupRes = mockMvc.perform(post("/api/auth/2fa/setup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.secret").isNotEmpty())
                .andReturn();

        String secret = objectMapper.readTree(setupRes.getResponse().getContentAsString())
                .path("data").path("secret").asText();

        mockMvc.perform(post("/api/auth/2fa/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + totpService.generateCurrentCode(secret) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.recoveryCodes.length()").value(8));
    }

    private User createActiveUser(String email, String prn, PrimaryPortal portal, String roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User u = new User();
        u.setTenantId(1L);
        u.setFullName("Test Student");
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("CampusStrongPassword#9"));
        u.setPrnNumber(prn);
        u.setDepartmentId(1L);
        u.setYearOfStudy(3);
        u.setDivision("A");
        u.setStatus(UserStatus.ACTIVE);
        u.setPrimaryPortal(portal);
        u.setEmailVerifiedAt(Instant.now());
        u.setRoles(Set.of(role));
        return userRepository.save(u);
    }
}
