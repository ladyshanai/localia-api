package com.localia.api.auth.google;

public record GoogleUserInfo (
        String subject,
        String email,
        boolean emailVerified,
        String name,
        String pictureUrl
){
}
