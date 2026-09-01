package com.localia.api.catalog.dto;

public record CatalogResponse(
        Long id,
        Long businessId,
        String name,
        String description,
        String currency,
        boolean active,
        int displayOrder
) {
}
