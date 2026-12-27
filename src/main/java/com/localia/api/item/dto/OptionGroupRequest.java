package com.localia.api.item.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Con {@code id} se modifica un grupo existente; sin él, se crea uno nuevo. */
public record OptionGroupRequest(

        Long id,

        @NotBlank
        @Size(max = 100)
        String name,

        @NotNull
        @Min(0)
        Integer minSelections,

        @NotNull
        @Min(1)
        Integer maxSelections,

        @NotEmpty
        @Size(max = 50)
        List<@NotNull @Valid Option> options
) {

    public record Option(

            Long id,

            @NotBlank
            @Size(max = 100)
            String name,

            @NotNull
            @DecimalMin("0.00")
            @Digits(integer = 12, fraction = 2)
            BigDecimal additionalPrice,

            @NotNull
            Boolean available
    ) {
    }
}
