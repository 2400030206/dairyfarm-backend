package com.dairyfarm.repository;

import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    boolean existsByOrderUserUserIdAndProductProductIdAndOrderOrderStatus(
            Long userId, Long productId, OrderStatus status);
}
