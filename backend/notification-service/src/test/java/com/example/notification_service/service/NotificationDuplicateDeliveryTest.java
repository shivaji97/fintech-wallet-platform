package com.example.notification_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.amqp.rabbit.test.context.SpringRabbitTest;
import org.springframework.test.context.TestPropertySource;

import com.example.notification_service.dto.NotificationEvent;
import com.example.notification_service.repository.NotificationRepository;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.rabbitmq.listener.simple.auto-startup=false"
})
class NotificationDuplicateDeliveryTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldCreateOnlyOneNotificationForDuplicateEvent()
            throws Exception {

        String eventId = "duplicate-" + UUID.randomUUID();

        String json = """
            {
                "eventId": "%s",
                "userId": 1,
                "walletId": 1,
                "eventType": "DEPOSIT_SUCCESS",
                "amount": 2000.00,
                "currency": "INR",
                "transactionReference": "DUPLICATE-TEST-001"
            }
            """.formatted(eventId);

        NotificationEvent event = objectMapper.readValue(
                json,
                NotificationEvent.class
        );

        // First delivery
        notificationService.processEvent(event);

        // Duplicate delivery
        notificationService.processEvent(event);

        long count = notificationRepository.countByEventId(eventId);

        assertEquals(
                1L,
                count,
                "Duplicate event must not create another notification"
        );
    }
}
