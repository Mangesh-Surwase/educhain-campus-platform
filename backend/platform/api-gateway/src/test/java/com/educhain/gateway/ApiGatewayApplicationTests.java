package com.educhain.gateway;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.gateway.config.GatewaySecurityProperties;
import com.educhain.gateway.filter.PortalJwtAuthGlobalFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "educhain.gateway.security.jwt-enabled=false",
        "management.health.redis.enabled=false"
})
class ApiGatewayApplicationTests {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthEndpointReturnsUp() {
        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void fallbackEndpointReturnsStandardErrorEnvelope() {
        webTestClient.get().uri("/fallback/skill-service")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.error.code").isEqualTo(ErrorCode.INTERNAL_ERROR.name())
                .jsonPath("$.error.message").value(msg ->
                        assertThat((String) msg).contains("skill-service"));
    }

    @Test
    void unknownRouteReturnsStandard404Envelope() {
        webTestClient.get().uri("/does-not-exist")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.error.code").isEqualTo(ErrorCode.NOT_FOUND.name());
    }

    @Test
    void portalJwtFilterEnforcesAudienceWhenEnabled() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair kp = gen.generateKeyPair();

        GatewaySecurityProperties props = new GatewaySecurityProperties();
        props.setJwtEnabled(true);
        PortalJwtAuthGlobalFilter filter = new PortalJwtAuthGlobalFilter(props, objectMapper);
        filter.setPublicKeyForTesting((RSAPublicKey) kp.getPublic());

        String studentToken = sign((RSAPrivateKey) kp.getPrivate(), "10", "student");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .header(CorrelationIdHolder.HEADER_NAME, "corr-gw-1")
                        .build()
        );
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains(ErrorCode.WRONG_PORTAL.name());
    }

    private String sign(RSAPrivateKey privateKey, String sub, String aud) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(sub)
                .audience(aud)
                .claim("tenantId", 1L)
                .claim("roles", List.of("STUDENT"))
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(privateKey));
        return jwt.serialize();
    }
}
