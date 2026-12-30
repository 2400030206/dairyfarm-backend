package com.dairyfarm.repository;

import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Payment findByOrder(Order order);

    boolean existsBySubmittedReference(String reference);

    boolean existsByRazorpayIdKeyAndPaymentIdNot(String key, Long paymentId);

    boolean existsByTransactionIdIgnoreCaseAndPaymentIdNot(String transactionId, Long paymentId);

    @Override
    @EntityGraph(attributePaths = "order")
    Page<Payment> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "order")
    Page<Payment> findByOrderUserUserId(Long id, Pageable pageable);

    @Query("select p.order.orderId from Payment p where p.gatewayOrderId=:gatewayId")
    Optional<Long> orderId(String gatewayId);

    @Query("select p.order.orderId from Payment p where p.transactionId=:transactionId")
    Optional<Long> orderForTransaction(String transactionId);

    @Query(
            "select coalesce(sum(p.amount),0) from Payment p where p.status in :statuses and"
                    + " p.paidAt>=:start and p.paidAt<:end")
    BigDecimal revenue(List<PaymentStatus> statuses, Instant start, Instant end);

    @Query("select coalesce(sum(p.amount),0) from Payment p where p.status in :statuses")
    BigDecimal total(List<PaymentStatus> statuses);
}
