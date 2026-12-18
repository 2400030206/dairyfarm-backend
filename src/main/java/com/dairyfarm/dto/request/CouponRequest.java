package com.dairyfarm.dto.request;

import com.dairyfarm.enums.*;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CouponRequest {
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9_-]{2,40}")
    @Schema(example = "MILK10")
    private String code;

    @NotNull private DiscountType discountType;

    @NotNull
    @Positive
    @Digits(integer = 12, fraction = 2)
    private BigDecimal discountValue;

    @NotNull
    @Min(0)
    @Digits(integer = 12, fraction = 2)
    private BigDecimal minimumOrderAmount;

    @NotNull private LocalDate expiryDate;

    @NotNull @Positive private Integer usageLimit;
}
