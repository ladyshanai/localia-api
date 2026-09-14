package com.localia.api.publiccatalog.dto;

public record PublicCatalogInfoResponse(
        Long id,
        String name,
        String description,
        String currency,
        boolean whatsappEnabled
) {
}
