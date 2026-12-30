package com.example.notification_service.dto;

import java.math.BigDecimal;
import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationEvent {
    private String eventId;

    private String eventType;

    private Long userId;

    private Long walletId;

    private String transactionReference;

    private String transferReference;

    private String transactionType;

    private BigDecimal amount;

    private BigDecimal balanceAfter;

    private String currency;

    private Integer retryCount;

    private String description;

    private Instant occurredAt;
}
