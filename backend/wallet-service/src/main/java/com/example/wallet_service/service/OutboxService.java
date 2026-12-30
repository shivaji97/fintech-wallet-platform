package com.example.wallet_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.example.wallet_service.dto.NotificationEvent;
import com.example.wallet_service.entities.OutboxEvent;
import com.example.wallet_service.enums.OutboxStatus;
import com.example.wallet_service.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;

    private final ObjectMapper objectMapper;

    /**
     * Saves an event into the outbox table.
     *
     * MANDATORY ensures that this method is called
     * inside an existing database transaction.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent saveEvent(
            NotificationEvent event,
            String routingKey) {

        // 1. Validate event
        if (event == null) {
            throw new IllegalArgumentException(
                    "Notification event cannot be null"
            );
        }

        if (event.getEventType() == null
                || event.getEventType().isBlank()) {

            throw new IllegalArgumentException(
                    "Event type cannot be empty"
            );
        }

        if (routingKey == null || routingKey.isBlank()) {
            throw new IllegalArgumentException(
                    "RabbitMQ routing key cannot be empty"
            );
        }

        if (event.getWalletId() == null) {
            throw new IllegalArgumentException(
                    "Wallet ID cannot be null"
            );
        }

        // 2. Generate event ID if missing.
        // The same ID must be stored in the payload
        // and the outbox database record.
        if (event.getEventId() == null
                || event.getEventId().isBlank()) {

            event.setEventId(UUID.randomUUID().toString());
        }

        // 3. Convert NotificationEvent into JSON.
        String payload;

        try {
            payload = objectMapper.writeValueAsString(event);

        } catch (JsonProcessingException exception) {

            throw new IllegalStateException(
                    "Failed to serialize notification event",
                    exception
            );
        }

        // 4. Create OutboxEvent.
        OutboxEvent outboxEvent = OutboxEvent.builder()
                .eventId(event.getEventId())
                .aggregateType("WALLET")
                .aggregateId(event.getWalletId().toString())
                .eventType(event.getEventType())
                .routingKey(routingKey)
                .payload(payload)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .nextAttemptAt(Instant.now())
                .build();

        // 5. Save event to the outbox table.
        return outboxEventRepository.save(outboxEvent);
    }
}
