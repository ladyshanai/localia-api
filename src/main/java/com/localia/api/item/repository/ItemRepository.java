package com.localia.api.item.repository;

import com.localia.api.item.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findAllByCategoryIdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long categoryId);

    List<Item> findAllByCategoryBusinessIdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long businessId);

    Optional<Item> findByIdAndCategoryIdAndActiveTrue(Long itemId, Long categoryId);

    Optional<Item> findByIdAndCategoryBusinessIdAndActiveTrueAndCategoryActiveTrue(Long itemId, Long businessId);

    Optional<Item> findTopByCategoryIdOrderByDisplayOrderDesc(Long categoryId);

    boolean existsByCategoryBusinessIdAndCategoryActiveTrueAndActiveTrue(Long businessId);
}
