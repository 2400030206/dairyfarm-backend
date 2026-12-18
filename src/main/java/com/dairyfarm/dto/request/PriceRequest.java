package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PriceRequest {
    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 12, fraction = 2)
    @Schema(example = "52.00")
    private BigDecimal price;
}
