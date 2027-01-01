package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderResponse {
    private Long orderId;

    private String orderNumber;

    private Long userId;

    private String customerName;

    private String customerEmail;

    private String deliveryAddress;

    private Instant orderDate;

    private OrderStatus orderStatus;

    private PaymentMethod paymentMethod;

    private PaymentStatus paymentStatus;

    private DeliverySlot deliverySlot;

    private LocalDate expectedDeliveryDate;

    private BigDecimal discount;

    private BigDecimal totalAmount;

    private List<OrderItemResponse> items;

    private Instant expiresAt;

    private Long subscriptionId;

    private BigDecimal deliveryCharge;

    private String submittedReference;

    private String transactionId;

    private String rejectionReason;
}
