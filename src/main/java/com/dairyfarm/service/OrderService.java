package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.Subscription;

import org.springframework.data.domain.Page;

import java.time.LocalDate;

public interface OrderService {
    CheckoutPreview preview(OrderRequest request);

    OrderResponse placeOrder(OrderRequest request);

    void placeSubscriptionOrder(Subscription subscription, LocalDate date);

    OrderResponse getOrderById(Long id);

    OrderResponse invoiceDetails(Long id);

    Page<OrderResponse> getAllOrders(int page, int size);

    Page<OrderResponse> getUserOrders(int page, int size);

    OrderResponse updateOrderStatus(Long id, OrderStatusRequest request);

    OrderResponse cancelOrder(Long id);

    TrackingResponse trackOrder(Long id);
}
