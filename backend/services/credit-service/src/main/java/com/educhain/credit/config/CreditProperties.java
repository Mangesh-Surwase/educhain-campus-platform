package com.educhain.credit.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Runtime configuration properties for {@code credit-service}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.credit")
public class CreditProperties {

    private boolean outboxRelayEnabled = true;
    private boolean reconciliationJobEnabled = true;
    private boolean decayJobEnabled = true;
    private boolean redisLeaderboardEnabled = true;
    private String userServiceUrl = "http://localhost:8082";
    private String skillServiceUrl = "http://localhost:8083";
    private String sessionServiceUrl = "http://localhost:8085";
    private long defaultTenantId = 1L;
    private int pairLimitPer30Days = 3;
    private int minBillableMinutes = 15;
    private BigDecimal lowBalanceThreshold = new BigDecimal("5.00");
}
