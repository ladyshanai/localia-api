package com.localia.api.publiccatalog.dto;

import java.util.List;

public record PublicCatalogResponse(
        PublicBusinessResponse business,
        PublicCatalogInfoResponse catalog,
        List<PublicCategoryResponse> categories
) {
}
