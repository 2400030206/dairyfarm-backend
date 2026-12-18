package com.dairyfarm.entity;

import com.dairyfarm.enums.*;

import jakarta.persistence.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "coupons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Coupon {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long couponId;

    @Column(unique = true, nullable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DiscountType discountType;

    @Column(nullable = false, precision = 21, scale = 2)
    private BigDecimal discountValue;

    @Column(nullable = false, precision = 21, scale = 2)
    private BigDecimal minimumOrderAmount;

    private LocalDate expiryDate;

    private int usageLimit;
}
