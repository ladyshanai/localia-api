package com.localia.api.business.dto;

import com.localia.api.business.entity.Business;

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
        boolean published
) {
    public static BusinessResponse from(Business business) {
        return new BusinessResponse(
                business.getId(),
                business.getName(),
                business.getSlug(),
                business.getDescription(),
                business.getBusinessType(),
                business.getPhone(),
                business.getWhatsapp(),
                business.getAddress(),
                business.getLogoUrl(),
                business.getCoverImageUrl(),
                business.getPrimaryColor(),
                business.getSecondaryColor(),
                business.isPublished()
        );
    }
}
