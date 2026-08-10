package com.localia.api.auth.dto;

import com.localia.api.user.dto.UserResponse;

public record AuthResponse(
        String token,
        UserResponse user
) {
}
