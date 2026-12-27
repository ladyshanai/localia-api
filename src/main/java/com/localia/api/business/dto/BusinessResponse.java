package com.localia.api.business.dto;

import com.localia.api.team.entity.BusinessRole;

public record BusinessResponse(
        Long id,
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
        String secondaryColor,
        boolean active,
        boolean published,
        BusinessRole role
) {
}
