package com.dairyfarm.entity;

import jakarta.persistence.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "milk_production")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MilkProduction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long productionId;

    @Column(unique = true, nullable = false)
    private LocalDate productionDate;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal cowMilkLitres;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal buffaloMilkLitres;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal wastedLitres;
}
