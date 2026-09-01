package com.localia.api.category.controller;

import com.localia.api.category.dto.CategoryResponse;
import com.localia.api.category.dto.CreateCategoryRequest;
import com.localia.api.category.dto.UpdateCategoryRequest;
import com.localia.api.category.service.CategoryService;
import com.localia.api.user.entity.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/businesses/{businessId}/catalogs/{catalogId}/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @Valid @RequestBody CreateCategoryRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(categoryService.createCategory(user, businessId, catalogId, request));
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> getCategories(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId
    ) {
        return ResponseEntity.ok(categoryService.getCategories(user, businessId, catalogId));
    }

    @GetMapping("/{categoryId}")
    public ResponseEntity<CategoryResponse> getCategory(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId
    ) {
        return ResponseEntity.ok(categoryService.getCategory(user, businessId, catalogId, categoryId));
    }

    @PutMapping("/{categoryId}")
    public ResponseEntity<CategoryResponse> updateCategory(
            @AuthenticationPrincipal User user,
            @PathVariable Long businessId,
            @PathVariable Long catalogId,
            @PathVariable Long categoryId,
            @Valid @RequestBody UpdateCategoryRequest request
    ) {
        return ResponseEntity.ok(
                categoryService.updateCategory(user, businessId, catalogId, categoryId, request)
        );
    }
}