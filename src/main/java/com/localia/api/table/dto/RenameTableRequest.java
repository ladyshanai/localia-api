package com.localia.api.table.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameTableRequest(@NotBlank @Size(max = 60) String name) {
}
