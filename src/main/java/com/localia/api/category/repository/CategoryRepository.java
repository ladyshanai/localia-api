package com.localia.api.category.repository;

import com.localia.api.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByCatalogIdOrderByDisplayOrderAsc(Long catalogId);

    List<Category> findAllByCatalogIdAndActiveTrueOrderByDisplayOrderAsc(Long catalogId);

    Optional<Category> findByIdAndCatalogId(Long categoryId, Long catalogId);

    Optional<Category> findTopByCatalogIdOrderByDisplayOrderDesc(Long catalogId);

    boolean existsByCatalogBusinessIdAndCatalogActiveTrueAndActiveTrue(Long businessId);
}
