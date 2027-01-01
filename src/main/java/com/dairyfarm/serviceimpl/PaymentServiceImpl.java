package com.dairyfarm.serviceimpl;

import com.dairyfarm.config.RazorpayConfig;
import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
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
import java.util.Locale;

@Service
@Transactional
public class PaymentServiceImpl implements PaymentService {
    @Autowired private PaymentRepository payments;

    @Autowired private PaymentScreenshotRepository screenshots;

    @Autowired private OrderWorkflow workflow;

    @Autowired private RazorpayGateway gateway;

    @Autowired private RazorpayConfig config;

    @Autowired private CurrentUser current;

    @Autowired private ObjectMapper mapper;

    @Autowired private NotificationService notifications;

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public PaymentScreenshot screenshot(Long paymentId) {
        return screenshots.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment screenshot"));
    }

    private void reservePaymentId(Payment payment, String transactionId) {
        String key = transactionId.toUpperCase(Locale.ROOT);
        // The database unique key also covers races between different locked orders.
        if (payments.existsByRazorpayIdKeyAndPaymentIdNot(key, payment.getPaymentId())
                || payments.existsByTransactionIdIgnoreCaseAndPaymentIdNot(
                        transactionId, payment.getPaymentId()))
            throw new ApiException(409, "Razorpay payment ID already recorded");
        payment.setRazorpayIdKey(key);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public PaymentResponse recordRazorpayMeRefund(Long id, RazorpayMeRefundRequest request) {
        Order order = workflow.lock(id);
        Payment payment = payments.findByOrder(order);
        if (order.getPaymentMethod().canonical() != PaymentMethod.RAZORPAY_LINK
                || order.getOrderStatus() != OrderStatus.CANCELLED
                || payment.getStatus() != PaymentStatus.REFUND_PENDING
                || payment.getAmount().compareTo(request.getAmount()) != 0
                || !request.getTransactionId().equals(payment.getTransactionId()))
            throw new ApiException("Refund does not match a cancelled Razorpay.me payment");
        payment.setRefundId(request.getRefundId());
        workflow.paymentStatus(order, payment, PaymentStatus.REFUNDED);
        return response(payment);
    }

    private void requireCheckout(Order order) {
        if (!order.getPaymentMethod().usesCheckout())
            throw new ApiException("This order cannot use Razorpay Checkout");
    }

    private Payment checkedPayment(Order order) {
        Payment payment = payments.findByOrder(order);
        if (payment == null || payment.getAmount().compareTo(order.getTotalAmount()) != 0
                || !"INR".equals(payment.getCurrency()) || payment.getStatus() != order.getPaymentStatus())
            throw new ApiException(409, "Inconsistent payment details");
        return payment;
    }

    @Override
    public PaymentResponse status(Long orderId) {
        Order order = workflow.lock(orderId);
        current.checkOwner(order.getUser());
        Payment payment = checkedPayment(order);
        if (order.getPaymentMethod().usesCheckout() && order.getOrderStatus() == OrderStatus.PENDING_PAYMENT) {
            if (workflow.expired(order)) workflow.cancel(order);
            else if (config.enabled()) refresh(order, payment);
        }
        return response(payment);
    }

    // Razorpay can capture while the browser is closed. Check all attempts on the same
    // gateway order, preferring a capture to an authorization or an older failed attempt.
    private void refresh(Order order, Payment payment) {
        if (payment.getGatewayOrderId() == null || payment.getTransactionId() != null) return;
        JsonNode selected = null;
        int best = 0;
        for (JsonNode attempt : gateway.attempts(payment.getGatewayOrderId())) {
            int rank = switch (attempt.path("status").asText()) {
                case "captured" -> 4;
                case "authorized" -> 3;
                case "created" -> 2;
                case "failed" -> 1;
                default -> throw new ApiException(409, "Unexpected payment state. Please contact support.");
            };
            if (rank > best || (rank == best && attempt.path("created_at").asLong()
                    > selected.path("created_at").asLong())) {
                best = rank;
                selected = attempt;
            }
        }
        if (selected != null) applyAttempt(order, payment, selected.path("id").asText(), selected);
    }

    private boolean payable(Order order) {
        return config.enabled() && order.getPaymentMethod().usesCheckout()
                && order.getOrderStatus() == OrderStatus.PENDING_PAYMENT && !workflow.expired(order)
                && (order.getPaymentStatus() == PaymentStatus.PENDING
                        || order.getPaymentStatus() == PaymentStatus.FAILED);
    }

    @Override
    public CheckoutResponse createPayment(PaymentRequest request) {
        Order order = workflow.lock(request.getOrderId());
        current.checkOwner(order.getUser());
        requireCheckout(order);
        config.requireEnabled();
        if (order.getOrderStatus() != OrderStatus.PENDING_PAYMENT || workflow.expired(order))
            throw new ApiException(409, "Order is not awaiting online payment");
        Payment payment = checkedPayment(order);
        refresh(order, payment);
        if (!payable(order)) return null;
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
        requireCheckout(order);
        Payment payment = checkedPayment(order);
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
        requireCheckout(order);
        if (!transactionId.matches("pay_[A-Za-z0-9]{1,80}"))
            throw new ApiException("Invalid payment ID");
        if (payment.getTransactionId() != null) {
            if (transactionId.equals(payment.getTransactionId())) return;
            throw new ApiException(409, "Another payment is recorded for this order");
        }
        applyAttempt(order, payment, transactionId, gateway.payment(transactionId));
    }

    private void applyAttempt(Order order, Payment payment, String transactionId, JsonNode remote) {
        if (!transactionId.matches("pay_[A-Za-z0-9]{1,80}"))
            throw new ApiException("Invalid payment ID");
        checkAmount(remote, payment);
        if (!transactionId.equals(remote.path("id").asText())
                || payment.getGatewayOrderId() == null
                || !payment.getGatewayOrderId().equals(remote.path("order_id").asText())) {
            throw new ApiException("Payment identifiers do not match");
        }
        String status = remote.path("status").asText();
        if (status.equals("failed") || status.equals("authorized") || status.equals("created")) {
            if (order.getOrderStatus() != OrderStatus.PENDING_PAYMENT) return;
            PaymentStatus next = status.equals("failed") ? PaymentStatus.FAILED : PaymentStatus.PROCESSING;
            payment.setRazorpayPaymentId(transactionId);
            if (payment.getStatus() != next) workflow.paymentStatus(order, payment, next);
            return;
        }
        requireCaptured(remote, transactionId);
        // Funds arriving after stock release must never reopen the order.
        if (workflow.expired(order)) workflow.cancel(order);
        reservePaymentId(payment, transactionId);
        payment.setTransactionId(transactionId);
        payment.setRazorpayPaymentId(transactionId);
        String method = remote.path("method").asText("").toUpperCase(Locale.ROOT);
        if (method.matches("[A-Z_]{1,32}")) payment.setPaymentMethod(method);
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            workflow.paymentStatus(order, payment, PaymentStatus.REFUND_PENDING);
            notifications.alertAdmins("Late capture needs refund for " + order.getOrderNumber());
        } else if (order.getOrderStatus() == OrderStatus.PENDING_PAYMENT) {
            workflow.paymentStatus(order, payment, PaymentStatus.PAID);
            workflow.confirm(order);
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
        if (name.equals("payment.authorized")
                || name.equals("payment.captured")
                || name.equals("payment.failed")
                || name.equals("order.paid")) {
            JsonNode entity = payload.path("payment").path("entity");
            String gatewayId = entity.path("order_id").asText();
            Long id =
                    payments.orderId(gatewayId)
                            .orElseThrow(() -> new ApiException("Unknown payment order"));
            Order order = workflow.lock(id);
            Payment payment = checkedPayment(order);
            if (!gatewayId.equals(payment.getGatewayOrderId())) throw new ApiException("Payment order mismatch");
            if (payment.getTransactionId() != null) return;
            if (name.equals("payment.failed") && payment.getStatus() == PaymentStatus.PROCESSING
                    && !entity.path("id").asText().equals(payment.getRazorpayPaymentId())) return;
            reconcile(order, payment, entity.path("id").asText());
        } else if (name.equals("refund.processed") || name.equals("refund.failed")) {
            JsonNode entity = payload.path("refund").path("entity");
            Long id =
                    payments.orderForTransaction(entity.path("payment_id").asText())
                            .orElseThrow(() -> new ApiException("Unknown refund"));
            Order order = workflow.lock(id);
            requireCheckout(order);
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
        requireCheckout(order);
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

    private void requireCaptured(JsonNode remote, String transactionId) {
        if (!transactionId.equals(remote.path("id").asText())
                || !"captured".equals(remote.path("status").asText())
                || !remote.path("captured").isBoolean() || !remote.path("captured").asBoolean()
                || !remote.path("amount_refunded").isIntegralNumber()
                || remote.path("amount_refunded").asLong() != 0
                || remote.hasNonNull("refund_status")) {
            throw new ApiException(409, "An unrefunded capture could not be verified");
        }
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
        if (payment.getStatus().canonical() != PaymentStatus.PAID) {
            payment.setTransactionId("COD-" + order.getOrderNumber());
            workflow.paymentStatus(order, payment, PaymentStatus.PAID);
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
                p.getOrder().getOrderNumber(),
                p.getOrder().getPaymentMethod().canonical(),
                p.getAmount(),
                p.getCurrency(),
                p.getStatus().canonical(),
                p.getGatewayOrderId(),
                p.getTransactionId(),
                p.getSubmittedReference(),
                p.getSubmittedAt(),
                p.getReviewedAt(),
                p.getRejectionReason(),
                p.getRefundId(),
                p.getCreatedAt(),
                p.getPaidAt(),
                p.getOrder().getCustomerName(),
                p.getOrder().getCustomerEmail(),
                p.getSubmittedAt() != null && screenshots.existsById(p.getPaymentId()),
                p.getRazorpayPaymentId(),
                p.getPaymentMethod(),
                p.getOrder().getOrderStatus(),
                payable(p.getOrder()),
                p.getUpdatedAt());
    }
}
