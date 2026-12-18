package com.educhain.credit.repository;

import com.educhain.credit.entity.Escrow;
import com.educhain.credit.entity.EscrowStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface EscrowRepository extends JpaRepository<Escrow, Long> {

    Optional<Escrow> findByRequestId(Long requestId);

    Optional<Escrow> findBySessionId(Long sessionId);

    long countByPayerWalletIdAndPayeeWalletIdAndStatusAndSettledAtAfter(
            Long payerWalletId,
            Long payeeWalletId,
            EscrowStatus status,
            Instant since
    );
}
