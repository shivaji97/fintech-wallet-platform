package com.example.notification_service.service;

import lombok.RequiredArgsConstructor;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;
import com.example.notification_service.dto.NotificationCountResponse;
import com.example.notification_service.dto.NotificationEvent;
import com.example.notification_service.dto.NotificationResponse;
import com.example.notification_service.dto.PageResponse;
import com.example.notification_service.entity.Notification;
import com.example.notification_service.enums.NotificationType;
import com.example.notification_service.exception.NotificationNotFoundException;
import com.example.notification_service.repository.NotificationRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    // ==========================================
    // 1. PROCESS RABBITMQ EVENT
    // ==========================================


@Transactional
public void processEvent(NotificationEvent event) {

    // 1. Validate incoming event
    if (event == null
            || event.getEventId() == null
            || event.getEventId().isBlank()
            || event.getUserId() == null
            || event.getUserId() <= 0
            || event.getEventType() == null
            || event.getEventType().isBlank()) {

        throw new IllegalArgumentException(
                "Invalid notification event"
        );
    }

    // 2. Convert event type
    NotificationType type;

    try {
        type = NotificationType.valueOf(event.getEventType());

    } catch (IllegalArgumentException exception) {

        throw new IllegalArgumentException(
                "Unsupported notification event type: "
                        + event.getEventType(),
                exception
        );
    }

    // 3. Prepare notification content
    String title;
    String message;

    String amount = event.getAmount() == null
            ? ""
            : event.getAmount().toPlainString();

    String currency = event.getCurrency() == null
            ? ""
            : event.getCurrency();

    switch (type) {

        case WALLET_CREATED -> {
            title = "Wallet Created";
            message = "Your wallet has been created successfully.";
        }

        case DEPOSIT_SUCCESS -> {
            title = "Money Credited";
            message = currency + " " + amount
                    + " has been credited to your wallet.";
        }

        case WITHDRAWAL_SUCCESS -> {
            title = "Money Debited";
            message = currency + " " + amount
                    + " has been debited from your wallet.";
        }

        case TRANSFER_SENT -> {
            title = "Transfer Successful";
            message = currency + " " + amount
                    + " has been transferred successfully.";
        }

        case TRANSFER_RECEIVED -> {
            title = "Money Received";
            message = currency + " " + amount
                    + " has been received in your wallet.";
        }

        default -> throw new IllegalArgumentException(
                "Unsupported notification type: " + type
        );
    }

    // 4. Atomically insert notification.
    // If this eventId already exists, PostgreSQL inserts nothing.
    int insertedRows = notificationRepository.insertIfNotExists(
            event.getEventId(),
            event.getUserId(),
            event.getWalletId(),
            type.name(),
            title,
            message,
            event.getTransactionReference(),
            event.getTransferReference(),
            event.getAmount(),
            event.getCurrency()
    );

    // 5. Log the result
    if (insertedRows == 1) {

        log.info(
                "Notification saved successfully. Event ID: {}",
                event.getEventId()
        );

    } else {

        log.info(
                "Duplicate notification ignored. Event ID: {}",
                event.getEventId()
        );
    }
}


    // ==========================================
    // 2. GET PAGINATED NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getNotifications(
            Long userId,
            int page,
            int size) {

        validatePagination(page, size);

        Page<Notification> notificationPage =
            notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                userId,
                PageRequest.of(
                    page,
                    size,
                    Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                    )
                )
            );

        List<NotificationResponse> content =
            notificationPage.getContent()
                .stream()
                .map(this::mapToResponse)
                .toList();

        return PageResponse.<NotificationResponse>builder()
            .content(content)
            .page(notificationPage.getNumber())
            .size(notificationPage.getSize())
            .totalElements(notificationPage.getTotalElements())
            .totalPages(notificationPage.getTotalPages())
            .first(notificationPage.isFirst())
            .last(notificationPage.isLast())
            .empty(notificationPage.isEmpty())
            .build();
    }

    // ==========================================
    // 3. GET UNREAD COUNT
    // ==========================================

    @Transactional(readOnly = true)
    public NotificationCountResponse getUnreadCount(Long userId) {

        long count =
            notificationRepository.countByUserIdAndReadFalse(userId);

        return new NotificationCountResponse(count);
    }

    // ==========================================
    // 4. MARK ONE NOTIFICATION AS READ
    // ==========================================

    @Transactional
    public NotificationResponse markAsRead(
            Long userId,
            Long notificationId) {

        Notification notification =
            notificationRepository.findByIdAndUserId(
                notificationId,
                userId
            ).orElseThrow(() ->
                new NotificationNotFoundException(
                    "Notification not found: " + notificationId
                )
            );

        notification.setRead(true);

        Notification saved =
            notificationRepository.save(notification);

        return mapToResponse(saved);
    }

    // ==========================================
    // 5. MARK ALL NOTIFICATIONS AS READ
    // ==========================================

    @Transactional
public void markAllAsRead(Long userId) {

    notificationRepository.markAllAsReadByUserId(userId);
}

    // ==========================================
    // 6. VALIDATE PAGINATION
    // ==========================================

    private void validatePagination(int page, int size) {

        if (page < 0) {
            throw new IllegalArgumentException(
                "Page number cannot be negative"
            );
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                "Page size must be between 1 and 100"
            );
        }
    }

    // ==========================================
    // 7. ENTITY TO RESPONSE MAPPING
    // ==========================================

    private NotificationResponse mapToResponse(
            Notification notification) {

        return NotificationResponse.builder()
            .notificationId(notification.getId())
            .notificationType(notification.getNotificationType())
            .title(notification.getTitle())
            .message(notification.getMessage())
            .transactionReference(
                notification.getTransactionReference()
            )
            .transferReference(
                notification.getTransferReference()
            )
            .amount(notification.getAmount())
            .currency(notification.getCurrency())
            .read(notification.isRead())
            .createdAt(notification.getCreatedAt())
            .build();
    }
}
