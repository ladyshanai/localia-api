package com.localia.api.category.dto;

public record CategoryResponse(
        Long id,
        String name,
        String description,
        boolean active,
        int displayOrder
) {
}
