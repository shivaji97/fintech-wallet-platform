package com.example.notification_service.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import com.example.notification_service.dto.NotificationCountResponse;
import com.example.notification_service.dto.NotificationResponse;
import com.example.notification_service.dto.PageResponse;
import com.example.notification_service.service.NotificationService;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // ==========================================
    // GET NOTIFICATIONS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<NotificationResponse>>
            getNotifications(

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            Authentication authentication) {

        Long userId = (Long) authentication.getPrincipal();

        PageResponse<NotificationResponse> response =
            notificationService.getNotifications(
                userId,
                page,
                size
            );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // GET UNREAD COUNT
    // ==========================================

    @GetMapping("/unread-count")
    public ResponseEntity<NotificationCountResponse> getUnreadCount(
            Authentication authentication) {

        Long userId = (Long) authentication.getPrincipal();

        return ResponseEntity.ok(
            notificationService.getUnreadCount(userId)
        );
    }

    // ==========================================
    // MARK ONE AS READ
    // ==========================================

    @PatchMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long id,
            Authentication authentication) {

        Long userId = (Long) authentication.getPrincipal();

        NotificationResponse response =
            notificationService.markAsRead(userId, id);

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // MARK ALL AS READ
    // ==========================================

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(
            Authentication authentication) {

        Long userId = (Long) authentication.getPrincipal();

        notificationService.markAllAsRead(userId);

        return ResponseEntity.noContent().build();
    }
}
