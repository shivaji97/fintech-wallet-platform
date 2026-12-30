package com.example.wallet_service.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;

import com.example.wallet_service.entities.OutboxEvent;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.wallet_service.enums.OutboxStatus;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    // 1. Fetch events that are waiting to be published.
    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(
            OutboxStatus status,
            Pageable pageable
    );

    // 2. Fetch eligible events and lock them.
    // SKIP LOCKED allows multiple publisher instances
    // to process different events concurrently.
    @Query(value = """
            SELECT *
            FROM outbox_events
            WHERE status = 'PENDING'
            AND next_attempt_at <= :currentTime
            ORDER BY created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> findPendingEventsForUpdate(
            @Param("currentTime") Instant currentTime,
            @Param("batchSize") int batchSize
    );

    // 3. Update event status.
    @Modifying
    @Query("""
            UPDATE OutboxEvent e
            SET e.status = :status
            WHERE e.id = :id
            """)
    int updateStatus(
            @Param("id") Long id,
            @Param("status") OutboxStatus status
    );

      // Recover events whose processing lease has expired.
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Transactional
@Query(value = """
        UPDATE outbox_events
        SET status = :pendingStatus
        WHERE status = :processingStatus
        AND next_attempt_at <= :now
        """, nativeQuery = true)
int recoverExpiredProcessingEvents(
        @Param("now") Instant now,
        @Param("pendingStatus") String pendingStatus,
        @Param("processingStatus") String processingStatus
);

    // 4. Find events by status and retry time.
    List<OutboxEvent> findByStatusAndNextAttemptAtLessThanEqual(
            OutboxStatus status,
            Instant currentTime,
            Pageable pageable
    );

    // 5. Count events by status for monitoring.
    long countByStatus(OutboxStatus status);


}
