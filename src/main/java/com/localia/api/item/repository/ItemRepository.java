package com.localia.api.item.repository;

import com.localia.api.item.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findAllByCategoryIdAndActiveTrueOrderByDisplayOrderAsc(Long categoryId);

    List<Item> findAllByCategoryCatalogIdAndActiveTrueOrderByCategoryDisplayOrderAscDisplayOrderAsc(Long catalogId);

    Optional<Item> findByIdAndCategoryId(Long itemId, Long categoryId);

    Optional<Item> findTopByCategoryIdOrderByDisplayOrderDesc(Long categoryId);

    boolean existsByCategoryCatalogBusinessIdAndCategoryCatalogActiveTrueAndCategoryActiveTrueAndActiveTrue(
            Long businessId
    );
}
