package com.localia.api.team.dto;

import com.localia.api.team.entity.BusinessRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull
        BusinessRole role
) {
}
