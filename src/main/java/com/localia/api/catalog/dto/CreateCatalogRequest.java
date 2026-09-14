package com.localia.api.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCatalogRequest(

        @NotBlank
        @Size(max = 150)
        String name,

        @Size(max = 1000)
        String description,

        @NotBlank
        @Pattern(
                regexp = "^[A-Z]{3}$",
                message = "La moneda debe tener exactamente 3 letras mayúsculas"
        )
        String currency,

        boolean whatsappEnabled

) {
}