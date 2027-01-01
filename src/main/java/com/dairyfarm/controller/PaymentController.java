package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.config.RazorpayConfig;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Payment APIs")
public class PaymentController {
    @Autowired private PaymentService paymentService;

    @Autowired private RazorpayConfig config;

    @Operation(summary = "Check Standard Checkout availability without exposing credentials")
    @GetMapping("/payments/options")
    public java.util.Map<String, Boolean> options() {
        return java.util.Map.of("online", config.enabled());
    }

    @Operation(summary = "Reconcile this customer's payment with Razorpay before retrying")
    @GetMapping("/payments/status/{orderId}")
    public ResponseEntity<PaymentResponse> status(@PathVariable Long orderId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(paymentService.status(orderId));
    }

    @Operation(summary = "Admin • View a customer payment screenshot")
    @GetMapping("/admin/payments/{paymentId}/screenshot")
    public ResponseEntity<byte[]> screenshot(@PathVariable Long paymentId) {
        var screenshot = paymentService.screenshot(paymentId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(screenshot.getContentType()))
                .body(screenshot.getImage());
    }

    @Operation(summary = "Admin • Record a processed full refund from the live Razorpay dashboard")
    @PostMapping("/admin/orders/{id}/razorpay-me/refund")
    public ResponseEntity<PaymentResponse> recordRazorpayMeRefund(
            @PathVariable Long id, @Valid @RequestBody RazorpayMeRefundRequest request) {
        return ResponseEntity.ok(paymentService.recordRazorpayMeRefund(id, request));
    }

    @Operation(summary = "Create or reuse a Razorpay Checkout order",
            description = "Use the numeric ID of your reserved order. Amount is returned in INR paise. A 409 requires a status refresh.")
    @PostMapping("/payments/create-order")
    public ResponseEntity<CheckoutResponse> createPayment(
            @Valid @RequestBody PaymentRequest request) {
        CheckoutResponse checkout = paymentService.createPayment(request);
        // A retry may discover an existing capture. Commit reconciliation before returning 409.
        if (checkout == null)
            throw new ApiException(409, "Check payment status before retrying.");
        return ResponseEntity.ok(checkout);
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
