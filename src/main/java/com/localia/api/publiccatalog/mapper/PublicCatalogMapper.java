package com.localia.api.publiccatalog.mapper;

import com.localia.api.business.entity.Business;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.item.entity.Item;
import com.localia.api.publiccatalog.dto.PublicBusinessCatalogResponse;
import com.localia.api.publiccatalog.dto.PublicBusinessResponse;
import com.localia.api.publiccatalog.dto.PublicCatalogInfoResponse;
import com.localia.api.publiccatalog.dto.PublicItemResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PublicCatalogMapper {

    PublicBusinessResponse toPublicBusinessResponse(Business business);

    PublicCatalogInfoResponse toPublicCatalogInfoResponse(Catalog catalog);

    PublicBusinessCatalogResponse toPublicBusinessCatalogResponse(Catalog catalog);

    PublicItemResponse toPublicItemResponse(Item item);
}
