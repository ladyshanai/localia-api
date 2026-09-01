package com.localia.api.category.service;

import com.localia.api.business.entity.Business;
import com.localia.api.business.exception.BusinessNotFoundException;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.catalog.exception.CatalogNotFoundException;
import com.localia.api.catalog.repository.CatalogRepository;
import com.localia.api.category.dto.CategoryResponse;
import com.localia.api.category.dto.CreateCategoryRequest;
import com.localia.api.category.dto.UpdateCategoryRequest;
import com.localia.api.category.entity.Category;
import com.localia.api.category.exception.CategoryNotFoundException;
import com.localia.api.category.mapper.CategoryMapper;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CatalogRepository catalogRepository;
    private final BusinessRepository businessRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(
            CategoryRepository categoryRepository,
            CatalogRepository catalogRepository,
            BusinessRepository businessRepository,
            CategoryMapper categoryMapper
    ) {
        this.categoryRepository = categoryRepository;
        this.catalogRepository = catalogRepository;
        this.businessRepository = businessRepository;
        this.categoryMapper = categoryMapper;
    }

    @Transactional
    public CategoryResponse createCategory(
            User user,
            Long businessId,
            Long catalogId,
            CreateCategoryRequest request
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);

        Category category = categoryMapper.toEntity(request);
        category.setCatalog(catalog);
        category.setActive(true);

        int displayOrder = categoryRepository
                .findTopByCatalogIdOrderByDisplayOrderDesc(catalogId)
                .map(existingCategory -> existingCategory.getDisplayOrder() + 1)
                .orElse(0);

        category.setDisplayOrder(displayOrder);

        Category savedCategory = categoryRepository.save(category);
        return categoryMapper.toResponse(savedCategory);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getCategories(
            User user,
            Long businessId,
            Long catalogId
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        findCatalogInBusinessOrThrow(business.getId(), catalogId);

        List<Category> categories = categoryRepository.findAllByCatalogIdOrderByDisplayOrderAsc(catalogId);
        return categoryMapper.toResponseList(categories);
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategory(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        findCatalogInBusinessOrThrow(business.getId(), catalogId);

        Category category = categoryRepository.findByIdAndCatalogId(categoryId, catalogId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));

        return categoryMapper.toResponse(category);
    }

    @Transactional
    public CategoryResponse updateCategory(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            UpdateCategoryRequest request
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        findCatalogInBusinessOrThrow(business.getId(), catalogId);

        Category category = categoryRepository.findByIdAndCatalogId(categoryId, catalogId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));

        categoryMapper.updateEntityFromRequest(request, category);
        return categoryMapper.toResponse(category);
    }

    private Business findOwnedBusinessOrThrow(User user, Long businessId) {
        return businessRepository.findByIdAndOwnerId(businessId, user.getId())
                .orElseThrow(() -> new BusinessNotFoundException(businessId));
    }

    private Catalog findCatalogInBusinessOrThrow(Long businessId, Long catalogId) {
        return catalogRepository.findByIdAndBusinessId(catalogId, businessId)
                .orElseThrow(() -> new CatalogNotFoundException(catalogId));
    }
}