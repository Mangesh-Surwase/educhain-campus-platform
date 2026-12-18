package com.educhain.session.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI specification metadata for {@code session-service}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI sessionOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain Session & Review Service API")
                        .version("0.1.0")
                        .description("Live Jitsi room provisioning, attendance heartbeats, safety incidents, and reviews."))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
