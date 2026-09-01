package com.localia.api.item.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateItemFeaturedRequest(

        @NotNull
        Boolean featured

) {
}
