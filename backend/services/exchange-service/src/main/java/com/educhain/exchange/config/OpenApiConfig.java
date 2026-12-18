package com.educhain.exchange.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI specification metadata for {@code exchange-service}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI exchangeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain Exchange & Scheduling Service API")
                        .version("0.1.0")
                        .description("Exchange request state machine, counter-proposals, prep briefs, and IST scheduling."))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
