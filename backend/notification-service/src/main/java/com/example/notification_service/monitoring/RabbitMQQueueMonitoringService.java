package com.example.notification_service.monitoring;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class RabbitMQQueueMonitoringService {

    private final RabbitMQManagementClient managementClient;

    private final RabbitMQQueueAlertService alertService;

    private final Map<String, RabbitMQQueueResponse> queueStatistics =
            new ConcurrentHashMap<>();

    @Value("${rabbitmq.monitoring.enabled:true}")
    private boolean monitoringEnabled;

    @Value("${rabbitmq.monitoring.queues}")
    private List<String> monitoredQueues;

    @Scheduled(
        fixedDelayString = "${rabbitmq.monitoring.refresh-interval:10000}"
    )
    public void refreshQueueStatistics() {

        if (!monitoringEnabled) {
            return;
        }

        try {

            List<RabbitMQQueueResponse> allQueues =
                    managementClient.getAllQueues();

            for (String queueName : monitoredQueues) {

                allQueues.stream()
                        .filter(queue -> queueName.equals(queue.getName()))
                        .findFirst()
                        .ifPresentOrElse(
                                queue -> {
                                    queueStatistics.put(queueName, queue);

                                    log.info(
                                        "RabbitMQ Queue: {}, State: {}, "
                                        + "Messages: {}, Ready: {}, "
                                        + "Unacked: {}, Consumers: {}",
                                        queue.getName(),
                                        queue.getState(),
                                        queue.getMessages(),
                                        queue.getMessagesReady(),
                                        queue.getMessagesUnacknowledged(),
                                        queue.getConsumers()
                                    );
                                },
                                () -> log.warn(
                                    "Monitored RabbitMQ queue not found: {}",
                                    queueName
                                )
                        );
            }

            alertService.evaluate(getAllQueueStatistics());

        } catch (Exception exception) {

            log.error(
                "RabbitMQ queue monitoring refresh failed: {}",
                exception.getMessage()
            );
        }
    }

    public RabbitMQQueueResponse getQueueStatistics(String queueName) {
        return queueStatistics.get(queueName);
    }

    public Map<String, RabbitMQQueueResponse> getAllQueueStatistics() {
        return Map.copyOf(queueStatistics);
    }
}
