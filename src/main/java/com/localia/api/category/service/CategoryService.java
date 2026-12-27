package com.localia.api.category.service;

import com.localia.api.business.entity.Business;
import com.localia.api.category.dto.CategoryResponse;
import com.localia.api.category.dto.CreateCategoryRequest;
import com.localia.api.category.dto.UpdateCategoryRequest;
import com.localia.api.category.entity.Category;
import com.localia.api.category.exception.CategoryNotFoundException;
import com.localia.api.category.mapper.CategoryMapper;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final BusinessAccessService accessService;
    private final CategoryMapper categoryMapper;

    public CategoryService(
            CategoryRepository categoryRepository,
            BusinessAccessService accessService,
            CategoryMapper categoryMapper
    ) {
        this.categoryRepository = categoryRepository;
        this.accessService = accessService;
        this.categoryMapper = categoryMapper;
    }

    @Transactional
    public CategoryResponse createCategory(User user, Long businessId, CreateCategoryRequest request) {
        Business business = accessService.requireOwner(user, businessId);

        Category category = categoryMapper.toEntity(request);
        category.setBusiness(business);
        category.setActive(true);
        category.setDisplayOrder(
                categoryRepository.findTopByBusinessIdOrderByDisplayOrderDesc(businessId)
                        .map(last -> last.getDisplayOrder() + 1)
                        .orElse(0)
        );

        return categoryMapper.toResponse(categoryRepository.save(category));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getCategories(User user, Long businessId) {
        accessService.requireMember(user, businessId);

        return categoryMapper.toResponseList(
                categoryRepository.findAllByBusinessIdAndActiveTrueOrderByDisplayOrderAscIdAsc(businessId)
        );
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategory(User user, Long businessId, Long categoryId) {
        accessService.requireMember(user, businessId);
        return categoryMapper.toResponse(findCategoryOrThrow(businessId, categoryId));
    }

    @Transactional
    public CategoryResponse updateCategory(
            User user,
            Long businessId,
            Long categoryId,
            UpdateCategoryRequest request
    ) {
        accessService.requireOwner(user, businessId);

        Category category = findCategoryOrThrow(businessId, categoryId);
        categoryMapper.updateEntityFromRequest(request, category);
        return categoryMapper.toResponse(category);
    }

    /** Baja lógica: la categoría y sus productos dejan de verse, pero no se borran. */
    @Transactional
    public void deleteCategory(User user, Long businessId, Long categoryId) {
        accessService.requireOwner(user, businessId);
        findCategoryOrThrow(businessId, categoryId).setActive(false);
    }

    private Category findCategoryOrThrow(Long businessId, Long categoryId) {
        return categoryRepository.findByIdAndBusinessIdAndActiveTrue(categoryId, businessId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }
}
