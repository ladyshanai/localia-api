package com.localia.api.team.dto;

import com.localia.api.team.entity.BusinessRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InviteMemberRequest(

        @NotBlank
        @Email
        @Size(max = 320)
        String email,

        @NotNull
        BusinessRole role
) {
}
