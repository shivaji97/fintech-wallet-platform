package com.example.notification_service.monitoring;


import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RabbitMQQueueAlertService {

    private static final String MAIN_QUEUE =
            "notification.events.queue";

    private static final String DLQ =
            "notification.events.dlq";

    private static final String[] RETRY_QUEUES = {
            "notification.retry.5s",
            "notification.retry.15s",
            "notification.retry.45s",
            "notification.retry.135s"
    };

    @Value("${rabbitmq.monitoring.thresholds.main-ready:100}")
    private int mainReadyThreshold;

    @Value("${rabbitmq.monitoring.thresholds.main-unacked:50}")
    private int mainUnackedThreshold;

    @Value("${rabbitmq.monitoring.thresholds.dlq-messages:1}")
    private int dlqThreshold;

    @Value("${rabbitmq.monitoring.thresholds.retry-messages:50}")
    private int retryThreshold;

    private final Map<String, Boolean> alertStates =
            new ConcurrentHashMap<>();

    public void evaluate(Map<String, RabbitMQQueueResponse> queues) {

        RabbitMQQueueResponse mainQueue = queues.get(MAIN_QUEUE);

        if (mainQueue != null) {

            checkThreshold(
                    "main-ready",
                    mainQueue.getMessagesReady(),
                    mainReadyThreshold,
                    "Main queue ready messages"
            );

            checkThreshold(
                    "main-unacked",
                    mainQueue.getMessagesUnacknowledged(),
                    mainUnackedThreshold,
                    "Main queue unacknowledged messages"
            );
        }

        RabbitMQQueueResponse dlq = queues.get(DLQ);

        if (dlq != null) {

            checkThreshold(
                    "dlq",
                    dlq.getMessages(),
                    dlqThreshold,
                    "Dead-letter queue messages"
            );
        }

        for (String retryQueueName : RETRY_QUEUES) {

            RabbitMQQueueResponse retryQueue =
                    queues.get(retryQueueName);

            if (retryQueue != null) {

                checkThreshold(
                        retryQueueName,
                        retryQueue.getMessages(),
                        retryThreshold,
                        "Retry queue messages: " + retryQueueName
                );
            }
        }
    }

    private void checkThreshold(
            String alertKey,
            int actualValue,
            int threshold,
            String description) {

        boolean thresholdExceeded = actualValue >= threshold;

        Boolean previousState =
                alertStates.put(alertKey, thresholdExceeded);

        if (thresholdExceeded && !Boolean.TRUE.equals(previousState)) {

            log.warn(
                    "RABBITMQ ALERT: {} reached {}. Threshold: {}",
                    description,
                    actualValue,
                    threshold
            );

        } else if (!thresholdExceeded
                && Boolean.TRUE.equals(previousState)) {

            log.info(
                    "RABBITMQ ALERT RECOVERED: {} is now {}. Threshold: {}",
                    description,
                    actualValue,
                    threshold
            );
        }
    }
}
