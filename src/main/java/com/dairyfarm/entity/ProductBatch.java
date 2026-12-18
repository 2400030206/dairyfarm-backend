package com.dairyfarm.entity;

import jakarta.persistence.*;

import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "product_batches", indexes = @Index(columnList = "product_id,expiry_date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductBatch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long batchId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    private int quantity;

    @Column(nullable = false)
    private LocalDate manufacturingDate;

    @Column(nullable = false, name = "expiry_date")
    private LocalDate expiryDate;

    private boolean expiryNotified;
}
