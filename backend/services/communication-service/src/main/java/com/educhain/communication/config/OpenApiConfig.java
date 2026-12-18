package com.educhain.communication.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI specification metadata for {@code communication-service}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI communicationOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain Communication Service API")
                        .version("0.1.0")
                        .description("Notification feed, preferences, Thymeleaf email alerts, and STOMP WebSocket real-time chat."))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
