package com.example.notification_service.listener;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.GetResponse;

class RabbitMQRedeliveryIntegrationTest {

    private static final String QUEUE =
            "notification.events.queue";

    private static final String EXCHANGE =
            "wallet.events.exchange";

    private static final String ROUTING_KEY =
            "wallet.redelivery.test";

    @Test
    void shouldRedeliverUnacknowledgedMessageAfterChannelCloses()
            throws Exception {

        ConnectionFactory factory = new ConnectionFactory();

        factory.setHost("localhost");
        factory.setPort(5672);
        factory.setUsername("guest");
        factory.setPassword("guest");
        factory.setVirtualHost("/");

        String eventId = "redelivery-" + UUID.randomUUID();

        String json = """
                {
                    "eventId": "%s",
                    "userId": 1,
                    "walletId": 1,
                    "eventType": "DEPOSIT_SUCCESS",
                    "amount": 2000.00,
                    "currency": "INR",
                    "transactionReference": "REDELIVERY-TEST"
                }
                """.formatted(eventId);

        byte[] body = json.getBytes(StandardCharsets.UTF_8);

        // Step 1: Publish a persistent message.
        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {

            AMQP.BasicProperties properties =
                    new AMQP.BasicProperties.Builder()
                            .contentType("application/json")
                            .deliveryMode(2)
                            .messageId(eventId)
                            .build();

            channel.basicPublish(
                    EXCHANGE,
                    ROUTING_KEY,
                    true,
                    properties,
                    body
            );
        }

        // Step 2: Receive the message without acknowledging it.
        GetResponse firstDelivery;

        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {

            firstDelivery = waitForMessage(channel);

            assertNotNull(
                    firstDelivery,
                    "Message should be available for first delivery"
            );

            assertFalse(
                    firstDelivery.getEnvelope().isRedeliver(),
                    "First delivery should not be marked as redelivered"
            );

            assertTrue(
                    new String(
                            firstDelivery.getBody(),
                            StandardCharsets.UTF_8
                    ).contains(eventId)
            );

            // Intentionally do NOT ACK.
            // Closing this channel should requeue the unacknowledged message.
        }

        // Step 3: Reconnect and receive the same message again.
        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {

            GetResponse secondDelivery = waitForMessage(channel);

            assertNotNull(
                    secondDelivery,
                    "Unacknowledged message should be redelivered"
            );

            try {

                assertTrue(
                        secondDelivery.getEnvelope().isRedeliver(),
                        "RabbitMQ should mark the second delivery as redelivered"
                );

                assertTrue(
                        new String(
                                secondDelivery.getBody(),
                                StandardCharsets.UTF_8
                        ).contains(eventId),
                        "Redelivered message should have the same event ID"
                );

            } finally {

                // Acknowledge the test message so it does not remain
                // in the production queue.
                channel.basicAck(
                        secondDelivery.getEnvelope().getDeliveryTag(),
                        false
                );
            }
        }
    }

    private GetResponse waitForMessage(Channel channel)
            throws Exception {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(10);

        while (System.nanoTime() < deadline) {

            GetResponse response = channel.basicGet(QUEUE, false);

            if (response != null) {
                return response;
            }

            Thread.sleep(100);
        }

        return null;
    }
}
