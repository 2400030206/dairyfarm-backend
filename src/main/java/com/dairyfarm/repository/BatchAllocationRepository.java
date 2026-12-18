package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BatchAllocationRepository extends JpaRepository<BatchAllocation, Long> {
    boolean existsByBatchBatchId(Long batchId);

    List<BatchAllocation> findByOrderOrderByAllocationIdAsc(Order order);
}
