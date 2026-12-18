package com.dairyfarm.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalesResponse {
    private LocalDate asOf;

    private BigDecimal dailySales;

    private BigDecimal weeklySales;

    private BigDecimal monthlySales;

    private BigDecimal totalRevenue;
}
