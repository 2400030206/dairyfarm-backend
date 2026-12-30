package com.dairyfarm.repository;

import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByUserUserId(Long userId, Pageable pageable);

    boolean existsByOrderNumber(String orderNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.orderId=:id")
    Optional<Order> lockById(Long id);

    @Query(
            "select o.orderId from CustomerOrder o where o.orderStatus=:status and"
                    + " o.expiresAt<=:now")
    List<Long> expired(OrderStatus status, Instant now);

    boolean existsBySubscriptionSubscriptionIdAndExpectedDeliveryDate(Long id, LocalDate date);
}
