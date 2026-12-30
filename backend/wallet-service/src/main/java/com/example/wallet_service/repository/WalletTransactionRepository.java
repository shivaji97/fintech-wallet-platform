package com.example.wallet_service.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.wallet_service.entities.WalletTransaction;
import com.example.wallet_service.enums.TransactionType;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface  WalletTransactionRepository
extends JpaRepository<WalletTransaction, Long>,
 JpaSpecificationExecutor<WalletTransaction>
{
   // Find one transaction belonging to the authenticated user
    Optional<WalletTransaction> findByTransactionReferenceAndWallet_UserId(
            String transactionReference,
            Long userId
    );

    // Paginated history with optional filters
    @Query(
        value = """
            SELECT t
            FROM WalletTransaction t
            WHERE t.wallet.userId = :userId
            AND (:type IS NULL OR t.transactionType = :type)
            AND (:fromDate IS NULL OR t.createdAt >= :fromDate)
            AND (:toDate IS NULL OR t.createdAt < :toDate)
            ORDER BY t.createdAt DESC, t.id DESC
            """,
        countQuery = """
            SELECT COUNT(t)
            FROM WalletTransaction t
            WHERE t.wallet.userId = :userId
            AND (
    :type IS NULL
    OR (
        :type = com.example.wallet_service.enums.TransactionType.TRANSFER
        AND t.transferReference IS NOT NULL
    )
    OR (
        :type <> com.example.wallet_service.enums.TransactionType.TRANSFER
        AND t.transactionType = :type
    )
)
            AND (:fromDate IS NULL OR t.createdAt >= :fromDate)
            AND (:toDate IS NULL OR t.createdAt < :toDate)
            """
    )
    Page<WalletTransaction> findTransactionHistory(
            @Param("userId") Long userId,
            @Param("type") TransactionType type,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            Pageable pageable
    );

    interface DashboardTotalsProjection {

    BigDecimal getTotalDeposits();

    BigDecimal getTotalWithdrawals();

    BigDecimal getTotalTransfers();

    Long getDepositCount();

    Long getWithdrawalCount();

    Long getTransferCount();
}

interface MonthlySummaryProjection {

    Integer getYear();

    Integer getMonth();

    BigDecimal getDeposits();

    BigDecimal getWithdrawals();

    BigDecimal getTransfers();

    Long getDepositCount();

    Long getWithdrawalCount();

    Long getTransferCount();
}

@Query(value = """
    SELECT
        COALESCE(SUM(
            CASE
                WHEN transaction_type = 'DEPOSIT'
                AND transfer_reference IS NULL
                THEN amount ELSE 0
            END
        ), 0) AS "totalDeposits",

        COALESCE(SUM(
            CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NULL
                THEN amount ELSE 0
            END
        ), 0) AS "totalWithdrawals",

        COALESCE(SUM(
            CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NOT NULL
                THEN amount ELSE 0
            END
        ), 0) AS "totalTransfers",

        COUNT(
            CASE
                WHEN transaction_type = 'DEPOSIT'
                AND transfer_reference IS NULL
                THEN 1
            END
        ) AS "depositCount",

        COUNT(
            CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NULL
                THEN 1
            END
        ) AS "withdrawalCount",

        COUNT(
            DISTINCT CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NOT NULL
                THEN transfer_reference
            END
        ) AS "transferCount"

    FROM wallet_transactions
    WHERE wallet_id = :walletId
    AND status = 'SUCCESS'
    """, nativeQuery = true)
DashboardTotalsProjection getDashboardTotals(
    @Param("walletId") Long walletId
);

@Query(value = """
    SELECT
        EXTRACT(YEAR FROM created_at)::INTEGER AS "year",
        EXTRACT(MONTH FROM created_at)::INTEGER AS "month",

        COALESCE(SUM(
            CASE
                WHEN transaction_type = 'DEPOSIT'
                AND transfer_reference IS NULL
                THEN amount ELSE 0
            END
        ), 0) AS "deposits",

        COALESCE(SUM(
            CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NULL
                THEN amount ELSE 0
            END
        ), 0) AS "withdrawals",

        COALESCE(SUM(
            CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NOT NULL
                THEN amount ELSE 0
            END
        ), 0) AS "transfers",

        COUNT(
            CASE
                WHEN transaction_type = 'DEPOSIT'
                AND transfer_reference IS NULL
                THEN 1
            END
        ) AS "depositCount",

        COUNT(
            CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NULL
                THEN 1
            END
        ) AS "withdrawalCount",

        COUNT(
            DISTINCT CASE
                WHEN transaction_type = 'WITHDRAWAL'
                AND transfer_reference IS NOT NULL
                THEN transfer_reference
            END
        ) AS "transferCount"

    FROM wallet_transactions
    WHERE wallet_id = :walletId
    AND status = 'SUCCESS'
    AND created_at >= :fromDate
    AND created_at < :toDate

    GROUP BY
        EXTRACT(YEAR FROM created_at),
        EXTRACT(MONTH FROM created_at)

    ORDER BY
        EXTRACT(YEAR FROM created_at),
        EXTRACT(MONTH FROM created_at)
    """, nativeQuery = true)
List<MonthlySummaryProjection> getMonthlyTransactionSummary(
    @Param("walletId") Long walletId,
    @Param("fromDate") Instant fromDate,
    @Param("toDate") Instant toDate
);
}
