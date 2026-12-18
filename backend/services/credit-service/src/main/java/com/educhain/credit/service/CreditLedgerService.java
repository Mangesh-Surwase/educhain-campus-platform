package com.educhain.credit.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.credit.client.SkillCatalogPort;
import com.educhain.credit.config.CreditProperties;
import com.educhain.credit.dto.CreditEstimateDto;
import com.educhain.credit.dto.EscrowOperationResponse;
import com.educhain.credit.dto.InternalBalanceCheckResponse;
import com.educhain.credit.dto.InternalHoldRequest;
import com.educhain.credit.dto.InternalRefundRequest;
import com.educhain.credit.dto.InternalReleaseRequest;
import com.educhain.credit.dto.InternalSettleRequest;
import com.educhain.credit.dto.LedgerEntryDto;
import com.educhain.credit.dto.WalletDto;
import com.educhain.credit.entity.CreditPolicy;
import com.educhain.credit.entity.Escrow;
import com.educhain.credit.entity.EscrowStatus;
import com.educhain.credit.entity.LedgerEntry;
import com.educhain.credit.entity.LedgerEntryType;
import com.educhain.credit.entity.Wallet;
import com.educhain.credit.repository.EscrowRepository;
import com.educhain.credit.repository.LedgerEntryRepository;
import com.educhain.credit.repository.OutboxEventRepository;
import com.educhain.credit.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core double-entry credit wallet, idempotent escrow lifecycle, rating-weighted settlement, and cap enforcement.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditLedgerService {

    private static final Set<LedgerEntryType> MONTHLY_EARN_TYPES = EnumSet.of(
            LedgerEntryType.TEACH_EARN,
            LedgerEntryType.QUALITY_BONUS
    );

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerRepository;
    private final EscrowRepository escrowRepository;
    private final OutboxEventRepository outboxRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final CreditPolicyService policyService;
    private final SkillCatalogPort skillCatalogPort;
    private final CreditProperties properties;

    /**
     * Grants idempotent welcome bonus credits to a newly verified user wallet.
     */
    @Transactional
    public WalletDto grantWelcomeBonus(Long userId) {
        Wallet wallet = ensureWalletWithWelcomeBonus(userId);
        return toWalletDto(wallet, policyService.getActivePolicy());
    }

    /**
     * Returns the caller's wallet summary, auto-initializing with welcome bonus on first visit.
     */
    @Transactional
    public WalletDto getWallet(Long userId) {
        Wallet wallet = ensureWalletWithWelcomeBonus(userId);
        return toWalletDto(wallet, policyService.getActivePolicy());
    }

    /**
     * Returns paginated immutable ledger entries for the caller's wallet.
     */
    @Transactional
    public Page<LedgerEntryDto> getLedger(Long userId, LedgerEntryType entryType, int page, int size) {
        Wallet wallet = ensureWalletWithWelcomeBonus(userId);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<LedgerEntry> entries = entryType != null
                ? ledgerRepository.findByWalletIdAndEntryTypeOrderByCreatedAtDesc(wallet.getId(), entryType, pageable)
                : ledgerRepository.findByWalletIdOrderByCreatedAtDesc(wallet.getId(), pageable);
        return entries.map(this::toLedgerDto);
    }

    /**
     * Previews credit cost for a skill offer and session duration against the user's current balance.
     */
    @Transactional
    public CreditEstimateDto estimateCost(Long userId, Long offerId, int minutes) {
        if (minutes < 15 || minutes > 180) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Session duration must be between 15 and 180 minutes");
        }
        Wallet wallet = ensureWalletWithWelcomeBonus(userId);
        CreditPolicy policy = policyService.getActivePolicy();

        SkillCatalogPort.OfferSnapshot offer = skillCatalogPort.getOffer(offerId)
                .orElse(null);
        BigDecimal rate = offer != null && offer.creditRatePerHour() != null
                ? offer.creditRatePerHour()
                : policy.getBaseRatePerHour();
        BigDecimal cost = policyService.calculateCost(rate, minutes);

        return new CreditEstimateDto(
                offerId,
                offer != null ? offer.title() : "Skill Offer #" + offerId,
                minutes,
                rate.setScale(2, RoundingMode.HALF_UP),
                cost,
                offer != null && offer.isVerified(),
                wallet.getBalance(),
                !wallet.isFrozen() && wallet.getBalance().compareTo(cost) >= 0
        );
    }

    /**
     * Checks whether a user wallet is active (not frozen) and holds at least {@code requiredAmount}.
     */
    @Transactional
    public InternalBalanceCheckResponse checkBalance(Long userId, BigDecimal requiredAmount) {
        Wallet wallet = ensureWalletWithWelcomeBonus(userId);
        BigDecimal req = normalizeAmount(requiredAmount);
        boolean sufficient = !wallet.isFrozen() && wallet.getBalance().compareTo(req) >= 0;
        return new InternalBalanceCheckResponse(userId, wallet.getBalance(), wallet.isFrozen(), sufficient);
    }

    /**
     * Places learner credits into idempotent escrow when an exchange request is accepted.
     */
    @Transactional
    public EscrowOperationResponse holdEscrow(InternalHoldRequest req) {
        Escrow existing = escrowRepository.findByRequestId(req.requestId()).orElse(null);
        if (existing != null) {
            return new EscrowOperationResponse(
                    existing.getId(), existing.getRequestId(), existing.getSessionId(),
                    existing.getStatus(), existing.getAmount(), existing.getSettledAmount(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    existing.getCreatedAt()
            );
        }

        Wallet learnerWallet = ensureWalletWithWelcomeBonus(req.learnerId());
        Wallet teacherWallet = ensureWalletWithWelcomeBonus(req.teacherId());

        if (learnerWallet.isFrozen()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Learner wallet is currently frozen");
        }

        BigDecimal holdAmount = normalizeAmount(req.amount());
        if (learnerWallet.getBalance().compareTo(holdAmount) < 0) {
            emitLowBalanceIfNeeded(learnerWallet, holdAmount);
            throw new BusinessException(
                    ErrorCode.INSUFFICIENT_CREDITS,
                    String.format("Insufficient credits: need %.2f Cr, available %.2f Cr",
                            holdAmount, learnerWallet.getBalance())
            );
        }

        Instant now = Instant.now();
        if (holdAmount.compareTo(BigDecimal.ZERO) > 0) {
            learnerWallet.setBalance(learnerWallet.getBalance().subtract(holdAmount));
            learnerWallet.setEscrowHeld(learnerWallet.getEscrowHeld().add(holdAmount));
            learnerWallet.setUpdatedAt(now);
            walletRepository.save(learnerWallet);

            appendLedger(
                    learnerWallet,
                    LedgerEntryType.ESCROW_HOLD,
                    holdAmount.negate(),
                    "EXCHANGE_REQUEST",
                    req.requestId(),
                    req.teacherId(),
                    "hold:" + req.requestId(),
                    "Escrow hold for exchange request #" + req.requestId(),
                    now
            );
        }

        Escrow escrow = new Escrow();
        escrow.setRequestId(req.requestId());
        escrow.setSessionId(req.sessionId());
        escrow.setPayerWalletId(learnerWallet.getId());
        escrow.setPayeeWalletId(teacherWallet.getId());
        escrow.setOfferId(req.offerId());
        escrow.setBookedMinutes(req.bookedMinutes());
        escrow.setOfferRatePerHour(normalizeAmount(req.offerRatePerHour()));
        escrow.setOfferVerified(req.offerVerified());
        escrow.setAmount(holdAmount);
        escrow.setStatus(EscrowStatus.HELD);
        escrow.setCreatedAt(now);
        Escrow saved = escrowRepository.save(escrow);

        outboxRepository.save(outboxEventFactory.create(
                "Escrow",
                String.valueOf(saved.getId()),
                EventTopics.CREDIT_ESCROW_HELD,
                "credit-service",
                Map.of(
                        "escrowId", saved.getId(),
                        "requestId", req.requestId(),
                        "learnerId", req.learnerId(),
                        "teacherId", req.teacherId(),
                        "amount", holdAmount
                )
        ));

        emitLowBalanceIfNeeded(learnerWallet, BigDecimal.ZERO);

        return new EscrowOperationResponse(
                saved.getId(), saved.getRequestId(), saved.getSessionId(),
                saved.getStatus(), saved.getAmount(), null,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                now
        );
    }

    /**
     * Releases escrowed credits back to the learner on cancellation and applies optional late-cancel penalty.
     */
    @Transactional
    public EscrowOperationResponse releaseEscrow(InternalReleaseRequest req) {
        Escrow escrow = escrowRepository.findByRequestId(req.requestId())
                .orElseThrow(() -> BusinessException.notFound("Escrow not found for request #" + req.requestId()));

        if (escrow.getStatus() != EscrowStatus.HELD) {
            return new EscrowOperationResponse(
                    escrow.getId(), escrow.getRequestId(), escrow.getSessionId(),
                    escrow.getStatus(), escrow.getAmount(), escrow.getSettledAmount(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    escrow.getStatus() == EscrowStatus.REFUNDED ? escrow.getAmount() : BigDecimal.ZERO,
                    escrow.getSettledAt() != null ? escrow.getSettledAt() : escrow.getCreatedAt()
            );
        }

        Instant now = Instant.now();
        Wallet learnerWallet = loadWalletById(escrow.getPayerWalletId());
        Wallet teacherWallet = loadWalletById(escrow.getPayeeWalletId());
        BigDecimal releaseAmount = escrow.getAmount();

        if (releaseAmount.compareTo(BigDecimal.ZERO) > 0) {
            learnerWallet.setEscrowHeld(learnerWallet.getEscrowHeld().subtract(releaseAmount).max(BigDecimal.ZERO));
            learnerWallet.setBalance(learnerWallet.getBalance().add(releaseAmount));
            learnerWallet.setUpdatedAt(now);
            walletRepository.save(learnerWallet);

            appendLedger(
                    learnerWallet,
                    LedgerEntryType.ESCROW_RELEASE,
                    releaseAmount,
                    "EXCHANGE_REQUEST",
                    escrow.getRequestId(),
                    teacherWallet.getUserId(),
                    "release:" + escrow.getRequestId(),
                    "Escrow released for cancelled request #" + escrow.getRequestId(),
                    now
            );
        }

        if (req.lateCancellation()) {
            CreditPolicy policy = policyService.getActivePolicy();
            Wallet penalizeWallet = req.teacherCancelled() ? teacherWallet : learnerWallet;
            BigDecimal penaltyBase = req.teacherCancelled()
                    ? policy.getNoShowPenalty()
                    : policy.getCancellationPenalty();
            applyPenaltyIfPositive(
                    penalizeWallet,
                    penaltyBase,
                    "EXCHANGE_REQUEST",
                    escrow.getRequestId(),
                    "late-cancel:" + escrow.getRequestId() + ":" + penalizeWallet.getUserId(),
                    "Late cancellation penalty (<2h) on request #" + escrow.getRequestId(),
                    now
            );
        }

        escrow.setStatus(EscrowStatus.REFUNDED);
        escrow.setSettledAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        escrow.setSettledAt(now);
        escrowRepository.save(escrow);

        outboxRepository.save(outboxEventFactory.create(
                "Escrow",
                String.valueOf(escrow.getId()),
                EventTopics.CREDIT_REFUNDED,
                "credit-service",
                Map.of(
                        "escrowId", escrow.getId(),
                        "requestId", escrow.getRequestId(),
                        "learnerId", learnerWallet.getUserId(),
                        "refundedAmount", releaseAmount
                )
        ));

        return new EscrowOperationResponse(
                escrow.getId(), escrow.getRequestId(), escrow.getSessionId(),
                escrow.getStatus(), escrow.getAmount(), escrow.getSettledAmount(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                releaseAmount, now
        );
    }

    /**
     * Executes Section 14.4 rating-weighted settlement on session completion, enforcing 15-min floor,
     * monthly earn cap, 3x/30d pair limit, quality/verified bonuses, and over-hold refund.
     */
    @Transactional
    public EscrowOperationResponse settleSession(InternalSettleRequest req) {
        Escrow escrow = escrowRepository.findBySessionId(req.sessionId())
                .or(() -> escrowRepository.findByRequestId(req.requestId()))
                .orElseThrow(() -> BusinessException.notFound("Escrow not found for session #" + req.sessionId()));

        if (escrow.getStatus() == EscrowStatus.SETTLED || escrow.getStatus() == EscrowStatus.REFUNDED) {
            return new EscrowOperationResponse(
                    escrow.getId(), escrow.getRequestId(), escrow.getSessionId(),
                    escrow.getStatus(), escrow.getAmount(), escrow.getSettledAmount(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    escrow.getSettledAt() != null ? escrow.getSettledAt() : escrow.getCreatedAt()
            );
        }

        escrow.setSessionId(req.sessionId());
        Instant now = Instant.now();
        CreditPolicy policy = policyService.getActivePolicy();
        Wallet learnerWallet = loadWalletById(escrow.getPayerWalletId());
        Wallet teacherWallet = loadWalletById(escrow.getPayeeWalletId());

        // 1. Zero-credit swap or < 15 effective minutes -> refund full hold cleanly
        if (escrow.getAmount().compareTo(BigDecimal.ZERO) == 0
                || req.effectiveMinutes() < properties.getMinBillableMinutes()) {
            return refundToLearnerAndMarkSettled(
                    escrow, learnerWallet, teacherWallet, req.sessionId(),
                    req.effectiveMinutes() < properties.getMinBillableMinutes()
                            ? "Below 15m minimum billable session; escrow refunded"
                            : "Zero-credit skill swap completed",
                    now
            );
        }

        // 2. Anti-farming 3x per 30 days pair limit
        long recentPairCount = escrowRepository.countByPayerWalletIdAndPayeeWalletIdAndStatusAndSettledAtAfter(
                learnerWallet.getId(),
                teacherWallet.getId(),
                EscrowStatus.SETTLED,
                now.minus(30, ChronoUnit.DAYS)
        );
        if (recentPairCount >= properties.getPairLimitPer30Days()) {
            log.warn("Pair earn limit reached between learner={} and teacher={}; settling at 0 Cr",
                    learnerWallet.getUserId(), teacherWallet.getUserId());
            return refundToLearnerAndMarkSettled(
                    escrow, learnerWallet, teacherWallet, req.sessionId(),
                    "30-day peer pair earn limit reached; escrow refunded",
                    now
            );
        }

        int billableMinutes = Math.min(Math.max(req.effectiveMinutes(), properties.getMinBillableMinutes()), escrow.getBookedMinutes());
        BigDecimal rate = req.hourlyRateOverride() != null ? req.hourlyRateOverride() : escrow.getOfferRatePerHour();
        boolean verified = req.offerVerifiedOverride() != null ? req.offerVerifiedOverride() : escrow.isOfferVerified();

        BigDecimal base = policyService.calculateCost(rate, billableMinutes).min(escrow.getAmount());
        BigDecimal qualityMult = policyService.resolveQualityMultiplier(policy, req.latestRating());
        BigDecimal verifiedMult = policyService.resolveVerifiedMultiplier(policy, verified);
        BigDecimal rawEarn = base.multiply(qualityMult).multiply(verifiedMult).setScale(2, RoundingMode.HALF_UP);

        BigDecimal earnedMonth = ledgerRepository.sumByWalletAndTypesSince(
                teacherWallet.getId(), MONTHLY_EARN_TYPES, startOfCurrentUtcMonth(now));
        BigDecimal capRemaining = policy.getMonthlyEarnCap().subtract(earnedMonth).max(BigDecimal.ZERO);
        BigDecimal actualEarn = rawEarn.min(capRemaining).setScale(2, RoundingMode.HALF_UP);

        // Learner accounting: release held escrow, spend base, refund any excess
        BigDecimal held = escrow.getAmount();
        BigDecimal learnerRefund = held.subtract(base).max(BigDecimal.ZERO);
        learnerWallet.setEscrowHeld(learnerWallet.getEscrowHeld().subtract(held).max(BigDecimal.ZERO));
        learnerWallet.setBalance(learnerWallet.getBalance().add(learnerRefund));
        learnerWallet.setLifetimeSpent(learnerWallet.getLifetimeSpent().add(base));
        learnerWallet.setUpdatedAt(now);
        walletRepository.save(learnerWallet);

        appendLedger(
                learnerWallet,
                LedgerEntryType.ESCROW_RELEASE,
                held,
                "SESSION",
                req.sessionId(),
                teacherWallet.getUserId(),
                "settle:release:" + req.sessionId(),
                "Escrow released for session #" + req.sessionId(),
                now
        );
        appendLedger(
                learnerWallet,
                LedgerEntryType.LEARN_SPEND,
                base.negate(),
                "SESSION",
                req.sessionId(),
                teacherWallet.getUserId(),
                "settle:spend:" + req.sessionId(),
                String.format("Session #%d (%d min @ %.2f Cr/hr)", req.sessionId(), billableMinutes, rate),
                now
        );

        // Teacher accounting: base teach earn + quality/verified bonus (if positive)
        BigDecimal teacherBasePart = actualEarn.min(base);
        BigDecimal bonusPart = actualEarn.subtract(teacherBasePart).max(BigDecimal.ZERO);

        if (actualEarn.compareTo(BigDecimal.ZERO) > 0) {
            teacherWallet.setBalance(teacherWallet.getBalance().add(actualEarn));
            teacherWallet.setLifetimeEarned(teacherWallet.getLifetimeEarned().add(actualEarn));
            teacherWallet.setUpdatedAt(now);
            walletRepository.save(teacherWallet);

            if (teacherBasePart.compareTo(BigDecimal.ZERO) > 0) {
                appendLedger(
                        teacherWallet,
                        LedgerEntryType.TEACH_EARN,
                        teacherBasePart,
                        "SESSION",
                        req.sessionId(),
                        learnerWallet.getUserId(),
                        "settle:earn:" + req.sessionId(),
                        String.format("Taught session #%d (%d min)", req.sessionId(), billableMinutes),
                        now
                );
            }
            if (bonusPart.compareTo(BigDecimal.ZERO) > 0) {
                appendLedger(
                        teacherWallet,
                        LedgerEntryType.QUALITY_BONUS,
                        bonusPart,
                        "SESSION",
                        req.sessionId(),
                        learnerWallet.getUserId(),
                        "settle:bonus:" + req.sessionId(),
                        String.format("Quality/verified bonus for session #%d", req.sessionId()),
                        now
                );
            }
        }

        escrow.setStatus(EscrowStatus.SETTLED);
        escrow.setSettledAmount(actualEarn);
        escrow.setSettledAt(now);
        escrowRepository.save(escrow);

        outboxRepository.save(outboxEventFactory.create(
                "Escrow",
                String.valueOf(escrow.getId()),
                EventTopics.CREDIT_SETTLED,
                "credit-service",
                new DomainPayloads.CreditSettledPayload(
                        req.sessionId(),
                        teacherWallet.getUserId(),
                        learnerWallet.getUserId(),
                        teacherBasePart,
                        bonusPart
                )
        ));

        return new EscrowOperationResponse(
                escrow.getId(), escrow.getRequestId(), escrow.getSessionId(),
                escrow.getStatus(), held, actualEarn, bonusPart, learnerRefund, now
        );
    }

    /**
     * Refunds held escrow on session no-show and applies the configured no-show penalty to the absent party.
     */
    @Transactional
    public EscrowOperationResponse refundNoShow(InternalRefundRequest req) {
        Escrow escrow = escrowRepository.findBySessionId(req.sessionId())
                .or(() -> req.requestId() != null ? escrowRepository.findByRequestId(req.requestId()) : java.util.Optional.empty())
                .orElseThrow(() -> BusinessException.notFound("Escrow not found for session #" + req.sessionId()));

        if (escrow.getStatus() != EscrowStatus.HELD) {
            return new EscrowOperationResponse(
                    escrow.getId(), escrow.getRequestId(), escrow.getSessionId(),
                    escrow.getStatus(), escrow.getAmount(), escrow.getSettledAmount(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    escrow.getStatus() == EscrowStatus.REFUNDED ? escrow.getAmount() : BigDecimal.ZERO,
                    escrow.getSettledAt() != null ? escrow.getSettledAt() : escrow.getCreatedAt()
            );
        }

        escrow.setSessionId(req.sessionId());
        Instant now = Instant.now();
        CreditPolicy policy = policyService.getActivePolicy();
        Wallet learnerWallet = loadWalletById(escrow.getPayerWalletId());
        Wallet absentWallet = ensureWalletWithWelcomeBonus(req.absentUserId());
        BigDecimal refund = escrow.getAmount();

        if (refund.compareTo(BigDecimal.ZERO) > 0) {
            learnerWallet.setEscrowHeld(learnerWallet.getEscrowHeld().subtract(refund).max(BigDecimal.ZERO));
            learnerWallet.setBalance(learnerWallet.getBalance().add(refund));
            learnerWallet.setUpdatedAt(now);
            walletRepository.save(learnerWallet);

            appendLedger(
                    learnerWallet,
                    LedgerEntryType.ESCROW_RELEASE,
                    refund,
                    "SESSION",
                    req.sessionId(),
                    req.absentUserId(),
                    "noshow:refund:" + req.sessionId(),
                    "Full escrow refunded after peer no-show on session #" + req.sessionId(),
                    now
            );
        }

        applyPenaltyIfPositive(
                absentWallet,
                policy.getNoShowPenalty(),
                "SESSION",
                req.sessionId(),
                "noshow:penalty:" + req.sessionId() + ":" + req.absentUserId(),
                "No-show penalty on session #" + req.sessionId(),
                now
        );

        escrow.setStatus(EscrowStatus.REFUNDED);
        escrow.setSettledAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        escrow.setSettledAt(now);
        escrowRepository.save(escrow);

        outboxRepository.save(outboxEventFactory.create(
                "Escrow",
                String.valueOf(escrow.getId()),
                EventTopics.CREDIT_REFUNDED,
                "credit-service",
                Map.of(
                        "escrowId", escrow.getId(),
                        "sessionId", req.sessionId(),
                        "learnerId", learnerWallet.getUserId(),
                        "absentUserId", req.absentUserId(),
                        "refundedAmount", refund
                )
        ));

        return new EscrowOperationResponse(
                escrow.getId(), escrow.getRequestId(), escrow.getSessionId(),
                escrow.getStatus(), escrow.getAmount(), escrow.getSettledAmount(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                refund, now
        );
    }

    /**
     * Verifies the wallet balance invariant ({@code SUM(ledger_entries.amount) == wallet.balance}).
     */
    @Transactional(readOnly = true)
    public boolean verifyWalletInvariant(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> BusinessException.notFound("Wallet not found for user #" + userId));
        BigDecimal ledgerSum = normalizeAmount(ledgerRepository.sumNetByWalletId(wallet.getId()));
        return wallet.getBalance().compareTo(ledgerSum) == 0;
    }

    /**
     * Reconciles every wallet's stored balance against its immutable ledger entries (Section 14.5).
     */
    @Transactional(readOnly = true)
    public ReconciliationReport reconcileAllWallets() {
        List<Wallet> wallets = walletRepository.findAll();
        int mismatches = 0;
        for (Wallet wallet : wallets) {
            BigDecimal ledgerSum = normalizeAmount(ledgerRepository.sumNetByWalletId(wallet.getId()));
            if (normalizeAmount(wallet.getBalance()).compareTo(ledgerSum) != 0) {
                mismatches++;
                log.error("Credit ledger drift detected for userId={} walletId={}: walletBalance={} ledgerSum={}",
                        wallet.getUserId(), wallet.getId(), wallet.getBalance(), ledgerSum);
            }
        }
        return new ReconciliationReport(wallets.size(), mismatches);
    }

    /**
     * Applies Section 14.2 monthly decay (default 5%) on excess balance above 100 Cr, idempotent per UTC month.
     */
    @Transactional
    public int applyMonthlyDecay() {
        CreditPolicy policy = policyService.getActivePolicy();
        BigDecimal decayPct = normalizeAmount(policy.getMonthlyDecayPercent());
        if (decayPct.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        BigDecimal threshold = new BigDecimal("100.00");
        BigDecimal hundred = new BigDecimal("100");
        Instant now = Instant.now();
        String monthKey = YearMonth.now(ZoneOffset.UTC).toString();
        int decayedCount = 0;

        for (Wallet wallet : walletRepository.findAll()) {
            BigDecimal balance = normalizeAmount(wallet.getBalance());
            if (balance.compareTo(threshold) <= 0) {
                continue;
            }
            String idempotencyKey = "decay:" + monthKey + ":" + wallet.getId();
            if (ledgerRepository.existsByIdempotencyKey(idempotencyKey)) {
                continue;
            }
            BigDecimal excess = balance.subtract(threshold);
            BigDecimal decayAmount = excess.multiply(decayPct).divide(hundred, 2, RoundingMode.HALF_UP);
            if (decayAmount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            wallet.setBalance(balance.subtract(decayAmount));
            wallet.setLifetimeSpent(wallet.getLifetimeSpent().add(decayAmount));
            wallet.setUpdatedAt(now);
            walletRepository.save(wallet);

            appendLedger(
                    wallet,
                    LedgerEntryType.DECAY,
                    decayAmount.negate(),
                    "MONTHLY_DECAY",
                    wallet.getId(),
                    null,
                    idempotencyKey,
                    "Monthly balance decay (" + decayPct + "% on excess above 100 Cr for " + monthKey + ")",
                    now
            );
            decayedCount++;
        }
        return decayedCount;
    }

    /**
     * Awards a 5-star review quality bonus post-settlement if one was not already applied at settlement time.
     */
    @Transactional
    public BigDecimal applyReviewQualityAdjustment(Long sessionId, Long teacherId, Integer rating) {
        if (sessionId == null || teacherId == null || rating == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Escrow escrow = escrowRepository.findBySessionId(sessionId).orElse(null);
        if (escrow == null || escrow.getStatus() != EscrowStatus.SETTLED
                || escrow.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        Wallet teacherWallet = loadWalletById(escrow.getPayeeWalletId());
        if (!teacherId.equals(teacherWallet.getUserId())) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (ledgerRepository.existsByIdempotencyKey("review:bonus:" + sessionId)) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        CreditPolicy policy = policyService.getActivePolicy();
        BigDecimal qualityMult = policyService.resolveQualityMultiplier(policy, rating);
        BigDecimal verifiedMult = policyService.resolveVerifiedMultiplier(policy, escrow.isOfferVerified());

        Instant now = Instant.now();
        BigDecimal base = policyService.calculateCost(escrow.getOfferRatePerHour(), escrow.getBookedMinutes())
                .min(escrow.getAmount());
        BigDecimal targetTotal = base.multiply(qualityMult).multiply(verifiedMult).setScale(2, RoundingMode.HALF_UP);
        BigDecimal alreadySettled = normalizeAmount(escrow.getSettledAmount());
        BigDecimal rawBonus = targetTotal.subtract(alreadySettled).max(BigDecimal.ZERO);
        if (rawBonus.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal earnedMonth = ledgerRepository.sumByWalletAndTypesSince(
                teacherWallet.getId(), MONTHLY_EARN_TYPES, startOfCurrentUtcMonth(now));
        BigDecimal capRemaining = policy.getMonthlyEarnCap().subtract(earnedMonth).max(BigDecimal.ZERO);
        BigDecimal actualBonus = rawBonus.min(capRemaining).setScale(2, RoundingMode.HALF_UP);
        if (actualBonus.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        Wallet learnerWallet = loadWalletById(escrow.getPayerWalletId());
        teacherWallet.setBalance(teacherWallet.getBalance().add(actualBonus));
        teacherWallet.setLifetimeEarned(teacherWallet.getLifetimeEarned().add(actualBonus));
        teacherWallet.setUpdatedAt(now);
        walletRepository.save(teacherWallet);

        escrow.setSettledAmount(alreadySettled.add(actualBonus));
        escrowRepository.save(escrow);

        appendLedger(
                teacherWallet,
                LedgerEntryType.QUALITY_BONUS,
                actualBonus,
                "SESSION",
                sessionId,
                learnerWallet.getUserId(),
                "review:bonus:" + sessionId,
                "Post-session 5-star review quality bonus for session #" + sessionId,
                now
        );
        return actualBonus;
    }

    /**
     * Summary returned by scheduled wallet-vs-ledger reconciliation.
     */
    public record ReconciliationReport(int checkedWallets, int mismatchCount) {
    }

    /**
     * Package-shared helper ensuring a user has a wallet initialized with the v1 welcome bonus.
     */
    @Transactional
    public Wallet ensureWalletWithWelcomeBonus(Long userId) {
        Wallet existing = walletRepository.findByUserId(userId).orElse(null);
        if (existing != null) {
            return existing;
        }
        CreditPolicy policy = policyService.getActivePolicy();
        Instant now = Instant.now();
        BigDecimal bonus = normalizeAmount(policy.getWelcomeBonus());

        Wallet wallet = new Wallet();
        wallet.setUserId(userId);
        wallet.setTenantId(properties.getDefaultTenantId());
        wallet.setBalance(bonus);
        wallet.setEscrowHeld(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        wallet.setLifetimeEarned(bonus);
        wallet.setLifetimeSpent(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        wallet.setFrozen(false);
        wallet.setCreatedAt(now);
        wallet.setUpdatedAt(now);
        Wallet saved = walletRepository.save(wallet);

        appendLedger(
                saved,
                LedgerEntryType.WELCOME_BONUS,
                bonus,
                "USER",
                userId,
                null,
                "welcome:" + userId,
                "Campus onboarding welcome bonus credits",
                now
        );
        return saved;
    }

    /**
     * Appends an immutable ledger row atomically within the caller's transaction.
     */
    public LedgerEntry appendLedger(
            Wallet wallet,
            LedgerEntryType type,
            BigDecimal amount,
            String relatedType,
            Long relatedId,
            Long counterpartyUserId,
            String idempotencyKey,
            String description,
            Instant timestamp
    ) {
        LedgerEntry existing = ledgerRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            return existing;
        }
        LedgerEntry entry = new LedgerEntry();
        entry.setWalletId(wallet.getId());
        entry.setEntryType(type);
        entry.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        entry.setBalanceAfter(wallet.getBalance().setScale(2, RoundingMode.HALF_UP));
        entry.setEscrowAfter(wallet.getEscrowHeld().setScale(2, RoundingMode.HALF_UP));
        entry.setRelatedType(relatedType);
        entry.setRelatedId(relatedId);
        entry.setCounterpartyUserId(counterpartyUserId);
        entry.setIdempotencyKey(idempotencyKey);
        entry.setDescription(description);
        entry.setCreatedAt(timestamp);
        return ledgerRepository.save(entry);
    }

    private EscrowOperationResponse refundToLearnerAndMarkSettled(
            Escrow escrow,
            Wallet learnerWallet,
            Wallet teacherWallet,
            Long sessionId,
            String reason,
            Instant now
    ) {
        BigDecimal held = escrow.getAmount();
        if (held.compareTo(BigDecimal.ZERO) > 0) {
            learnerWallet.setEscrowHeld(learnerWallet.getEscrowHeld().subtract(held).max(BigDecimal.ZERO));
            learnerWallet.setBalance(learnerWallet.getBalance().add(held));
            learnerWallet.setUpdatedAt(now);
            walletRepository.save(learnerWallet);

            appendLedger(
                    learnerWallet,
                    LedgerEntryType.ESCROW_RELEASE,
                    held,
                    "SESSION",
                    sessionId,
                    teacherWallet.getUserId(),
                    "settle:refund:" + sessionId,
                    reason,
                    now
            );
        }

        escrow.setStatus(EscrowStatus.SETTLED);
        escrow.setSettledAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        escrow.setSettledAt(now);
        escrowRepository.save(escrow);

        outboxRepository.save(outboxEventFactory.create(
                "Escrow",
                String.valueOf(escrow.getId()),
                EventTopics.CREDIT_REFUNDED,
                "credit-service",
                Map.of(
                        "escrowId", escrow.getId(),
                        "sessionId", sessionId,
                        "learnerId", learnerWallet.getUserId(),
                        "refundedAmount", held,
                        "reason", reason
                )
        ));

        return new EscrowOperationResponse(
                escrow.getId(), escrow.getRequestId(), sessionId,
                escrow.getStatus(), held, escrow.getSettledAmount(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                held, now
        );
    }

    private void applyPenaltyIfPositive(
            Wallet targetWallet,
            BigDecimal rawPenalty,
            String relatedType,
            Long relatedId,
            String idempotencyKey,
            String description,
            Instant now
    ) {
        if (ledgerRepository.existsByIdempotencyKey(idempotencyKey)) {
            return;
        }
        BigDecimal penalty = normalizeAmount(rawPenalty).min(targetWallet.getBalance());
        if (penalty.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        targetWallet.setBalance(targetWallet.getBalance().subtract(penalty));
        targetWallet.setLifetimeSpent(targetWallet.getLifetimeSpent().add(penalty));
        targetWallet.setUpdatedAt(now);
        walletRepository.save(targetWallet);

        appendLedger(
                targetWallet,
                LedgerEntryType.PENALTY,
                penalty.negate(),
                relatedType,
                relatedId,
                null,
                idempotencyKey,
                description,
                now
        );
    }

    private void emitLowBalanceIfNeeded(Wallet wallet, BigDecimal attemptedHold) {
        if (wallet.getBalance().compareTo(properties.getLowBalanceThreshold()) < 0
                || attemptedHold.compareTo(wallet.getBalance()) > 0) {
            outboxRepository.save(outboxEventFactory.create(
                    "Wallet",
                    String.valueOf(wallet.getId()),
                    EventTopics.CREDIT_LOW_BALANCE,
                    "credit-service",
                    Map.of(
                            "userId", wallet.getUserId(),
                            "balance", wallet.getBalance(),
                            "attemptedAmount", attemptedHold
                    )
            ));
        }
    }

    private Wallet loadWalletById(Long walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> BusinessException.notFound("Wallet not found: " + walletId));
    }

    private WalletDto toWalletDto(Wallet wallet, CreditPolicy policy) {
        Instant monthStart = startOfCurrentUtcMonth(Instant.now());
        BigDecimal earnedThisMonth = normalizeAmount(
                ledgerRepository.sumByWalletAndTypesSince(wallet.getId(), MONTHLY_EARN_TYPES, monthStart));
        return new WalletDto(
                wallet.getUserId(),
                normalizeAmount(wallet.getBalance()),
                normalizeAmount(wallet.getEscrowHeld()),
                normalizeAmount(wallet.getLifetimeEarned()),
                normalizeAmount(wallet.getLifetimeSpent()),
                earnedThisMonth,
                normalizeAmount(policy.getMonthlyEarnCap()),
                wallet.isFrozen(),
                wallet.getUpdatedAt()
        );
    }

    private LedgerEntryDto toLedgerDto(LedgerEntry entry) {
        return new LedgerEntryDto(
                entry.getId(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getEscrowAfter(),
                entry.getRelatedType(),
                entry.getRelatedId(),
                entry.getCounterpartyUserId(),
                entry.getDescription(),
                entry.getCreatedAt()
        );
    }

    private Instant startOfCurrentUtcMonth(Instant now) {
        return ZonedDateTime.ofInstant(now, ZoneOffset.UTC)
                .withDayOfMonth(1)
                .truncatedTo(ChronoUnit.DAYS)
                .toInstant();
    }

    private BigDecimal normalizeAmount(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
