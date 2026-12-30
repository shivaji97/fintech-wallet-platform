package com.example.wallet_service.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE =
        "wallet.events.exchange";

    @Bean
    public TopicExchange walletEventsExchange() {

        return new TopicExchange(
            EXCHANGE,
            true,
            false
        );
    }
}
