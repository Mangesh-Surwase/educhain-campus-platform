package com.educhain.credit.service;

import com.educhain.credit.client.UserGatewayPort;
import com.educhain.credit.config.CreditProperties;
import com.educhain.credit.dto.LeaderboardEntryDto;
import com.educhain.credit.entity.LedgerEntry;
import com.educhain.credit.entity.LedgerEntryType;
import com.educhain.credit.entity.Wallet;
import com.educhain.credit.repository.LedgerEntryRepository;
import com.educhain.credit.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Campus teaching/mentorship leaderboard powered by Redis sorted sets with MySQL ledger rebuild fallback.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private static final DateTimeFormatter YYYYMM = DateTimeFormatter.ofPattern("yyyyMM").withZone(ZoneOffset.UTC);
    private static final Set<LedgerEntryType> EARN_TYPES = EnumSet.of(
            LedgerEntryType.TEACH_EARN,
            LedgerEntryType.QUALITY_BONUS,
            LedgerEntryType.FACULTY_CREDIT_GRANT
    );

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerRepository;
    private final UserGatewayPort userGateway;
    private final CreditProperties properties;

    private StringRedisTemplate redisTemplate;

    @Autowired(required = false)
    public void setRedisTemplate(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Records positive earned credits into global and department Redis sorted sets cleanly.
     */
    public void recordEarnedScore(Long userId, BigDecimal earnedAmount) {
        if (userId == null || earnedAmount == null || earnedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        if (redisTemplate == null || !properties.isRedisLeaderboardEnabled()) {
            return;
        }
        try {
            double delta = earnedAmount.doubleValue();
            String monthKey = YYYYMM.format(Instant.now());
            redisTemplate.opsForZSet().incrementScore("lb:global:" + monthKey, String.valueOf(userId), delta);
            redisTemplate.opsForZSet().incrementScore("lb:global:all", String.valueOf(userId), delta);

            userGateway.getUserSummary(userId).ifPresent(summary -> {
                if (summary.departmentId() != null) {
                    redisTemplate.opsForZSet().incrementScore(
                            "lb:dept:" + summary.departmentId() + ":" + monthKey,
                            String.valueOf(userId), delta);
                    redisTemplate.opsForZSet().incrementScore(
                            "lb:dept:" + summary.departmentId() + ":all",
                            String.valueOf(userId), delta);
                }
            });
        } catch (Exception ex) {
            log.debug("Redis leaderboard increment skipped (fallback available): {}", ex.getMessage());
        }
    }

    /**
     * Returns top-N ranked campus educators for global or department scope across month or all-time windows.
     */
    @Transactional(readOnly = true)
    public List<LeaderboardEntryDto> getLeaderboard(String scope, Long scopeId, String period, int limit) {
        int clampedLimit = Math.min(100, Math.max(1, limit));
        boolean allTime = "all".equalsIgnoreCase(period);
        String monthKey = YYYYMM.format(Instant.now());
        String normalizedScope = scope == null ? "global" : scope.toLowerCase();

        String redisKey = switch (normalizedScope) {
            case "department" -> scopeId != null
                    ? "lb:dept:" + scopeId + ":" + (allTime ? "all" : monthKey)
                    : "lb:global:" + (allTime ? "all" : monthKey);
            default -> "lb:global:" + (allTime ? "all" : monthKey);
        };

        if (redisTemplate != null && properties.isRedisLeaderboardEnabled()) {
            try {
                Set<ZSetOperations.TypedTuple<String>> tuples =
                        redisTemplate.opsForZSet().reverseRangeWithScores(redisKey, 0, clampedLimit - 1L);
                if (tuples != null && !tuples.isEmpty()) {
                    return hydrateRedisTuples(tuples);
                }
            } catch (Exception ex) {
                log.debug("Redis leaderboard query failed; falling back to ledger: {}", ex.getMessage());
            }
        }

        List<LeaderboardEntryDto> rebuilt = rebuildFromLedger(normalizedScope, scopeId, allTime, clampedLimit);
        populateRedisCache(redisKey, rebuilt);
        return rebuilt;
    }

    private List<LeaderboardEntryDto> hydrateRedisTuples(Set<ZSetOperations.TypedTuple<String>> tuples) {
        List<LeaderboardEntryDto> result = new ArrayList<>();
        int rank = 1;
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            if (tuple.getValue() == null || tuple.getScore() == null) {
                continue;
            }
            Long userId = Long.valueOf(tuple.getValue());
            Optional<UserGatewayPort.UserSummary> summary = userGateway.getUserSummary(userId);
            result.add(new LeaderboardEntryDto(
                    rank++,
                    userId,
                    summary.map(UserGatewayPort.UserSummary::fullName).orElse("Campus Peer #" + userId),
                    summary.map(UserGatewayPort.UserSummary::departmentCode).orElse(null),
                    summary.map(UserGatewayPort.UserSummary::avatarUrl).orElse(null),
                    BigDecimal.valueOf(tuple.getScore()).setScale(2, RoundingMode.HALF_UP),
                    summary.map(UserGatewayPort.UserSummary::reliabilityScore).orElse(new BigDecimal("5.00"))
            ));
        }
        return result;
    }

    private List<LeaderboardEntryDto> rebuildFromLedger(String scope, Long scopeId, boolean allTime, int limit) {
        Instant monthStart = YearMonth.now(ZoneOffset.UTC).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        List<Wallet> wallets = walletRepository.findAll();
        Map<Long, Wallet> walletById = new HashMap<>();
        for (Wallet w : wallets) {
            walletById.put(w.getId(), w);
        }

        Map<Long, BigDecimal> totalsByUser = new HashMap<>();
        for (LedgerEntry entry : ledgerRepository.findAll()) {
            if (!EARN_TYPES.contains(entry.getEntryType())) {
                continue;
            }
            if (!allTime && entry.getCreatedAt().isBefore(monthStart)) {
                continue;
            }
            Wallet w = walletById.get(entry.getWalletId());
            if (w == null) {
                continue;
            }
            totalsByUser.merge(w.getUserId(), entry.getAmount(), BigDecimal::add);
        }

        List<LeaderboardEntryDto> list = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : totalsByUser.entrySet()) {
            if (e.getValue().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            Long userId = e.getKey();
            Optional<UserGatewayPort.UserSummary> summary = userGateway.getUserSummary(userId);
            if ("department".equals(scope) && scopeId != null) {
                Long deptId = summary.map(UserGatewayPort.UserSummary::departmentId).orElse(null);
                if (!scopeId.equals(deptId)) {
                    continue;
                }
            }
            list.add(new LeaderboardEntryDto(
                    0,
                    userId,
                    summary.map(UserGatewayPort.UserSummary::fullName).orElse("Campus Peer #" + userId),
                    summary.map(UserGatewayPort.UserSummary::departmentCode).orElse(null),
                    summary.map(UserGatewayPort.UserSummary::avatarUrl).orElse(null),
                    e.getValue().setScale(2, RoundingMode.HALF_UP),
                    summary.map(UserGatewayPort.UserSummary::reliabilityScore).orElse(new BigDecimal("5.00"))
            ));
        }

        list.sort(Comparator.comparing(LeaderboardEntryDto::scoreCredits).reversed()
                .thenComparing(LeaderboardEntryDto::userId));

        List<LeaderboardEntryDto> ranked = new ArrayList<>();
        int count = Math.min(limit, list.size());
        for (int i = 0; i < count; i++) {
            LeaderboardEntryDto item = list.get(i);
            ranked.add(new LeaderboardEntryDto(
                    i + 1,
                    item.userId(),
                    item.fullName(),
                    item.departmentCode(),
                    item.avatarUrl(),
                    item.scoreCredits(),
                    item.reliabilityScore()
            ));
        }
        return ranked;
    }

    private void populateRedisCache(String redisKey, List<LeaderboardEntryDto> entries) {
        if (redisTemplate == null || !properties.isRedisLeaderboardEnabled() || entries.isEmpty()) {
            return;
        }
        try {
            for (LeaderboardEntryDto dto : entries) {
                redisTemplate.opsForZSet().add(redisKey, String.valueOf(dto.userId()), dto.scoreCredits().doubleValue());
            }
        } catch (Exception ex) {
            log.debug("Failed populating Redis cache {}: {}", redisKey, ex.getMessage());
        }
    }
}
