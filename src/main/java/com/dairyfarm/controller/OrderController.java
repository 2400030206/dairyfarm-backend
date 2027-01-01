package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.enums.PaymentMethod;
import com.dairyfarm.exception.ApiException;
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
@Tag(name = "Order APIs")
public class OrderController {
    @Autowired private OrderService orderService;

    @Operation(summary = "Review the current cart, delivery stock and discount without reserving anything")
    @PostMapping("/orders/preview")
    public ResponseEntity<CheckoutPreview> preview(@Valid @RequestBody OrderRequest request) {
        return ResponseEntity.ok(orderService.preview(request));
    }

    @Operation(summary = "Check out using current stock and prices")
    @PostMapping("/orders/place")
    public ResponseEntity<OrderResponse> placeOrder(@Valid @RequestBody OrderRequest request) {
        return ResponseEntity.ok(orderService.placeOrder(request));
    }

    @Operation(summary = "Confirm cash on delivery, leaving collection pending",
            description = "Send CASH_ON_DELIVERY and a unique checkoutId with the reviewed cart.")
    @PostMapping("/orders/cod")
    public ResponseEntity<OrderResponse> cod(@Valid @RequestBody OrderRequest request) {
        if (request.getPaymentMethod() != PaymentMethod.CASH_ON_DELIVERY
                || request.getCheckoutId() == null)
            throw new ApiException("Cash on delivery and checkoutId required");
        return ResponseEntity.ok(orderService.placeOrder(request));
    }

    @Operation(summary = "View my order history")
    @GetMapping("/orders/my-orders")
    public ResponseEntity<Page<OrderResponse>> getUserOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(orderService.getUserOrders(page, size));
    }

    @Operation(summary = "View my order")
    @GetMapping("/orders/{id}")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @Operation(summary = "Track my order and assigned delivery")
    @GetMapping("/orders/{id}/track")
    public ResponseEntity<TrackingResponse> trackOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.trackOrder(id));
    }

    @Operation(summary = "Cancel before packing")
    @PatchMapping("/orders/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }

    @Operation(summary = "Advance or cancel an order")
    @PatchMapping("/admin/orders/{id}/status")
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long id, @Valid @RequestBody OrderStatusRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request));
    }
}
