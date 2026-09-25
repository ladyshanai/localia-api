package com.localia.api.item.service;

import com.localia.api.business.entity.Business;
import com.localia.api.business.exception.BusinessNotFoundException;
import com.localia.api.business.repository.BusinessRepository;
import com.localia.api.catalog.entity.Catalog;
import com.localia.api.catalog.exception.CatalogNotFoundException;
import com.localia.api.catalog.repository.CatalogRepository;
import com.localia.api.category.entity.Category;
import com.localia.api.category.exception.CategoryNotFoundException;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.common.storage.ImageFileValidator;
import com.localia.api.common.storage.ImageStorageService;
import com.localia.api.item.dto.CreateItemRequest;
import com.localia.api.item.dto.ItemResponse;
import com.localia.api.item.dto.UpdateItemRequest;
import com.localia.api.item.entity.Item;
import com.localia.api.item.exception.ItemNotFoundException;
import com.localia.api.item.mapper.ItemMapper;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class ItemService {

    private static final String ITEMS_FOLDER = "items";

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final CatalogRepository catalogRepository;
    private final BusinessRepository businessRepository;
    private final ItemMapper itemMapper;
    private final ImageFileValidator imageFileValidator;
    private final ImageStorageService imageStorageService;

    public ItemService(
            ItemRepository itemRepository,
            CategoryRepository categoryRepository,
            CatalogRepository catalogRepository,
            BusinessRepository businessRepository,
            ItemMapper itemMapper,
            ImageFileValidator imageFileValidator,
            ImageStorageService imageStorageService
    ) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.catalogRepository = catalogRepository;
        this.businessRepository = businessRepository;
        this.itemMapper = itemMapper;
        this.imageFileValidator = imageFileValidator;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public ItemResponse createItem(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            CreateItemRequest request
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        Category category = findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemMapper.toEntity(request);
        item.setCategory(category);
        item.setActive(true);
        item.setAvailable(true);
        item.setFeatured(false);

        int displayOrder = itemRepository
                .findTopByCategoryIdOrderByDisplayOrderDesc(categoryId)
                .map(existing -> existing.getDisplayOrder() + 1)
                .orElse(0);
        item.setDisplayOrder(displayOrder);

        if (item.getPromotionalPrice() != null
                && item.getPromotionalPrice().compareTo(item.getPrice()) >= 0) {
            throw new IllegalArgumentException(
                    "El precio promocional debe ser menor que el precio normal."
            );
        }

        Item savedItem = itemRepository.save(item);
        return itemMapper.toResponse(savedItem);
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> getItems(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        List<Item> items = itemRepository.findAllByCategoryIdAndActiveTrueOrderByDisplayOrderAsc(categoryId);
        return itemMapper.toResponseList(items);
    }

    @Transactional(readOnly = true)
    public ItemResponse getItem(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            Long itemId
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemRepository.findByIdAndCategoryId(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        return itemMapper.toResponse(item);
    }

    @Transactional
    public ItemResponse updateItem(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            Long itemId,
            UpdateItemRequest request
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemRepository.findByIdAndCategoryId(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        itemMapper.updateEntityFromRequest(request, item);
        item.setPromotionalPrice(request.promotionalPrice());

        if (item.getPromotionalPrice() != null
                && item.getPromotionalPrice().compareTo(item.getPrice()) >= 0) {
            throw new IllegalArgumentException(
                    "El precio promocional debe ser menor que el precio normal."
            );
        }

        return itemMapper.toResponse(item);
    }

    @Transactional
    public ItemResponse updateAvailability(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            Long itemId,
            boolean available
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemRepository.findByIdAndCategoryId(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        item.setAvailable(available);

        return itemMapper.toResponse(item);
    }

    @Transactional
    public ItemResponse updateFeatured(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            Long itemId,
            boolean featured
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemRepository.findByIdAndCategoryId(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        item.setFeatured(featured);

        return itemMapper.toResponse(item);
    }

    @Transactional
    public void deleteItem(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            Long itemId
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemRepository.findByIdAndCategoryId(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        item.setActive(false);
    }

    @Transactional
    public ItemResponse updateImage(
            User user,
            Long businessId,
            Long catalogId,
            Long categoryId,
            Long itemId,
            MultipartFile file
    ) {
        Business business = findOwnedBusinessOrThrow(user, businessId);
        Catalog catalog = findCatalogInBusinessOrThrow(business.getId(), catalogId);
        findCategoryInCatalogOrThrow(catalog.getId(), categoryId);

        Item item = itemRepository.findByIdAndCategoryId(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));

        imageFileValidator.validate(file);

        String previousImageUrl = item.getImageUrl();

        String imageUrl = imageStorageService.store(file, ITEMS_FOLDER);
        item.setImageUrl(imageUrl);

        imageStorageService.delete(previousImageUrl);

        return itemMapper.toResponse(item);
    }

    private Business findOwnedBusinessOrThrow(User user, Long businessId) {
        return businessRepository.findByIdAndOwnerId(businessId, user.getId())
                .orElseThrow(() -> new BusinessNotFoundException(businessId));
    }

    private Catalog findCatalogInBusinessOrThrow(Long businessId, Long catalogId) {
        return catalogRepository.findByIdAndBusinessId(catalogId, businessId)
                .orElseThrow(() -> new CatalogNotFoundException(catalogId));
    }

    private Category findCategoryInCatalogOrThrow(Long catalogId, Long categoryId) {
        return categoryRepository.findByIdAndCatalogId(categoryId, catalogId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }
}
