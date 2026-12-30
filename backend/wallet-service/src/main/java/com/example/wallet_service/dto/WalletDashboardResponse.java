package com.example.wallet_service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class WalletDashboardResponse {
    private Long walletId;

    private String walletNumber;

    private BigDecimal currentBalance;

    private String currency;

    private BigDecimal totalDeposits;

    private BigDecimal totalWithdrawals;

    private BigDecimal totalTransfers;

    private long totalDepositTransactions;

    private long totalWithdrawalTransactions;

    private long totalTransfersCount;

    private List<MonthlyTransactionSummary> monthlySummaries;

    private Instant generatedAt;
}
