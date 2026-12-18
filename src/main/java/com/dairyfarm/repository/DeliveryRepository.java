package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    Optional<Delivery> findByOrder(Order order);

    @Query("select d.order.orderId from Delivery d where d.deliveryId=:id")
    Optional<Long> orderId(Long id);
}
