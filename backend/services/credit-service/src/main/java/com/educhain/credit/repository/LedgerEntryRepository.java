package com.educhain.credit.repository;

import com.educhain.credit.entity.LedgerEntry;
import com.educhain.credit.entity.LedgerEntryType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    Optional<LedgerEntry> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    Page<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);

    Page<LedgerEntry> findByWalletIdAndEntryTypeOrderByCreatedAtDesc(
            Long walletId,
            LedgerEntryType entryType,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(l.amount), 0)
            FROM LedgerEntry l
            WHERE l.walletId = :walletId
              AND l.entryType IN :types
              AND l.createdAt >= :since
            """)
    BigDecimal sumByWalletAndTypesSince(
            @Param("walletId") Long walletId,
            @Param("types") Collection<LedgerEntryType> types,
            @Param("since") Instant since
    );

    @Query("SELECT COALESCE(SUM(l.amount), 0) FROM LedgerEntry l WHERE l.walletId = :walletId")
    BigDecimal sumNetByWalletId(@Param("walletId") Long walletId);
}
