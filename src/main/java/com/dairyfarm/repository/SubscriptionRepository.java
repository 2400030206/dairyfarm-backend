package com.dairyfarm.repository;

import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    long countBySubscriptionStatus(SubscriptionStatus status);

    Page<Subscription> findByUserUserId(Long id, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscription s where s.subscriptionId=:id")
    Optional<Subscription> lockById(Long id);

    @Query(
            "select s.subscriptionId from Subscription s where s.subscriptionStatus=:status and"
                    + " s.nextDeliveryDate<=:date order by s.subscriptionId")
    List<Long> due(SubscriptionStatus status, LocalDate date);
}
