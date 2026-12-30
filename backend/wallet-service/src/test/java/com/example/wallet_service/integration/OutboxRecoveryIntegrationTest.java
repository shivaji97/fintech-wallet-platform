package com.example.wallet_service.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import com.example.wallet_service.entities.OutboxEvent;
import com.example.wallet_service.enums.OutboxStatus;
import com.example.wallet_service.repository.OutboxEventRepository;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class OutboxRecoveryIntegrationTest {

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void expiredProcessingEvent_shouldReturnToPending_andBecomeClaimable() {

        // Arrange: simulate an event abandoned by a crashed publisher.
        Instant now = Instant.now();

        OutboxEvent event = new OutboxEvent();

        String eventId = UUID.randomUUID().toString();

        event.setEventId(eventId);
        event.setAggregateType("WALLET");
        event.setAggregateId("1001");
        event.setEventType("DEPOSIT_SUCCESS");
        event.setRoutingKey("wallet.deposit.success");
        event.setPayload("{\"eventType\":\"DEPOSIT_SUCCESS\"}");
        event.setStatus(OutboxStatus.PROCESSING);
        event.setRetryCount(0);

        // The lease expired five seconds ago.
        event.setNextAttemptAt(now.minusSeconds(5));

        OutboxEvent savedEvent =
                outboxEventRepository.saveAndFlush(event);

        // Act: recover expired PROCESSING events.
        int recovered =
        outboxEventRepository.recoverExpiredProcessingEvents(
                now,
                OutboxStatus.PENDING.name(),
                OutboxStatus.PROCESSING.name()
        );

        // Bulk JPQL updates bypass the persistence context.
        entityManager.clear();

        // Assert: the event is now PENDING.
        OutboxEvent recoveredEvent =
                outboxEventRepository.findById(savedEvent.getId())
                        .orElseThrow();

        assertEquals(
                OutboxStatus.PENDING,
                recoveredEvent.getStatus()
        );

        assertEquals(1, recovered);

        // Assert: the normal publisher claim query can select it again.
        List<OutboxEvent> claimableEvents =
                outboxEventRepository.findPendingEventsForUpdate(
                        now,
                        10
                );

        assertTrue(
                claimableEvents.stream()
                        .anyMatch(e -> e.getEventId().equals(eventId)),
                "Recovered event should be claimable by the publisher"
        );
    }

}
