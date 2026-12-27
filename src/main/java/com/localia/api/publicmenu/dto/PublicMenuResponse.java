package com.localia.api.publicmenu.dto;

import java.util.List;

public record PublicMenuResponse(
        PublicBusinessResponse business,
        List<PublicCategoryResponse> categories
) {
}
