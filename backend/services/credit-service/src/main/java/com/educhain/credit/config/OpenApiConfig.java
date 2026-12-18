package com.educhain.credit.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI specification metadata for {@code credit-service}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI creditOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain Credit & Rewards Service API")
                        .version("0.1.0")
                        .description("Immutable double-entry credit ledger, escrow, rating-weighted settlements, rewards, and leaderboard."))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
