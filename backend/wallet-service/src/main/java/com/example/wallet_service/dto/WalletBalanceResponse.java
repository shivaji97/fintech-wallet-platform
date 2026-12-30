package com.example.wallet_service.dto;

import java.math.BigDecimal;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class WalletBalanceResponse {
    private Long walletId;
    private BigDecimal balance;
    private String currency;
}
