package com.educhain.auth.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI authServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain Auth Service API")
                        .version("1.0")
                        .description("Campus identity, registration, OTP verification, and portal-scoped JWT issuance."));
    }
}
