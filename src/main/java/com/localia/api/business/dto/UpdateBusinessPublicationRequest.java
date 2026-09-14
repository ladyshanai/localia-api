package com.localia.api.business.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateBusinessPublicationRequest(
        @NotNull
        Boolean published
) {
}
