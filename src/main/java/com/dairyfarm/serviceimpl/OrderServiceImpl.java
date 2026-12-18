package com.dairyfarm.serviceimpl;

import com.dairyfarm.config.RazorpayConfig;
import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.entity.Subscription;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@Transactional
public class OrderServiceImpl implements OrderService {
    @Autowired private OrderRepository orders;

    @Autowired private OrderStatusHistoryRepository history;

    @Autowired private CartRepository carts;

    @Autowired private CartItemRepository cartItems;

    @Autowired private PaymentRepository payments;

    @Autowired private BatchAllocationRepository allocations;

    @Autowired private DeliveryRepository deliveries;

    @Autowired private OrderWorkflow workflow;

    @Autowired private Inventory inventory;

    @Autowired private CurrentUser current;

    @Autowired private AddressService addresses;

    @Autowired private CouponService coupons;

    @Autowired private RazorpayConfig gateway;

    @Autowired private Clock clock;

    @Value("${app.payment.timeout-minutes}")
    private int timeoutMinutes;

    @Override
    public OrderResponse placeOrder(OrderRequest request) {
        User user = current.lock();
        if (request.getPaymentMethod() != PaymentMethod.CASH_ON_DELIVERY) gateway.requireEnabled();
        String address = addresses.snapshot(request.getAddressId());
        Cart cart =
                carts.findByUserUserId(user.getUserId())
                        .orElseThrow(() -> new ApiException("Empty cart"));
        Map<Long, Integer> quantities = new TreeMap<>();
        for (CartItem item : cartItems.findByCartOrderByProductProductIdAsc(cart)) {
            quantities.put(item.getProduct().getProductId(), item.getQuantity());
        }
        if (quantities.isEmpty()) throw new ApiException("Empty cart");
        LocalDate date = request.getExpectedDeliveryDate();
        if (date == null) date = LocalDate.now(clock);
        if (date.isBefore(LocalDate.now(clock)))
            throw new ApiException("Delivery date is in the past");
        Order order =
                create(
                        user,
                        quantities,
                        address,
                        request.getPaymentMethod(),
                        date,
                        request.getDeliverySlot(),
                        request.getCouponCode(),
                        null);
        cartItems.deleteByCart(cart);
        return response(order);
    }

    @Override
    public void placeSubscriptionOrder(Subscription subscription, LocalDate date) {
        Map<Long, Integer> items =
                Map.of(subscription.getProduct().getProductId(), subscription.getQuantity());
        create(
                subscription.getUser(),
                items,
                subscription.getDeliveryAddress(),
                PaymentMethod.CASH_ON_DELIVERY,
                date,
                subscription.getDeliverySlot(),
                null,
                subscription);
    }

