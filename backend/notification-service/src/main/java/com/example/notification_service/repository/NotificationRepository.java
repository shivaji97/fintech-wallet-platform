package com.example.notification_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import com.example.notification_service.entity.Notification;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    boolean existsByEventId(String eventId);

    Page<Notification> findByUserIdOrderByCreatedAtDescIdDesc(
            Long userId,
            Pageable pageable
    );

    Optional<Notification> findByIdAndUserId(
            Long id,
            Long userId
    );

    long countByUserIdAndReadFalse(Long userId);

    long countByEventId(String eventId);

    @Modifying
    @Query(value = """
        INSERT INTO notifications (
            event_id,
            user_id,
            wallet_id,
            notification_type,
            title,
            message,
            transaction_reference,
            transfer_reference,
            amount,
            currency,
            is_read,
            created_at
        )
        VALUES (
            :eventId,
            :userId,
            :walletId,
            :notificationType,
            :title,
            :message,
            :transactionReference,
            :transferReference,
            :amount,
            :currency,
            false,
            CURRENT_TIMESTAMP
        )
        ON CONFLICT (event_id) DO NOTHING
        """, nativeQuery = true)
    int insertIfNotExists(
            @Param("eventId") String eventId,
            @Param("userId") Long userId,
            @Param("walletId") Long walletId,
            @Param("notificationType") String notificationType,
            @Param("title") String title,
            @Param("message") String message,
            @Param("transactionReference") String transactionReference,
            @Param("transferReference") String transferReference,
            @Param("amount") BigDecimal amount,
            @Param("currency") String currency
    );

    @Modifying
    @Query("""
        UPDATE Notification n
        SET n.read = true
        WHERE n.userId = :userId
        AND n.read = false
        """)
    int markAllAsReadByUserId(@Param("userId") Long userId);
}
