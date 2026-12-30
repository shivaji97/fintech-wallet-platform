package com.example.notification_service.monitoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

class RabbitMQQueueAlertServiceTest {

private static final String MAIN_QUEUE =
        "notification.events.queue";

private static final String DLQ =
        "notification.events.dlq";

private static final String RETRY_QUEUE =
        "notification.retry.5s";

private RabbitMQQueueAlertService alertService;

private Logger logger;

private ListAppender<ILoggingEvent> logAppender;

@BeforeEach
void setUp() {

        alertService = new RabbitMQQueueAlertService();

        ReflectionTestUtils.setField(
                alertService, "mainReadyThreshold", 100);

        ReflectionTestUtils.setField(
                alertService, "mainUnackedThreshold", 50);

        ReflectionTestUtils.setField(
                alertService, "dlqThreshold", 1);

        ReflectionTestUtils.setField(
                alertService, "retryThreshold", 50);

        logger = (Logger) LoggerFactory.getLogger(
                RabbitMQQueueAlertService.class);

        logAppender = new ListAppender<>();
        logAppender.start();

        logger.addAppender(logAppender);
}

@AfterEach
void tearDown() {
        logger.detachAppender(logAppender);
        logAppender.stop();
}

@Test
void shouldAlertWhenMainQueueReadyMessagesReach100() {

        Map<String, RabbitMQQueueResponse> queues =
                createQueueStatistics(MAIN_QUEUE, 100, 100, 0);

        alertService.evaluate(queues);

        assertLogContains(
                Level.WARN,
                "Main queue ready messages"
        );
}

@Test
void shouldAlertWhenMainQueueUnackedMessagesReach50() {

        Map<String, RabbitMQQueueResponse> queues =
                createQueueStatistics(MAIN_QUEUE, 50, 0, 50);

        alertService.evaluate(queues);

        assertLogContains(
                Level.WARN,
                "Main queue unacknowledged messages"
        );
}

@Test
void shouldAlertWhenDlqContainsOneMessage() {

        Map<String, RabbitMQQueueResponse> queues =
                createQueueStatistics(DLQ, 1, 1, 0);

        alertService.evaluate(queues);

        assertLogContains(
                Level.WARN,
                "Dead-letter queue messages"
        );
}

@Test
void shouldAlertWhenRetryQueueReaches50Messages() {

        Map<String, RabbitMQQueueResponse> queues =
                createQueueStatistics(RETRY_QUEUE, 50, 50, 0);

        alertService.evaluate(queues);

        assertLogContains(
                Level.WARN,
                "Retry queue messages"
        );
}

@Test
void shouldLogRecoveryWhenQueueDepthFallsBelowThreshold() {

        Map<String, RabbitMQQueueResponse> queues =
                createQueueStatistics(MAIN_QUEUE, 100, 100, 0);

        alertService.evaluate(queues);

        logAppender.list.clear();

        queues = createQueueStatistics(MAIN_QUEUE, 99, 99, 0);

        alertService.evaluate(queues);

        assertLogContains(
                Level.INFO,
                "RABBITMQ ALERT RECOVERED"
        );
}

@Test
void shouldNotRepeatAlertWhileThresholdRemainsExceeded() {

        Map<String, RabbitMQQueueResponse> queues =
                createQueueStatistics(MAIN_QUEUE, 100, 100, 0);

        alertService.evaluate(queues);

        alertService.evaluate(queues);

        long alertCount = logAppender.list.stream()
                .filter(event -> event.getLevel() == Level.WARN)
                .filter(event -> event.getFormattedMessage()
                        .contains("Main queue ready messages"))
                .count();

        assertEquals(1, alertCount);
}

private Map<String, RabbitMQQueueResponse> createQueueStatistics(
        String queueName,
        int messages,
        int ready,
        int unacked) {

        RabbitMQQueueResponse queue =
                new RabbitMQQueueResponse();

        queue.setName(queueName);
        queue.setMessages(messages);
        queue.setMessagesReady(ready);
        queue.setMessagesUnacknowledged(unacked);

        Map<String, RabbitMQQueueResponse> queues =
                new HashMap<>();

        queues.put(queueName, queue);

        return queues;
}

private void assertLogContains(
        Level expectedLevel,
        String expectedMessage) {

        boolean found = logAppender.list.stream()
                .anyMatch(event ->
                        event.getLevel() == expectedLevel
                        && event.getFormattedMessage()
                                .contains(expectedMessage));

        assertTrue(
                found,
                "Expected log not found: " + expectedMessage
        );
}
}
