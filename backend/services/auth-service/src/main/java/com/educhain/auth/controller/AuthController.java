package com.educhain.auth.controller;

import com.educhain.auth.config.AuthProperties;
import com.educhain.auth.dto.AdminLoginChallengeResponse;
import com.educhain.auth.dto.AdminTwoFactorVerifyRequest;
import com.educhain.auth.dto.AuthTokenResponse;
import com.educhain.auth.dto.ChangePasswordRequest;
import com.educhain.auth.dto.ForgotPasswordRequest;
import com.educhain.auth.dto.LoginRequest;
import com.educhain.auth.dto.ResetPasswordRequest;
import com.educhain.auth.dto.TotpConfirmRequest;
import com.educhain.auth.dto.TotpConfirmResponse;
import com.educhain.auth.dto.TotpSetupResponse;
import com.educhain.auth.service.AuthService;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Portal-scoped authentication, token rotation, password recovery, and 2FA endpoints (Phase 1B).
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication & Tokens", description = "Portal logins, refresh rotation, password reset, and TOTP 2FA")
public class AuthController {

    private final AuthService authService;
    private final AuthProperties properties;

    @Operation(summary = "Student portal login (issues aud=student JWT + HttpOnly refresh cookie)")
    @PostMapping("/student/login")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> loginStudent(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        AuthService.IssuedTokens issued = authService.loginForPortal(
                request, PortalType.STUDENT, extractIp(servletRequest), userAgent);
        return okWithRefreshCookie(issued);
    }

    @Operation(summary = "Mentor portal login (issues aud=mentor JWT + HttpOnly refresh cookie)")
    @PostMapping("/mentor/login")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> loginMentor(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        AuthService.IssuedTokens issued = authService.loginForPortal(
                request, PortalType.MENTOR, extractIp(servletRequest), userAgent);
        return okWithRefreshCookie(issued);
    }

    @Operation(summary = "Admin portal login step 1 (returns 2FA challenge)")
    @PostMapping("/admin/login")
    public ResponseEntity<ApiResponse<AdminLoginChallengeResponse>> loginAdmin(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                authService.adminLoginStep1(request, extractIp(servletRequest))));
    }

    @Operation(summary = "Admin portal login step 2 (verifies TOTP code and issues aud=admin JWT)")
    @PostMapping("/admin/login/2fa")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> verifyAdmin2fa(
            @Valid @RequestBody AdminTwoFactorVerifyRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        AuthService.IssuedTokens issued = authService.adminLoginVerify2fa(request, userAgent);
        return okWithRefreshCookie(issued);
    }

    @Operation(summary = "Rotate refresh cookie and issue a new access token")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(
            HttpServletRequest servletRequest,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        String rawRefresh = extractRefreshCookie(servletRequest);
        AuthService.IssuedTokens issued = authService.refresh(rawRefresh, userAgent);
        return okWithRefreshCookie(issued);
    }

    @Operation(summary = "Revoke current refresh token and clear cookie")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest servletRequest) {
        authService.logout(extractRefreshCookie(servletRequest));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .body(ApiResponse.okMessage());
    }

    @Operation(summary = "Revoke all active sessions for the current user")
    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll(CurrentUser currentUser) {
        authService.logoutAll(currentUser.userId());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .body(ApiResponse.okMessage());
    }

    @Operation(summary = "Initiate password reset (always returns 202)")
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.accepted().body(ApiResponse.okMessage());
    }

    @Operation(summary = "Reset password using 15-minute reset token")
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "Change password for authenticated user")
    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            CurrentUser currentUser,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        authService.changePassword(currentUser.userId(), request);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "Initialize TOTP 2FA secret for authenticated user")
    @PostMapping("/2fa/setup")
    public ResponseEntity<ApiResponse<TotpSetupResponse>> setup2fa(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(authService.setupTotp(currentUser.userId())));
    }

    @Operation(summary = "Confirm TOTP 2FA setup with authenticator code")
    @PostMapping("/2fa/confirm")
    public ResponseEntity<ApiResponse<TotpConfirmResponse>> confirm2fa(
            CurrentUser currentUser,
            @Valid @RequestBody TotpConfirmRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(authService.confirmTotp(currentUser.userId(), request)));
    }

    private ResponseEntity<ApiResponse<AuthTokenResponse>> okWithRefreshCookie(AuthService.IssuedTokens issued) {
        ResponseCookie cookie = ResponseCookie.from(properties.getJwt().getRefreshCookieName(), issued.rawRefreshToken())
                .httpOnly(true)
                .secure(properties.getJwt().isCookieSecure())
                .sameSite("Strict")
                .path("/api/auth/refresh")
                .maxAge(issued.refreshMaxAgeSeconds())
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.ok(issued.body()));
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(properties.getJwt().getRefreshCookieName(), "")
                .httpOnly(true)
                .secure(properties.getJwt().isCookieSecure())
                .sameSite("Strict")
                .path("/api/auth/refresh")
                .maxAge(0)
                .build();
    }

    private String extractRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String name = properties.getJwt().getRefreshCookieName();
        for (Cookie c : cookies) {
            if (name.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }

    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
