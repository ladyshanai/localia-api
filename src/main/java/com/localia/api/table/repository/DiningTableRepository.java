package com.localia.api.table.repository;

import com.localia.api.table.entity.DiningTable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    List<DiningTable> findAllByBusinessIdAndActiveTrueOrderByIdAsc(Long businessId);

    Optional<DiningTable> findByIdAndBusinessIdAndActiveTrue(Long id, Long businessId);

    Optional<DiningTable> findByCodeAndActiveTrue(String code);
}
