package com.educhain.credit.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.credit.client.UserGatewayPort;
import com.educhain.credit.dto.RewardCatalogItemDto;
import com.educhain.credit.dto.RewardRedemptionDto;
import com.educhain.credit.entity.LedgerEntryType;
import com.educhain.credit.entity.RedemptionStatus;
import com.educhain.credit.entity.RewardCatalogItem;
import com.educhain.credit.entity.RewardRedemption;
import com.educhain.credit.entity.Wallet;
import com.educhain.credit.repository.OutboxEventRepository;
import com.educhain.credit.repository.RewardCatalogRepository;
import com.educhain.credit.repository.RewardRedemptionRepository;
import com.educhain.credit.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Campus reward catalog discovery and idempotent atomic credit redemption service.
 */
@Service
@RequiredArgsConstructor
public class CreditRewardService {

    private final RewardCatalogRepository catalogRepository;
    private final RewardRedemptionRepository redemptionRepository;
    private final WalletRepository walletRepository;
    private final CreditLedgerService ledgerService;
    private final OutboxEventRepository outboxRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final UserGatewayPort userGateway;

    @Transactional(readOnly = true)
    public List<RewardCatalogItemDto> listActiveRewards() {
        return catalogRepository.findByActiveTrueOrderByCreditCostAsc().stream()
                .map(CreditRewardService::toCatalogDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RewardRedemptionDto> listMyRedemptions(Long userId) {
        return redemptionRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toRedemptionDto)
                .toList();
    }

    /**
     * Atomically debits credits, decrements stock, persists redemption request, and emits {@code credit.reward_redeemed}.
     */
    @Transactional
    public RewardRedemptionDto redeemReward(Long userId, Long rewardId) {
        RewardCatalogItem item = catalogRepository.findById(rewardId)
                .orElseThrow(() -> BusinessException.notFound("Reward item not found: " + rewardId));
        if (!item.isActive()) {
            throw BusinessException.conflict("This reward is currently unavailable");
        }
        if (item.getStockRemaining() <= 0) {
            throw BusinessException.conflict("This reward is out of stock");
        }

        Wallet wallet = ledgerService.ensureWalletWithWelcomeBonus(userId);
        if (wallet.isFrozen()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Wallet is frozen; reward redemption blocked");
        }
        if (wallet.getBalance().compareTo(item.getCreditCost()) < 0) {
            throw new BusinessException(
                    ErrorCode.INSUFFICIENT_CREDITS,
                    String.format("Need %.2f Cr to redeem %s (available %.2f Cr)",
                            item.getCreditCost(), item.getTitle(), wallet.getBalance())
            );
        }

        Instant now = Instant.now();
        item.setStockRemaining(item.getStockRemaining() - 1);
        item.setUpdatedAt(now);
        catalogRepository.save(item);

        wallet.setBalance(wallet.getBalance().subtract(item.getCreditCost()));
        wallet.setLifetimeSpent(wallet.getLifetimeSpent().add(item.getCreditCost()));
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        RewardRedemption redemption = new RewardRedemption();
        redemption.setUserId(userId);
        redemption.setRewardId(item.getId());
        redemption.setCreditsSpent(item.getCreditCost());
        redemption.setStatus(RedemptionStatus.REQUESTED);
        redemption.setCreatedAt(now);
        RewardRedemption saved = redemptionRepository.save(redemption);

        ledgerService.appendLedger(
                wallet,
                LedgerEntryType.REWARD_REDEEM,
                item.getCreditCost().negate(),
                "REWARD_REDEMPTION",
                saved.getId(),
                null,
                "redeem:" + saved.getId(),
                "Redeemed campus reward: " + item.getTitle(),
                now
        );

        outboxRepository.save(outboxEventFactory.create(
                "RewardRedemption",
                String.valueOf(saved.getId()),
                EventTopics.CREDIT_REWARD_REDEEMED,
                "credit-service",
                new DomainPayloads.RewardRedeemedPayload(
                        saved.getId(), userId, item.getId(), item.getTitle(), item.getCreditCost()
                )
        ));

        return toRedemptionDto(saved);
    }

    public static RewardCatalogItemDto toCatalogDto(RewardCatalogItem item) {
        return new RewardCatalogItemDto(
                item.getId(),
                item.getTitle(),
                item.getDescription(),
                item.getCategory(),
                item.getCreditCost(),
                item.getStockRemaining(),
                item.isActive(),
                item.getUpdatedAt()
        );
    }

    public RewardRedemptionDto toRedemptionDto(RewardRedemption r) {
        String title = catalogRepository.findById(r.getRewardId())
                .map(RewardCatalogItem::getTitle)
                .orElse("Reward #" + r.getRewardId());
        String userName = userGateway.getUserSummary(r.getUserId())
                .map(UserGatewayPort.UserSummary::fullName)
                .orElse("Peer #" + r.getUserId());
        return new RewardRedemptionDto(
                r.getId(),
                r.getUserId(),
                userName,
                r.getRewardId(),
                title,
                r.getCreditsSpent(),
                r.getStatus(),
                r.getReviewedBy(),
                r.getRemarks(),
                r.getCreatedAt(),
                r.getFulfilledAt()
        );
    }
}
