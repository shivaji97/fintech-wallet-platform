package com.example.notification_service.service;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import com.example.notification_service.dto.NotificationEvent;
import com.example.notification_service.repository.NotificationRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class NotificationServiceIntegrationTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
void shouldNotInsertDuplicateNotification() {

    String eventId = "duplicate-test-event-1001";

    NotificationEvent event = NotificationEvent.builder()
            .eventId(eventId)
            .userId(1001L)
            .walletId(2001L)
            .eventType("DEPOSIT_SUCCESS")
            .amount(new BigDecimal("500.00"))
            .currency("INR")
            .transactionReference("TXN-1001")
            .build();

    // First delivery
    notificationService.processEvent(event);

    // Duplicate delivery
    notificationService.processEvent(event);

    // Verify only one notification exists for this event
    assertEquals(
            1L,
            notificationRepository.countByEventId(eventId)
    );
}
}
