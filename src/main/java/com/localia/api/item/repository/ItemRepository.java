package com.localia.api.item.repository;

import com.localia.api.item.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findAllByCategoryIdAndActiveTrueOrderByDisplayOrderAsc(Long categoryId);

    List<Item> findAllByCategoryCatalogIdAndActiveTrueOrderByCategoryDisplayOrderAscDisplayOrderAsc(Long catalogId);

    Optional<Item> findByIdAndCategoryId(Long itemId, Long categoryId);

    @Query("""
            select i
            from Item i
            join i.category c
            join c.catalog cat
            join cat.business b
            where i.id = :itemId
              and cat.id = :catalogId
              and b.id = :businessId
              and i.active = true
              and c.active = true
              and cat.active = true
            """)
    Optional<Item> findPublicItem(
            @Param("itemId") Long itemId,
            @Param("catalogId") Long catalogId,
            @Param("businessId") Long businessId
    );

    Optional<Item> findTopByCategoryIdOrderByDisplayOrderDesc(Long categoryId);

    boolean existsByCategoryCatalogBusinessIdAndCategoryCatalogActiveTrueAndCategoryActiveTrueAndActiveTrue(
            Long businessId
    );
}
