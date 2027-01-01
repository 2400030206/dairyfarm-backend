package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;
import com.dairyfarm.service.NotificationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Component
@Transactional
public class OrderWorkflow {
    @Autowired private OrderRepository orders;
    @Autowired private PaymentRepository payments;
    @Autowired private InvoiceRepository invoices;
    @Autowired private DeliveryRepository deliveries;
    @Autowired private OrderStatusHistoryRepository history;
    @Autowired private BatchAllocationRepository allocations;
    @Autowired private CouponRedemptionRepository redemptions;
    @Autowired private NotificationService notifications;
    @Autowired private Inventory inventory;
    @Autowired private Clock clock;

    public Order lock(Long id) {
        return orders.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Order"));
    }

    public void record(Order order, OrderStatus next) {
        order.setOrderStatus(next);
        history.save(new OrderStatusHistory(null, order, next, clock.instant()));
        notifications.send(order.getUser(), "Order " + order.getOrderNumber() + " is " + next);
    }

    public void paymentStatus(Order order, Payment payment, PaymentStatus status) {
        payment.setStatus(status);
        order.setPaymentStatus(status);
        if (status == PaymentStatus.PAID) payment.setPaidAt(clock.instant());
        notifications.send(
                order.getUser(), "Payment for " + order.getOrderNumber() + " is " + status);
    }

    // Checkout already deducted the locked batch allocations. Only cancellation restores them.
    void confirm(Order order) {
        if (order.getOrderStatus() == OrderStatus.PENDING_PAYMENT) record(order, OrderStatus.PLACED);
        advance(order, OrderStatus.CONFIRMED);
        order.setExpiresAt(null);
        invoice(order);
        notifications.alertAdmins("Order " + order.getOrderNumber() + " confirmed · " + order.getPaymentStatus());
    }

    Invoice invoice(Order order) {
        return invoices.findByOrder(order).orElseGet(() ->
                invoices.save(new Invoice(null, order, "INV-" + order.getOrderNumber(), clock.instant())));
    }

    public void advance(Order order, OrderStatus next) {
        OrderStatus status = order.getOrderStatus();
        if (next == OrderStatus.CANCELLED) {
            cancel(order);
            return;
        }
        boolean allowed =
                status == OrderStatus.PLACED && next == OrderStatus.CONFIRMED
                        || status == OrderStatus.CONFIRMED && next == OrderStatus.PACKED
                        || status == OrderStatus.PACKED && next == OrderStatus.OUT_FOR_DELIVERY
                        || status == OrderStatus.OUT_FOR_DELIVERY && next == OrderStatus.DELIVERED;
        if (!allowed) throw new ApiException("Invalid transition from " + status + " to " + next);
        if (next == OrderStatus.OUT_FOR_DELIVERY || next == OrderStatus.DELIVERED) {
            Delivery d =
                    deliveries
                            .findByOrder(order)
                            .orElseThrow(() -> new ApiException("Assign a delivery first"));
            if (next == OrderStatus.DELIVERED) {
                if (order.getPaymentStatus().canonical() != PaymentStatus.PAID)
                    throw new ApiException("Confirm payment collection first");
                d.setDeliveryStatus(DeliveryStatus.DELIVERED);
                d.setDeliveredAt(clock.instant());
            } else {
                d.setDeliveryStatus(DeliveryStatus.OUT_FOR_DELIVERY);
            }
        }
        record(order, next);
    }

    public boolean expired(Order order) {
        return order.getOrderStatus() == OrderStatus.PENDING_PAYMENT
                && order.getExpiresAt() != null
                && !clock.instant().isBefore(order.getExpiresAt());
    }

    public void expire(Long id) {
        Order order = lock(id);
        if (expired(order)) cancel(order);
    }

    // Called with the order row locked. The status guard prevents a second release.
    public void cancel(Order order) {
        if (order.getPaymentStatus().canonical() == PaymentStatus.UNDER_VERIFICATION)
            throw new ApiException(409, "Review the submitted payment before cancellation");
        release(order);
    }

    void release(Order order) {
        OrderStatus status = order.getOrderStatus();
        if (status != OrderStatus.PENDING_PAYMENT
                && status != OrderStatus.PLACED
                && status != OrderStatus.CONFIRMED) {
            throw new ApiException("Only active orders before packing may be cancelled");
        }
        for (OrderItem item : order.getItems()) inventory.lock(item.getProduct().getProductId());
        for (BatchAllocation allocation : allocations.findByOrderOrderByAllocationIdAsc(order)) {
            ProductBatch batch = allocation.getBatch();
            batch.setQuantity(batch.getQuantity() + allocation.getQuantity());
        }
        for (OrderItem item : order.getItems()) inventory.refresh(item.getProduct());
        deliveries.findByOrder(order).ifPresent(d -> d.setDeliveryStatus(DeliveryStatus.CANCELLED));
        redemptions.deleteByOrder(order);
        Payment payment = payments.findByOrder(order);
        if (payment.getStatus().canonical() == PaymentStatus.PAID) {
            paymentStatus(order, payment, PaymentStatus.REFUND_PENDING);
        } else if (payment.getStatus().canonical() == PaymentStatus.UNDER_VERIFICATION) {
            paymentStatus(order, payment, PaymentStatus.REJECTED);
        } else {
            paymentStatus(order, payment, PaymentStatus.FAILED);
        }
        record(order, OrderStatus.CANCELLED);
    }

    public DeliveryResponse delivery(Delivery d) {
        return new DeliveryResponse(
                d.getDeliveryId(),
                d.getOrder().getOrderId(),
                d.getDeliveryPersonName(),
                d.getDeliveryPersonPhone(),
                d.getDeliveryDate(),
                d.getDeliverySlot(),
                d.getDeliveredAt(),
                d.getDeliveryStatus());
    }
}
