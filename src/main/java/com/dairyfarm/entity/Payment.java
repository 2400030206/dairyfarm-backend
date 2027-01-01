package com.dairyfarm.entity;

import com.dairyfarm.enums.*;

import jakarta.persistence.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments", indexes = @Index(columnList = "paid_at"))
@Getter
@Setter
@NoArgsConstructor
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long paymentId;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", unique = true)
    private Order order;

    @Column(nullable = false, precision = 21, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false)
    private PaymentStatus status;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, length = 32)
    private String paymentMethod;

    @Column(unique = true, length = 84)
    private String razorpayPaymentId;

    @Column(name = "razorpay_order_id", unique = true)
    private String gatewayOrderId;

    @Column(unique = true)
    private String transactionId;

    @Column(unique = true, length = 84)
    private String submittedReference;

    // Reserve a payment ID across both Razorpay flows, even if the original claim was a UTR.
    @Column(unique = true, length = 84)
    private String razorpayIdKey;

    private Instant submittedAt;

    private Long reviewedBy;

    private Instant reviewedAt;

    @Column(length = 250)
    private String rejectionReason;

    @Column(unique = true)
    private String refundId;

    private Instant createdAt;

    @org.hibernate.annotations.UpdateTimestamp
    private Instant updatedAt;

    @Column(name = "paid_at")
    private Instant paidAt;
}
