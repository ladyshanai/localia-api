package com.localia.api.business.mapper;

import com.localia.api.business.dto.BusinessResponse;
import com.localia.api.business.dto.CreateBusinessRequest;
import com.localia.api.business.entity.Business;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface BusinessMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "owner", ignore = true)
    @Mapping(target = "slug", ignore = true)
    @Mapping(target = "logoUrl", ignore = true)
    @Mapping(target = "coverImageUrl", ignore = true)
    @Mapping(target = "published", ignore = true)
    @Mapping(target = "publishedAt", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    Business toEntity(CreateBusinessRequest request);

    @Mapping(target = "active", source = "active")
    BusinessResponse toResponse(Business business);

    List<BusinessResponse> toResponseList(List<Business> businesses);
}
