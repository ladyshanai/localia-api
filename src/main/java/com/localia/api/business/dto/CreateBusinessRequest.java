package com.localia.api.business.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateBusinessRequest(

        @NotBlank
        @Size(max = 150)
        String name,

        @Size(max = 1000)
        String description,

        @NotBlank
        @Size(max = 100)
        String businessType,

        @Size(max = 30)
        String phone,

        @Size(max = 30)
        String whatsapp,

        @Size(max = 300)
        String address,

        @Pattern(
                regexp = "^#[0-9A-Fa-f]{6}$",
                message = "El color primario debe tener formato hexadecimal, por ejemplo #4C591B"
        )
        String primaryColor,

        @Pattern(
                regexp = "^#[0-9A-Fa-f]{6}$",
                message = "El color secundario debe tener formato hexadecimal, por ejemplo #FFFFFF"
        )
        String secondaryColor
) {
}
