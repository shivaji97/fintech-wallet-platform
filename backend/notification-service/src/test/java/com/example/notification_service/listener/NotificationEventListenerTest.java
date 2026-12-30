package com.example.notification_service.listener;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.notification_service.config.RabbitMQConfig;
import com.example.notification_service.metrics.NotificationMetrics;
import com.example.notification_service.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private NotificationService notificationService;

    @Mock
    private NotificationMetrics notificationMetrics;

    @Mock
    private Channel channel;

    private NotificationEventListener listener;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {

        listener = new NotificationEventListener(
                objectMapper,
                rabbitTemplate,
                notificationService,
                notificationMetrics
        );

        ReflectionTestUtils.setField(listener, "maxAttempts", 4);
        ReflectionTestUtils.setField(
                listener,
                "confirmTimeoutSeconds",
                2L
        );
    }

    private Message createMessage(int retryCount) {

    String json = """
        {
            "eventId": "test-event-001",
            "userId": 1,
            "walletId": 1,
            "eventType": "DEPOSIT_SUCCESS",
            "amount": 2000.00,
            "currency": "INR",
            "transactionReference": "TEST-001",
            "retryCount": %d
        }
        """.formatted(retryCount);

    MessageProperties properties = new MessageProperties();
    properties.setDeliveryTag(101L);

    return new Message(
            json.getBytes(StandardCharsets.UTF_8),
            properties
    );
}

    @Test
    void shouldAcknowledgeAfterSuccessfulProcessing() throws Exception {

        Message message = createMessage(0);

        listener.consumeNotificationEvent(message, channel);

        verify(notificationService, times(1))
                .processEvent(any());

        verify(channel, times(1))
                .basicAck(101L, false);

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void shouldPublishRetryAndAcknowledgeOriginalMessage()
            throws Exception {

        Message message = createMessage(0);

        doThrow(new RuntimeException("Temporary database failure"))
                .when(notificationService)
                .processEvent(any());

        doAnswer(invocation -> {

            CorrelationData correlationData =
                    invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(true, null)
            );

            return null;

        }).when(rabbitTemplate).send(
                anyString(),
                anyString(),
                any(Message.class),
                any(CorrelationData.class)
        );

        listener.consumeNotificationEvent(message, channel);

        verify(rabbitTemplate).send(
                eq(RabbitMQConfig.NOTIFICATION_RETRY_EXCHANGE),
                eq(RabbitMQConfig.RETRY_ROUTING_KEY_5S),
                any(Message.class),
                any(CorrelationData.class)
        );

        verify(channel).basicAck(101L, false);

        verify(channel, never())
                .basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

   @Test
void shouldPublishSecondRetryTo15SecondsQueue() throws Exception {

    Message message = createMessage(1);

    doThrow(new RuntimeException("Temporary failure"))
            .when(notificationService)
            .processEvent(any());

    doAnswer(invocation -> {

        CorrelationData correlationData =
                invocation.getArgument(3);

        correlationData.getFuture().complete(
                new CorrelationData.Confirm(true, null)
        );

        return null;

    }).when(rabbitTemplate).send(
            anyString(),
            anyString(),
            any(Message.class),
            any(CorrelationData.class)
    );

    listener.consumeNotificationEvent(message, channel);

    verify(rabbitTemplate).send(
            eq(RabbitMQConfig.NOTIFICATION_RETRY_EXCHANGE),
            eq(RabbitMQConfig.RETRY_ROUTING_KEY_15S),
            argThat(retryMessage ->
                    Integer.valueOf(2).equals(
                            retryMessage.getMessageProperties()
                                    .getHeaders()
                                    .get("retry-count")
                    )
            ),
            any(CorrelationData.class)
    );

    verify(channel).basicAck(101L, false);
}

    @Test
    void shouldNotAcknowledgeWhenRetryPublicationFails()
            throws Exception {

        Message message = createMessage(0);

        doThrow(new RuntimeException("Temporary database failure"))
                .when(notificationService)
                .processEvent(any());

        doThrow(new RuntimeException("RabbitMQ unavailable"))
                .when(rabbitTemplate).send(
                        anyString(),
                        anyString(),
                        any(Message.class),
                        any(CorrelationData.class)
                );

        listener.consumeNotificationEvent(message, channel);

        verify(channel).basicNack(101L, false, false);

        verify(channel, never())
                .basicAck(anyLong(), anyBoolean());
    }
}
