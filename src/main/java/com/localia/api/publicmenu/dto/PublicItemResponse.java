package com.localia.api.publicmenu.dto;

import com.localia.api.item.dto.OptionGroupResponse;

import java.math.BigDecimal;
import java.util.List;

public record PublicItemResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        BigDecimal promotionalPrice,
        String unit,
        String imageUrl,
        boolean available,
        boolean featured,
        List<OptionGroupResponse> optionGroups
) {
}
