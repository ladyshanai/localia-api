package com.localia.api.category.dto;

import jakarta.validation.constraints.Size;

public record UpdateCategoryRequest(

        @Size(
                max = 150,
                message = "El nombre no puede superar los 150 caracteres."
        )
        String name,

        @Size(
                max = 1000,
                message = "La descripción no puede superar los 1000 caracteres."
        )
        String description

) {
}