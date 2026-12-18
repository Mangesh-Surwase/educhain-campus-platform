package com.educhain.admin.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.admin")
public class AdminProperties {
    private boolean outboxRelayEnabled = true;
    private String mentorshipServiceUrl = "http://localhost:8087";
    private Long defaultTenantId = 1L;
}
