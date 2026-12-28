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
    @Schema(example = "CASH_ON_DELIVERY", description = "RAZORPAY_ME reserves the order for manual verification. Use the returned totalAmount and orderNumber in the payment note.")
    private PaymentMethod paymentMethod;

    @NotNull
    @Schema(example = "MORNING")
    private DeliverySlot deliverySlot;

    private LocalDate expectedDeliveryDate;

    @Size(max = 40)
    private String couponCode;
}
