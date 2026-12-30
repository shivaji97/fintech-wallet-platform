package com.example.wallet_service.entities;

import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import com.example.wallet_service.enums.OutboxStatus;

import lombok.Setter;

@Entity
@Table(
    name = "outbox_events",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_outbox_event_id",
            columnNames = "event_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_outbox_status_created",
            columnList = "status, created_at"
        ),
        @Index(
            name = "idx_outbox_next_attempt",
            columnList = "status, next_attempt_at"
        )
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
        name = "event_id",
        nullable = false,
        updatable = false,
        length = 36
    )
    private String eventId;

    @Column(
        name = "aggregate_type",
        nullable = false,
        length = 100
    )
    private String aggregateType;

    @Column(
        name = "aggregate_id",
        nullable = false,
        length = 100
    )
    private String aggregateId;

    @Column(
        name = "event_type",
        nullable = false,
        length = 100
    )
    private String eventType;

    @Column(
        name = "routing_key",
        nullable = false,
        length = 150
    )
    private String routingKey;

    @Column(
        name = "payload",
        nullable = false,
        columnDefinition = "TEXT"
    )
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "status",
        nullable = false,
        length = 20
    )
    private OutboxStatus status;

    @Column(
        name = "retry_count",
        nullable = false
    )
    private Integer retryCount;

    @Column(
        name = "next_attempt_at"
    )
    private Instant nextAttemptAt;

    @Column(
        name = "last_error",
        columnDefinition = "TEXT"
    )
    private String lastError;

    @CreationTimestamp
    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Version
    private Long version;

    @PrePersist
    public void initializeDefaults() {

        if (eventId == null || eventId.isBlank()) {
            eventId = UUID.randomUUID().toString();
        }

        if (status == null) {
            status = OutboxStatus.PENDING;
        }

        if (retryCount == null) {
            retryCount = 0;
        }

        if (nextAttemptAt == null) {
            nextAttemptAt = Instant.now();
        }
    }
}
