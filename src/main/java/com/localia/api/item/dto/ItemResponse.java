package com.localia.api.item.dto;

import java.math.BigDecimal;

public record ItemResponse(
        Long id,
        Long categoryId,
        String name,
        String description,
        BigDecimal price,
        BigDecimal promotionalPrice,
        String unit,
        String imageUrl,
        boolean available,
        boolean featured,
        int displayOrder,
        boolean active
) {
}
