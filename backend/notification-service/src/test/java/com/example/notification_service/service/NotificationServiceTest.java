package com.example.notification_service.service;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.example.notification_service.dto.NotificationEvent;
import com.example.notification_service.entity.Notification;
import com.example.notification_service.enums.NotificationType;
import com.example.notification_service.repository.NotificationRepository;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(
            notificationRepository
        );
    }

     @Test
    void processEvent_ShouldSaveDepositNotification() {

        NotificationEvent event = NotificationEvent.builder()
                .eventId("evt-test-001")
                .eventType("DEPOSIT_SUCCESS")
                .userId(101L)
                .walletId(1L)
                .transactionReference("TXN-TEST-001")
                .transactionType("DEPOSIT")
                .amount(new BigDecimal("1000.00"))
                .balanceAfter(new BigDecimal("6000.00"))
                .currency("INR")
                .description("Test deposit")
                .occurredAt(java.time.Instant.now())
                .build();

        notificationService.processEvent(event);

        verify(notificationRepository, times(1)).insertIfNotExists(
                eq("evt-test-001"),
                eq(101L),
                eq(1L),
                eq("DEPOSIT_SUCCESS"),
                eq("Money Credited"),
                eq("INR 1000.00 has been credited to your wallet."),
                eq("TXN-TEST-001"),
                isNull(),
                eq(new BigDecimal("1000.00")),
                eq("INR")
        );
    }

    @Test
    void processEvent_ShouldNotSaveDuplicateEvent() {

        NotificationEvent event = NotificationEvent.builder()
                .eventId("evt-test-001")
                .eventType("DEPOSIT_SUCCESS")
                .userId(101L)
                .walletId(1L)
                .amount(new BigDecimal("1000.00"))
                .currency("INR")
                .build();

        notificationService.processEvent(event);

        // insertIfNotExists is called; PostgreSQL handles duplicates.
        verify(notificationRepository, times(1)).insertIfNotExists(
                eq("evt-test-001"),
                eq(101L),
                eq(1L),
                eq("DEPOSIT_SUCCESS"),
                anyString(),
                anyString(),
                isNull(),
                isNull(),
                eq(new BigDecimal("1000.00")),
                eq("INR")
        );

        verifyNoMoreInteractions(notificationRepository);
    }

    @Test
    void processEvent_ShouldRejectInvalidEvent() {

        NotificationEvent event = NotificationEvent.builder()
                .eventId("evt-invalid")
                .eventType("DEPOSIT_SUCCESS")
                .userId(null)
                .build();

        assertThrows(
                IllegalArgumentException.class,
                () -> notificationService.processEvent(event)
        );

        verifyNoInteractions(notificationRepository);
    }
}
