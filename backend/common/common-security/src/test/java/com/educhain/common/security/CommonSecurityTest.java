package com.educhain.common.security;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.aspect.PortalAuthorizationAspect;
import com.educhain.common.security.aspect.PortalGuard;
import com.educhain.common.security.filter.JwtAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.FilterChain;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CommonSecurityTest {

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwksVerifierParsesValidTokenAndRejectsExpiredToken() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair kp = gen.generateKeyPair();

        JwksTokenVerifier verifier = new JwksTokenVerifier((RSAPublicKey) kp.getPublic());
        String validToken = signRsa((RSAPrivateKey) kp.getPrivate(), "101", "student", Instant.now().plusSeconds(300));
        CurrentUser user = verifier.verify(validToken);

        assertThat(user.userId()).isEqualTo(101L);
        assertThat(user.portal()).isEqualTo("student");
        assertThat(user.email()).isEqualTo("riya@college.edu.in");
        assertThat(user.hasRole("STUDENT")).isTrue();

        String expiredToken = signRsa((RSAPrivateKey) kp.getPrivate(), "101", "student", Instant.now().minusSeconds(10));
        assertThatThrownBy(() -> verifier.verify(expiredToken))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void jwtFilterPopulatesSecurityContext() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair kp = gen.generateKeyPair();

        JwksTokenVerifier verifier = new JwksTokenVerifier((RSAPublicKey) kp.getPublic());
        JwtAuthFilter filter = new JwtAuthFilter(verifier);
        String token = signRsa((RSAPrivateKey) kp.getPrivate(), "55", "mentor", Instant.now().plusSeconds(300));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/mentorship/mentees");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        CurrentUser principal = (CurrentUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        assertThat(principal.userId()).isEqualTo(55L);
        assertThat(new PortalGuard().is("mentor")).isTrue();
        assertThat(new PortalGuard().is("admin")).isFalse();
    }

    @Test
    void portalAspectThrowsWrongPortalOnMismatch() throws NoSuchMethodException {
        CurrentUser student = new CurrentUser(1L, 1L, "s@college.edu.in", Set.of("STUDENT"), "student");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(student, null, List.of()));

        JoinPoint jp = mock(JoinPoint.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(jp.getSignature()).thenReturn(sig);
        when(jp.getTarget()).thenReturn(new SampleMentorEndpoint());
        when(sig.getMethod()).thenReturn(SampleMentorEndpoint.class.getMethod("mentorOnly"));

        PortalAuthorizationAspect aspect = new PortalAuthorizationAspect();
        assertThatThrownBy(() -> aspect.enforcePortal(jp))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.WRONG_PORTAL);
    }

    @Test
    void internalTokenRoundTripWorks() {
        InternalServiceTokenService svc = new InternalServiceTokenService("0123456789abcdef0123456789abcdef");
        String token = svc.issueToken("exchange-service");
        assertThat(svc.verifyToken(token)).isEqualTo("exchange-service");
    }

    private String signRsa(RSAPrivateKey privateKey, String sub, String aud, Instant exp) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(sub)
                .audience(aud)
                .claim("tenantId", 1L)
                .claim("email", "riya@college.edu.in")
                .claim("roles", List.of("STUDENT"))
                .expirationTime(Date.from(exp))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(privateKey));
        return jwt.serialize();
    }

    static class SampleMentorEndpoint {
        @RequirePortal(PortalType.MENTOR)
        public void mentorOnly() {
        }
    }
}
