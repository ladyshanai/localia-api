package com.localia.api.item.mapper;

import com.localia.api.item.dto.CreateItemRequest;
import com.localia.api.item.dto.ItemResponse;
import com.localia.api.item.dto.UpdateItemRequest;
import com.localia.api.item.entity.Item;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ItemMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "available", ignore = true)
    @Mapping(target = "optionGroups", ignore = true)
    @Mapping(target = "featured", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "displayOrder", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    Item toEntity(CreateItemRequest request);

    @Mapping(target = "categoryId", source = "category.id")
    ItemResponse toResponse(Item item);

    List<ItemResponse> toResponseList(List<Item> items);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "available", ignore = true)
    @Mapping(target = "optionGroups", ignore = true)
    @Mapping(target = "featured", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "displayOrder", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntityFromRequest(UpdateItemRequest request, @MappingTarget Item item);
}
