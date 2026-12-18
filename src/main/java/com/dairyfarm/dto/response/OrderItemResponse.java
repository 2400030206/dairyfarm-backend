package com.dairyfarm.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {
    private Long productId;

    private String productName;

    private int quantity;

    private BigDecimal unitPrice;

    private BigDecimal subtotal;
}
