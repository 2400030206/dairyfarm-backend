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
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Payment APIs")
public class PaymentController {
    @Autowired private PaymentService paymentService;

    @Operation(summary = "Submit a Razorpay.me receipt for my reserved order",
            description = "Pay the exact INR order total with the order number as the note. Submission only sets UNDER_VERIFICATION.")
    @PostMapping("/payments/razorpay-me/{id}/reference")
    public ResponseEntity<PaymentResponse> submitReference(
            @PathVariable Long id, @Valid @RequestBody RazorpayMeReferenceRequest request) {
        return ResponseEntity.ok(paymentService.submitReference(id, request, null));
    }

    @Operation(summary = "Submit my UTR with an optional private JPEG or PNG receipt (2 MB)")
    @PostMapping(value = "/payments/razorpay-me/{id}/receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PaymentResponse> receipt(
            @PathVariable Long id,
            @Valid @ModelAttribute RazorpayMeReceiptRequest request) {
        return ResponseEntity.ok(paymentService.submitReference(id, request, request.getScreenshot()));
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

    @Operation(summary = "Admin • Match captured Razorpay.me dashboard details and confirm the order",
            description = "Manually check the live dashboard first. Enter the amount, order note, payment ID and any submitted UTR for this order ID.")
    @PostMapping("/admin/orders/{id}/razorpay-me/verify")
    public ResponseEntity<PaymentResponse> verifyRazorpayMe(
            @PathVariable Long id, @Valid @RequestBody RazorpayMeVerificationRequest request) {
        return ResponseEntity.ok(paymentService.verifyRazorpayMe(id, request));
    }

    @Operation(summary = "Admin • Reject an unmatched Razorpay.me reference and release stock")
    @PostMapping("/admin/orders/{id}/razorpay-me/reject")
    public ResponseEntity<PaymentResponse> rejectRazorpayMe(
            @PathVariable Long id, @Valid @RequestBody RazorpayMeRejectionRequest request) {
        return ResponseEntity.ok(paymentService.rejectRazorpayMe(id, request));
    }

    @Operation(summary = "Admin • Record a processed full refund from the live Razorpay dashboard")
    @PostMapping("/admin/orders/{id}/razorpay-me/refund")
    public ResponseEntity<PaymentResponse> recordRazorpayMeRefund(
            @PathVariable Long id, @Valid @RequestBody RazorpayMeRefundRequest request) {
        return ResponseEntity.ok(paymentService.recordRazorpayMeRefund(id, request));
    }

    @Operation(summary = "Create or reuse a Razorpay Checkout order")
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
