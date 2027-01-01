package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import com.dairyfarm.entity.PaymentScreenshot;
import org.springframework.data.domain.Page;

public interface PaymentService {
    PaymentResponse status(Long orderId);

    PaymentScreenshot screenshot(Long paymentId);

    PaymentResponse recordRazorpayMeRefund(Long id, RazorpayMeRefundRequest request);

    CheckoutResponse createPayment(PaymentRequest request);

    PaymentResponse verifyPayment(VerifyPaymentRequest request);

    void webhook(byte[] body, String signature);

    PaymentResponse refund(Long id);

    PaymentResponse confirmCod(Long id);

    Page<PaymentResponse> getAllPayments(int page, int size);

    Page<PaymentResponse> history(int page, int size);
}
