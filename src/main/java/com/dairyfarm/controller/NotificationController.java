package com.dairyfarm.controller;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Notification APIs")
public class NotificationController {
    @Autowired private NotificationService notificationService;

    @Operation(summary = "View customer notifications")
    @GetMapping("/notifications")
    public ResponseEntity<Page<NotificationResponse>> inbox(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(notificationService.inbox(page, size));
    }

    @Operation(summary = "Mark a notification read")
    @PatchMapping("/notifications/{id}/read")
    public ResponseEntity<NotificationResponse> markRead(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markRead(id));
    }

    @GetMapping("/admin/notifications")
    @Operation(summary = "Read order confirmations, refund and inventory alerts")
    public ResponseEntity<Page<NotificationResponse>> alerts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(notificationService.inbox(page, size));
    }

    @PatchMapping("/admin/notifications/{id}/read")
    @Operation(summary = "Mark an admin alert read")
    public ResponseEntity<NotificationResponse> readAlert(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markRead(id));
    }
}
