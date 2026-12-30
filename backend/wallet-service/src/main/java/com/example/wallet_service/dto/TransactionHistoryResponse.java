package com.example.wallet_service.dto;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.wallet_service.enums.TransactionStatus;
import com.example.wallet_service.enums.TransactionType;

import lombok.Builder;

@Getter
@Builder
public class TransactionHistoryResponse {
    private Long transactionId;

    private String transactionReference;

    private String transferReference;

    private Long walletId;

    private TransactionType transactionType;

    private BigDecimal amount;

    private BigDecimal balanceAfter;

    private String currency;

    private TransactionStatus status;

    private String description;

    private Instant createdAt;
}
