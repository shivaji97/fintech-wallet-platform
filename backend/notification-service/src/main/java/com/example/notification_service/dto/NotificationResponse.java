package com.example.notification_service.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.notification_service.enums.NotificationType;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NotificationResponse {
    private Long notificationId;

    private NotificationType notificationType;

    private String title;

    private String message;

    private String transactionReference;

    private String transferReference;

    private BigDecimal amount;

    private String currency;

    private boolean read;

    private Instant createdAt;
}
