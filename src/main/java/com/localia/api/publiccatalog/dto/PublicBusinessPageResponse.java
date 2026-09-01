package com.localia.api.publiccatalog.dto;

import java.util.List;

public record PublicBusinessPageResponse(
        PublicBusinessResponse business,
        List<PublicBusinessCatalogResponse> catalogs
) {
}
