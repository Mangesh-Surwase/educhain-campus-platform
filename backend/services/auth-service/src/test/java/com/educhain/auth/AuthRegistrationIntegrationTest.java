package com.educhain.auth;

import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.repository.OutboxEventRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.auth.service.OtpMailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthRegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @MockitoBean
    private OtpMailService otpMailService;

    @Test
    void superAdminIsBootstrappedOnStartup() {
        var admin = userRepository.findByTenantIdAndEmailIgnoreCase(1L, "admin@college.edu.in");
        assertThat(admin).isPresent();
        assertThat(admin.get().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(admin.get().getRoles()).extracting("name").contains("ADMIN", "SUPER_ADMIN");
    }

    @Test
    void studentRegistrationAndOtpVerificationFlowWorksEndToEnd() throws Exception {
        String registerBody = """
                {
                  "fullName": "Riya Sharma",
                  "email": "riya.sharma@college.edu.in",
                  "password": "CampusStrongPassword#1",
                  "prnNumber": "PRN2026101",
                  "departmentId": 1,
                  "yearOfStudy": 2,
                  "division": "A"
                }
                """;

        mockMvc.perform(post("/api/auth/student/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING_VERIFICATION"))
                .andExpect(jsonPath("$.data.primaryPortal").value("STUDENT"));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpMailService).sendOtpEmail(
                eq("riya.sharma@college.edu.in"),
                eq("Riya Sharma"),
                eq("student"),
                otpCaptor.capture()
        );
        String otp = otpCaptor.getValue();
        assertThat(otp).matches("\\d{6}");

        String verifyBody = """
                {
                  "email": "riya.sharma@college.edu.in",
                  "code": "%s"
                }
                """.formatted(otp);

        mockMvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        var savedUser = userRepository.findByTenantIdAndEmailIgnoreCase(1L, "riya.sharma@college.edu.in").orElseThrow();
        assertThat(savedUser.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(savedUser.getPrnNumber()).isEqualTo("PRN2026101");
        assertThat(outboxEventRepository.findAll())
                .extracting("eventType")
                .contains("user.registered", "user.verified");
    }

    @Test
    void invalidCollegeDomainReturns422DomainNotAllowed() throws Exception {
        String badDomainBody = """
                {
                  "fullName": "Outsider User",
                  "email": "outsider@gmail.com",
                  "password": "CampusStrongPassword#1",
                  "prnNumber": "PRN2026999",
                  "departmentId": 1,
                  "yearOfStudy": 2,
                  "division": "B"
                }
                """;

        mockMvc.perform(post("/api/auth/mentor/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badDomainBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("DOMAIN_NOT_ALLOWED"));
    }

    @Test
    void missingPrnReturns400ValidationError() throws Exception {
        String missingPrnBody = """
                {
                  "fullName": "Missing PRN",
                  "email": "missingprn@college.edu.in",
                  "password": "CampusStrongPassword#1",
                  "prnNumber": "",
                  "departmentId": 1,
                  "yearOfStudy": 2,
                  "division": "A"
                }
                """;

        mockMvc.perform(post("/api/auth/student/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingPrnBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
