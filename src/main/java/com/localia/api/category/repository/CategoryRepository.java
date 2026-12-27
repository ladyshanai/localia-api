package com.localia.api.category.repository;

import com.localia.api.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByBusinessIdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long businessId);

    Optional<Category> findByIdAndBusinessIdAndActiveTrue(Long categoryId, Long businessId);

    Optional<Category> findTopByBusinessIdOrderByDisplayOrderDesc(Long businessId);

    boolean existsByBusinessIdAndActiveTrue(Long businessId);
}
