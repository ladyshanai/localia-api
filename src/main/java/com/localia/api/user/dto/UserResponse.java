package com.localia.api.user.dto;

public record UserResponse(
        Long id,
        String name,
        String email,
        String pictureUrl
) {
}
