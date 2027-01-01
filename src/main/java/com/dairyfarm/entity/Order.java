package com.dairyfarm.entity;

import com.dairyfarm.enums.*;

import jakarta.persistence.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Entity(name = "CustomerOrder")
@Table(
        name = "orders",
        uniqueConstraints =
                @UniqueConstraint(columnNames = {"subscription_id", "expected_delivery_date"}),
        indexes = @Index(columnList = "user_id,order_date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;

    @Column(nullable = false, unique = true)
    private String orderNumber;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private String customerName;

    private String customerEmail;

    @Column(nullable = false, precision = 21, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, precision = 21, scale = 2)
    private BigDecimal discount;

    @Column(nullable = false, precision = 21, scale = 2)
    private BigDecimal deliveryCharge;

    @Column(nullable = false, length = 1200)
    private String deliveryAddress;

    @Column(nullable = false, name = "order_date")
    private Instant orderDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus orderStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliverySlot deliverySlot;

    @Column(nullable = false, name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    private Instant expiresAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_id")
    private Subscription subscription;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("orderItemId ASC")
    private List<OrderItem> items;
}
