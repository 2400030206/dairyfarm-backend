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

    @Autowired private DeliveryRateRepository rates;

    @Autowired private CouponService coupons;

    @Autowired private RazorpayConfig gateway;

    @Autowired private Clock clock;

    @Value("${app.payment.timeout-minutes}")
    private int timeoutMinutes;

    @Override
    public CheckoutPreview preview(OrderRequest request) {
        User user = current.lock();
        LocalDate date = deliveryDate(request);
        addresses.snapshot(request.getAddressId());
        List<OrderItemResponse> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var entry : quantities(cart(user)).entrySet()) {
            Product product = inventory.lock(entry.getKey());
            int quantity = entry.getValue();
            inventory.check(product, quantity, date);
            BigDecimal line = product.getPrice().multiply(BigDecimal.valueOf(quantity));
            subtotal = subtotal.add(line);
            items.add(new OrderItemResponse(entry.getKey(), product.getProductName(), quantity,
                    product.getPrice(), line));
        }
        BigDecimal discount = coupons.preview(request.getCouponCode(), subtotal);
        BigDecimal delivery = deliveryCharge();
        BigDecimal total = subtotal.subtract(discount).add(delivery);
        validateAmount(request.getPaymentMethod(), total);
        return new CheckoutPreview(items, discount, delivery, total);
    }

    private BigDecimal deliveryCharge() {
        BigDecimal charge = rates.findById(1).map(DeliveryRate::getCharge).orElse(BigDecimal.ZERO);
        if (charge.signum() < 0) throw new ApiException(503, "Invalid delivery rate");
        return charge;
    }

    private LocalDate deliveryDate(OrderRequest request) {
        PaymentMethod method = request.getPaymentMethod().canonical();
        if (method.usesCheckout()) gateway.requireEnabled();
        if (method == PaymentMethod.RAZORPAY_LINK)
            throw new ApiException("Select Razorpay Checkout or cash on delivery");
        LocalDate date = request.getExpectedDeliveryDate();
        if (date == null) date = LocalDate.now(clock);
        if (!request.getDeliverySlot().available(date, clock))
            throw new ApiException("Choose a future delivery slot. Times are in Asia/Kolkata.");
        return date;
    }

    private Cart cart(User user) {
        return carts.findByUserUserId(user.getUserId())
                .orElseThrow(() -> new ApiException("Empty cart"));
    }

    private Map<Long, Integer> quantities(Cart cart) {
        Map<Long, Integer> quantities = new TreeMap<>();
        for (CartItem item : cartItems.findByCartOrderByProductProductIdAsc(cart)) {
            quantities.put(item.getProduct().getProductId(), item.getQuantity());
        }
        if (quantities.isEmpty()) throw new ApiException("Empty cart");
        return quantities;
    }

    @Override
    public OrderResponse placeOrder(OrderRequest request) {
        // Serialize checkout with cart writes. A retry cannot consume a refilled cart.
        User user = current.lock();
        String number = "DF-" + (request.getCheckoutId() == null ? UUID.randomUUID() : request.getCheckoutId());
        if (orders.existsByOrderNumber(number))
            throw new ApiException(409, "Order already submitted. Check My Orders before retrying.");
        LocalDate date = deliveryDate(request);
        Cart cart = cart(user);
        Order order = create(user, quantities(cart), addresses.snapshot(request.getAddressId()),
                request.getPaymentMethod().canonical(), date, request.getDeliverySlot(),
                request.getCouponCode(), null, number);
        if (!request.getDeliverySlot().available(date, clock))
            throw new ApiException(409, "The delivery window has started. Choose another slot.");
        checkReview(request, order);
        cartItems.deleteByCart(cart);
        return response(order);
    }

    // A stale review rolls back the entire transaction including coupon and batch allocations.
    private void checkReview(OrderRequest request, Order order) {
        var reviewed = request.getReviewedItems();
        if (request.getExpectedTotal() != null
                && order.getTotalAmount().compareTo(request.getExpectedTotal()) != 0)
            throw new ApiException(409, "Your total changed. Review your cart again.");
        if (reviewed == null) return;
        if (reviewed.size() != order.getItems().size()) throw changedCart();
        for (int i = 0; i < reviewed.size(); i++) {
            var before = reviewed.get(i);
            OrderItem item = order.getItems().get(i);
            if (!before.productId().equals(item.getProduct().getProductId())
                    || before.quantity() != item.getQuantity()
                    || before.unitPrice().compareTo(item.getUnitPrice()) != 0)
                throw changedCart();
        }
    }

    private ApiException changedCart() {
        return new ApiException(409, "Cart items or prices changed. Review your cart again.");
    }

    private void validateAmount(PaymentMethod method, BigDecimal total) {
        if (method != PaymentMethod.CASH_ON_DELIVERY
                && (total.compareTo(BigDecimal.ONE) < 0
                        || total.compareTo(new BigDecimal("999999999.99")) > 0))
            throw new ApiException("Online payment amount outside supported range. Select cash on delivery.");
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
                subscription,
                "DF-" + UUID.randomUUID());
    }

    private Order create(
            User user,
            Map<Long, Integer> quantities,
            String address,
            PaymentMethod method,
            LocalDate date,
            DeliverySlot slot,
            String code,
            Subscription subscription,
            String orderNumber) {
        Order order = new Order();
        order.setOrderNumber(orderNumber);
        order.setUser(user);
        order.setCustomerName(user.getFullName());
        order.setCustomerEmail(user.getEmail());
        order.setDeliveryAddress(address);
        order.setOrderDate(clock.instant());
        order.setExpectedDeliveryDate(date);
        order.setDeliverySlot(slot);
        order.setPaymentMethod(method);
        order.setPaymentStatus(method.usesCheckout() ? PaymentStatus.PENDING : PaymentStatus.COD_PENDING);
        order.setDeliveryCharge(deliveryCharge());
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
        order.setTotalAmount(total.subtract(discount).add(order.getDeliveryCharge()));
        validateAmount(method, order.getTotalAmount());
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setStatus(order.getPaymentStatus());
        payment.setPaymentMethod(method.name());
        payment.setCreatedAt(clock.instant());
        payments.save(payment);
        workflow.record(order, order.getOrderStatus());
        if (!online) workflow.confirm(order);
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
        Payment payment = payments.findByOrder(o);
        return new OrderResponse(
                o.getOrderId(),
                o.getOrderNumber(),
                o.getUser().getUserId(),
                o.getCustomerName(),
                o.getCustomerEmail(),
                o.getDeliveryAddress(),
                o.getOrderDate(),
                o.getOrderStatus(),
                o.getPaymentMethod().canonical(),
                o.getPaymentStatus().canonical(),
                o.getDeliverySlot(),
                o.getExpectedDeliveryDate(),
                o.getDiscount(),
                o.getTotalAmount(),
                lines,
                o.getExpiresAt(),
                subscriptionId,
                o.getDeliveryCharge(),
                payment == null ? null : payment.getSubmittedReference(),
                payment == null ? null : payment.getTransactionId(),
                payment == null ? null : payment.getRejectionReason());
    }
}
