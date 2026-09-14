package com.localia.api.publiccatalog.dto;

public record PublicItemDetailResponse(
        PublicBusinessResponse business,
        PublicCatalogInfoResponse catalog,
        PublicItemResponse item
) {
}
