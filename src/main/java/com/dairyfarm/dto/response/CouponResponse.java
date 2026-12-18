package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CouponResponse {
    private Long couponId;

    private String code;

    private DiscountType discountType;

    private BigDecimal discountValue;

    private BigDecimal minimumOrderAmount;

    private LocalDate expiryDate;

    private int usageLimit;

    private long used;
}
