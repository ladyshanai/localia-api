package com.localia.api.publicmenu.dto;

import java.util.List;

public record PublicCategoryResponse(
        Long id,
        String name,
        String description,
        List<PublicItemResponse> items
) {
}
