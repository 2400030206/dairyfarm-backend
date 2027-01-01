package com.dairyfarm.entity;

import jakarta.persistence.*;
import lombok.Getter;
import java.math.BigDecimal;

@Entity
@Table(name = "delivery_rates")
@Getter
public class DeliveryRate {
    @Id private Integer id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal charge;
}
