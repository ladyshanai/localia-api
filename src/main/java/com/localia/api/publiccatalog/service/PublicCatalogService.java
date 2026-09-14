package com.localia.api.publiccatalog.service;

import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.catalog.repository.CatalogRepository;
import com.localia.api.category.entity.Category;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.item.entity.Item;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.publiccatalog.dto.PublicBusinessPageResponse;
import com.localia.api.publiccatalog.dto.PublicCatalogResponse;
import com.localia.api.publiccatalog.dto.PublicCategoryResponse;
import com.localia.api.publiccatalog.dto.PublicItemDetailResponse;
import com.localia.api.publiccatalog.dto.PublicItemResponse;
import com.localia.api.publiccatalog.exception.PublicCatalogNotFoundException;
import com.localia.api.publiccatalog.mapper.PublicCatalogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PublicCatalogService {

    private final BusinessRepository businessRepository;
    private final CatalogRepository catalogRepository;
    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;
    private final PublicCatalogMapper mapper;

    public PublicCatalogService(
            BusinessRepository businessRepository,
            CatalogRepository catalogRepository,
            CategoryRepository categoryRepository,
            ItemRepository itemRepository,
            PublicCatalogMapper mapper
    ) {
        this.businessRepository = businessRepository;
        this.catalogRepository = catalogRepository;
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PublicCatalogResponse getPublicCatalog(String businessSlug, Long catalogId) {

        Business business = businessRepository
                .findBySlugAndActiveTrueAndPublishedTrue(businessSlug)
                .orElseThrow(PublicCatalogNotFoundException::new);

        Catalog catalog = catalogRepository
                .findByIdAndBusinessIdAndActiveTrue(catalogId, business.getId())
                .orElseThrow(PublicCatalogNotFoundException::new);

        List<Category> categories = categoryRepository
                .findAllByCatalogIdAndActiveTrueOrderByDisplayOrderAsc(catalogId);

        List<Item> items = itemRepository
                .findAllByCategoryCatalogIdAndActiveTrueOrderByCategoryDisplayOrderAscDisplayOrderAsc(catalogId);

        Map<Long, List<PublicItemResponse>> itemsByCategory = new HashMap<>();
        for (Item item : items) {
            Long categoryId = item.getCategory().getId();
            itemsByCategory
                    .computeIfAbsent(categoryId, k -> new ArrayList<>())
                    .add(mapper.toPublicItemResponse(item));
        }

        List<PublicCategoryResponse> categoryResponses = new ArrayList<>();
        for (Category category : categories) {
            List<PublicItemResponse> categoryItems =
                    itemsByCategory.getOrDefault(category.getId(), List.of());
            categoryResponses.add(new PublicCategoryResponse(
                    category.getId(),
                    category.getName(),
                    category.getDescription(),
                    categoryItems
            ));
        }

        return new PublicCatalogResponse(
                mapper.toPublicBusinessResponse(business),
                mapper.toPublicCatalogInfoResponse(catalog),
                categoryResponses
        );
    }

    @Transactional(readOnly = true)
    public PublicBusinessPageResponse getPublicBusiness(String businessSlug) {
        Business business = businessRepository
                .findBySlugAndActiveTrueAndPublishedTrue(businessSlug)
                .orElseThrow(PublicCatalogNotFoundException::new);

        List<Catalog> catalogs = catalogRepository
                .findAllByBusinessIdAndActiveTrueOrderByDisplayOrderAsc(business.getId());

        return new PublicBusinessPageResponse(
                mapper.toPublicBusinessResponse(business),
                catalogs.stream()
                        .map(mapper::toPublicBusinessCatalogResponse)
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public PublicItemDetailResponse getPublicItem(String businessSlug, Long catalogId, Long itemId) {
        Business business = businessRepository
                .findBySlugAndActiveTrueAndPublishedTrue(businessSlug)
                .orElseThrow(PublicCatalogNotFoundException::new);

        Catalog catalog = catalogRepository
                .findByIdAndBusinessIdAndActiveTrue(catalogId, business.getId())
                .orElseThrow(PublicCatalogNotFoundException::new);

        Item item = itemRepository
                .findPublicItem(itemId, catalog.getId(), business.getId())
                .orElseThrow(PublicCatalogNotFoundException::new);

        return new PublicItemDetailResponse(
                mapper.toPublicBusinessResponse(business),
                mapper.toPublicCatalogInfoResponse(catalog),
                mapper.toPublicItemResponse(item)
        );
    }
}
