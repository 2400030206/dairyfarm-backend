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
@Tag(name = "Payment APIs")
public class PaymentController {
    @Autowired private PaymentService paymentService;

    @Operation(summary = "Create or reuse a Razorpay test order")
    @PostMapping("/payments/create")
    public ResponseEntity<CheckoutResponse> createPayment(
            @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.ok(paymentService.createPayment(request));
    }

    @Operation(summary = "Verify Checkout signature and captured amount")
    @PostMapping("/payments/verify")
    public ResponseEntity<PaymentResponse> verifyPayment(
            @Valid @RequestBody VerifyPaymentRequest request) {
        return ResponseEntity.ok(paymentService.verifyPayment(request));
    }

    @Operation(summary = "Receive a signed Razorpay event using the raw body")
    @PostMapping("/payments/webhook")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> webhook(
            @RequestBody byte[] body, @RequestHeader("X-Razorpay-Signature") String signature) {
        paymentService.webhook(body, signature);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List my transactions")
    @GetMapping("/payments/history")
    public ResponseEntity<Page<PaymentResponse>> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(paymentService.history(page, size));
    }

    @Operation(summary = "Confirm receipt of cash")
    @PatchMapping("/admin/orders/{id}/confirm-cod")
    public ResponseEntity<PaymentResponse> confirmCod(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.confirmCod(id));
    }

    @Operation(summary = "Request or refresh a full refund")
    @PostMapping("/admin/orders/{id}/refund")
    public ResponseEntity<PaymentResponse> refund(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.refund(id));
    }
}
