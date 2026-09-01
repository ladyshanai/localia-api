package com.localia.api.publiccatalog.dto;

public record PublicBusinessCatalogResponse(
        Long id,
        String name,
        String description,
        String currency
) {
}
