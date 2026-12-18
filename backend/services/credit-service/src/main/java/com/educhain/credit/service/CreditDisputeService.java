package com.educhain.credit.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.credit.client.SessionGatewayPort;
import com.educhain.credit.client.UserGatewayPort;
import com.educhain.credit.dto.CreateDisputeRequest;
import com.educhain.credit.dto.CreditDisputeDto;
import com.educhain.credit.entity.CreditDispute;
import com.educhain.credit.entity.DisputeStatus;
import com.educhain.credit.entity.Escrow;
import com.educhain.credit.entity.Wallet;
import com.educhain.credit.repository.CreditDisputeRepository;
import com.educhain.credit.repository.EscrowRepository;
import com.educhain.credit.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Participant credit settlement dispute submission and listing.
 */
@Service
@RequiredArgsConstructor
public class CreditDisputeService {

    private final CreditDisputeRepository disputeRepository;
    private final EscrowRepository escrowRepository;
    private final WalletRepository walletRepository;
    private final SessionGatewayPort sessionGateway;
    private final UserGatewayPort userGateway;

    @Transactional
    public CreditDisputeDto openDispute(Long userId, CreateDisputeRequest body) {
        boolean isParticipant = false;
        Escrow escrow = escrowRepository.findBySessionId(body.sessionId()).orElse(null);
        if (escrow != null) {
            Wallet payer = walletRepository.findById(escrow.getPayerWalletId()).orElse(null);
            Wallet payee = walletRepository.findById(escrow.getPayeeWalletId()).orElse(null);
            isParticipant = (payer != null && Objects.equals(payer.getUserId(), userId))
                    || (payee != null && Objects.equals(payee.getUserId(), userId));
        } else {
            isParticipant = sessionGateway.getSession(body.sessionId())
                    .map(s -> Objects.equals(s.teacherId(), userId) || Objects.equals(s.learnerId(), userId))
                    .orElse(true);
        }
        if (!isParticipant) {
            throw BusinessException.forbidden("Only session participants can open a credit dispute");
        }

        CreditDispute dispute = new CreditDispute();
        dispute.setSessionId(body.sessionId());
        dispute.setRaisedBy(userId);
        dispute.setReason(body.reason().trim());
        dispute.setStatus(DisputeStatus.OPEN);
        dispute.setCreatedAt(Instant.now());
        CreditDispute saved = disputeRepository.save(dispute);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CreditDisputeDto> listMyDisputes(Long userId) {
        return disputeRepository.findByRaisedByOrderByCreatedAtDesc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    public CreditDisputeDto toDto(CreditDispute d) {
        String name = userGateway.getUserSummary(d.getRaisedBy())
                .map(UserGatewayPort.UserSummary::fullName)
                .orElse("Peer #" + d.getRaisedBy());
        return new CreditDisputeDto(
                d.getId(),
                d.getSessionId(),
                d.getRaisedBy(),
                name,
                d.getReason(),
                d.getStatus(),
                d.getResolution(),
                d.getResolvedBy(),
                d.getCreatedAt(),
                d.getResolvedAt()
        );
    }
}
