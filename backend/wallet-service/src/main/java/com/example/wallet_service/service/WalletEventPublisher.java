package com.example.wallet_service.service;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.wallet_service.dto.NotificationEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class WalletEventPublisher {

    private static final String EXCHANGE =
        "wallet.events.exchange";

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    public WalletEventPublisher(
        RabbitTemplate rabbitTemplate,
        ObjectMapper objectMapper) {

    this.rabbitTemplate = rabbitTemplate;
    this.objectMapper = objectMapper;
}

    public void publishAfterCommit(
            NotificationEvent event,
            String routingKey) {

                log.info(
                "Preparing wallet event. EventId={}, EventType={}, RoutingKey={}",
                event.getEventId(),
                event.getEventType(),
                routingKey
        );

        Runnable publishTask = () -> {

            try {

                log.info(
                        "Publishing event to RabbitMQ. Exchange={}, RoutingKey={}, EventId={}",
                        EXCHANGE,
                        routingKey,
                        event.getEventId()
                );

                String message =
                    objectMapper.writeValueAsString(event);

                rabbitTemplate.convertAndSend(
                    EXCHANGE,
                    routingKey,
                    message
                );

                log.info(
                        "RabbitMQ send completed. EventId={}",
                        event.getEventId()
                );

            } catch (JsonProcessingException exception) {

                log.error(
                    "Failed to serialize wallet event: {}",
                    event.getEventId(),
                    exception
                );

            } catch (Exception exception) {

                log.error(
                        "RabbitMQ event publishing failed. EventId={}",
                        event.getEventId(),
                        exception
                );
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            log.info(
                    "Transaction synchronization active. Registering afterCommit callback."
            );
            TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        log.info(
                                    "Database transaction committed. Executing event publisher."
                            );
                        publishTask.run();
                    }
                }
            );

        } else {
            log.warn(
                    "Transaction synchronization inactive. Publishing event immediately."
            );
            publishTask.run();
        }
    }
}
