package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import com.dairyfarm.entity.PaymentScreenshot;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.Page;

public interface PaymentService {
    PaymentResponse submitReference(Long id, RazorpayMeReferenceRequest request, MultipartFile screenshot);

    PaymentScreenshot screenshot(Long paymentId);

    PaymentResponse verifyRazorpayMe(Long id, RazorpayMeVerificationRequest request);

    PaymentResponse rejectRazorpayMe(Long id, RazorpayMeRejectionRequest request);

    PaymentResponse recordRazorpayMeRefund(Long id, RazorpayMeRefundRequest request);

    CheckoutResponse createPayment(PaymentRequest request);

    PaymentResponse verifyPayment(VerifyPaymentRequest request);

    void webhook(byte[] body, String signature);

    PaymentResponse refund(Long id);

    PaymentResponse confirmCod(Long id);

    Page<PaymentResponse> getAllPayments(int page, int size);

    Page<PaymentResponse> history(int page, int size);
}
