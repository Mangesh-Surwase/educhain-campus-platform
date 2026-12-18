package com.educhain.auth.config;

import com.educhain.auth.service.JwtKeyProvider;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.filter.JwtAuthFilter;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless Spring Security configuration for {@code auth-service}.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthFilter jwtAuthFilter,
            InternalAuthFilter internalAuthFilter
    ) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/student/register",
                                "/api/auth/mentor/register",
                                "/api/auth/verify-otp",
                                "/api/auth/resend-otp",
                                "/api/auth/student/login",
                                "/api/auth/mentor/login",
                                "/api/auth/admin/login",
                                "/api/auth/admin/login/2fa",
                                "/api/auth/refresh",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/api/auth/.well-known/jwks.json",
                                "/actuator/health",
                                "/actuator/info",
                                "/v3/api-docs/**",
                                "/swagger-ui/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(internalAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public OutboxEventFactory outboxEventFactory(ObjectMapper objectMapper) {
        return new OutboxEventFactory(objectMapper);
    }

    @Bean
    public JwksTokenVerifier jwksTokenVerifier(JwtKeyProvider keyProvider) {
        return new JwksTokenVerifier(keyProvider.getPublicKey());
    }
}
