package com.educhain.credit.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.credit.client.SessionGatewayPort;
import com.educhain.credit.client.UserGatewayPort;
import com.educhain.credit.config.CreditProperties;
import com.educhain.credit.dto.AdminCreditAdjustmentRequest;
import com.educhain.credit.dto.CollegeCreditGrantDto;
import com.educhain.credit.dto.CreateCreditPolicyRequest;
import com.educhain.credit.dto.CreateGrantRequest;
import com.educhain.credit.dto.CreditDisputeDto;
import com.educhain.credit.dto.GrantDecisionRequest;
import com.educhain.credit.dto.RedemptionDecisionRequest;
import com.educhain.credit.dto.ResolveDisputeRequest;
import com.educhain.credit.dto.RewardCatalogItemDto;
import com.educhain.credit.dto.RewardRedemptionDto;
import com.educhain.credit.dto.SaveRewardCatalogRequest;
import com.educhain.credit.dto.WalletDto;
import com.educhain.credit.entity.CollegeCreditGrant;
import com.educhain.credit.entity.CreditDispute;
import com.educhain.credit.entity.CreditPolicy;
import com.educhain.credit.entity.DisputeStatus;
import com.educhain.credit.entity.GrantStatus;
import com.educhain.credit.entity.LedgerEntryType;
import com.educhain.credit.entity.RedemptionStatus;
import com.educhain.credit.entity.RewardCatalogItem;
import com.educhain.credit.entity.RewardRedemption;
import com.educhain.credit.entity.Wallet;
import com.educhain.credit.repository.CollegeCreditGrantRepository;
import com.educhain.credit.repository.CreditDisputeRepository;
import com.educhain.credit.repository.CreditPolicyRepository;
import com.educhain.credit.repository.OutboxEventRepository;
import com.educhain.credit.repository.RewardCatalogRepository;
import com.educhain.credit.repository.RewardRedemptionRepository;
import com.educhain.credit.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Faculty Admin governance operations: policies, grants, reward catalog/redemptions, disputes, and wallet adjustments.
 */
@Service
@RequiredArgsConstructor
public class AdminCreditService {

    private final CreditPolicyRepository policyRepository;
    private final CollegeCreditGrantRepository grantRepository;
    private final RewardCatalogRepository rewardCatalogRepository;
    private final RewardRedemptionRepository redemptionRepository;
    private final CreditDisputeRepository disputeRepository;
    private final WalletRepository walletRepository;
    private final OutboxEventRepository outboxRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final CreditLedgerService ledgerService;
    private final CreditRewardService rewardService;
    private final CreditDisputeService disputeService;
    private final LeaderboardService leaderboardService;
    private final UserGatewayPort userGateway;
    private final SessionGatewayPort sessionGateway;
    private final CreditProperties properties;

    @Transactional(readOnly = true)
    public List<CreateCreditPolicyRequest.PolicyDto> listPolicies() {
        return policyRepository.findAll().stream()
                .map(this::toPolicyDto)
                .toList();
    }

    @Transactional
    public CreateCreditPolicyRequest.PolicyDto createPolicyVersion(CreateCreditPolicyRequest req) {
        if (req.minRate().compareTo(req.maxRate()) > 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "minRate cannot exceed maxRate");
        }
        CreditPolicy current = policyRepository.findFirstByActiveTrueOrderByVersionDesc().orElse(null);
        int nextVersion = policyRepository.findTopByOrderByVersionDesc()
                .map(p -> p.getVersion() + 1)
                .orElse(1);
        if (current != null) {
            current.setActive(false);
            policyRepository.save(current);
        }

