package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WishlistRepository extends JpaRepository<Wishlist, Long> {
    List<Wishlist> findByUserUserId(Long id);

    Optional<Wishlist> findByUserUserIdAndProductProductId(Long userId, Long productId);
}
