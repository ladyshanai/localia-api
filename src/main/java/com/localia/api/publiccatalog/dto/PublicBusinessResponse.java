package com.localia.api.publiccatalog.dto;

public record PublicBusinessResponse(
        String name,
        String slug,
        String description,
        String businessType,
        String phone,
        String whatsapp,
        String address,
        String logoUrl,
        String coverImageUrl,
        String primaryColor,
        String secondaryColor
) {
}
