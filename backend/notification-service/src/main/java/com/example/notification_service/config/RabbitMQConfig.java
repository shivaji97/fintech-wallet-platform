
package com.example.notification_service.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableRabbit
public class RabbitMQConfig {

    public static final String WALLET_EVENTS_EXCHANGE =
            "wallet.events.exchange";

    public static final String WALLET_EVENTS_DLX =
            "wallet.events.dlx";

    public static final String NOTIFICATION_QUEUE =
            "notification.events.queue";

    public static final String NOTIFICATION_DLQ =
            "notification.events.dlq";

    public static final String NOTIFICATION_DLQ_ROUTING_KEY =
            "notification.events.dlq";

    public static final String ROUTING_KEY = "wallet.#";


public static final String NOTIFICATION_RETRY_EXCHANGE =
        "notification.retry.exchange";

public static final String RETRY_QUEUE_5S =
        "notification.retry.5s";

public static final String RETRY_QUEUE_15S =
        "notification.retry.15s";

public static final String RETRY_QUEUE_45S =
        "notification.retry.45s";

public static final String RETRY_QUEUE_135S =
        "notification.retry.135s";

public static final String RETRY_ROUTING_KEY_5S = "retry.5s";
public static final String RETRY_ROUTING_KEY_15S = "retry.15s";
public static final String RETRY_ROUTING_KEY_45S = "retry.45s";
public static final String RETRY_ROUTING_KEY_135S = "retry.135s";

public static final String MAIN_RETRY_ROUTING_KEY = "wallet.retry";

/**
 * Exchange used to route messages into retry queues.
 */
@Bean
public DirectExchange notificationRetryExchange() {

    return new DirectExchange(
            NOTIFICATION_RETRY_EXCHANGE,
            true,
            false
    );
}

/**
 * Retry queue: 5 seconds.
 */
@Bean
public Queue notificationRetryQueue5s() {

    return QueueBuilder.durable(RETRY_QUEUE_5S)
            .quorum()
            .ttl(5000)
            .deadLetterExchange(WALLET_EVENTS_EXCHANGE)
            .deadLetterRoutingKey(MAIN_RETRY_ROUTING_KEY)
            .build();
}

/**
 * Retry queue: 15 seconds.
 */
@Bean
public Queue notificationRetryQueue15s() {

    return QueueBuilder.durable(RETRY_QUEUE_15S)
            .quorum()
            .ttl(15000)
            .deadLetterExchange(WALLET_EVENTS_EXCHANGE)
            .deadLetterRoutingKey(MAIN_RETRY_ROUTING_KEY)
            .build();
}

/**
 * Retry queue: 45 seconds.
 */
@Bean
public Queue notificationRetryQueue45s() {

    return QueueBuilder.durable(RETRY_QUEUE_45S)
            .quorum()
            .ttl(45000)
            .deadLetterExchange(WALLET_EVENTS_EXCHANGE)
            .deadLetterRoutingKey(MAIN_RETRY_ROUTING_KEY)
            .build();
}

/**
 * Retry queue: 135 seconds.
 */
@Bean
public Queue notificationRetryQueue135s() {

    return QueueBuilder.durable(RETRY_QUEUE_135S)
            .quorum()
            .ttl(135000)
            .deadLetterExchange(WALLET_EVENTS_EXCHANGE)
            .deadLetterRoutingKey(MAIN_RETRY_ROUTING_KEY)
            .build();
}

/**
 * Retry queue bindings.
 */
@Bean
public Binding retryBinding5s() {

    return BindingBuilder
            .bind(notificationRetryQueue5s())
            .to(notificationRetryExchange())
            .with(RETRY_ROUTING_KEY_5S);
}

@Bean
public Binding retryBinding15s() {

    return BindingBuilder
            .bind(notificationRetryQueue15s())
            .to(notificationRetryExchange())
            .with(RETRY_ROUTING_KEY_15S);
}

@Bean
public Binding retryBinding45s() {

    return BindingBuilder
            .bind(notificationRetryQueue45s())
            .to(notificationRetryExchange())
            .with(RETRY_ROUTING_KEY_45S);
}

@Bean
public Binding retryBinding135s() {

    return BindingBuilder
            .bind(notificationRetryQueue135s())
            .to(notificationRetryExchange())
            .with(RETRY_ROUTING_KEY_135S);
}

/**
 * Route returned retry messages to the main notification queue.
 *
 * Your existing wallet.# binding also matches wallet.retry.
 * This explicit binding documents the retry route.
 */
@Bean
public Binding notificationRetryReturnBinding() {

    return BindingBuilder
            .bind(notificationQueue())
            .to(walletEventsExchange())
            .with(MAIN_RETRY_ROUTING_KEY);
}


    /**
     * Main durable topic exchange.
     */
    @Bean
    public TopicExchange walletEventsExchange() {
        return new TopicExchange(
                WALLET_EVENTS_EXCHANGE,
                true,
                false
        );
    }

    /**
     * Durable dead-letter exchange.
     */
    @Bean
    public DirectExchange walletEventsDeadLetterExchange() {
        return new DirectExchange(
                WALLET_EVENTS_DLX,
                true,
                false
        );
    }

    /**
     * Main durable quorum notification queue.
     */
    @Bean
    public Queue notificationQueue() {
        return QueueBuilder
                .durable(NOTIFICATION_QUEUE)
                .quorum()
                .deadLetterExchange(WALLET_EVENTS_DLX)
                .deadLetterRoutingKey(
                        NOTIFICATION_DLQ_ROUTING_KEY
                )
                .build();
    }

    /**
     * Durable quorum dead-letter queue.
     */
    @Bean
    public Queue notificationDeadLetterQueue() {
        return QueueBuilder
                .durable(NOTIFICATION_DLQ)
                .quorum()
                .build();
    }

    /**
     * Bind wallet events to notification queue.
     */
    @Bean
    public Binding notificationBinding() {
        return BindingBuilder
                .bind(notificationQueue())
                .to(walletEventsExchange())
                .with(ROUTING_KEY);
    }

    /**
     * Bind dead-letter queue to DLX.
     */
    @Bean
    public Binding notificationDeadLetterBinding() {
        return BindingBuilder
                .bind(notificationDeadLetterQueue())
                .to(walletEventsDeadLetterExchange())
                .with(NOTIFICATION_DLQ_ROUTING_KEY);
    }

    /**
     * RabbitMQ listener configuration.
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {

        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();

        factory.setConnectionFactory(connectionFactory);

        // Listener manually acknowledges messages.
    factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);

        // Rejected messages are not requeued.
        // RabbitMQ dead-letter configuration handles them.
        factory.setDefaultRequeueRejected(false);

        factory.setConcurrentConsumers(2);
        factory.setMaxConcurrentConsumers(5);

        factory.setPrefetchCount(10);

        factory.setContainerCustomizer(container ->
        container.setShutdownTimeout(30_000L)
);

        return factory;
    }
}
