package com.educhain.skill;

import com.educhain.skill.config.SkillProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Skill offerings, learning needs, urgent bounties, taxonomy, search, social interactions, and verification service (port 8083).
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EntityScan(basePackages = {"com.educhain.skill.entity", "com.educhain.common.events.outbox"})
@EnableConfigurationProperties(SkillProperties.class)
@EnableScheduling
public class SkillServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SkillServiceApplication.class, args);
    }
}
