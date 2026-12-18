package com.educhain.common.security.config;

import com.educhain.common.security.aspect.PortalAuthorizationAspect;
import com.educhain.common.security.aspect.PortalGuard;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.filter.JwtAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.jwt.JwtProperties;
import com.educhain.common.security.resolver.CurrentUserArgumentResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Auto-configuration providing JWT verification, portal guards, internal auth filter, and {@code CurrentUser} resolver.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(JwtProperties.class)
public class CommonSecurityAutoConfiguration implements WebMvcConfigurer {

    @Bean
    @ConditionalOnMissingBean
    public JwksTokenVerifier jwksTokenVerifier(JwtProperties properties) {
        return new JwksTokenVerifier(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public InternalServiceTokenService internalServiceTokenService(JwtProperties properties) {
        return new InternalServiceTokenService(properties.getInternalSecret());
    }

    @Bean
    @ConditionalOnMissingBean
    public JwtAuthFilter jwtAuthFilter(JwksTokenVerifier tokenVerifier) {
        return new JwtAuthFilter(tokenVerifier);
    }

    @Bean
    @ConditionalOnMissingBean
    public InternalAuthFilter internalAuthFilter(
            InternalServiceTokenService tokenService,
            ObjectMapper objectMapper
    ) {
        return new InternalAuthFilter(tokenService, objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public PortalAuthorizationAspect portalAuthorizationAspect() {
        return new PortalAuthorizationAspect();
    }

    @Bean(name = "portal")
    @ConditionalOnMissingBean
    public PortalGuard portalGuard() {
        return new PortalGuard();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }
}
