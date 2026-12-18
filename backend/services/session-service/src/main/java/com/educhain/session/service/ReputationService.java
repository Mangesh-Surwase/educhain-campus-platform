package com.educhain.session.service;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.session.dto.ReputationSummaryDto;
import com.educhain.session.entity.ReputationScore;
import com.educhain.session.repository.OutboxEventRepository;
import com.educhain.session.repository.ReputationScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Maintains Bayesian ratings and reliability metrics per campus user and publishes {@code reputation.updated}.
 */
@Service
@RequiredArgsConstructor
public class ReputationService {

    private static final BigDecimal PRIOR_MEAN = new BigDecimal("4.00");
    private static final BigDecimal PRIOR_WEIGHT = new BigDecimal("5");
    private static final BigDecimal MAX_RELIABILITY = new BigDecimal("100.00");
    private static final BigDecimal COMPLETION_BOOST = new BigDecimal("0.50");
    private static final BigDecimal NO_SHOW_PENALTY = new BigDecimal("10.00");

    private final ReputationScoreRepository reputationRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;

    /**
     * Applies a rating delta (new rating or 24h edit delta), recomputes Bayesian average, and emits {@code reputation.updated}.
     */
    @Transactional
    public ReputationSummaryDto applyRatingDelta(Long userId, int ratingSumDelta, int ratingCountDelta) {
        Instant now = Instant.now();
        ReputationScore score = loadOrInit(userId, now);
        int nextCount = Math.max(0, score.getRatingCount() + ratingCountDelta);
        int nextSum = Math.max(0, score.getRatingSum() + ratingSumDelta);
        score.setRatingCount(nextCount);
        score.setRatingSum(nextSum);
        score.setBayesianScore(computeBayesian(nextSum, nextCount));
        score.setUpdatedAt(now);
        ReputationScore saved = reputationRepository.save(score);

        outboxEventRepository.save(outboxEventFactory.create(
                "ReputationScore",
                String.valueOf(userId),
                EventTopics.REPUTATION_UPDATED,
                "session-service",
                new DomainPayloads.ReputationUpdatedPayload(
                        userId,
                        saved.getBayesianScore(),
                        saved.getRatingCount()
                )
        ));
        return toSummaryDto(saved);
    }

    /**
     * Records a completed session and rewards participant reliability up to 100.00.
     */
    @Transactional
    public void recordCompletedSession(Long userId) {
        if (userId == null) {
            return;
        }
        Instant now = Instant.now();
        ReputationScore score = loadOrInit(userId, now);
        score.setCompletedSessions(score.getCompletedSessions() + 1);
        BigDecimal nextReliability = score.getReliability().add(COMPLETION_BOOST);
        score.setReliability(nextReliability.compareTo(MAX_RELIABILITY) > 0 ? MAX_RELIABILITY : nextReliability);
        score.setUpdatedAt(now);
        reputationRepository.save(score);
    }

    /**
     * Records a confirmed no-show incident against the absent user.
     */
    @Transactional
    public void recordNoShow(Long userId) {
        if (userId == null) {
            return;
        }
        Instant now = Instant.now();
        ReputationScore score = loadOrInit(userId, now);
        score.setNoShows(score.getNoShows() + 1);
        BigDecimal nextReliability = score.getReliability().subtract(NO_SHOW_PENALTY);
        score.setReliability(nextReliability.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : nextReliability);
        score.setUpdatedAt(now);
        reputationRepository.save(score);
    }

    @Transactional(readOnly = true)
    public ReputationSummaryDto getSummary(Long userId) {
        return reputationRepository.findById(userId)
                .map(this::toSummaryDto)
                .orElseGet(() -> new ReputationSummaryDto(
                        userId,
                        0,
                        0,
                        PRIOR_MEAN,
                        0,
                        0,
                        MAX_RELIABILITY,
                        Instant.now()
                ));
    }

    public static BigDecimal computeBayesian(int ratingSum, int ratingCount) {
        if (ratingCount <= 0) {
            return PRIOR_MEAN;
        }
        BigDecimal numerator = PRIOR_WEIGHT.multiply(PRIOR_MEAN).add(BigDecimal.valueOf(ratingSum));
        BigDecimal denominator = PRIOR_WEIGHT.add(BigDecimal.valueOf(ratingCount));
        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    private ReputationScore loadOrInit(Long userId, Instant now) {
        return reputationRepository.findById(userId).orElseGet(() -> {
            ReputationScore created = new ReputationScore();
            created.setUserId(userId);
            created.setBayesianScore(PRIOR_MEAN);
            created.setReliability(MAX_RELIABILITY);
            created.setUpdatedAt(now);
            return created;
        });
    }

    private ReputationSummaryDto toSummaryDto(ReputationScore s) {
        return new ReputationSummaryDto(
                s.getUserId(),
                s.getRatingCount(),
                s.getRatingSum(),
                s.getBayesianScore(),
                s.getCompletedSessions(),
                s.getNoShows(),
                s.getReliability(),
                s.getUpdatedAt()
        );
    }
}
