package com.localia.api.catalog.repository;

import com.localia.api.catalog.entity.Catalog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CatalogRepository extends JpaRepository<Catalog, Long> {

    List<Catalog> findAllByBusinessIdOrderByDisplayOrderAsc(Long businessId);

    List<Catalog> findAllByBusinessIdAndActiveTrueOrderByDisplayOrderAsc(Long businessId);

    Optional<Catalog> findByIdAndBusinessId(Long catalogId, Long businessId);

    Optional<Catalog> findByIdAndBusinessIdAndActiveTrue(Long catalogId, Long businessId);

    Optional<Catalog> findTopByBusinessIdOrderByDisplayOrderDesc(Long businessId);

    boolean existsByBusinessIdAndActiveTrue(Long businessId);
}
