package com.dairyfarm.controller;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin APIs")
public class AdminController {
    @Autowired private AdminService adminService;

    @Operation(summary = "View customer, inventory, order and revenue totals")
    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> getDashboardStatistics() {
        return ResponseEntity.ok(adminService.getDashboardStatistics());
    }

    @Operation(summary = "List all users")
    @GetMapping("/users")
    public ResponseEntity<Page<UserResponse>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.getAllUsers(page, size));
    }

    @Operation(summary = "List all orders")
    @GetMapping("/orders")
    public ResponseEntity<Page<OrderResponse>> getAllOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.getAllOrders(page, size));
    }

    @Operation(summary = "List all payments")
    @GetMapping("/payments")
    public ResponseEntity<Page<PaymentResponse>> getAllPayments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.getAllPayments(page, size));
    }

    @Operation(summary = "List all subscriptions")
    @GetMapping("/subscriptions")
    public ResponseEntity<Page<SubscriptionResponse>> getAllSubscriptions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.getAllSubscriptions(page, size));
    }

    @Operation(summary = "Daily, week-to-date and month-to-date collected sales")
    @GetMapping("/reports/sales")
    public ResponseEntity<SalesResponse> salesReport(
            @RequestParam(required = false) LocalDate date) {
        return ResponseEntity.ok(adminService.salesReport(date));
    }

    @Operation(summary = "Total successful payments in INR")
    @GetMapping("/reports/revenue")
    public ResponseEntity<BigDecimal> getTotalRevenue() {
        return ResponseEntity.ok(adminService.getTotalRevenue());
    }
}
