package com.dairyfarm.entity;

import jakarta.persistence.*;

import lombok.*;

@Entity
@Table(
        name = "batch_allocations",
        uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "batch_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BatchAllocation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long allocationId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private ProductBatch batch;

    private int quantity;
}
