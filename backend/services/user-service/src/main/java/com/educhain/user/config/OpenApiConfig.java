package com.educhain.user.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI userServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain User Service API")
                        .version("1.0")
                        .description("Campus profiles, onboarding, availability, privacy, achievements, and MinIO storage."));
    }
}
