package com.example.wallet_service.dto;
import java.math.BigDecimal;
import java.time.Instant;

import com.example.wallet_service.enums.WalletStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class WalletResponse {

    private Long walletId;
    private Long userId;
    private String walletNumber;
    private BigDecimal balance;
    private String currency;
    private WalletStatus status;
    private Instant createdAt;
}
