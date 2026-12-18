package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Subscription APIs")
public class SubscriptionController {
    @Autowired private SubscriptionService subscriptionService;

    @Operation(summary = "Start a COD milk subscription")
    @PostMapping("/subscriptions")
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @Valid @RequestBody SubscriptionRequest request) {
        return ResponseEntity.ok(subscriptionService.createSubscription(request));
    }

    @Operation(summary = "View my subscriptions and estimated costs")
    @GetMapping("/subscriptions/my-subscriptions")
    public ResponseEntity<Page<SubscriptionResponse>> getUserSubscriptions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(subscriptionService.getUserSubscriptions(page, size));
    }

    @Operation(summary = "Pause scheduled milk deliveries")
    @PatchMapping({"/subscriptions/{id}/pause", "/admin/subscriptions/{id}/pause"})
    public ResponseEntity<SubscriptionResponse> pauseSubscription(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.pauseSubscription(id));
    }

    @Operation(summary = "Resume scheduled milk deliveries")
    @PatchMapping({"/subscriptions/{id}/resume", "/admin/subscriptions/{id}/resume"})
    public ResponseEntity<SubscriptionResponse> resumeSubscription(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.resumeSubscription(id));
    }

    @Operation(summary = "Cancel scheduled milk deliveries")
    @PatchMapping({"/subscriptions/{id}/cancel", "/admin/subscriptions/{id}/cancel"})
    public ResponseEntity<SubscriptionResponse> cancelSubscription(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.cancelSubscription(id));
    }

    @Operation(summary = "Renew scheduled milk deliveries")
    @PatchMapping({"/subscriptions/{id}/renew", "/admin/subscriptions/{id}/renew"})
    public ResponseEntity<SubscriptionResponse> renewSubscription(
            @PathVariable Long id, @Valid @RequestBody RenewRequest request) {
        return ResponseEntity.ok(subscriptionService.renewSubscription(id, request));
    }

    @Operation(summary = "Skip scheduled milk deliveries")
    @PatchMapping({"/subscriptions/{id}/skip", "/admin/subscriptions/{id}/skip"})
    public ResponseEntity<SubscriptionResponse> skipDelivery(
            @PathVariable Long id, @Valid @RequestBody SkipRequest request) {
        return ResponseEntity.ok(subscriptionService.skipDelivery(id, request));
    }
}
