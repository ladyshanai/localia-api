package com.localia.api.catalog.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateCatalogRequest(

        @Size(
                max = 150,
                message = "El nombre no puede superar los 150 caracteres."
        )
        String name,

        @Size(
                max = 1000,
                message = "La descripción no puede superar los 1000 caracteres."
        )
        String description,

        @Pattern(
                regexp = "^[A-Z]{3}$",
                message = "La moneda debe tener exactamente 3 letras mayúsculas."
        )
        String currency,

        Boolean whatsappEnabled
) {
}
