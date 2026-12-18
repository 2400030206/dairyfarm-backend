package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface ProductBatchRepository extends JpaRepository<ProductBatch, Long> {
    List<ProductBatch> findByProductProductIdOrderByExpiryDateAscBatchIdAsc(Long id);

    List<ProductBatch> findByExpiryDateBeforeAndQuantityGreaterThan(LocalDate today, int minimum);

    @Query(
            "select coalesce(sum(b.quantity),0) from ProductBatch b where b.product.productId=:id"
                    + " and b.expiryDate>=:date")
    long available(Long id, LocalDate date);
}
