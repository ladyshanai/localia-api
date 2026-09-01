package com.localia.api.publiccatalog.dto;

import java.math.BigDecimal;

public record PublicItemResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        BigDecimal promotionalPrice,
        String unit,
        String imageUrl,
        boolean available,
        boolean featured
) {
}