    private Order create(
            User user,
            Map<Long, Integer> quantities,
            String address,
            PaymentMethod method,
            LocalDate date,
            DeliverySlot slot,
            String code,
            Subscription subscription) {
        Order order = new Order();
        order.setOrderNumber("DF-" + UUID.randomUUID());
        order.setUser(user);
        order.setCustomerName(user.getFullName());
        order.setCustomerEmail(user.getEmail());
        order.setDeliveryAddress(address);
        order.setOrderDate(clock.instant());
        order.setExpectedDeliveryDate(date);
        order.setDeliverySlot(slot);
        order.setPaymentMethod(method);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setSubscription(subscription);
        order.setDiscount(BigDecimal.ZERO);
        order.setItems(new ArrayList<>());
        boolean online = method != PaymentMethod.CASH_ON_DELIVERY;
        order.setOrderStatus(online ? OrderStatus.PENDING_PAYMENT : OrderStatus.PLACED);
        if (online) order.setExpiresAt(clock.instant().plus(Duration.ofMinutes(timeoutMinutes)));

        // Lock by product ID in ascending order, then re-read prices and eligible batches.
        BigDecimal total = BigDecimal.ZERO;
        List<BatchAllocation> reserved = new ArrayList<>();
        for (Long productId : quantities.keySet()) {
            int quantity = quantities.get(productId);
            Product product = inventory.lock(productId);
            inventory.check(product, quantity, date);
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
            total = total.add(subtotal);
            order.getItems()
                    .add(
                            new OrderItem(
                                    null,
                                    order,
                                    product,
                                    product.getProductName(),
                                    quantity,
                                    product.getPrice(),
                                    subtotal));
            var used = inventory.remove(product, quantity, date);
            for (var entry : used.entrySet()) {
                reserved.add(new BatchAllocation(null, order, entry.getKey(), entry.getValue()));
            }
        }
        order.setTotalAmount(total);
        orders.save(order);
        allocations.saveAll(reserved);
        BigDecimal discount = coupons.redeem(code, order);
        order.setDiscount(discount);
        order.setTotalAmount(total.subtract(discount));
        if (online
                && (order.getTotalAmount().compareTo(BigDecimal.ONE) < 0
                        || order.getTotalAmount().compareTo(new BigDecimal("999999999.99")) > 0)) {
            throw new ApiException(
                    "Online payment amount outside supported range. Select cash on delivery.");
        }
        payments.save(
                new Payment(
                        null,
                        order,
                        order.getTotalAmount(),
                        PaymentStatus.PENDING,
                        null,
                        null,
                        null,
                        clock.instant(),
                        null));
        workflow.record(order, order.getOrderStatus());
        return order;
    }

    private Order owned(Long id) {
        Order order = orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Order"));
        current.checkOwner(order.getUser());
        return order;
    }

    @Override
    public OrderResponse getOrderById(Long id) {
        return response(owned(id));
    }

    @Override
    public OrderResponse invoiceDetails(Long id) {
        if (current.isAdmin())
            return response(
                    orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Order")));
        return getOrderById(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public Page<OrderResponse> getAllOrders(int page, int size) {
        return orders.findAll(Pages.of(page, size, "orderId")).map(this::response);
    }

    @Override
    public Page<OrderResponse> getUserOrders(int page, int size) {
        return orders.findByUserUserId(current.id(), Pages.of(page, size, "orderId"))
                .map(this::response);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public OrderResponse updateOrderStatus(Long id, OrderStatusRequest request) {
        Order order = workflow.lock(id);
        workflow.advance(order, request.getOrderStatus());
        return response(order);
    }

    @Override
    public OrderResponse cancelOrder(Long id) {
        Order order = workflow.lock(id);
        current.checkOwner(order.getUser());
        workflow.cancel(order);
        return response(order);
    }

    @Override
    public TrackingResponse trackOrder(Long id) {
        Order order = owned(id);
        List<HistoryResponse> changes = new ArrayList<>();
        for (OrderStatusHistory h : history.findByOrderOrderByHistoryIdAsc(order)) {
            changes.add(new HistoryResponse(h.getOrderStatus(), h.getChangedAt()));
        }
        DeliveryResponse delivery =
                deliveries.findByOrder(order).map(workflow::delivery).orElse(null);
        return new TrackingResponse(response(order), changes, delivery);
    }

    private OrderResponse response(Order o) {
        List<OrderItemResponse> lines = new ArrayList<>();
        for (OrderItem item : o.getItems()) {
            lines.add(
                    new OrderItemResponse(
                            item.getProduct().getProductId(),
                            item.getProductName(),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            item.getSubtotal()));
        }
        Long subscriptionId =
                o.getSubscription() == null ? null : o.getSubscription().getSubscriptionId();
        return new OrderResponse(
                o.getOrderId(),
                o.getOrderNumber(),
                o.getUser().getUserId(),
                o.getCustomerName(),
                o.getCustomerEmail(),
                o.getDeliveryAddress(),
                o.getOrderDate(),
                o.getOrderStatus(),
                o.getPaymentMethod(),
                o.getPaymentStatus(),
                o.getDeliverySlot(),
                o.getExpectedDeliveryDate(),
                o.getDiscount(),
                o.getTotalAmount(),
                lines,
                o.getExpiresAt(),
                subscriptionId);
    }
}
