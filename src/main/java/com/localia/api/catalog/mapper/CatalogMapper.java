package com.localia.api.catalog.mapper;

import com.localia.api.catalog.dto.CatalogResponse;
import com.localia.api.catalog.dto.CreateCatalogRequest;
import com.localia.api.catalog.dto.UpdateCatalogRequest;
import com.localia.api.catalog.entity.Catalog;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CatalogMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "business", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "displayOrder", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    Catalog toEntity(CreateCatalogRequest request);

    @Mapping(target = "businessId", source = "business.id")
    CatalogResponse toResponse(Catalog catalog);

    List<CatalogResponse> toResponseList(List<Catalog> catalogs);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "business", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "displayOrder", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntityFromRequest(UpdateCatalogRequest request, @MappingTarget Catalog catalog);
}
