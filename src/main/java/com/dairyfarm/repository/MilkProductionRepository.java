package com.dairyfarm.repository;

import com.dairyfarm.entity.*;

import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MilkProductionRepository extends JpaRepository<MilkProduction, Long> {
    Optional<MilkProduction> findByProductionDate(LocalDate date);

    List<MilkProduction> findByProductionDateBetweenOrderByProductionDateDesc(
            LocalDate start, LocalDate end);
}
