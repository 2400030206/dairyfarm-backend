package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    List<CartItem> findByCartOrderByProductProductIdAsc(Cart cart);

    Optional<CartItem> findByCartAndProductProductId(Cart cart, Long productId);

    Optional<CartItem> findByCartAndCartItemId(Cart cart, Long id);

    void deleteByCart(Cart cart);
}
