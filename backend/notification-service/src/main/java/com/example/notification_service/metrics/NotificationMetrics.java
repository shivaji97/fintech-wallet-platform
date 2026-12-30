package com.example.notification_service.metrics;

import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;


@Component
public class NotificationMetrics {

    private final Counter processedCounter;
    private final Counter failedCounter;
    private final Counter retriedCounter;
    private final Counter dlqCounter;

    public NotificationMetrics(MeterRegistry meterRegistry) {

        this.processedCounter = Counter.builder("notifications.processed")
                .description("Total successfully processed notifications")
                .register(meterRegistry);

        this.failedCounter = Counter.builder("notifications.failed")
                .description("Total notification processing failures")
                .register(meterRegistry);

        this.retriedCounter = Counter.builder("notifications.retried")
                .description("Total notifications successfully published for retry")
                .register(meterRegistry);

        this.dlqCounter = Counter.builder("notifications.dlq")
                .description("Total notifications successfully published to DLQ")
                .register(meterRegistry);
    }

    public void incrementProcessed() {
        processedCounter.increment();
    }

    public void incrementFailed() {
        failedCounter.increment();
    }

    public void incrementRetried() {
        retriedCounter.increment();
    }

    public void incrementDlq() {
        dlqCounter.increment();
    }

}
