package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    Page<Review> findByProductProductId(Long productId, Pageable pageable);

    boolean existsByUserUserIdAndProductProductId(Long userId, Long productId);

    @Query("select coalesce(avg(r.rating),0) from Review r where r.product.productId=:productId")
    double average(Long productId);
}
