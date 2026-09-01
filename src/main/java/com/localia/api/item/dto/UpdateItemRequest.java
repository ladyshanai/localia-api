package com.localia.api.item.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateItemRequest(

        @Size(max = 150)
        String name,

        String description,

        @DecimalMin(value = "0.00")
        BigDecimal price,

        @DecimalMin(value = "0.00")
        BigDecimal promotionalPrice,

        @Size(max = 50)
        String unit,

        @Size(max = 1000)
        String imageUrl

) {
}
