package com.localia.api.item.service;

import com.localia.api.category.entity.Category;
import com.localia.api.category.exception.CategoryNotFoundException;
import com.localia.api.category.repository.CategoryRepository;
import com.localia.api.common.storage.ImageFileValidator;
import com.localia.api.common.storage.ImageStorageService;
import com.localia.api.item.dto.CreateItemRequest;
import com.localia.api.item.dto.ItemResponse;
import com.localia.api.item.dto.UpdateItemRequest;
import com.localia.api.item.entity.Item;
import com.localia.api.item.exception.InvalidItemException;
import com.localia.api.item.exception.ItemNotFoundException;
import com.localia.api.item.mapper.ItemMapper;
import com.localia.api.item.repository.ItemRepository;
import com.localia.api.team.service.BusinessAccessService;
import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class ItemService {

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final BusinessAccessService accessService;
    private final ItemMapper itemMapper;
    private final ItemOptionsUpdater optionsUpdater;
    private final ImageFileValidator imageFileValidator;
    private final ImageStorageService imageStorageService;

    public ItemService(
            ItemRepository itemRepository,
            CategoryRepository categoryRepository,
            BusinessAccessService accessService,
            ItemMapper itemMapper,
            ItemOptionsUpdater optionsUpdater,
            ImageFileValidator imageFileValidator,
            ImageStorageService imageStorageService
    ) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.accessService = accessService;
        this.itemMapper = itemMapper;
        this.optionsUpdater = optionsUpdater;
        this.imageFileValidator = imageFileValidator;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public ItemResponse createItem(
            User user,
            Long businessId,
            Long categoryId,
            CreateItemRequest request
    ) {
        accessService.requireOwner(user, businessId);
        Category category = findCategoryOrThrow(businessId, categoryId);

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

        validatePromotionalPrice(item);

        if (request.optionGroups() != null) {
            optionsUpdater.update(item, request.optionGroups());
        }

        Item savedItem = itemRepository.save(item);
        return itemMapper.toResponse(savedItem);
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> getItems(
            User user,
            Long businessId,
            Long categoryId
    ) {
        accessService.requireMember(user, businessId);
        findCategoryOrThrow(businessId, categoryId);

        List<Item> items = itemRepository.findAllByCategoryIdAndActiveTrueOrderByDisplayOrderAscIdAsc(categoryId);
        return itemMapper.toResponseList(items);
    }

    @Transactional(readOnly = true)
    public ItemResponse getItem(
            User user,
            Long businessId,
            Long categoryId,
            Long itemId
    ) {
        accessService.requireMember(user, businessId);
        Item item = findItemOrThrow(businessId, categoryId, itemId);

        return itemMapper.toResponse(item);
    }

    @Transactional
    public ItemResponse updateItem(
            User user,
            Long businessId,
            Long categoryId,
            Long itemId,
            UpdateItemRequest request
    ) {
        accessService.requireOwner(user, businessId);
        Item item = findItemOrThrow(businessId, categoryId, itemId);

        itemMapper.updateEntityFromRequest(request, item);
        item.setUnit(request.unit());
        item.setPromotionalPrice(request.promotionalPrice());

        validatePromotionalPrice(item);

        if (request.optionGroups() != null) {
            optionsUpdater.update(item, request.optionGroups());
        }

        // Las opciones nuevas reciben su id al guardarse.
        return itemMapper.toResponse(itemRepository.saveAndFlush(item));
    }

    @Transactional
    public ItemResponse updateAvailability(
            User user,
            Long businessId,
            Long categoryId,
            Long itemId,
            boolean available
    ) {
        accessService.requireMember(user, businessId);
        Item item = findItemOrThrow(businessId, categoryId, itemId);

        item.setAvailable(available);

        return itemMapper.toResponse(item);
    }

    @Transactional
    public ItemResponse updateFeatured(
            User user,
            Long businessId,
            Long categoryId,
            Long itemId,
            boolean featured
    ) {
        accessService.requireOwner(user, businessId);
        Item item = findItemOrThrow(businessId, categoryId, itemId);

        item.setFeatured(featured);

        return itemMapper.toResponse(item);
    }

    @Transactional
    public void deleteItem(
            User user,
            Long businessId,
            Long categoryId,
            Long itemId
    ) {
        accessService.requireOwner(user, businessId);
        Item item = findItemOrThrow(businessId, categoryId, itemId);

        item.setActive(false);
    }

    @Transactional
    public ItemResponse updateImage(
            User user,
            Long businessId,
            Long categoryId,
            Long itemId,
            MultipartFile file
    ) {
        accessService.requireOwner(user, businessId);
        Item item = findItemOrThrow(businessId, categoryId, itemId);

        imageFileValidator.validate(file);

        String previousImageUrl = item.getImageUrl();

        String imageUrl = imageStorageService.store(file, "items/" + item.getId());
        item.setImageUrl(imageUrl);

        imageStorageService.delete(previousImageUrl);

        return itemMapper.toResponse(item);
    }

    private Category findCategoryOrThrow(Long businessId, Long categoryId) {
        return categoryRepository.findByIdAndBusinessIdAndActiveTrue(categoryId, businessId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }

    private Item findItemOrThrow(Long businessId, Long categoryId, Long itemId) {
        findCategoryOrThrow(businessId, categoryId);

        return itemRepository.findByIdAndCategoryIdAndActiveTrue(itemId, categoryId)
                .orElseThrow(() -> new ItemNotFoundException(itemId));
    }

    private void validatePromotionalPrice(Item item) {
        if (item.getPromotionalPrice() != null
                && item.getPromotionalPrice().compareTo(item.getPrice()) >= 0) {
            throw new InvalidItemException("El precio promocional debe ser menor que el precio normal.");
        }
    }
}
