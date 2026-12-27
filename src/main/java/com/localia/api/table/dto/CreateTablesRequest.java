package com.localia.api.table.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateTablesRequest(
        @NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 60) String> names
) {
}
