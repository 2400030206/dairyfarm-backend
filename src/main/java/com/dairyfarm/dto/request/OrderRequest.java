package com.dairyfarm.dto.request;

import com.dairyfarm.enums.*;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {
    @NotNull
    @Positive
    @Schema(example = "1")
    private Long addressId;

    @NotNull
    @Schema(example = "CASH_ON_DELIVERY")
    private PaymentMethod paymentMethod;

    @NotNull
    @Schema(example = "MORNING")
    private DeliverySlot deliverySlot;

    private LocalDate expectedDeliveryDate;

    @Size(max = 40)
    private String couponCode;
}
