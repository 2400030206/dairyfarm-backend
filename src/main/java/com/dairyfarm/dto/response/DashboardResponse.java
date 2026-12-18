package com.dairyfarm.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponse {
    private long customers;

    private long products;

    private long orders;

    private long activeSubscriptions;

    private int lowStockProducts;

    private int expiredBatches;

    private BigDecimal totalRevenue;
}
