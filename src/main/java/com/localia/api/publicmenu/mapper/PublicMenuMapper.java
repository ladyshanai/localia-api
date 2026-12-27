package com.localia.api.publicmenu.mapper;

import com.localia.api.business.entity.Business;
import com.localia.api.item.entity.Item;
import com.localia.api.publicmenu.dto.PublicBusinessResponse;
import com.localia.api.publicmenu.dto.PublicItemResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PublicMenuMapper {

    PublicBusinessResponse toPublicBusinessResponse(Business business);

    PublicItemResponse toPublicItemResponse(Item item);
}
