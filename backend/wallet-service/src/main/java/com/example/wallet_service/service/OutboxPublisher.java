package com.example.wallet_service.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;

import com.example.wallet_service.entities.OutboxEvent;
import com.example.wallet_service.enums.OutboxStatus;
import com.example.wallet_service.repository.OutboxEventRepository;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;

    private final RabbitTemplate rabbitTemplate;

    private final TransactionTemplate transactionTemplate;

    @Value("${outbox.publisher.enabled:true}")
    private boolean enabled;

    @Value("${outbox.publisher.batch-size:10}")
    private int batchSize;

    @Value("${outbox.publisher.max-retries:10}")
    private int maxRetries;

    @Value("${outbox.publisher.processing-lease-seconds:120}")
    private long processingLeaseSeconds;

    @Value("${outbox.publisher.confirm-timeout-seconds:10}")
    private long confirmTimeoutSeconds;

    private static final String EXCHANGE =
            "wallet.events.exchange";

    /**
     * Runs periodically and publishes pending outbox events.
     */
    @Scheduled(
        fixedDelayString = "${outbox.publisher.fixed-delay:2000}"
    )
    public void publishPendingEvents() {

        if (!enabled) {
            return;
        }

        try {
            recoverExpiredProcessingEvents();

            List<OutboxEvent> events = claimPendingEvents();

            if (events.isEmpty()) {
                return;
            }

            log.info(
                "Claimed {} outbox events for publishing",
                events.size()
            );

            for (OutboxEvent event : events) {
                publishEvent(event);
            }

        } catch (Exception exception) {
            log.error(
                "Error while processing outbox events",
                exception
            );
        }
    }

    /**
     * Claims pending events inside a short database transaction.
     */
    private List<OutboxEvent> claimPendingEvents() {

        return transactionTemplate.execute(status -> {

            Instant now = Instant.now();

            List<OutboxEvent> events =
                    outboxEventRepository.findPendingEventsForUpdate(
                            now,
                            batchSize
                    );

            Instant leaseExpiry =
                    now.plusSeconds(processingLeaseSeconds);

            for (OutboxEvent event : events) {

                event.setStatus(OutboxStatus.PROCESSING);

                // Used as processing lease expiry while PROCESSING.
                event.setNextAttemptAt(leaseExpiry);
            }

            outboxEventRepository.saveAll(events);

            return events;
        });
    }

    /**
     * Sends an event to RabbitMQ and waits for publisher confirmation.
     */
    private void publishEvent(OutboxEvent event) {

    try {
        Message message = MessageBuilder
                .withBody(event.getPayload().getBytes(
                        StandardCharsets.UTF_8
                ))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setMessageId(event.getEventId())
                .build();

        CorrelationData correlationData =
                new CorrelationData(event.getEventId());

        rabbitTemplate.convertAndSend(
                EXCHANGE,
                event.getRoutingKey(),
                message,
                correlationData
        );

        CorrelationData.Confirm confirm =
                correlationData.getFuture().get(
                        confirmTimeoutSeconds,
                        TimeUnit.SECONDS
                );

        if (!confirm.isAck()) {
            throw new IllegalStateException(
                    "RabbitMQ rejected message: " + confirm.getReason()
            );
        }

        // ACK alone is insufficient: check for an unroutable return.
        ReturnedMessage returned = correlationData.getReturned();

        if (returned != null) {
            throw new IllegalStateException(
                    "RabbitMQ returned unroutable message: "
                    + returned.getReplyText()
            );
        }

        markAsPublished(event.getId());

        log.info(
                "Outbox event successfully published. eventId={}",
                event.getEventId()
        );

    } catch (Exception exception) {

        log.error(
                "Failed to publish outbox event. eventId={}",
                event.getEventId(),
                exception
        );

        scheduleRetry(event.getId(), exception);
    }
}

    /**
     * Marks an acknowledged event as PUBLISHED.
     */
    private void markAsPublished(Long eventId) {

        transactionTemplate.executeWithoutResult(status -> {

            OutboxEvent event = outboxEventRepository.findById(eventId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Outbox event not found: " + eventId
                    ));

            event.setStatus(OutboxStatus.PUBLISHED);
            event.setPublishedAt(Instant.now());
            event.setLastError(null);
            event.setNextAttemptAt(null);

            outboxEventRepository.save(event);
        });
    }

    /**
     * Schedules retry using exponential backoff.
     */
    private void scheduleRetry(
            Long eventId,
            Exception exception) {

        transactionTemplate.executeWithoutResult(status -> {

            OutboxEvent event = outboxEventRepository.findById(eventId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Outbox event not found: " + eventId
                    ));

            int retryCount = event.getRetryCount() + 1;

            event.setRetryCount(retryCount);

            event.setLastError(
                    exception.getMessage() != null
                            ? exception.getMessage()
                            : exception.getClass().getSimpleName()
            );

            if (retryCount >= maxRetries) {

                event.setStatus(OutboxStatus.FAILED);
                event.setNextAttemptAt(null);

                log.error(
                    "Outbox event permanently failed. eventId={}",
                    event.getEventId()
                );

            } else {

                event.setStatus(OutboxStatus.PENDING);

                long delaySeconds = calculateBackoff(retryCount);

                event.setNextAttemptAt(
                        Instant.now().plusSeconds(delaySeconds)
                );

                log.warn(
                    "Outbox retry scheduled. eventId={}, retry={}, delay={}s",
                    event.getEventId(),
                    retryCount,
                    delaySeconds
                );
            }

            outboxEventRepository.save(event);
        });
    }

    /**
     * Exponential backoff:
     * 2, 4, 8, 16 ... capped at 900 seconds.
     */
    private long calculateBackoff(int retryCount) {

        int exponent = Math.min(retryCount, 9);

        return Math.min(
                2L * (1L << (exponent - 1)),
                900L
        );
    }

    /**
     * Requeues events left PROCESSING after a publisher crash.
     */
@Transactional
public void recoverExpiredProcessingEvents() {

    Instant now = Instant.now();

    int recovered = outboxEventRepository.recoverExpiredProcessingEvents(
        now,
        OutboxStatus.PENDING.name(),
        OutboxStatus.PROCESSING.name()
);

    if (recovered > 0) {
        log.warn(
                "Recovered {} expired PROCESSING outbox events",
                recovered
        );
    }
}
}
