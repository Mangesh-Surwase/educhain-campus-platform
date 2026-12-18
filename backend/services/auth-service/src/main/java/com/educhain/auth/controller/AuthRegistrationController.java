package com.educhain.auth.controller;

import com.educhain.auth.dto.RegistrationRequest;
import com.educhain.auth.dto.RegistrationResponse;
import com.educhain.auth.dto.ResendOtpRequest;
import com.educhain.auth.dto.VerifyOtpRequest;
import com.educhain.auth.service.RegistrationService;
import com.educhain.common.core.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public campus registration and email OTP verification endpoints (Phase 1A).
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication & Registration", description = "Campus student/mentor onboarding and OTP verification")
public class AuthRegistrationController {

    private final RegistrationService registrationService;

    @Operation(summary = "Register a new student account with college email and PRN")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Student registered, OTP sent"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email or PRN already registered"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "College email domain not allowed")
    })
    @PostMapping("/student/register")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerStudent(
            @Valid @RequestBody RegistrationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(registrationService.registerStudent(request)));
    }

    @Operation(summary = "Register a senior/mentor candidate account on Mentor Portal")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Mentor account registered, OTP sent"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email or PRN already registered"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "College email domain not allowed")
    })
    @PostMapping("/mentor/register")
    public ResponseEntity<ApiResponse<RegistrationResponse>> registerMentor(
            @Valid @RequestBody RegistrationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(registrationService.registerMentor(request)));
    }

    @Operation(summary = "Verify 6-digit email OTP to activate account")
    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse<RegistrationResponse>> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(registrationService.verifyOtp(request)));
    }

    @Operation(summary = "Resend 6-digit email verification OTP (60 s cooldown)")
    @PostMapping("/resend-otp")
    public ResponseEntity<ApiResponse<RegistrationResponse>> resendOtp(
            @Valid @RequestBody ResendOtpRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(registrationService.resendOtp(request)));
    }
}
