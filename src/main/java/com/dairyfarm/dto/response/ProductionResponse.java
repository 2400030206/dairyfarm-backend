package com.dairyfarm.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductionResponse {
    private Long productionId;

    private LocalDate productionDate;

    private BigDecimal cowMilkLitres;

    private BigDecimal buffaloMilkLitres;

    private BigDecimal wastedLitres;

    private BigDecimal netLitres;
}
