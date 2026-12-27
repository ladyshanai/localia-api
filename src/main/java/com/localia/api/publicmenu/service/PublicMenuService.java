package com.localia.api.publicmenu.service;

import com.localia.api.business.entity.Business;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.item.entity.Item;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.publicmenu.dto.PublicCategoryResponse;
import com.localia.api.publicmenu.dto.PublicItemDetailResponse;
import com.localia.api.publicmenu.dto.PublicItemResponse;
import com.localia.api.publicmenu.dto.PublicMenuResponse;
import com.localia.api.publicmenu.dto.PublicTableResponse;
import com.localia.api.publicmenu.exception.PublicMenuNotFoundException;
import com.localia.api.publicmenu.mapper.PublicMenuMapper;
import com.localia.api.table.exception.TableNotFoundException;
import com.localia.api.table.repository.DiningTableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

@Service
public class PublicMenuService {

    private final BusinessRepository businessRepository;
    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;
    private final DiningTableRepository tableRepository;
    private final PublicMenuMapper mapper;

    public PublicMenuService(
            BusinessRepository businessRepository,
            CategoryRepository categoryRepository,
            ItemRepository itemRepository,
            DiningTableRepository tableRepository,
            PublicMenuMapper mapper
    ) {
        this.businessRepository = businessRepository;
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
        this.tableRepository = tableRepository;
        this.mapper = mapper;
    }

    /** Menú completo. Las categorías sin productos no se muestran. */
    @Transactional(readOnly = true)
    public PublicMenuResponse getMenu(String businessSlug) {
        Business business = findPublishedBusinessOrThrow(businessSlug);

        Map<Long, List<PublicItemResponse>> itemsByCategory = itemRepository
                .findAllByCategoryBusinessIdAndActiveTrueOrderByDisplayOrderAscIdAsc(business.getId())
                .stream()
                .collect(groupingBy(
                        item -> item.getCategory().getId(),
                        mapping(mapper::toPublicItemResponse, toList())
                ));

        List<PublicCategoryResponse> categories = categoryRepository
                .findAllByBusinessIdAndActiveTrueOrderByDisplayOrderAscIdAsc(business.getId())
                .stream()
                .filter(category -> itemsByCategory.containsKey(category.getId()))
                .map(category -> new PublicCategoryResponse(
                        category.getId(),
                        category.getName(),
                        category.getDescription(),
                        itemsByCategory.get(category.getId())
                ))
                .toList();

        return new PublicMenuResponse(mapper.toPublicBusinessResponse(business), categories);
    }

    @Transactional(readOnly = true)
    public PublicItemDetailResponse getItem(String businessSlug, Long itemId) {
        Business business = findPublishedBusinessOrThrow(businessSlug);

        Item item = itemRepository
                .findByIdAndCategoryBusinessIdAndActiveTrueAndCategoryActiveTrue(itemId, business.getId())
                .orElseThrow(PublicMenuNotFoundException::new);

        return new PublicItemDetailResponse(
                mapper.toPublicBusinessResponse(business),
                mapper.toPublicItemResponse(item)
        );
    }

    /** No exige que el menú esté publicado: así se distingue un QR anulado de un menú oculto. */
    @Transactional(readOnly = true)
    public PublicTableResponse getTable(String code) {
        return tableRepository.findByCodeAndActiveTrue(code)
                .map(table -> new PublicTableResponse(
                        table.getName(),
                        table.getBusiness().getSlug(),
                        table.getBusiness().acceptsOrders()
                ))
                .orElseThrow(TableNotFoundException::new);
    }

    private Business findPublishedBusinessOrThrow(String businessSlug) {
        return businessRepository
                .findBySlugAndActiveTrueAndPublishedTrue(businessSlug)
                .orElseThrow(PublicMenuNotFoundException::new);
    }
}
