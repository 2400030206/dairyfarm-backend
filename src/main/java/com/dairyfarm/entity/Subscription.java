package com.dairyfarm.entity;

import com.dairyfarm.enums.*;

import jakarta.persistence.*;

import lombok.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

@Entity
@Table(
        name = "subscriptions",
        indexes = @Index(columnList = "subscription_status,next_delivery_date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Subscription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long subscriptionId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubscriptionType subscriptionType;

    private LocalDate startDate;

    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliverySlot deliverySlot;

    @Column(nullable = false, length = 1200)
    private String deliveryAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, name = "subscription_status")
    private SubscriptionStatus subscriptionStatus;

    @Column(name = "next_delivery_date")
    private LocalDate nextDeliveryDate;

    @ElementCollection
    @CollectionTable(
            name = "subscription_delivery_days",
            joinColumns = @JoinColumn(name = "subscription_id"),
            uniqueConstraints = @UniqueConstraint(columnNames = {"subscription_id", "weekday"}))
    @Enumerated(EnumType.STRING)
    @Column(name = "weekday")
    private Set<DayOfWeek> deliveryDays;

    @ElementCollection
    @CollectionTable(
            name = "subscription_skips",
            joinColumns = @JoinColumn(name = "subscription_id"),
            uniqueConstraints = @UniqueConstraint(columnNames = {"subscription_id", "skip_date"}))
    @Column(name = "skip_date")
    private Set<LocalDate> skips;
}
