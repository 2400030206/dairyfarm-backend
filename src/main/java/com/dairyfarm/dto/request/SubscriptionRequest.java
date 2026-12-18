package com.dairyfarm.dto.request;

import com.dairyfarm.enums.*;

import jakarta.validation.constraints.*;

import lombok.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionRequest {
    @NotNull @Positive private Long productId;

    @NotNull @Positive private Long addressId;

    @NotNull
    @Min(1)
    @Max(10000)
    private Integer quantity;

    @NotNull private SubscriptionType subscriptionType;

    @NotNull private LocalDate startDate;

    @NotNull private LocalDate endDate;

    @NotNull private DeliverySlot deliverySlot;

    private Set<DayOfWeek> deliveryDays;
}
