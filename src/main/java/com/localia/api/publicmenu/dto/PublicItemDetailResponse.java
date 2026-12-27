package com.localia.api.publicmenu.dto;

public record PublicItemDetailResponse(
        PublicBusinessResponse business,
        PublicItemResponse item
) {
}
