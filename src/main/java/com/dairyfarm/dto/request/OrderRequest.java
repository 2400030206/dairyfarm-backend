package com.dairyfarm.dto.request;

import com.dairyfarm.enums.*;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {
    @NotNull
    @Positive
    @Schema(example = "1")
    private Long addressId;

    @NotNull
    @Schema(example = "CASH_ON_DELIVERY", description = "RAZORPAY_LINK reserves the order for manual verification. Use the returned totalAmount and orderNumber in the payment note.")
    private PaymentMethod paymentMethod;

    @NotNull
    @Schema(example = "MORNING")
    private DeliverySlot deliverySlot;

    private LocalDate expectedDeliveryDate;

    @Size(max = 40)
    private String couponCode;

    @Schema(description = "Use the same checkout ID from review through placement and retries")
    private UUID checkoutId;

    @PositiveOrZero @Digits(integer = 19, fraction = 2)
    private BigDecimal expectedTotal;

    @Valid
    private List<@NotNull ReviewedItem> reviewedItems;

    public record ReviewedItem(
            @NotNull Long productId, @Positive int quantity, @NotNull @Positive BigDecimal unitPrice) {}

}
