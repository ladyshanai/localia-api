package com.localia.api.item.dto;

import java.math.BigDecimal;
import java.util.List;

public record OptionGroupResponse(
        Long id,
        String name,
        int minSelections,
        int maxSelections,
        List<Option> options
) {

    public record Option(
            Long id,
            String name,
            BigDecimal additionalPrice,
            boolean available
    ) {
    }
}
