package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionRequest {
    @NotNull private LocalDate productionDate;

    @NotNull
    @Min(0)
    @Digits(integer = 11, fraction = 3)
    private BigDecimal cowMilkLitres;

    @NotNull
    @Min(0)
    @Digits(integer = 11, fraction = 3)
    private BigDecimal buffaloMilkLitres;

    @NotNull
    @Min(0)
    @Digits(integer = 11, fraction = 3)
    private BigDecimal wastedLitres;
}
