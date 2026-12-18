package com.dairyfarm.serviceimpl;

import com.dairyfarm.config.RazorpayConfig;
import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.security.Signatures;
import com.dairyfarm.service.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
@Transactional
public class PaymentServiceImpl implements PaymentService {
    @Autowired private PaymentRepository payments;

    @Autowired private OrderWorkflow workflow;

    @Autowired private RazorpayGateway gateway;

    @Autowired private RazorpayConfig config;

    @Autowired private CurrentUser current;

    @Autowired private ObjectMapper mapper;

    @Override
    public CheckoutResponse createPayment(PaymentRequest request) {
        config.requireEnabled();
        Order order = workflow.lock(request.getOrderId());
        current.checkOwner(order.getUser());
        if (order.getOrderStatus() != OrderStatus.PENDING_PAYMENT || workflow.expired(order)) {
            throw new ApiException("Order is not awaiting online payment");
        }
        Payment payment = payments.findByOrder(order);
        if (payment.getGatewayOrderId() == null) {
            JsonNode remote = gateway.create(order.getOrderNumber(), paise(payment));
            checkAmount(remote, payment);
            String id = remote.path("id").asText();
            if (!id.matches("order_[A-Za-z0-9]+")
                    || !order.getOrderNumber().equals(remote.path("receipt").asText())) {
                throw new ApiException(502, "Invalid gateway order");
            }
            payment.setGatewayOrderId(id);
        }
        return new CheckoutResponse(
                order.getOrderId(),
                config.keyId(),
                payment.getGatewayOrderId(),
                paise(payment),
                "INR");
    }

    @Override
    public PaymentResponse verifyPayment(VerifyPaymentRequest request) {
        config.requireEnabled();
        Order order = workflow.lock(request.getOrderId());
        current.checkOwner(order.getUser());
        Payment payment = payments.findByOrder(order);
        if (!request.getRazorpayOrderId().equals(payment.getGatewayOrderId()))
            throw new ApiException("Payment order mismatch");
        String signed = payment.getGatewayOrderId() + "|" + request.getRazorpayPaymentId();
        Signatures.verify(
                signed.getBytes(StandardCharsets.UTF_8),
                config.keySecret(),
                request.getRazorpaySignature());
        reconcile(order, payment, request.getRazorpayPaymentId());
        return response(payment);
    }

