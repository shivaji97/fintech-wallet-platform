package com.example.notification_service.listener;

import org.springframework.stereotype.Component;
import java.io.IOException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import com.rabbitmq.client.Channel;
import java.util.concurrent.TimeUnit;
import com.example.notification_service.config.RabbitMQConfig;
import com.example.notification_service.dto.NotificationEvent;
import com.example.notification_service.metrics.NotificationMetrics;
import com.example.notification_service.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private static final String RETRY_COUNT_HEADER = "retry-count";
    private final ObjectMapper objectMapper;
    private final RabbitTemplate rabbitTemplate;
    private final NotificationService notificationService;
    private final NotificationMetrics notificationMetrics;

    @Value("${notification.retry.max-attempts:4}")
    private int maxAttempts;

    @Value("${notification.retry.confirm-timeout-seconds:10}")
    private long confirmTimeoutSeconds;

    @RabbitListener(
        queues = RabbitMQConfig.NOTIFICATION_QUEUE,
        containerFactory = "rabbitListenerContainerFactory"
    )
    public void consumeNotificationEvent(
            Message message,
            Channel channel
    ) throws IOException {

        // Log RabbitMQ delivery metadata
    log.info(
            "RabbitMQ delivery details. Event ID: {}, Redelivered: {}, Delivery Tag: {}",
            getEventId(message),
            message.getMessageProperties().isRedelivered(),
            message.getMessageProperties().getDeliveryTag()
    );

        long deliveryTag =
                message.getMessageProperties().getDeliveryTag();

        String messageBody = new String(
                message.getBody(),
                java.nio.charset.StandardCharsets.UTF_8
        );

        log.info(
    "Incoming message. Event ID: {}, Retry count: {}, Headers: {}",
    getEventId(message),
    message.getMessageProperties()
            .getHeaders()
            .get(RETRY_COUNT_HEADER),
    message.getMessageProperties().getHeaders()
);

        try {

            log.info("Received wallet notification event: {}", messageBody);

            NotificationEvent event = objectMapper.readValue(
                    message.getBody(),
                    NotificationEvent.class
            );

            log.info(
        "Received event. Event ID: {}, Retry count: {}",
        event.getEventId(),
        event.getRetryCount()
);

            notificationService.processEvent(event);
            notificationMetrics.incrementProcessed();



            log.info(
                    "Notification processed successfully. Event ID: {}",
                    event.getEventId()
            );



        } catch (Exception processingException) {

            notificationMetrics.incrementFailed();
            log.error(
                    "Notification processing failed. Message will be retried or sent to DLQ.",
                    processingException
            );

            try {

                handleFailedMessage(message, processingException);

            }catch (Exception publishException) {

    log.error(
            "Retry/DLQ publication failed. " +
            "Attempting to dead-letter the original message.",
            publishException
    );

    // Add failure information to the original message.
    message.getMessageProperties().setHeader(
            "fallback-failure-class",
            publishException.getClass().getName()
    );

    String reason = publishException.getMessage();

    if (reason == null || reason.isBlank()) {
        reason = "Retry/DLQ publication failed";
    }

    if (reason.length() > 1000) {
        reason = reason.substring(0, 1000);
    }

    message.getMessageProperties().setHeader(
            "fallback-failure-reason",
            reason
    );

    message.getMessageProperties().setHeader(
            "fallback-failed-at",
            java.time.Instant.now().toString()
    );



    // requeue=false invokes the main queue's DLX configuration.
    channel.basicNack(deliveryTag, false, false);

    return;
}



            // Retry or DLQ publication was confirmed.
            // It is now safe to acknowledge the original message.
            channel.basicAck(deliveryTag, false);

            return;
        }

        // Acknowledge only after successful notification processing.
        channel.basicAck(deliveryTag, false);
    }

    private void handleFailedMessage(
            Message originalMessage,
            Exception exception
    ) throws Exception {

        int currentRetryCount = getRetryCount(originalMessage);

        log.info(
        "Retry processing. Current attempt: {}, Maximum attempts: {}",
        currentRetryCount,
        maxAttempts
);

        if (currentRetryCount >= maxAttempts) {

    log.error(
            "Maximum retry attempts reached. Sending message to DLQ. Retry count: {}",
            currentRetryCount
    );

    Message dlqMessage = buildDlqMessage(
        originalMessage,
        exception,
        currentRetryCount
);

String dlqEventId = (String) dlqMessage
        .getMessageProperties()
        .getHeaders()
        .get("event-id");

log.info("Publishing failed event to DLQ. Event ID: {}", dlqEventId);

publishAndConfirm(
        dlqMessage,
        RabbitMQConfig.WALLET_EVENTS_DLX,
        RabbitMQConfig.NOTIFICATION_DLQ_ROUTING_KEY,
        currentRetryCount
);

notificationMetrics.incrementDlq();


log.info(
        "Failed notification successfully published to DLQ. Event ID: {}",
        dlqEventId
);

    return;
}



int nextRetryCount = currentRetryCount + 1;

String retryRoutingKey = getRetryRoutingKey(nextRetryCount);

try {

    NotificationEvent event = objectMapper.readValue(
            originalMessage.getBody(),
            NotificationEvent.class
    );

    log.info(
        "Received event. Event ID: {}, Retry count: {}",
        event.getEventId(),
        event.getRetryCount()
);

    event.setRetryCount(nextRetryCount);

    byte[] updatedBody = objectMapper.writeValueAsBytes(event);

    Message retryMessage = MessageBuilder
        .withBody(updatedBody)
        .copyHeaders(originalMessage.getMessageProperties().getHeaders())
        .setHeader(RETRY_COUNT_HEADER, nextRetryCount)
        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
        .build();

    log.info(
            "Publishing retry message. Event ID: {}, Retry count: {}",
            event.getEventId(),
            event.getRetryCount()
    );



    publishAndConfirm(
            retryMessage,
            RabbitMQConfig.NOTIFICATION_RETRY_EXCHANGE,
            retryRoutingKey,
            nextRetryCount
    );

    notificationMetrics.incrementRetried();



} catch (IOException ioException) {
    throw new IllegalStateException(
            "Failed to update notification retry count",
            ioException
    );
}

return;

    }

    private int getRetryCount(Message message) {

    try {
        NotificationEvent event = objectMapper.readValue(
                message.getBody(),
                NotificationEvent.class
        );
        log.info(
        "Received event. Event ID: {}, Retry count: {}",
        event.getEventId(),
        event.getRetryCount()
);

        Integer retryCount = event.getRetryCount();

        return retryCount == null
                ? 0
                : Math.max(0, retryCount);

    } catch (IOException exception) {
        throw new IllegalArgumentException(
                "Unable to read retry count from notification event",
                exception
        );
    }
}

    private String getRetryRoutingKey(int retryCount) {

        return switch (retryCount) {

            case 1 -> RabbitMQConfig.RETRY_ROUTING_KEY_5S;

            case 2 -> RabbitMQConfig.RETRY_ROUTING_KEY_15S;

            case 3 -> RabbitMQConfig.RETRY_ROUTING_KEY_45S;

            case 4 -> RabbitMQConfig.RETRY_ROUTING_KEY_135S;

            default -> throw new IllegalArgumentException(
                    "Unsupported retry attempt: " + retryCount
            );
        };
    }

    private void publishAndConfirm(
            Message message,
            String exchange,
            String routingKey,
            int retryCount
    ) throws Exception {

        String correlationId = java.util.UUID.randomUUID().toString();

        CorrelationData correlationData =
                new CorrelationData(correlationId);

        // Ensure retry and DLQ messages are persistent.
        Message persistentMessage = MessageBuilder
                .fromMessage(message)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();

        rabbitTemplate.send(
                exchange,
                routingKey,
                persistentMessage,
                correlationData
        );

        // Wait for RabbitMQ publisher confirmation.
        CorrelationData.Confirm confirm = correlationData
                .getFuture()
                .get(confirmTimeoutSeconds, TimeUnit.SECONDS);

        if (!confirm.isAck()) {

            throw new IllegalStateException(
                    "RabbitMQ rejected message publication. Reason: "
                            + confirm.getReason()
            );
        }

        // Publisher ACK alone does not guarantee that a message
        // was routed to a queue. Check for returned messages too.
        if (correlationData.getReturned() != null) {

            throw new IllegalStateException(
                    "RabbitMQ returned an unroutable message. Exchange: "
                            + exchange
                            + ", routing key: "
                            + routingKey
            );
        }

        log.debug(
                "RabbitMQ publisher confirmation received. Retry count: {}, exchange: {}, routing key: {}",
                retryCount,
                exchange,
                routingKey
        );
    }

    private Message buildDlqMessage(

        Message originalMessage,
        Exception exception,
        int retryCount
) {

    String failureReason = exception.getMessage();

    if (failureReason == null || failureReason.isBlank()) {
        failureReason = "No exception message available";
    }

    // Avoid unnecessarily large message headers.
    if (failureReason.length() > 1000) {
        failureReason = failureReason.substring(0, 1000);
    }

    String eventId = getEventId(originalMessage);

    log.info(
        "Building DLQ message. Extracted Event ID: {}, Original Message ID: {}",
        eventId,
        originalMessage.getMessageProperties().getMessageId()
);

    return MessageBuilder
        .fromMessage(originalMessage)
        .setMessageId(eventId)
        .setHeader("event-id", eventId)
        .setHeader("retry-count", retryCount)
        .setHeader("failure-class", exception.getClass().getName())
        .setHeader("failure-reason", failureReason)
        .setHeader("failed-at", java.time.Instant.now().toString())
        .setHeader(
                "original-exchange",
                originalMessage.getMessageProperties().getReceivedExchange()
        )
        .setHeader(
                "original-routing-key",
                originalMessage.getMessageProperties().getReceivedRoutingKey()
        )
        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
        .build();
}

private String getEventId(Message message) {

    try {
        JsonNode root = objectMapper.readTree(message.getBody());

        String eventId = root.path("eventId").asText(null);

        if (eventId != null && !eventId.isBlank()) {
            return eventId;
        }

    } catch (Exception exception) {
        log.error("Unable to extract event ID from JSON body", exception);
    }

    String messageId = message.getMessageProperties().getMessageId();

    return messageId != null ? messageId : "UNKNOWN";
}
}
