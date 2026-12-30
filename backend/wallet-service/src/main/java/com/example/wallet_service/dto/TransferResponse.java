package com.example.wallet_service.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.wallet_service.enums.TransactionStatus;

import lombok.Getter;
import lombok.Builder;

@Builder
@Getter
public class TransferResponse {
    private String transferReference;

    private Long senderTransactionId;
    private Long receiverTransactionId;

    private Long senderWalletId;
    private Long receiverWalletId;

    private BigDecimal amount;
    private String currency;

    private BigDecimal senderBalanceAfter;
    private BigDecimal receiverBalanceAfter;

    private TransactionStatus status;

    private String description;
    private Instant createdAt;
}
