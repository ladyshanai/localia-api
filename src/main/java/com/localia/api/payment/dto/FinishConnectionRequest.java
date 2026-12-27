package com.localia.api.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FinishConnectionRequest(
        @NotBlank @Size(max = 500) String code,
        @NotBlank @Size(max = 500) String state
) {
}