        Instant now = Instant.now();
        CreditPolicy policy = new CreditPolicy();
        policy.setVersion(nextVersion);
        policy.setEffectiveFrom(now);
        policy.setWelcomeBonus(req.welcomeBonus().setScale(2, RoundingMode.HALF_UP));
        policy.setBaseRatePerHour(req.baseRatePerHour().setScale(2, RoundingMode.HALF_UP));
        policy.setMinRate(req.minRate().setScale(2, RoundingMode.HALF_UP));
        policy.setMaxRate(req.maxRate().setScale(2, RoundingMode.HALF_UP));
        policy.setQualityMultiplierJson(current != null
                ? current.getQualityMultiplierJson()
                : "{\"highThreshold\":4.5,\"highMult\":1.10,\"midThreshold\":4.0,\"midMult\":1.00,\"lowThreshold\":3.0,\"lowMult\":0.80}");
        policy.setVerifiedBonusPercent(req.verifiedBonusPercent().setScale(2, RoundingMode.HALF_UP));
        policy.setMonthlyEarnCap(req.monthlyEarnCap().setScale(2, RoundingMode.HALF_UP));
        policy.setMonthlyDecayPercent(req.monthlyDecayPercent().setScale(2, RoundingMode.HALF_UP));
        policy.setCancellationPenalty(req.cancellationPenalty().setScale(2, RoundingMode.HALF_UP));
        policy.setNoShowPenalty(req.noShowPenalty().setScale(2, RoundingMode.HALF_UP));
        policy.setActive(true);
        policy.setCreatedAt(now);
        return toPolicyDto(policyRepository.save(policy));
    }

    @Transactional
    public WalletDto adjustWallet(Long adminId, AdminCreditAdjustmentRequest req) {
        BigDecimal delta = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Adjustment amount must be non-zero");
        }

        Wallet wallet = ledgerService.ensureWalletWithWelcomeBonus(req.userId());
        BigDecimal nextBalance = wallet.getBalance().add(delta);
        if (nextBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Adjustment would result in negative balance");
        }

        Instant now = Instant.now();
        wallet.setBalance(nextBalance);
        if (delta.compareTo(BigDecimal.ZERO) > 0) {
            wallet.setLifetimeEarned(wallet.getLifetimeEarned().add(delta));
        } else {
            wallet.setLifetimeSpent(wallet.getLifetimeSpent().add(delta.abs()));
        }
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        ledgerService.appendLedger(
                wallet,
                LedgerEntryType.ADMIN_ADJUST,
                delta,
                "ADMIN_ADJUSTMENT",
                adminId,
                adminId,
                "admin-adj:" + UUID.randomUUID(),
                req.reason().trim(),
                now
        );

        return ledgerService.getWallet(req.userId());
    }

    @Transactional
    public WalletDto setWalletFrozen(Long userId, boolean frozen) {
        Wallet wallet = ledgerService.ensureWalletWithWelcomeBonus(userId);
        wallet.setFrozen(frozen);
        wallet.setUpdatedAt(Instant.now());
        walletRepository.save(wallet);
        return ledgerService.getWallet(userId);
    }

    @Transactional(readOnly = true)
    public List<CollegeCreditGrantDto> listGrants(GrantStatus status) {
        List<CollegeCreditGrant> rows = status != null
                ? grantRepository.findByStatusOrderByCreatedAtDesc(status)
                : grantRepository.findAllByOrderByCreatedAtDesc();
        return rows.stream().map(this::toGrantDto).toList();
    }

    @Transactional
    public CollegeCreditGrantDto createGrant(Long adminId, CreateGrantRequest req) {
        Instant now = Instant.now();
        SessionGatewayPort.ReputationSnapshot rep = sessionGateway.getReputation(req.userId()).orElse(null);

        CollegeCreditGrant grant = new CollegeCreditGrant();
        grant.setUserId(req.userId());
        grant.setSourceType(req.sourceType());
        grant.setSuggestedCredits(req.suggestedCredits().setScale(2, RoundingMode.HALF_UP));
        grant.setAvgRatingSnapshot(rep != null ? rep.bayesianScore() : null);
        grant.setSessionsCountSnapshot(rep != null ? rep.completedSessions() : 0);
        grant.setRemarks(req.remarks() != null ? req.remarks().trim() : null);
        grant.setStatus(GrantStatus.PENDING_APPROVAL);
        grant.setCreatedAt(now);
        CollegeCreditGrant saved = grantRepository.save(grant);

        if (req.autoApprove()) {
            return decideGrant(adminId, saved.getId(), new GrantDecisionRequest(true, req.suggestedCredits(), req.remarks()));
        }
        return toGrantDto(saved);
    }

    @Transactional
    public CollegeCreditGrantDto decideGrant(Long adminId, Long grantId, GrantDecisionRequest body) {
        CollegeCreditGrant grant = grantRepository.findById(grantId)
                .orElseThrow(() -> BusinessException.notFound("Credit grant not found: " + grantId));
        if (grant.getStatus() != GrantStatus.PENDING_APPROVAL) {
            throw BusinessException.conflict("Grant #" + grantId + " is already " + grant.getStatus());
        }

        Instant now = Instant.now();
        grant.setReviewedByAdminId(adminId);
        grant.setDecidedAt(now);
        if (body.remarks() != null && !body.remarks().isBlank()) {
            grant.setRemarks(body.remarks().trim());
        }

        if (Boolean.TRUE.equals(body.approve())) {
            BigDecimal award = body.approvedCredits() != null
                    ? body.approvedCredits().setScale(2, RoundingMode.HALF_UP)
                    : grant.getSuggestedCredits();
            if (award.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Approved credits must be positive");
            }

            Wallet wallet = ledgerService.ensureWalletWithWelcomeBonus(grant.getUserId());
            wallet.setBalance(wallet.getBalance().add(award));
            wallet.setLifetimeEarned(wallet.getLifetimeEarned().add(award));
            wallet.setUpdatedAt(now);
            walletRepository.save(wallet);

            ledgerService.appendLedger(
                    wallet,
                    LedgerEntryType.FACULTY_CREDIT_GRANT,
                    award,
                    "COLLEGE_CREDIT_GRANT",
                    grant.getId(),
                    adminId,
                    "grant:" + grant.getId(),
                    grant.getRemarks() != null ? grant.getRemarks() : "Faculty Admin College Credit Grant",
                    now
            );

            grant.setApprovedCredits(award);
            grant.setStatus(GrantStatus.APPROVED);
            grantRepository.save(grant);

            leaderboardService.recordEarnedScore(grant.getUserId(), award);

            outboxRepository.save(outboxEventFactory.create(
                    "CollegeCreditGrant",
                    String.valueOf(grant.getId()),
                    EventTopics.CREDIT_FACULTY_GRANT_APPROVED,
                    "credit-service",
                    new DomainPayloads.FacultyCreditGrantApprovedPayload(
                            grant.getId(), grant.getUserId(), award, adminId, grant.getRemarks()
                    )
            ));
        } else {
            grant.setApprovedCredits(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            grant.setStatus(GrantStatus.REJECTED);
            grantRepository.save(grant);
        }

        return toGrantDto(grant);
    }

    @Transactional(readOnly = true)
    public List<RewardCatalogItemDto> listAllRewards() {
        return rewardCatalogRepository.findAllByOrderByIdAsc().stream()
                .map(CreditRewardService::toCatalogDto)
                .toList();
    }

    @Transactional
    public RewardCatalogItemDto createReward(SaveRewardCatalogRequest req) {
        Instant now = Instant.now();
        RewardCatalogItem item = new RewardCatalogItem();
        item.setTenantId(properties.getDefaultTenantId());
        item.setTitle(req.title().trim());
        item.setDescription(req.description().trim());
        item.setCategory(req.category());
        item.setCreditCost(req.creditCost().setScale(2, RoundingMode.HALF_UP));
        item.setStockRemaining(req.stockRemaining());
        item.setActive(req.active() == null || req.active());
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        return CreditRewardService.toCatalogDto(rewardCatalogRepository.save(item));
    }

    @Transactional
    public RewardCatalogItemDto updateReward(Long rewardId, SaveRewardCatalogRequest req) {
        RewardCatalogItem item = rewardCatalogRepository.findById(rewardId)
                .orElseThrow(() -> BusinessException.notFound("Reward item not found: " + rewardId));
        item.setTitle(req.title().trim());
        item.setDescription(req.description().trim());
        item.setCategory(req.category());
        item.setCreditCost(req.creditCost().setScale(2, RoundingMode.HALF_UP));
        item.setStockRemaining(req.stockRemaining());
        if (req.active() != null) {
            item.setActive(req.active());
        }
        item.setUpdatedAt(Instant.now());
        return CreditRewardService.toCatalogDto(rewardCatalogRepository.save(item));
    }

    @Transactional(readOnly = true)
    public List<RewardRedemptionDto> listRedemptions(RedemptionStatus status) {
        List<RewardRedemption> rows = status != null
                ? redemptionRepository.findByStatusOrderByCreatedAtDesc(status)
                : redemptionRepository.findAll();
        return rows.stream().map(rewardService::toRedemptionDto).toList();
    }

    @Transactional
    public RewardRedemptionDto decideRedemption(Long adminId, Long redemptionId, RedemptionDecisionRequest body) {
        RewardRedemption redemption = redemptionRepository.findById(redemptionId)
                .orElseThrow(() -> BusinessException.notFound("Redemption not found: " + redemptionId));
        if (redemption.getStatus() == RedemptionStatus.FULFILLED || redemption.getStatus() == RedemptionStatus.REJECTED) {
            throw BusinessException.conflict("Redemption #" + redemptionId + " is already finalized");
        }

        Instant now = Instant.now();
        redemption.setReviewedBy(adminId);
        if (body.remarks() != null) {
            redemption.setRemarks(body.remarks().trim());
        }
        redemption.setStatus(body.status());

        if (body.status() == RedemptionStatus.FULFILLED) {
            redemption.setFulfilledAt(now);
        } else if (body.status() == RedemptionStatus.REJECTED) {
            Wallet wallet = ledgerService.ensureWalletWithWelcomeBonus(redemption.getUserId());
            wallet.setBalance(wallet.getBalance().add(redemption.getCreditsSpent()));
            wallet.setUpdatedAt(now);
            walletRepository.save(wallet);

            ledgerService.appendLedger(
                    wallet,
                    LedgerEntryType.REFUND,
                    redemption.getCreditsSpent(),
                    "REWARD_REDEMPTION",
                    redemption.getId(),
                    adminId,
                    "redeem-refund:" + redemption.getId(),
                    "Refunded rejected reward redemption #" + redemption.getId(),
                    now
            );

            rewardCatalogRepository.findById(redemption.getRewardId()).ifPresent(item -> {
                item.setStockRemaining(item.getStockRemaining() + 1);
                item.setUpdatedAt(now);
                rewardCatalogRepository.save(item);
            });
        }

        return rewardService.toRedemptionDto(redemptionRepository.save(redemption));
    }

    @Transactional(readOnly = true)
    public List<CreditDisputeDto> listDisputes(DisputeStatus status) {
        List<CreditDispute> rows = status != null
                ? disputeRepository.findByStatusOrderByCreatedAtDesc(status)
                : disputeRepository.findAll();
        return rows.stream().map(disputeService::toDto).toList();
    }

    @Transactional
    public CreditDisputeDto resolveDispute(Long adminId, Long disputeId, ResolveDisputeRequest body) {
        CreditDispute dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> BusinessException.notFound("Credit dispute not found: " + disputeId));
        if (dispute.getStatus() != DisputeStatus.OPEN) {
            throw BusinessException.conflict("Dispute #" + disputeId + " is already resolved");
        }

        if (body.creditUserId() != null && body.adjustmentAmount() != null
                && body.adjustmentAmount().compareTo(BigDecimal.ZERO) != 0) {
            adjustWallet(adminId, new AdminCreditAdjustmentRequest(
                    body.creditUserId(),
                    body.adjustmentAmount(),
                    "Dispute #" + disputeId + " resolution: " + body.resolution()
            ));
        }

        dispute.setStatus(DisputeStatus.RESOLVED);
        dispute.setResolution(body.resolution().trim());
        dispute.setResolvedBy(adminId);
        dispute.setResolvedAt(Instant.now());
        return disputeService.toDto(disputeRepository.save(dispute));
    }

    private CollegeCreditGrantDto toGrantDto(CollegeCreditGrant g) {
        UserGatewayPort.UserSummary summary = userGateway.getUserSummary(g.getUserId()).orElse(null);
        return new CollegeCreditGrantDto(
                g.getId(),
                g.getUserId(),
                summary != null ? summary.fullName() : "Peer #" + g.getUserId(),
                summary != null ? summary.departmentCode() : null,
                g.getSourceType(),
                g.getSuggestedCredits(),
                g.getApprovedCredits(),
                g.getAvgRatingSnapshot(),
                g.getSessionsCountSnapshot(),
                g.getStatus(),
                g.getReviewedByAdminId(),
                g.getRemarks(),
                g.getDecidedAt(),
                g.getCreatedAt()
        );
    }

    private CreateCreditPolicyRequest.PolicyDto toPolicyDto(CreditPolicy p) {
        return new CreateCreditPolicyRequest.PolicyDto(
                p.getId(),
                p.getVersion(),
                p.getEffectiveFrom(),
                p.getWelcomeBonus(),
                p.getBaseRatePerHour(),
                p.getMinRate(),
                p.getMaxRate(),
                p.getQualityMultiplierJson(),
                p.getVerifiedBonusPercent(),
                p.getMonthlyEarnCap(),
                p.getMonthlyDecayPercent(),
                p.getCancellationPenalty(),
                p.getNoShowPenalty(),
                p.isActive(),
                p.getCreatedAt()
        );
    }
}
