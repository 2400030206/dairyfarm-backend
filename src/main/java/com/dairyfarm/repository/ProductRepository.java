package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    boolean existsByProductNameIgnoreCase(String productName);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.productId = :id")
    Optional<Product> lockById(Long id);

    @Query(
            "select p from Product p where (:category is null or p.category.categoryId = :category)"
                + " and lower(p.productName) like lower(concat('%',:name,'%')) and p.price between"
                + " :min and :max and (:available = false or (p.available = true and exists (select"
                + " b from ProductBatch b where b.product = p and b.quantity > 0 and b.expiryDate"
                + " >= :today)))")
    Page<Product> search(
            Long category,
            String name,
            BigDecimal min,
            BigDecimal max,
            boolean available,
            LocalDate today,
            Pageable pageable);

    @Query(
            "select p from Product p where (select coalesce(sum(b.quantity),0) from ProductBatch b"
                    + " where b.product=p and b.expiryDate >= :today) <= :limitStock")
    List<Product> lowStock(LocalDate today, int limitStock);

    @Query("select p.productId from Product p order by p.productId")
    List<Long> ids();
}