    private void reconcile(Order order, Payment payment, String transactionId) {
        if (!transactionId.matches("pay_[A-Za-z0-9]+"))
            throw new ApiException("Invalid payment ID");
        if (payment.getTransactionId() != null) {
            if (transactionId.equals(payment.getTransactionId())) return;
            throw new ApiException(409, "Another payment is recorded for this order");
        }
        JsonNode remote = gateway.payment(transactionId);
        checkAmount(remote, payment);
        if (!transactionId.equals(remote.path("id").asText())
                || !payment.getGatewayOrderId().equals(remote.path("order_id").asText())) {
            throw new ApiException("Payment identifiers do not match");
        }
        String status = remote.path("status").asText();
        if (status.equals("failed")) {
            if (payment.getStatus() != PaymentStatus.FAILED)
                workflow.paymentStatus(order, payment, PaymentStatus.FAILED);
            return;
        }
        if (!status.equals("captured") || !remote.path("captured").asBoolean()) {
            throw new ApiException(409, "Payment capture has not been confirmed");
        }
        // Funds arriving after stock release must never reopen the order.
        if (workflow.expired(order)) workflow.cancel(order);
        payment.setTransactionId(transactionId);
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            workflow.paymentStatus(order, payment, PaymentStatus.REFUND_PENDING);
        } else if (order.getOrderStatus() == OrderStatus.PENDING_PAYMENT) {
            workflow.paymentStatus(order, payment, PaymentStatus.SUCCESS);
            workflow.record(order, OrderStatus.PLACED);
        } else {
            throw new ApiException(409, "Unexpected payment state");
        }
    }

    @Override
    public void webhook(byte[] body, String signature) {
        Signatures.verify(body, config.webhookSecret(), signature);
        JsonNode event;
        try {
            event = mapper.readTree(body);
        } catch (java.io.IOException e) {
            throw new ApiException("Invalid webhook JSON");
        }
        if (event == null || !event.isObject()) throw new ApiException("Invalid webhook");
        String name = event.path("event").asText();
        JsonNode payload = event.path("payload");
        if (name.equals("payment.captured")
                || name.equals("payment.failed")
                || name.equals("order.paid")) {
            JsonNode entity = payload.path("payment").path("entity");
            String gatewayId = entity.path("order_id").asText();
            Long id =
                    payments.orderId(gatewayId)
                            .orElseThrow(() -> new ApiException("Unknown payment order"));
            Order order = workflow.lock(id);
            Payment payment = payments.findByOrder(order);
            if (name.equals("payment.failed") && payment.getTransactionId() != null) return;
            reconcile(order, payment, entity.path("id").asText());
        } else if (name.equals("refund.processed") || name.equals("refund.failed")) {
            JsonNode entity = payload.path("refund").path("entity");
            Long id =
                    payments.orderForTransaction(entity.path("payment_id").asText())
                            .orElseThrow(() -> new ApiException("Unknown refund"));
            Order order = workflow.lock(id);
            Payment payment = payments.findByOrder(order);
            if (payment.getStatus() == PaymentStatus.REFUNDED) return;
            String refundId = entity.path("id").asText();
            if (!refundId.matches("rfnd_[A-Za-z0-9]+")) throw new ApiException("Invalid refund ID");
            applyRefund(order, payment, gateway.fetchRefund(refundId));
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public PaymentResponse refund(Long id) {
        Order order = workflow.lock(id);
        Payment payment = payments.findByOrder(order);
        if (payment.getStatus() == PaymentStatus.REFUNDED) return response(payment);
        if (order.getOrderStatus() != OrderStatus.CANCELLED
                || payment.getStatus() != PaymentStatus.REFUND_PENDING
                || payment.getTransactionId() == null
                || order.getPaymentMethod() == PaymentMethod.CASH_ON_DELIVERY) {
            throw new ApiException("Only captured, cancelled online orders can be refunded");
        }
        JsonNode refund;
        if (payment.getRefundId() == null) {
            refund =
                    gateway.refund(
                            payment.getTransactionId(), paise(payment), order.getOrderNumber());
        } else {
            refund = gateway.fetchRefund(payment.getRefundId());
        }
        applyRefund(order, payment, refund);
        return response(payment);
    }

    private void applyRefund(Order order, Payment payment, JsonNode refund) {
        checkAmount(refund, payment);
        String id = refund.path("id").asText();
        if (payment.getStatus() != PaymentStatus.REFUND_PENDING
                || !id.matches("rfnd_[A-Za-z0-9]+")
                || !payment.getTransactionId().equals(refund.path("payment_id").asText())
                || (payment.getRefundId() != null && !payment.getRefundId().equals(id))) {
            throw new ApiException("Unexpected refund");
        }
        if ("failed".equals(refund.path("status").asText()))
            throw new ApiException(409, "Refund failed. Reconcile in Razorpay.");
        payment.setRefundId(id);
        if ("processed".equals(refund.path("status").asText()))
            workflow.paymentStatus(order, payment, PaymentStatus.REFUNDED);
    }

    private long paise(Payment payment) {
        return payment.getAmount().movePointRight(2).longValueExact();
    }

    private void checkAmount(JsonNode remote, Payment payment) {
        if (!"INR".equals(remote.path("currency").asText())
                || !remote.path("amount").isIntegralNumber()
                || !remote.path("amount").canConvertToLong()
                || remote.path("amount").asLong() != paise(payment)) {
            throw new ApiException("Payment amount or currency mismatch");
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public PaymentResponse confirmCod(Long id) {
        Order order = workflow.lock(id);
        if (order.getPaymentMethod() != PaymentMethod.CASH_ON_DELIVERY
                || order.getOrderStatus() != OrderStatus.OUT_FOR_DELIVERY) {
            throw new ApiException("Cash collection requires a COD order out for delivery");
        }
        Payment payment = payments.findByOrder(order);
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            payment.setTransactionId("COD-" + order.getOrderNumber());
            workflow.paymentStatus(order, payment, PaymentStatus.SUCCESS);
        }
        return response(payment);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public Page<PaymentResponse> getAllPayments(int page, int size) {
        return payments.findAll(Pages.of(page, size, "paymentId")).map(this::response);
    }

    @Override
    public Page<PaymentResponse> history(int page, int size) {
        return payments.findByOrderUserUserId(current.id(), Pages.of(page, size, "paymentId"))
                .map(this::response);
    }

    private PaymentResponse response(Payment p) {
        return new PaymentResponse(
                p.getPaymentId(),
                p.getOrder().getOrderId(),
                p.getOrder().getPaymentMethod(),
                p.getAmount(),
                "INR",
                p.getStatus(),
                p.getGatewayOrderId(),
                p.getTransactionId(),
                p.getRefundId(),
                p.getCreatedAt(),
                p.getPaidAt());
    }
}
