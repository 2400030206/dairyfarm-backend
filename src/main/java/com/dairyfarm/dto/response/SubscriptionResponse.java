package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionResponse {
    private Long subscriptionId;

    private Long userId;

    private Long productId;

    private String productName;

    private int quantity;

    private SubscriptionType subscriptionType;

    private LocalDate startDate;

    private LocalDate endDate;

    private DeliverySlot deliverySlot;

    private String deliveryAddress;

    private SubscriptionStatus subscriptionStatus;

    private LocalDate nextDeliveryDate;

    private Set<DayOfWeek> deliveryDays;

    private Set<LocalDate> skips;

    private BigDecimal costPerDelivery;

    private BigDecimal estimatedRemainingCost;
}
