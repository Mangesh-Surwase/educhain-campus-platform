package com.educhain.skill.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Runtime configuration properties for {@code skill-service}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.skill")
public class SkillProperties {

    private boolean outboxRelayEnabled = true;
    private String userServiceUrl = "http://localhost:8082";
    private String searchMode = "mysql";
    private long userCacheMinutes = 5;
}
