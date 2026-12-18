package com.educhain.exchange.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for {@code exchange-service}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.exchange")
public class ExchangeProperties {
    private boolean outboxRelayEnabled = true;
    private boolean expiryJobEnabled = true;
    private boolean reminderJobEnabled = true;
    private boolean creditCheckEnabled = true;
    private String userServiceUrl = "http://localhost:8082";
    private String skillServiceUrl = "http://localhost:8083";
    private String creditServiceUrl = "http://localhost:8086";
    private int cacheMinutes = 5;
    private int dailyRequestCap = 15;
    private int requestExpiryHours = 72;
}
