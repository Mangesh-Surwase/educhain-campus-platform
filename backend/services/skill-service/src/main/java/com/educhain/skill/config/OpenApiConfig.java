package com.educhain.skill.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI skillServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EduChain Skill Service API")
                        .version("1.0")
                        .description("Taxonomy, skill offerings, learning needs/bounties, search, social interactions, and mentor verification."));
    }
}
