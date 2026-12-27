package com.localia.api.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Lo que eligió el cliente. No lleva precios: los pone siempre el backend. */
public record OrderLineRequest(
        @NotNull Long itemId,
        @NotNull @Size(max = 100) List<@NotNull Long> optionIds,
        @NotNull @Min(1) @Max(99) Integer quantity,
        @Size(max = 200) String note
) {
}
