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
@RequestMapping("/api/admin/deliveries")
@Tag(name = "Delivery APIs")
public class DeliveryController {
    @Autowired private DeliveryService deliveryService;

    @Operation(summary = "Assign or reassign a delivery")
    @PostMapping
    public ResponseEntity<DeliveryResponse> assignDelivery(
            @Valid @RequestBody DeliveryRequest request) {
        return ResponseEntity.ok(deliveryService.assignDelivery(request));
    }

    @Operation(summary = "List assigned deliveries")
    @GetMapping
    public ResponseEntity<Page<DeliveryResponse>> getDeliveries(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(deliveryService.getDeliveries(page, size));
    }

    @Operation(summary = "Dispatch, complete or cancel a delivery")
    @PatchMapping("/{id}/status")
    public ResponseEntity<DeliveryResponse> updateDeliveryStatus(
            @PathVariable Long id, @Valid @RequestBody DeliveryStatusRequest request) {
        return ResponseEntity.ok(deliveryService.updateDeliveryStatus(id, request));
    }
}
