package com.example.notification_service.monitoring;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class RabbitMQManagementClient {

    private final RestClient restClient;

    @Value("${rabbitmq.management.vhost}")
    private String vhost;

    public RabbitMQManagementClient(
            @Value("${rabbitmq.management.base-url}") String baseUrl,
            @Value("${rabbitmq.management.username}") String username,
            @Value("${rabbitmq.management.password}") String password) {

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeaders(headers ->
                        headers.setBasicAuth(username, password))
                .build();
    }

    public List<RabbitMQQueueResponse> getAllQueues() {

        try {

            List<RabbitMQQueueResponse> queues =
                    restClient.get()
                            .uri("/api/queues/{vhost}", vhost)
                            .retrieve()
                            .body(new org.springframework.core.ParameterizedTypeReference<>() {});

            return queues != null ? queues : List.of();

        } catch (Exception exception) {

            log.error(
                    "Failed to retrieve RabbitMQ queue statistics: {}",
                    exception.getMessage()
            );

            throw new IllegalStateException(
                    "Unable to retrieve RabbitMQ queue statistics",
                    exception
            );
        }
    }

    public RabbitMQQueueResponse getQueue(String queueName) {

        try {

            return restClient.get()
                    .uri(
                            "/api/queues/{vhost}/{queueName}",
                            vhost,
                            queueName
                    )
                    .retrieve()
                    .body(RabbitMQQueueResponse.class);

        } catch (Exception exception) {

            log.error(
                    "Failed to retrieve RabbitMQ queue: {}",
                    queueName,
                    exception
            );

            throw new IllegalStateException(
                    "Unable to retrieve RabbitMQ queue: " + queueName,
                    exception
            );
        }
    }
}
