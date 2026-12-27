package com.localia.api.item.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateItemRequest(

        @NotBlank
        @Size(max = 150)
        String name,

        String description,

        @NotNull
        @DecimalMin(value = "0.00")
        BigDecimal price,

        @DecimalMin(value = "0.00")
        BigDecimal promotionalPrice,

        @Size(max = 50)
        String unit,

        @Size(max = 1000)
        String imageUrl,

        @Size(max = 20)
        List<@NotNull @Valid OptionGroupRequest> optionGroups

) {
}
